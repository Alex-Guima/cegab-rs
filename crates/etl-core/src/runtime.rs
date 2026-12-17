//! Execution runtime: one reader task and one writer task per partition, joined by a
//! bounded channel, with partitions scheduled up to `parallelism` at a time.

use std::sync::Arc;
use std::time::Duration;

use arrow::datatypes::SchemaRef;

use crate::{Result, Sink, Source, Transform};

#[derive(Debug, Clone)]
pub struct ExecConfig {
    /// Partitions processed at the same time.
    pub parallelism: usize,
    /// Batches buffered between a partition's reader and writer.
    pub channel_capacity: usize,
    /// Upper bound on bytes of batches in flight across all partitions.
    pub memory_limit_bytes: usize,
}

#[derive(Debug, Default, Clone, PartialEq)]
pub struct RunStats {
    pub partitions: usize,
    pub rows_read: u64,
    pub rows_written: u64,
    pub elapsed: Duration,
}

/// A linear batch pipeline: one source, a chain of transforms, one sink.
pub struct Pipeline {
    pub name: String,
    pub source: Arc<dyn Source>,
    pub transforms: Vec<Box<dyn Transform>>,
    pub sink: Arc<dyn Sink>,
    pub config: ExecConfig,
}

impl Pipeline {
    /// Resolve the output schema without moving any data.
    pub async fn plan(&self) -> Result<SchemaRef> {
        todo!()
    }

    /// Run every partition, then commit the sink (or abort it on failure).
    pub async fn run(&self) -> Result<RunStats> {
        todo!()
    }
}
