use std::pin::Pin;

use arrow::array::RecordBatch;
use arrow::datatypes::SchemaRef;
use async_trait::async_trait;
use futures::Stream;

use crate::Result;

/// A stream of batches. Bounded for batch sources; a streaming source (Kafka) yields forever.
pub type BatchStream = Pin<Box<dyn Stream<Item = Result<RecordBatch>> + Send>>;

/// A half-open range `[start, end)` on an integer key column, used to split a table
/// into slices that can be read concurrently. `end == None` means unbounded.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct KeyRange {
    pub column: String,
    pub start: i64,
    pub end: Option<i64>,
}

/// One independently readable slice of a source.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Partition {
    pub index: usize,
    /// `None` reads the whole source in this partition.
    pub range: Option<KeyRange>,
}

impl Partition {
    pub fn whole() -> Self {
        Self {
            index: 0,
            range: None,
        }
    }
}

#[async_trait]
pub trait Source: Send + Sync {
    fn name(&self) -> &str;

    /// Schema of every batch this source yields.
    async fn schema(&self) -> Result<SchemaRef>;

    /// Split the source into at most `target` partitions. Returning fewer is fine.
    async fn partitions(&self, target: usize) -> Result<Vec<Partition>>;

    /// Open a stream over one partition.
    async fn read(&self, partition: &Partition) -> Result<BatchStream>;
}
