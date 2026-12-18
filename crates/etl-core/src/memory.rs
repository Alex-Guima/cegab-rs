//! Memory accounting: a byte budget for in-flight batches that applies backpressure
//! to sources when the pipeline is full. Spilling to disk will plug in here.

use std::sync::Arc;

use tokio::sync::{OwnedSemaphorePermit, Semaphore, TryAcquireError};

use crate::{EtlError, Result};

/// Caps the bytes held by in-flight batches across the whole pipeline.
///
/// Each semaphore permit is one byte. Waiters are served in FIFO order, so a large
/// request is not overtaken forever by small ones. A request larger than the whole
/// pool is clamped to the pool's limit: it waits until the pool is empty and then
/// runs alone, instead of waiting forever.
#[derive(Clone, Debug)]
pub struct MemoryPool {
    semaphore: Arc<Semaphore>,
    limit: usize,
}

/// Memory held until dropped.
#[derive(Debug)]
pub struct Reservation {
    _permit: Option<OwnedSemaphorePermit>,
    bytes: usize,
}

impl MemoryPool {
    /// A pool of `limit_bytes`. The limit is raised to 1 byte if 0, and lowered to the
    /// most a semaphore can hold.
    pub fn new(limit_bytes: usize) -> Self {
        let limit = limit_bytes.clamp(1, Semaphore::MAX_PERMITS);
        Self {
            semaphore: Arc::new(Semaphore::new(limit)),
            limit,
        }
    }

    /// The pool's size in bytes.
    pub fn limit(&self) -> usize {
        self.limit
    }

    /// Bytes not reserved right now.
    pub fn available(&self) -> usize {
        self.semaphore.available_permits()
    }

    /// Waits until `bytes` are free, then holds them until the reservation is dropped.
    pub async fn reserve(&self, bytes: usize) -> Result<Reservation> {
        let held = self.clamp(bytes);
        if held == 0 {
            return Ok(Reservation::empty());
        }
        let permit = Arc::clone(&self.semaphore)
            .acquire_many_owned(held)
            .await
            .map_err(|e| EtlError::Execution(format!("memory pool: {e}")))?;
        Ok(Reservation {
            _permit: Some(permit),
            bytes: held as usize,
        })
    }

    /// Reserves `bytes` if they are free now; `None` if the caller would have to wait.
    pub fn try_reserve(&self, bytes: usize) -> Result<Option<Reservation>> {
        let held = self.clamp(bytes);
        if held == 0 {
            return Ok(Some(Reservation::empty()));
        }
        match Arc::clone(&self.semaphore).try_acquire_many_owned(held) {
            Ok(permit) => Ok(Some(Reservation {
                _permit: Some(permit),
                bytes: held as usize,
            })),
            Err(TryAcquireError::NoPermits) => Ok(None),
            Err(e @ TryAcquireError::Closed) => {
                Err(EtlError::Execution(format!("memory pool: {e}")))
            }
        }
    }

    /// Bytes actually held for a request: at most the pool's limit, and at most what
    /// one semaphore acquisition can take (`u32::MAX`).
    fn clamp(&self, bytes: usize) -> u32 {
        let bytes = bytes.min(self.limit);
        u32::try_from(bytes).unwrap_or(u32::MAX)
    }
}

impl Reservation {
    fn empty() -> Self {
        Self {
            _permit: None,
            bytes: 0,
        }
    }

    /// Bytes this reservation holds (after clamping to the pool's limit).
    pub fn bytes(&self) -> usize {
        self.bytes
    }
}

#[cfg(test)]
mod tests {
    use std::time::Duration;

    use super::*;

    #[tokio::test]
    async fn reserves_and_releases() {
        let pool = MemoryPool::new(100);
        let a = pool.reserve(60).await.unwrap();
        assert_eq!(a.bytes(), 60);
        assert_eq!(pool.available(), 40);
        drop(a);
        assert_eq!(pool.available(), 100);
    }

    #[tokio::test]
    async fn waits_until_memory_is_released() {
        let pool = MemoryPool::new(100);
        let held = pool.reserve(80).await.unwrap();

        let waiter = {
            let pool = pool.clone();
            tokio::spawn(async move { pool.reserve(50).await.unwrap().bytes() })
        };
        tokio::time::sleep(Duration::from_millis(20)).await;
        assert!(!waiter.is_finished(), "must wait while the pool is full");

        drop(held);
        let got = tokio::time::timeout(Duration::from_secs(1), waiter)
            .await
            .expect("must proceed once memory is released")
            .unwrap();
        assert_eq!(got, 50);
    }

    #[tokio::test]
    async fn oversized_request_is_clamped_to_the_limit() {
        let pool = MemoryPool::new(100);
        let r = pool.reserve(1_000).await.unwrap();
        assert_eq!(r.bytes(), 100);
        assert_eq!(pool.available(), 0);
    }

    #[tokio::test]
    async fn zero_bytes_never_waits() {
        let pool = MemoryPool::new(10);
        let _full = pool.reserve(10).await.unwrap();
        let r = pool.reserve(0).await.unwrap();
        assert_eq!(r.bytes(), 0);
    }

    #[test]
    fn try_reserve_does_not_wait() {
        let pool = MemoryPool::new(100);
        let a = pool.try_reserve(70).unwrap().unwrap();
        assert!(pool.try_reserve(40).unwrap().is_none());
        drop(a);
        assert_eq!(pool.try_reserve(40).unwrap().unwrap().bytes(), 40);
    }

    #[test]
    fn zero_limit_becomes_one_byte() {
        assert_eq!(MemoryPool::new(0).limit(), 1);
    }
}
