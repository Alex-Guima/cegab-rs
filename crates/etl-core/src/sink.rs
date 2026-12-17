use arrow::array::RecordBatch;
use arrow::datatypes::SchemaRef;
use async_trait::async_trait;

use crate::Result;

#[derive(Debug, Default, Clone, Copy, PartialEq, Eq)]
pub struct WriteStats {
    pub rows: u64,
    pub batches: u64,
}

#[async_trait]
pub trait Sink: Send + Sync {
    fn name(&self) -> &str;

    /// Open a writer for one partition. Writers run concurrently.
    async fn open(&self, schema: SchemaRef, partition: usize) -> Result<Box<dyn SinkWriter>>;

    /// Called once after every writer closed successfully. Sinks with commit
    /// semantics (rename staged files, commit a transaction) do it here.
    async fn commit(&self) -> Result<()> {
        Ok(())
    }

    /// Called if the run failed, to discard staged output.
    async fn abort(&self) -> Result<()> {
        Ok(())
    }
}

#[async_trait]
pub trait SinkWriter: Send {
    async fn write(&mut self, batch: RecordBatch) -> Result<()>;
    async fn close(self: Box<Self>) -> Result<WriteStats>;
}
