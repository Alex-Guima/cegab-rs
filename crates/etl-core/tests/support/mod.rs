//! Test doubles for the runtime: an in-memory source and a recording sink.

#![allow(dead_code)]

use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::{Arc, Mutex};
use std::time::Duration;

use async_trait::async_trait;
use etl_core::arrow::array::{ArrayRef, Int64Array, RecordBatch};
use etl_core::arrow::datatypes::{DataType, Field, Schema, SchemaRef};
use etl_core::{
    BatchStream, EtlError, Partition, Result, Sink, SinkWriter, Source, Transform, WriteStats,
};
use futures::StreamExt;

/// Schema `id: Int64, amount: Int64` used by every helper here.
pub fn schema() -> SchemaRef {
    Arc::new(Schema::new(vec![
        Field::new("id", DataType::Int64, false),
        Field::new("amount", DataType::Int64, true),
    ]))
}

/// A batch of `rows` rows with ids starting at `start` and `amount = id % 200`.
pub fn batch(start: i64, rows: usize) -> RecordBatch {
    let ids: Vec<i64> = (start..start + rows as i64).collect();
    let amounts: Vec<i64> = ids.iter().map(|i| i % 200).collect();
    RecordBatch::try_new(
        schema(),
        vec![
            Arc::new(Int64Array::from(ids)) as ArrayRef,
            Arc::new(Int64Array::from(amounts)) as ArrayRef,
        ],
    )
    .unwrap()
}

/// A batch whose `amount` column is Utf8 instead of Int64 (schema drift).
pub fn drifted_batch() -> RecordBatch {
    let schema = Arc::new(Schema::new(vec![
        Field::new("id", DataType::Int64, false),
        Field::new("amount", DataType::Utf8, true),
    ]));
    RecordBatch::try_new(
        schema,
        vec![
            Arc::new(Int64Array::from(vec![1_i64])) as ArrayRef,
            Arc::new(etl_core::arrow::array::StringArray::from(vec!["x"])) as ArrayRef,
        ],
    )
    .unwrap()
}

/// What one partition of [`MemSource`] yields.
#[derive(Clone)]
pub enum Item {
    Batch(RecordBatch),
    Fail(String),
}

/// In-memory source: each partition is a list of batches or injected failures.
pub struct MemSource {
    pub partitions: Vec<Vec<Item>>,
    pub delay: Option<Duration>,
    pub reads: AtomicUsize,
    pub schema_calls: AtomicUsize,
    pub fail_schema: Option<String>,
}

impl MemSource {
    /// `partitions` partitions of `batches` batches of `rows` rows each.
    pub fn uniform(partitions: usize, batches: usize, rows: usize) -> Self {
        let mut next = 0_i64;
        let parts = (0..partitions)
            .map(|_| {
                (0..batches)
                    .map(|_| {
                        let b = batch(next, rows);
                        next += rows as i64;
                        Item::Batch(b)
                    })
                    .collect()
            })
            .collect();
        Self::new(parts)
    }

    pub fn new(partitions: Vec<Vec<Item>>) -> Self {
        Self {
            partitions,
            delay: None,
            reads: AtomicUsize::new(0),
            schema_calls: AtomicUsize::new(0),
            fail_schema: None,
        }
    }

    pub fn with_delay(mut self, delay: Duration) -> Self {
        self.delay = Some(delay);
        self
    }
}

#[async_trait]
impl Source for MemSource {
    fn name(&self) -> &str {
        "mem"
    }

    async fn schema(&self) -> Result<SchemaRef> {
        self.schema_calls.fetch_add(1, Ordering::SeqCst);
        match &self.fail_schema {
            Some(m) => Err(EtlError::source("mem", m)),
            None => Ok(schema()),
        }
    }

    async fn partitions(&self, target: usize) -> Result<Vec<Partition>> {
        Ok((0..self.partitions.len().min(target.max(1)))
            .map(|index| Partition { index, range: None })
            .collect())
    }

    async fn read(&self, partition: &Partition) -> Result<BatchStream> {
        self.reads.fetch_add(1, Ordering::SeqCst);
        let items = self.partitions[partition.index].clone();
        let delay = self.delay;
        let stream = futures::stream::iter(items).then(move |item| async move {
            if let Some(d) = delay {
                tokio::time::sleep(d).await;
            }
            match item {
                Item::Batch(b) => Ok(b),
                Item::Fail(m) => Err(EtlError::source("mem", m)),
            }
        });
        Ok(Box::pin(stream))
    }
}

/// Counters shared by [`RecordingSink`] and its writers.
#[derive(Default)]
pub struct SinkLog {
    pub opens: AtomicUsize,
    pub commits: AtomicUsize,
    pub aborts: AtomicUsize,
    pub active: AtomicUsize,
    pub max_active: AtomicUsize,
    pub rows: AtomicUsize,
    pub batches: Mutex<Vec<RecordBatch>>,
}

/// Sink that records every call; writes can be slowed down or made to fail.
#[derive(Clone, Default)]
pub struct RecordingSink {
    pub log: Arc<SinkLog>,
    pub write_delay: Option<Duration>,
    pub fail_partition: Option<usize>,
    pub fail_commit: bool,
}

#[async_trait]
impl Sink for RecordingSink {
    fn name(&self) -> &str {
        "recording"
    }

    async fn open(&self, _schema: SchemaRef, partition: usize) -> Result<Box<dyn SinkWriter>> {
        self.log.opens.fetch_add(1, Ordering::SeqCst);
        let now = self.log.active.fetch_add(1, Ordering::SeqCst) + 1;
        self.log.max_active.fetch_max(now, Ordering::SeqCst);
        Ok(Box::new(RecordingWriter {
            log: self.log.clone(),
            delay: self.write_delay,
            fail: self.fail_partition == Some(partition),
            partition,
            rows: 0,
            batches: 0,
        }))
    }

    async fn commit(&self) -> Result<()> {
        self.log.commits.fetch_add(1, Ordering::SeqCst);
        if self.fail_commit {
            return Err(EtlError::sink("recording", "commit falhou"));
        }
        Ok(())
    }

    async fn abort(&self) -> Result<()> {
        self.log.aborts.fetch_add(1, Ordering::SeqCst);
        Ok(())
    }
}

pub struct RecordingWriter {
    log: Arc<SinkLog>,
    delay: Option<Duration>,
    fail: bool,
    partition: usize,
    rows: u64,
    batches: u64,
}

#[async_trait]
impl SinkWriter for RecordingWriter {
    async fn write(&mut self, batch: RecordBatch) -> Result<()> {
        if let Some(d) = self.delay {
            tokio::time::sleep(d).await;
        }
        if self.fail {
            return Err(EtlError::sink(
                "recording",
                format!("falha injetada na partição {}", self.partition),
            ));
        }
        self.rows += batch.num_rows() as u64;
        self.batches += 1;
        self.log.rows.fetch_add(batch.num_rows(), Ordering::SeqCst);
        self.log.batches.lock().unwrap().push(batch);
        Ok(())
    }

    async fn close(self: Box<Self>) -> Result<WriteStats> {
        self.log.active.fetch_sub(1, Ordering::SeqCst);
        Ok(WriteStats {
            rows: self.rows,
            batches: self.batches,
        })
    }
}

/// Transform that keeps rows with `amount >= threshold` (or drops everything).
pub struct KeepAmountAtLeast(pub i64);

impl Transform for KeepAmountAtLeast {
    fn name(&self) -> &str {
        "keep"
    }

    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        input
            .index_of("amount")
            .map_err(|_| EtlError::transform("keep", "coluna 'amount' inexistente"))?;
        Ok(input.clone())
    }

    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        let amounts = batch
            .column_by_name("amount")
            .unwrap()
            .as_any()
            .downcast_ref::<Int64Array>()
            .unwrap();
        let mask: etl_core::arrow::array::BooleanArray =
            amounts.iter().map(|v| v.map(|a| a >= self.0)).collect();
        let out = etl_core::arrow::compute::filter_record_batch(&batch, &mask)?;
        Ok((out.num_rows() > 0).then_some(out))
    }
}

/// Transform that panics on the first batch.
pub struct Panics;

impl Transform for Panics {
    fn name(&self) -> &str {
        "panics"
    }
    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        Ok(input.clone())
    }
    fn apply(&self, _batch: RecordBatch) -> Result<Option<RecordBatch>> {
        panic!("pânico de teste")
    }
}
