//! Keep, reorder and rename columns.

use etl_core::{RecordBatch, Result, SchemaRef, Transform};

pub struct Select {
    /// `(source column, output name)`
    pub columns: Vec<(String, String)>,
}

impl Transform for Select {
    fn name(&self) -> &str {
        "select"
    }

    fn output_schema(&self, _input: &SchemaRef) -> Result<SchemaRef> {
        todo!()
    }

    fn apply(&self, _batch: RecordBatch) -> Result<Option<RecordBatch>> {
        todo!()
    }
}
