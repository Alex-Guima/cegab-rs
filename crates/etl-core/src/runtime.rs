//! Execution runtime: one reader and one writer per partition, joined by a bounded
//! channel, with partitions scheduled up to `parallelism` at a time.
//!
//! Every batch travels with the [`Reservation`] of its bytes in the [`MemoryPool`]: the
//! reader reserves before running the transforms and the writer releases after the
//! sink wrote the batch. A fast source therefore waits for a slow sink instead of
//! filling memory. Transforms run in `spawn_blocking`, away from the I/O threads.

use std::sync::Arc;
use std::sync::atomic::{AtomicU64, AtomicUsize, Ordering};
use std::time::{Duration, Instant};

use arrow::array::RecordBatch;
use arrow::datatypes::SchemaRef;
use std::panic::AssertUnwindSafe;

use futures::{FutureExt, StreamExt};
use tokio::sync::mpsc;
use tokio::task::{JoinError, JoinHandle, JoinSet};

use crate::{EtlError, MemoryPool, Partition, Reservation, Result, Sink, Source, Transform};

#[derive(Debug, Clone)]
pub struct ExecConfig {
    /// Partitions processed at the same time.
    pub parallelism: usize,
    /// Batches buffered between a partition's reader and writer.
    pub channel_capacity: usize,
    /// Upper bound on bytes of batches in flight across all partitions.
    pub memory_limit_bytes: usize,
    /// Interval between progress log lines.
    pub progress_interval: Duration,
}

impl Default for ExecConfig {
    fn default() -> Self {
        Self {
            parallelism: 4,
            channel_capacity: 4,
            memory_limit_bytes: 1024 * 1024 * 1024,
            progress_interval: Duration::from_secs(30),
        }
    }
}

impl ExecConfig {
    /// Checks the limits; errors name the offending field.
    pub fn validate(&self) -> Result<()> {
        let fields = [
            ("parallelism", self.parallelism),
            ("channel_capacity", self.channel_capacity),
            ("memory_limit_bytes", self.memory_limit_bytes),
        ];
        for (name, value) in fields {
            if value == 0 {
                return Err(EtlError::Config(format!(
                    "{name} deve ser maior ou igual a 1"
                )));
            }
        }
        if self.progress_interval.is_zero() {
            return Err(EtlError::Config(
                "progress_interval deve ser maior que zero".into(),
            ));
        }
        Ok(())
    }
}

#[derive(Debug, Default, Clone, PartialEq)]
pub struct RunStats {
    pub partitions: usize,
    pub rows_read: u64,
    pub rows_written: u64,
    pub elapsed: Duration,
    /// Highest number of bytes reserved in the memory pool during the run.
    pub peak_memory_bytes: usize,
}

/// A linear batch pipeline: one source, a chain of transforms, one sink.
pub struct Pipeline {
    pub name: String,
    pub source: Arc<dyn Source>,
    pub transforms: Vec<Arc<dyn Transform>>,
    pub sink: Arc<dyn Sink>,
    pub config: ExecConfig,
}

/// Counters read by the progress task; updating them costs one atomic add per batch.
#[derive(Default)]
struct Progress {
    rows_read: AtomicU64,
    rows_written: AtomicU64,
    partitions_done: AtomicUsize,
}

/// What a partition reports when it finishes.
struct PartitionDone {
    index: usize,
    rows_read: u64,
    rows_written: u64,
    batches: u64,
    elapsed: Duration,
}

/// Everything a partition task needs, cheap to clone.
#[derive(Clone)]
struct Shared {
    source: Arc<dyn Source>,
    transforms: Arc<[Arc<dyn Transform>]>,
    sink: Arc<dyn Sink>,
    source_schema: SchemaRef,
    schema: SchemaRef,
    pool: MemoryPool,
    channel_capacity: usize,
    progress: Arc<Progress>,
}

/// Aborts the task when dropped.
struct AbortOnDrop(JoinHandle<()>);

impl Drop for AbortOnDrop {
    fn drop(&mut self) {
        self.0.abort();
    }
}

impl Pipeline {
    /// Resolve the output schema without moving any data.
    pub async fn plan(&self) -> Result<SchemaRef> {
        self.config.validate()?;
        let source_schema = self.source.schema().await?;
        self.output_schema(&source_schema)
    }

    fn output_schema(&self, source_schema: &SchemaRef) -> Result<SchemaRef> {
        let mut schema = source_schema.clone();
        for t in &self.transforms {
            schema = t.output_schema(&schema)?;
        }
        Ok(schema)
    }

    /// Run every partition, then commit the sink (or abort it on failure).
    pub async fn run(&self) -> Result<RunStats> {
        self.run_with_pool(MemoryPool::new(self.config.memory_limit_bytes.max(1)))
            .await
    }

    /// Like [`run`](Self::run), with a pool supplied by the caller (to watch it).
    /// The pool's limit replaces `memory_limit_bytes`.
    pub async fn run_with_pool(&self, pool: MemoryPool) -> Result<RunStats> {
        let started = Instant::now();
        self.config.validate()?;
        let source_schema = self.source.schema().await?;
        let schema = self.output_schema(&source_schema)?;
        let parallelism = self.config.parallelism;
        let partitions = self.source.partitions(parallelism * 4).await?;
        let total = partitions.len();

        tracing::info!(
            pipeline = %self.name,
            partitions = total,
            parallelism,
            memory_limit_bytes = pool.limit(),
            "início da execução"
        );
        if total == 1 {
            tracing::warn!(
                pipeline = %self.name,
                "a fonte gerou uma única partição; a leitura não será paralela \
                 (configure partition_column para dividir a tabela)"
            );
        }

        let progress = Arc::new(Progress::default());
        let _progress_task = AbortOnDrop(tokio::spawn(report_progress(
            self.name.clone(),
            self.config.progress_interval,
            progress.clone(),
            pool.clone(),
            total,
        )));

        let shared = Shared {
            source: self.source.clone(),
            transforms: self.transforms.clone().into(),
            sink: self.sink.clone(),
            source_schema,
            schema,
            pool: pool.clone(),
            channel_capacity: self.config.channel_capacity,
            progress: progress.clone(),
        };

        // Dropping `tasks` (the future of `run` was dropped) aborts every partition.
        let mut tasks: JoinSet<(usize, Result<PartitionDone>)> = JoinSet::new();
        let mut pending = partitions.into_iter();
        let mut failure: Option<EtlError> = None;
        loop {
            while failure.is_none() && tasks.len() < parallelism {
                let Some(partition) = pending.next() else {
                    break;
                };
                let shared = shared.clone();
                let index = partition.index;
                tasks.spawn(async move {
                    let result = AssertUnwindSafe(run_partition(shared, partition))
                        .catch_unwind()
                        .await
                        .unwrap_or_else(|panic| {
                            Err(EtlError::Execution(format!(
                                "pânico na partição {index}: {}",
                                panic_message(panic)
                            )))
                        });
                    (index, result)
                });
            }
            let Some(joined) = tasks.join_next().await else {
                break;
            };
            match joined {
                Ok((_, Ok(done))) => {
                    progress.partitions_done.fetch_add(1, Ordering::Relaxed);
                    tracing::info!(
                        pipeline = %self.name,
                        partition = done.index,
                        rows_read = done.rows_read,
                        rows_written = done.rows_written,
                        batches = done.batches,
                        elapsed_ms = done.elapsed.as_millis() as u64,
                        "partição concluída"
                    );
                }
                Ok((index, Err(e))) => {
                    if failure.is_none() {
                        failure = Some(with_partition(e, index));
                        tasks.abort_all();
                    }
                }
                Err(e) => {
                    if failure.is_none() {
                        failure = Some(join_error(e));
                        tasks.abort_all();
                    }
                }
            }
        }

        if let Some(e) = failure {
            self.abort_sink().await;
            return Err(e);
        }
        if let Err(e) = self.sink.commit().await {
            self.abort_sink().await;
            return Err(e);
        }

        let stats = RunStats {
            partitions: total,
            rows_read: progress.rows_read.load(Ordering::Relaxed),
            rows_written: progress.rows_written.load(Ordering::Relaxed),
            elapsed: started.elapsed(),
            peak_memory_bytes: pool.peak(),
        };
        tracing::info!(
            pipeline = %self.name,
            partitions = stats.partitions,
            rows_read = stats.rows_read,
            rows_written = stats.rows_written,
            elapsed_ms = stats.elapsed.as_millis() as u64,
            peak_memory_bytes = stats.peak_memory_bytes,
            memory_limit_bytes = pool.limit(),
            "fim da execução"
        );
        Ok(stats)
    }

    /// The original error wins: a failing abort is only logged.
    async fn abort_sink(&self) {
        if let Err(e) = self.sink.abort().await {
            tracing::error!(pipeline = %self.name, error = %e, "falha ao abortar o destino");
        }
    }
}

async fn report_progress(
    name: String,
    every: Duration,
    progress: Arc<Progress>,
    pool: MemoryPool,
    total: usize,
) {
    let mut ticks = tokio::time::interval_at(tokio::time::Instant::now() + every, every);
    ticks.set_missed_tick_behavior(tokio::time::MissedTickBehavior::Delay);
    loop {
        ticks.tick().await;
        tracing::info!(
            pipeline = %name,
            rows_read = progress.rows_read.load(Ordering::Relaxed),
            rows_written = progress.rows_written.load(Ordering::Relaxed),
            partitions_done = progress.partitions_done.load(Ordering::Relaxed),
            partitions_total = total,
            memory_used_bytes = pool.used(),
            memory_limit_bytes = pool.limit(),
            memory_peak_bytes = pool.peak(),
            "progresso"
        );
    }
}

/// Puts `partição N` in front of the message, keeping the error kind.
fn with_partition(e: EtlError, index: usize) -> EtlError {
    let prefix = format!("partição {index}");
    match e {
        EtlError::Source { name, message } => EtlError::Source {
            name,
            message: format!("{prefix}: {message}"),
        },
        EtlError::Transform { name, message } => EtlError::Transform {
            name,
            message: format!("{prefix}: {message}"),
        },
        EtlError::Sink { name, message } => EtlError::Sink {
            name,
            message: format!("{prefix}: {message}"),
        },
        EtlError::Execution(m) if m.contains(&prefix) => EtlError::Execution(m),
        EtlError::Execution(m) => EtlError::Execution(format!("{prefix}: {m}")),
        EtlError::Config(m) => EtlError::Config(format!("{prefix}: {m}")),
        other => EtlError::Execution(format!("{prefix}: {other}")),
    }
}

fn join_error(e: JoinError) -> EtlError {
    if e.is_panic() {
        EtlError::Execution(format!("pânico: {}", panic_message(e.into_panic())))
    } else {
        EtlError::Execution("tarefa cancelada".into())
    }
}

fn panic_message(payload: Box<dyn std::any::Any + Send>) -> String {
    if let Some(s) = payload.downcast_ref::<&str>() {
        s.to_string()
    } else if let Some(s) = payload.downcast_ref::<String>() {
        s.clone()
    } else {
        "sem mensagem".into()
    }
}

/// Checks names and types against the planned schema and stamps the batch with it.
fn conform(batch: RecordBatch, expected: &SchemaRef) -> Result<RecordBatch> {
    let actual = batch.schema();
    if Arc::ptr_eq(&actual, expected) || actual == *expected {
        return Ok(batch);
    }
    if actual.fields().len() != expected.fields().len() {
        return Err(EtlError::Execution(format!(
            "batch com {} colunas, esperado {}",
            actual.fields().len(),
            expected.fields().len()
        )));
    }
    for (a, e) in actual.fields().iter().zip(expected.fields()) {
        if a.name() != e.name() || a.data_type() != e.data_type() {
            return Err(EtlError::Execution(format!(
                "coluna '{}' do batch tem tipo {}, esperado '{}' {}",
                a.name(),
                a.data_type(),
                e.name(),
                e.data_type()
            )));
        }
    }
    Ok(RecordBatch::try_new(
        expected.clone(),
        batch.columns().to_vec(),
    )?)
}

async fn run_partition(shared: Shared, partition: Partition) -> Result<PartitionDone> {
    let started = Instant::now();
    let index = partition.index;
    let mut writer = shared.sink.open(shared.schema.clone(), index).await?;
    let (tx, mut rx) = mpsc::channel::<(RecordBatch, Reservation)>(shared.channel_capacity);

    let reader = {
        let shared = shared.clone();
        async move {
            let mut stream = shared.source.read(&partition).await?;
            let mut rows_read = 0_u64;
            while let Some(batch) = stream.next().await {
                let batch = conform(batch?, &shared.source_schema)?;
                rows_read += batch.num_rows() as u64;
                shared
                    .progress
                    .rows_read
                    .fetch_add(batch.num_rows() as u64, Ordering::Relaxed);
                let mut reservation = shared.pool.reserve(batch.get_array_memory_size()).await?;
                let out = apply_transforms(shared.transforms.clone(), batch, index).await?;
                let Some(out) = out else {
                    continue; // dropped by a transform: the reservation goes with it
                };
                let out = conform(out, &shared.schema)?;
                let size = out.get_array_memory_size();
                if reservation.try_resize(size).is_err() {
                    // Growing in place while other readers also wait could deadlock:
                    // release everything held and queue for the whole size again.
                    drop(reservation);
                    reservation = shared.pool.reserve(size).await?;
                }
                if tx.send((out, reservation)).await.is_err() {
                    break; // the writer stopped; its error is reported by try_join
                }
            }
            drop(tx);
            Ok::<u64, EtlError>(rows_read)
        }
    };

    let writing = {
        let progress = shared.progress.clone();
        async move {
            while let Some((batch, reservation)) = rx.recv().await {
                let rows = batch.num_rows() as u64;
                writer.write(batch).await?;
                drop(reservation);
                progress.rows_written.fetch_add(rows, Ordering::Relaxed);
            }
            writer.close().await
        }
    };

    let (rows_read, stats) = tokio::try_join!(reader, writing)?;
    Ok(PartitionDone {
        index,
        rows_read,
        rows_written: stats.rows,
        batches: stats.batches,
        elapsed: started.elapsed(),
    })
}

async fn apply_transforms(
    transforms: Arc<[Arc<dyn Transform>]>,
    batch: RecordBatch,
    index: usize,
) -> Result<Option<RecordBatch>> {
    if transforms.is_empty() {
        return Ok(Some(batch));
    }
    tokio::task::spawn_blocking(move || {
        let mut current = batch;
        for t in transforms.iter() {
            match t.apply(current)? {
                Some(next) => current = next,
                None => return Ok(None),
            }
        }
        Ok(Some(current))
    })
    .await
    .map_err(|e| {
        if e.is_panic() {
            EtlError::Execution(format!(
                "pânico na partição {index} (transform): {}",
                panic_message(e.into_panic())
            ))
        } else {
            EtlError::Execution(format!("partição {index}: transform cancelado"))
        }
    })?
}
