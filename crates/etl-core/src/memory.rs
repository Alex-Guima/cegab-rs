//! Memory accounting: a byte budget for in-flight batches that applies backpressure
//! to sources when the pipeline is full. Spilling to disk will plug in here.

/// Caps the bytes held by in-flight batches across the whole pipeline.
#[derive(Clone, Debug)]
pub struct MemoryPool {
    // TODO: semaphore-based byte budget
}

/// Memory held until dropped.
#[derive(Debug)]
pub struct Reservation {
    // TODO: owned permit
}

impl MemoryPool {
    pub fn new(_limit_bytes: usize) -> Self {
        todo!()
    }

    pub async fn reserve(&self, _bytes: usize) -> crate::Result<Reservation> {
        todo!()
    }
}
