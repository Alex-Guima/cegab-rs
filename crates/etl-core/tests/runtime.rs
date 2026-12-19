//! Runtime tests with in-memory doubles (`sdd/runtime-execucao.md`).

mod support;

use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use etl_core::{
    EtlError, ExecConfig, MemoryPool, Pipeline, RecordBatch, Result, SchemaRef, Transform,
};
use support::*;

fn config(parallelism: usize) -> ExecConfig {
    ExecConfig {
        parallelism,
        channel_capacity: 2,
        memory_limit_bytes: 64 * 1024 * 1024,
        progress_interval: Duration::from_secs(30),
    }
}

fn pipeline(
    source: MemSource,
    sink: RecordingSink,
    transforms: Vec<Arc<dyn Transform>>,
) -> Pipeline {
    Pipeline {
        name: "teste".into(),
        source: Arc::new(source),
        transforms,
        sink: Arc::new(sink),
        config: config(4),
    }
}

#[tokio::test]
async fn at_most_parallelism_partitions_are_active() {
    let sink = RecordingSink {
        write_delay: Some(Duration::from_millis(5)),
        ..Default::default()
    };
    let log = sink.log.clone();
    let p = pipeline(MemSource::uniform(16, 3, 100), sink, vec![]);
    let stats = p.run().await.unwrap();
    assert_eq!(stats.partitions, 16);
    assert_eq!((stats.rows_read, stats.rows_written), (4800, 4800));
    assert_eq!(log.opens.load(Ordering::SeqCst), 16);
    assert!(log.max_active.load(Ordering::SeqCst) <= 4);
    assert_eq!(log.commits.load(Ordering::SeqCst), 1);
    assert_eq!(log.aborts.load(Ordering::SeqCst), 0);
}

#[tokio::test]
async fn partitions_requested_are_parallelism_times_four() {
    // 40 partitions available, parallelism 4: the source is asked for 16.
    let p = pipeline(
        MemSource::uniform(40, 1, 10),
        RecordingSink::default(),
        vec![],
    );
    assert_eq!(p.run().await.unwrap().partitions, 16);
}

#[tokio::test]
async fn pool_peak_stays_under_the_limit_with_a_slow_writer() {
    // 65536 rows × 2 Int64 columns ≈ 1 MiB per batch; pool of 10 MiB.
    let limit = 10 * 1024 * 1024;
    let sink = RecordingSink {
        write_delay: Some(Duration::from_millis(10)),
        ..Default::default()
    };
    let mut p = pipeline(MemSource::uniform(8, 6, 65536), sink, vec![]);
    p.config.channel_capacity = 8;
    let pool = MemoryPool::new(limit);
    let stats = p.run_with_pool(pool.clone()).await.unwrap();
    assert!(stats.peak_memory_bytes > 0);
    assert!(
        stats.peak_memory_bytes <= limit,
        "{}",
        stats.peak_memory_bytes
    );
    assert_eq!(pool.used(), 0);
    assert_eq!(stats.rows_written, 8 * 6 * 65536);
}

#[tokio::test]
async fn filter_counts_rows_read_and_written() {
    // amount = id % 200: keeping amount >= 120 keeps 80 of every 200 rows.
    let p = pipeline(
        MemSource::uniform(2, 5, 100),
        RecordingSink::default(),
        vec![Arc::new(KeepAmountAtLeast(120))],
    );
    let stats = p.run().await.unwrap();
    assert_eq!((stats.rows_read, stats.rows_written), (1000, 400));
}

#[tokio::test]
async fn filter_that_drops_everything_releases_the_pool() {
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let p = pipeline(
        MemSource::uniform(4, 3, 100),
        sink,
        vec![Arc::new(KeepAmountAtLeast(1000))],
    );
    let pool = MemoryPool::new(1024 * 1024);
    let stats = p.run_with_pool(pool.clone()).await.unwrap();
    assert_eq!(stats.rows_written, 0);
    assert_eq!(pool.used(), 0);
    assert!(log.batches.lock().unwrap().is_empty());
    assert_eq!(log.commits.load(Ordering::SeqCst), 1);
}

#[tokio::test]
async fn schema_drift_fails_with_partition_and_column() {
    let source = MemSource::new(vec![vec![
        Item::Batch(batch(0, 10)),
        Item::Batch(drifted_batch()),
    ]]);
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let err = pipeline(source, sink, vec![]).run().await.unwrap_err();
    let msg = err.to_string();
    assert!(matches!(err, EtlError::Execution(_)), "{msg}");
    assert!(
        msg.contains("partição 0") && msg.contains("amount"),
        "{msg}"
    );
    assert_eq!(log.aborts.load(Ordering::SeqCst), 1);
    assert_eq!(log.commits.load(Ordering::SeqCst), 0);
}

#[tokio::test]
async fn failure_in_partition_three_aborts_once() {
    let sink = RecordingSink {
        fail_partition: Some(3),
        ..Default::default()
    };
    let log = sink.log.clone();
    let err = pipeline(MemSource::uniform(16, 2, 10), sink, vec![])
        .run()
        .await
        .unwrap_err();
    let msg = err.to_string();
    assert!(
        msg.contains("partição 3") && msg.contains("falha injetada"),
        "{msg}"
    );
    assert!(matches!(err, EtlError::Sink { .. }));
    assert_eq!(log.aborts.load(Ordering::SeqCst), 1);
    assert_eq!(log.commits.load(Ordering::SeqCst), 0);
    // Scheduling stops at the first failure: not every partition was opened.
    assert!(log.opens.load(Ordering::SeqCst) < 16);
}

#[tokio::test]
async fn source_error_mid_partition() {
    let source = MemSource::new(vec![
        vec![Item::Batch(batch(0, 10))],
        vec![
            Item::Batch(batch(10, 10)),
            Item::Fail("conexão perdida".into()),
        ],
    ]);
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let err = pipeline(source, sink, vec![]).run().await.unwrap_err();
    let msg = err.to_string();
    assert!(
        msg.starts_with("source 'mem': partição 1: conexão perdida"),
        "{msg}"
    );
    assert_eq!(log.aborts.load(Ordering::SeqCst), 1);
}

#[tokio::test]
async fn zero_partitions_commits_an_empty_run() {
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let stats = pipeline(MemSource::new(vec![]), sink, vec![])
        .run()
        .await
        .unwrap();
    assert_eq!(
        (stats.partitions, stats.rows_read, stats.rows_written),
        (0, 0, 0)
    );
    assert_eq!(log.commits.load(Ordering::SeqCst), 1);
    assert_eq!(log.opens.load(Ordering::SeqCst), 0);
}

#[tokio::test]
async fn panic_in_transform_is_an_execution_error() {
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let err = pipeline(MemSource::uniform(2, 1, 10), sink, vec![Arc::new(Panics)])
        .run()
        .await
        .unwrap_err();
    let msg = err.to_string();
    assert!(matches!(err, EtlError::Execution(_)));
    assert!(
        msg.contains("pânico na partição") && msg.contains("pânico de teste"),
        "{msg}"
    );
    assert_eq!(log.aborts.load(Ordering::SeqCst), 1);
}

#[tokio::test]
async fn commit_failure_aborts_and_returns_the_commit_error() {
    let sink = RecordingSink {
        fail_commit: true,
        ..Default::default()
    };
    let log = sink.log.clone();
    let err = pipeline(MemSource::uniform(2, 1, 10), sink, vec![])
        .run()
        .await
        .unwrap_err();
    assert!(err.to_string().contains("commit falhou"));
    assert_eq!(log.commits.load(Ordering::SeqCst), 1);
    assert_eq!(log.aborts.load(Ordering::SeqCst), 1);
}

/// Transform whose plan always fails.
struct UnknownColumn;

impl Transform for UnknownColumn {
    fn name(&self) -> &str {
        "select"
    }
    fn output_schema(&self, _input: &SchemaRef) -> Result<SchemaRef> {
        Err(EtlError::transform("select", "coluna 'valor' inexistente"))
    }
    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        Ok(Some(batch))
    }
}

#[tokio::test]
async fn plan_reads_no_rows_and_run_stops_on_plan_errors() {
    let source = Arc::new(MemSource::uniform(2, 1, 10));
    let p = Pipeline {
        name: "plano".into(),
        source: source.clone(),
        transforms: vec![Arc::new(KeepAmountAtLeast(1))],
        sink: Arc::new(RecordingSink::default()),
        config: config(2),
    };
    assert_eq!(p.plan().await.unwrap(), schema());
    assert_eq!(source.reads.load(Ordering::SeqCst), 0);

    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let err = pipeline(
        MemSource::uniform(2, 1, 10),
        sink,
        vec![Arc::new(UnknownColumn)],
    )
    .run()
    .await
    .unwrap_err();
    assert!(err.to_string().contains("valor"));
    assert_eq!(log.opens.load(Ordering::SeqCst), 0);
    assert_eq!(log.aborts.load(Ordering::SeqCst), 0);
}

#[tokio::test]
async fn invalid_config_names_the_field() {
    for (field, cfg) in [
        (
            "parallelism",
            ExecConfig {
                parallelism: 0,
                ..config(1)
            },
        ),
        (
            "channel_capacity",
            ExecConfig {
                channel_capacity: 0,
                ..config(1)
            },
        ),
        (
            "memory_limit_bytes",
            ExecConfig {
                memory_limit_bytes: 0,
                ..config(1)
            },
        ),
    ] {
        let mut p = pipeline(
            MemSource::uniform(1, 1, 1),
            RecordingSink::default(),
            vec![],
        );
        p.config = cfg;
        for err in [p.plan().await.unwrap_err(), p.run().await.unwrap_err()] {
            assert!(matches!(err, EtlError::Config(_)));
            assert!(err.to_string().contains(field), "{err}");
        }
    }
}

#[tokio::test]
async fn dropping_the_run_future_releases_everything() {
    let source = MemSource::uniform(4, 100, 1000).with_delay(Duration::from_millis(20));
    let sink = RecordingSink::default();
    let log = sink.log.clone();
    let p = pipeline(source, sink, vec![]);
    let pool = MemoryPool::new(64 * 1024 * 1024);
    let timed_out =
        tokio::time::timeout(Duration::from_millis(150), p.run_with_pool(pool.clone())).await;
    assert!(timed_out.is_err(), "a execução deveria estar em andamento");
    // Aborted tasks are dropped on the runtime's next turns.
    for _ in 0..50 {
        if pool.used() == 0 {
            break;
        }
        tokio::time::sleep(Duration::from_millis(10)).await;
    }
    assert_eq!(pool.used(), 0);
    let rows = log.rows.load(Ordering::SeqCst);
    tokio::time::sleep(Duration::from_millis(100)).await;
    assert_eq!(
        log.rows.load(Ordering::SeqCst),
        rows,
        "nenhuma tarefa continua gravando"
    );
    assert_eq!(log.commits.load(Ordering::SeqCst), 0);
}

/// Transform that burns 100 ms of CPU-bound (blocking) time per batch.
struct Slow;

impl Transform for Slow {
    fn name(&self) -> &str {
        "slow"
    }
    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        Ok(input.clone())
    }
    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        std::thread::sleep(Duration::from_millis(100));
        Ok(Some(batch))
    }
}

#[tokio::test]
async fn transforms_run_off_the_async_threads() {
    // Single-threaded runtime: if transforms ran inline, 4 partitions × 3 batches would
    // take 1.2 s; on blocking threads they overlap.
    let started = Instant::now();
    pipeline(
        MemSource::uniform(4, 3, 10),
        RecordingSink::default(),
        vec![Arc::new(Slow)],
    )
    .run()
    .await
    .unwrap();
    assert!(
        started.elapsed() < Duration::from_millis(900),
        "{:?}",
        started.elapsed()
    );
}

// ─── Logs ───

/// Minimal subscriber that keeps (level, message) of every event.
#[derive(Clone, Default)]
struct Capture(Arc<Mutex<Vec<(tracing::Level, String)>>>);

struct Message(String);

impl tracing::field::Visit for Message {
    fn record_debug(&mut self, field: &tracing::field::Field, value: &dyn std::fmt::Debug) {
        if field.name() == "message" {
            self.0 = format!("{value:?}");
        }
    }
}

impl tracing::Subscriber for Capture {
    fn enabled(&self, _: &tracing::Metadata<'_>) -> bool {
        true
    }
    fn new_span(&self, _: &tracing::span::Attributes<'_>) -> tracing::span::Id {
        tracing::span::Id::from_u64(1)
    }
    fn record(&self, _: &tracing::span::Id, _: &tracing::span::Record<'_>) {}
    fn record_follows_from(&self, _: &tracing::span::Id, _: &tracing::span::Id) {}
    fn event(&self, event: &tracing::Event<'_>) {
        let mut m = Message(String::new());
        event.record(&mut m);
        self.0
            .lock()
            .unwrap()
            .push((*event.metadata().level(), m.0));
    }
    fn enter(&self, _: &tracing::span::Id) {}
    fn exit(&self, _: &tracing::span::Id) {}
}

impl Capture {
    fn count(&self, message: &str) -> usize {
        self.0
            .lock()
            .unwrap()
            .iter()
            .filter(|(_, m)| m == message)
            .count()
    }
    fn count_level(&self, level: tracing::Level) -> usize {
        self.0
            .lock()
            .unwrap()
            .iter()
            .filter(|(l, _)| *l == level)
            .count()
    }
}

#[tokio::test]
async fn start_partition_and_end_logs() {
    let capture = Capture::default();
    let _guard = tracing::dispatcher::set_default(&tracing::Dispatch::new(capture.clone()));
    pipeline(
        MemSource::uniform(4, 2, 10),
        RecordingSink::default(),
        vec![],
    )
    .run()
    .await
    .unwrap();
    assert_eq!(capture.count("início da execução"), 1);
    assert_eq!(capture.count("partição concluída"), 4);
    assert_eq!(capture.count("fim da execução"), 1);
    assert_eq!(capture.count_level(tracing::Level::WARN), 0);
}

#[tokio::test]
async fn single_partition_warns() {
    let capture = Capture::default();
    let _guard = tracing::dispatcher::set_default(&tracing::Dispatch::new(capture.clone()));
    pipeline(
        MemSource::uniform(1, 1, 10),
        RecordingSink::default(),
        vec![],
    )
    .run()
    .await
    .unwrap();
    assert_eq!(capture.count_level(tracing::Level::WARN), 1);
}

#[tokio::test]
async fn progress_is_logged_at_the_configured_interval() {
    let capture = Capture::default();
    let _guard = tracing::dispatcher::set_default(&tracing::Dispatch::new(capture.clone()));
    // One partition of 10 batches 50 ms apart: about 500 ms of work, ticks every 100 ms.
    let source = MemSource::uniform(1, 10, 10).with_delay(Duration::from_millis(50));
    let mut p = pipeline(source, RecordingSink::default(), vec![]);
    p.config.progress_interval = Duration::from_millis(100);
    p.run().await.unwrap();
    let n = capture.count("progresso");
    assert!(n >= 4, "{n} logs de progresso");
}
