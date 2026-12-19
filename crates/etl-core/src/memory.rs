//! Memory accounting: a byte budget for in-flight batches that applies backpressure
//! to sources when the pipeline is full. Spilling to disk will plug in here.
//!
//! The budget is a fair (FIFO) Tokio semaphore. One permit stands for `unit` bytes,
//! where `unit` is 1 for limits up to `u32::MAX` bytes and grows just enough above
//! that for any single reservation to fit in one `acquire_many` call. The number of
//! permits is `limit / unit` rounded down, so the reserved bytes never exceed the
//! limit; exact byte counts are kept apart for [`MemoryPool::used`] and
//! [`MemoryPool::peak`].

use std::sync::Arc;
use std::sync::atomic::{AtomicUsize, Ordering};

use tokio::sync::{OwnedSemaphorePermit, Semaphore};

use crate::{EtlError, Result};

#[derive(Debug)]
struct Inner {
    semaphore: Arc<Semaphore>,
    limit: usize,
    unit: usize,
    units: usize,
    used: AtomicUsize,
    peak: AtomicUsize,
}

impl Inner {
    fn units_for(&self, bytes: usize) -> usize {
        bytes.div_ceil(self.unit)
    }

    fn check(&self, bytes: usize) -> Result<usize> {
        let units = self.units_for(bytes);
        if bytes > self.limit || units > self.units {
            return Err(EtlError::Execution(format!(
                "batch de {bytes} bytes excede o limite do pool de memória de {} bytes; \
                 reduza batch_size ou aumente memory_limit_mb",
                self.limit
            )));
        }
        Ok(units)
    }

    fn add(&self, bytes: usize) {
        let now = self.used.fetch_add(bytes, Ordering::SeqCst) + bytes;
        self.peak.fetch_max(now, Ordering::SeqCst);
    }

    fn sub(&self, bytes: usize) {
        self.used.fetch_sub(bytes, Ordering::SeqCst);
    }
}

/// Caps the bytes held by in-flight batches across the whole pipeline.
///
/// Clones share the same budget.
#[derive(Clone, Debug)]
pub struct MemoryPool {
    inner: Arc<Inner>,
}

/// Memory held until dropped.
#[derive(Debug)]
pub struct Reservation {
    pool: Arc<Inner>,
    bytes: usize,
    permit: Option<OwnedSemaphorePermit>,
}

impl MemoryPool {
    pub fn new(limit_bytes: usize) -> Self {
        let unit = limit_bytes.div_ceil(u32::MAX as usize).max(1);
        let units = (limit_bytes / unit).min(Semaphore::MAX_PERMITS);
        Self {
            inner: Arc::new(Inner {
                semaphore: Arc::new(Semaphore::new(units)),
                limit: limit_bytes,
                unit,
                units,
                used: AtomicUsize::new(0),
                peak: AtomicUsize::new(0),
            }),
        }
    }

    /// Reserves `bytes`, waiting (in FIFO order) while the budget is full.
    ///
    /// Fails at once, without waiting, when `bytes` is larger than the whole limit.
    /// Dropping the returned future while it waits reserves nothing.
    pub async fn reserve(&self, bytes: usize) -> Result<Reservation> {
        let units = self.inner.check(bytes)?;
        let permit = acquire(&self.inner, units).await?;
        self.inner.add(bytes);
        Ok(Reservation {
            pool: self.inner.clone(),
            bytes,
            permit,
        })
    }

    /// Like [`reserve`](Self::reserve), but returns `None` instead of waiting.
    pub fn try_reserve(&self, bytes: usize) -> Option<Reservation> {
        let units = self.inner.check(bytes).ok()?;
        let permit = try_acquire(&self.inner, units)?;
        self.inner.add(bytes);
        Some(Reservation {
            pool: self.inner.clone(),
            bytes,
            permit,
        })
    }

    /// Bytes reserved right now.
    pub fn used(&self) -> usize {
        self.inner.used.load(Ordering::SeqCst)
    }

    /// The budget, in bytes.
    pub fn limit(&self) -> usize {
        self.inner.limit
    }

    /// Highest [`used`](Self::used) value since the pool was created.
    pub fn peak(&self) -> usize {
        self.inner.peak.load(Ordering::SeqCst)
    }
}

impl Reservation {
    /// Bytes held by this reservation.
    pub fn size(&self) -> usize {
        self.bytes
    }

    /// Changes the size of this reservation. Shrinking returns the difference to the
    /// pool at once; growing waits like [`MemoryPool::reserve`] and fails the same way
    /// when `new_bytes` is larger than the whole limit.
    ///
    /// Growing while holding memory can deadlock if every holder waits to grow at the
    /// same time; callers that may grow should prefer [`try_resize`](Self::try_resize).
    pub async fn resize(&mut self, new_bytes: usize) -> Result<()> {
        if new_bytes <= self.bytes {
            self.shrink(new_bytes);
            return Ok(());
        }
        let extra = self.extra_units(new_bytes)?;
        let more = acquire(&self.pool, extra).await?;
        self.grow(new_bytes, more);
        Ok(())
    }

    /// Like [`resize`](Self::resize), but fails instead of waiting when growing needs
    /// memory that is not free right now. On failure the reservation is unchanged.
    pub fn try_resize(&mut self, new_bytes: usize) -> Result<()> {
        if new_bytes <= self.bytes {
            self.shrink(new_bytes);
            return Ok(());
        }
        let extra = self.extra_units(new_bytes)?;
        let more = try_acquire(&self.pool, extra).ok_or_else(|| {
            EtlError::Execution(format!(
                "sem memória livre no pool para crescer a reserva para {new_bytes} bytes"
            ))
        })?;
        self.grow(new_bytes, more);
        Ok(())
    }

    fn held_units(&self) -> usize {
        self.permit.as_ref().map_or(0, |p| p.num_permits())
    }

    fn extra_units(&self, new_bytes: usize) -> Result<usize> {
        let units = self.pool.check(new_bytes)?;
        Ok(units - self.held_units())
    }

    fn shrink(&mut self, new_bytes: usize) {
        // Account first, release permits after: the other order lets a waiter add its
        // bytes before ours are subtracted, and `used` would briefly exceed the limit.
        self.pool.sub(self.bytes - new_bytes);
        self.bytes = new_bytes;
        let keep = self.pool.units_for(new_bytes);
        let release = self.held_units() - keep;
        if release > 0 {
            if let Some(permit) = self.permit.as_mut() {
                drop(permit.split(release));
            }
            if keep == 0 {
                self.permit = None;
            }
        }
    }

    fn grow(&mut self, new_bytes: usize, more: Option<OwnedSemaphorePermit>) {
        match (self.permit.as_mut(), more) {
            (Some(permit), Some(more)) => permit.merge(more),
            (None, Some(more)) => self.permit = Some(more),
            (_, None) => {}
        }
        self.pool.add(new_bytes - self.bytes);
        self.bytes = new_bytes;
    }
}

impl Drop for Reservation {
    fn drop(&mut self) {
        // The permit (if any) goes back to the semaphore when it is dropped right after.
        self.pool.sub(self.bytes);
    }
}

async fn acquire(inner: &Arc<Inner>, units: usize) -> Result<Option<OwnedSemaphorePermit>> {
    if units == 0 {
        return Ok(None);
    }
    // `check` guarantees `units <= u32::MAX`; the semaphore is never closed.
    let permit = inner
        .semaphore
        .clone()
        .acquire_many_owned(units as u32)
        .await
        .map_err(|e| EtlError::Execution(format!("pool de memória fechado: {e}")))?;
    Ok(Some(permit))
}

fn try_acquire(inner: &Arc<Inner>, units: usize) -> Option<Option<OwnedSemaphorePermit>> {
    if units == 0 {
        return Some(None);
    }
    inner
        .semaphore
        .clone()
        .try_acquire_many_owned(units as u32)
        .ok()
        .map(Some)
}

#[cfg(test)]
mod tests {
    use std::time::Duration;

    use super::*;

    fn pending<F: std::future::Future>(f: F) -> bool {
        // Polls once with a no-op waker.
        let mut f = std::pin::pin!(f);
        let waker = std::task::Waker::noop();
        let mut cx = std::task::Context::from_waker(waker);
        f.as_mut().poll(&mut cx).is_pending()
    }

    #[test]
    fn new_keeps_exact_limit() {
        assert_eq!(MemoryPool::new(1_048_576).limit(), 1_048_576);
    }

    #[tokio::test]
    async fn reserve_within_limit_is_immediate() {
        let pool = MemoryPool::new(1000);
        let r = pool.reserve(600).await.unwrap();
        assert_eq!(pool.used(), 600);
        assert_eq!(r.size(), 600);
    }

    #[tokio::test]
    async fn reserve_waits_until_release() {
        let pool = MemoryPool::new(1000);
        let first = pool.reserve(600).await.unwrap();
        let p2 = pool.clone();
        let waiter = tokio::spawn(async move { p2.reserve(500).await.unwrap() });
        tokio::time::sleep(Duration::from_millis(50)).await;
        assert!(!waiter.is_finished());
        assert_eq!(pool.used(), 600);
        drop(first);
        let second = tokio::time::timeout(Duration::from_secs(1), waiter)
            .await
            .unwrap()
            .unwrap();
        assert_eq!(pool.used(), 500);
        drop(second);
        assert_eq!(pool.used(), 0);
    }

    #[tokio::test]
    async fn drop_returns_bytes() {
        let pool = MemoryPool::new(1000);
        let r = pool.reserve(600).await.unwrap();
        drop(r);
        assert_eq!(pool.used(), 0);
    }

    #[tokio::test]
    async fn larger_than_limit_fails_at_once() {
        let pool = MemoryPool::new(1000);
        let err = pool.reserve(1001).await.unwrap_err().to_string();
        assert!(err.contains("1001") && err.contains("1000"), "{err}");
        assert_eq!(pool.used(), 0);
    }

    #[tokio::test]
    async fn waiters_are_served_fifo() {
        let pool = MemoryPool::new(1000);
        let all = pool.reserve(1000).await.unwrap();
        let order = Arc::new(std::sync::Mutex::new(Vec::new()));
        let (p1, o1) = (pool.clone(), order.clone());
        let big = tokio::spawn(async move {
            let r = p1.reserve(800).await.unwrap();
            o1.lock().unwrap().push(800);
            r
        });
        tokio::time::sleep(Duration::from_millis(20)).await;
        let (p2, o2) = (pool.clone(), order.clone());
        let small = tokio::spawn(async move {
            let r = p2.reserve(100).await.unwrap();
            o2.lock().unwrap().push(100);
            r
        });
        tokio::time::sleep(Duration::from_millis(20)).await;
        drop(all);
        let _big = big.await.unwrap();
        let _small = small.await.unwrap();
        assert_eq!(*order.lock().unwrap(), vec![800, 100]);
    }

    #[tokio::test]
    async fn clones_share_the_budget() {
        let pool = MemoryPool::new(1000);
        let a = pool.clone();
        let _r = a.reserve(600).await.unwrap();
        assert_eq!(pool.used(), 600);
    }

    #[tokio::test]
    async fn peak_tracks_highest_use() {
        let pool = MemoryPool::new(1000);
        drop(pool.reserve(600).await.unwrap());
        let _r = pool.reserve(300).await.unwrap();
        assert_eq!(pool.peak(), 600);
        assert_eq!(pool.used(), 300);
    }

    #[tokio::test]
    async fn zero_bytes_is_immediate_even_when_full() {
        let pool = MemoryPool::new(1000);
        let _all = pool.reserve(1000).await.unwrap();
        let z = pool.reserve(0).await.unwrap();
        assert_eq!(z.size(), 0);
        assert_eq!(pool.used(), 1000);
    }

    #[tokio::test]
    async fn try_reserve_does_not_wait() {
        let pool = MemoryPool::new(1000);
        let _all = pool.reserve(1000).await.unwrap();
        assert!(pool.try_reserve(1).is_none());
    }

    #[tokio::test]
    async fn zero_limit_rejects_any_positive_reserve() {
        let pool = MemoryPool::new(0);
        assert!(pool.reserve(1).await.is_err());
        assert!(pool.reserve(0).await.is_ok());
    }

    #[tokio::test]
    async fn large_limits_above_u32_work() {
        let limit = 6 * 1024 * 1024 * 1024_usize; // 6 GiB
        let pool = MemoryPool::new(limit);
        let r = pool.reserve(5 * 1024 * 1024 * 1024).await.unwrap();
        assert_eq!(pool.used(), 5 * 1024 * 1024 * 1024);
        assert!(pool.try_reserve(2 * 1024 * 1024 * 1024).is_none());
        drop(r);
        let _full = pool.reserve(limit).await.unwrap();
        assert_eq!(pool.used(), limit);
    }

    #[tokio::test]
    async fn resize_shrinks_and_grows() {
        let pool = MemoryPool::new(1000);
        let mut r = pool.reserve(600).await.unwrap();
        r.resize(200).await.unwrap();
        assert_eq!((r.size(), pool.used()), (200, 200));
        r.resize(900).await.unwrap();
        assert_eq!((r.size(), pool.used()), (900, 900));
        assert!(r.resize(1200).await.is_err());
        assert_eq!(pool.used(), 900, "failed resize keeps the reservation");
        r.resize(0).await.unwrap();
        assert_eq!(pool.used(), 0);
        r.resize(10).await.unwrap();
        assert_eq!(pool.used(), 10);
        drop(r);
        assert_eq!(pool.used(), 0);
    }

    #[tokio::test]
    async fn resize_grow_waits_for_free_memory() {
        let pool = MemoryPool::new(1000);
        let other = pool.reserve(500).await.unwrap();
        let mut r = pool.reserve(400).await.unwrap();
        let p = pool.clone();
        let grow = tokio::spawn(async move {
            r.resize(700).await.unwrap();
            r
        });
        tokio::time::sleep(Duration::from_millis(30)).await;
        assert!(!grow.is_finished());
        drop(other);
        let r = grow.await.unwrap();
        assert_eq!((r.size(), p.used()), (700, 700));
    }

    #[tokio::test]
    async fn try_resize_fails_without_waiting() {
        let pool = MemoryPool::new(1000);
        let _other = pool.reserve(500).await.unwrap();
        let mut r = pool.reserve(400).await.unwrap();
        assert!(r.try_resize(700).is_err());
        assert_eq!((r.size(), pool.used()), (400, 900));
        r.try_resize(100).unwrap();
        assert_eq!(pool.used(), 600);
    }

    #[tokio::test]
    async fn panic_while_holding_returns_bytes() {
        let pool = MemoryPool::new(1000);
        let p = pool.clone();
        let task = tokio::spawn(async move {
            let _r = p.reserve(700).await.unwrap();
            panic!("pânico de teste com reserva viva");
        });
        assert!(task.await.is_err());
        assert_eq!(pool.used(), 0);
    }

    #[tokio::test(flavor = "multi_thread", worker_threads = 4)]
    async fn stress_never_exceeds_limit() {
        let pool = MemoryPool::new(10_000);
        let deadline = std::time::Instant::now() + Duration::from_millis(500);
        let mut tasks = Vec::new();
        for t in 0..64_usize {
            let p = pool.clone();
            tasks.push(tokio::spawn(async move {
                let mut i = 0_usize;
                while std::time::Instant::now() < deadline {
                    let bytes = 1 + (t * 131 + i * 17) % 3000;
                    let mut r = p.reserve(bytes).await.unwrap();
                    assert!(p.used() <= p.limit());
                    if i % 3 == 0 {
                        r.resize(bytes / 2).await.unwrap();
                    }
                    tokio::task::yield_now().await;
                    drop(r);
                    i += 1;
                }
            }));
        }
        for t in tasks {
            t.await.unwrap();
        }
        assert_eq!(pool.used(), 0);
        assert!(pool.peak() <= pool.limit());
    }

    #[test]
    fn cancelled_wait_leaks_nothing() {
        let rt = tokio::runtime::Builder::new_current_thread()
            .build()
            .unwrap();
        rt.block_on(async {
            let pool = MemoryPool::new(1000);
            let held = pool.reserve(900).await.unwrap();
            assert!(pending(pool.reserve(500)));
            drop(held);
            assert_eq!(pool.used(), 0);
            let _r = pool.reserve(1000).await.unwrap();
            assert_eq!(pool.used(), 1000);
        });
    }
}
