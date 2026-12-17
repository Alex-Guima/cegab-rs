use arrow::array::RecordBatch;
use arrow::datatypes::SchemaRef;

use crate::Result;

/// A synchronous, stateless batch-to-batch transformation.
///
/// Stateful operators (aggregations, joins) will get their own trait, because they
/// need to see every partition and may need to spill to disk.
pub trait Transform: Send + Sync {
    fn name(&self) -> &str;

    /// Schema produced for a given input schema. Called once when the plan is built,
    /// so configuration errors (unknown column, bad literal) fail before any data moves.
    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef>;

    /// Transform one batch. Returning `None` drops it (for example, everything was filtered out).
    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>>;
}
