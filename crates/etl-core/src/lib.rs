//! Core of the Motor ETL engine.
//!
//! Data moves through a pipeline as Arrow [`RecordBatch`]es:
//!
//! ```text
//!   Source ──partitions──▶ [reader task] ──bounded channel──▶ [writer task] ──▶ Sink
//!                            transforms run here                 one per partition
//! ```
//!
//! * A [`Source`] splits its data into independent [`Partition`]s that are read in parallel.
//! * [`Transform`]s are pure, synchronous batch-to-batch functions (CPU work).
//! * A [`Sink`] opens one [`SinkWriter`] per partition and commits once all of them succeed.
//! * The [`MemoryPool`] caps the bytes of in-flight batches, so a fast source cannot
//!   run ahead of a slow sink and exhaust memory.

pub mod error;
pub mod memory;
pub mod runtime;
pub mod sink;
pub mod source;
pub mod transform;

pub use arrow;
pub use arrow::array::RecordBatch;
pub use arrow::datatypes::SchemaRef;

pub use error::{EtlError, Result};
pub use memory::{MemoryPool, Reservation};
pub use runtime::{ExecConfig, Pipeline, RunStats};
pub use sink::{Sink, SinkWriter, WriteStats};
pub use source::{BatchStream, KeyRange, Partition, Source};
pub use transform::Transform;
