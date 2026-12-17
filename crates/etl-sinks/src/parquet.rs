//! Parquet sink: one file per partition, staged in `<dir>/_staging` until commit.

use std::path::PathBuf;

use async_trait::async_trait;
use etl_core::{Result, SchemaRef, Sink, SinkWriter};

pub struct ParquetSink {
    pub dir: PathBuf,
}

#[async_trait]
impl Sink for ParquetSink {
    fn name(&self) -> &str {
        "parquet"
    }

    async fn open(&self, _schema: SchemaRef, _partition: usize) -> Result<Box<dyn SinkWriter>> {
        todo!()
    }

    async fn commit(&self) -> Result<()> {
        todo!()
    }

    async fn abort(&self) -> Result<()> {
        todo!()
    }
}
