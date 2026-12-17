//! Filter rows by a predicate such as `amount > 100`.

use etl_core::{RecordBatch, Result, SchemaRef, Transform};

pub struct Filter {
    pub predicate: String,
}

impl Transform for Filter {
    fn name(&self) -> &str {
        "filter"
    }

    fn output_schema(&self, _input: &SchemaRef) -> Result<SchemaRef> {
        todo!()
    }

    fn apply(&self, _batch: RecordBatch) -> Result<Option<RecordBatch>> {
        todo!()
    }
}
