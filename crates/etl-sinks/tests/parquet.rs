//! Integration tests of the Parquet sink (`sdd/sink-parquet.md`).

mod support;

use std::sync::Arc;

use etl_core::arrow::array::{
    Array, Decimal128Array, Int64Array, StringArray, TimestampMicrosecondArray,
};
use etl_core::arrow::datatypes::{DataType, Field, Schema, TimeUnit};
use etl_core::{RecordBatch, SchemaRef, Sink};
use etl_sinks::parquet::{Compression, ParquetOptions, ParquetSink};
use parquet::file::reader::{FileReader, SerializedFileReader};
use support::*;

fn schema() -> SchemaRef {
    Arc::new(Schema::new(vec![
        Field::new("id", DataType::Int64, false),
        Field::new("amount", DataType::Decimal128(12, 2), true),
        Field::new(
            "at",
            DataType::Timestamp(TimeUnit::Microsecond, Some("UTC".into())),
            true,
        ),
        Field::new("name", DataType::Utf8, true),
    ]))
}

fn batch(start: i64, rows: usize) -> RecordBatch {
    let ids: Vec<i64> = (start..start + rows as i64).collect();
    let amounts: Vec<Option<i128>> = ids
        .iter()
        .map(|i| (i % 10 != 0).then_some(*i as i128 * 125))
        .collect();
    let at: Vec<Option<i64>> = ids
        .iter()
        .map(|i| Some(1_767_225_600_000_000 + i))
        .collect();
    let names: Vec<Option<String>> = ids.iter().map(|i| Some(format!("n{i}"))).collect();
    RecordBatch::try_new(
        schema(),
        vec![
            Arc::new(Int64Array::from(ids)),
            Arc::new(
                Decimal128Array::from(amounts)
                    .with_precision_and_scale(12, 2)
                    .unwrap(),
            ),
            Arc::new(TimestampMicrosecondArray::from(at).with_timezone("UTC")),
            Arc::new(StringArray::from(names)),
        ],
    )
    .unwrap()
}

fn options(name: &str) -> ParquetOptions {
    ParquetOptions {
        pipeline_name: name.into(),
        ..ParquetOptions::default()
    }
}

/// Writes `partitions` files of `rows` rows each and commits.
async fn load(sink: &ParquetSink, partitions: usize, rows: usize) {
    for p in 0..partitions {
        let mut w = sink.open(schema(), p).await.unwrap();
        w.write(batch((p * rows) as i64, rows)).await.unwrap();
        w.close().await.unwrap();
    }
    sink.commit().await.unwrap();
}

fn success(dir: &std::path::Path) -> serde_json::Value {
    serde_json::from_slice(&std::fs::read(dir.join("_SUCCESS")).unwrap()).unwrap()
}

#[tokio::test]
async fn round_trip_keeps_types_and_nullability() {
    let dir = temp_dir("roundtrip");
    let sink = ParquetSink::new(&dir, options("orders"));
    load(&sink, 1, 100).await;

    let back = read_file(&dir.join("part-00000.parquet"));
    assert_eq!(back.schema.fields(), schema().fields());
    assert_eq!(back.rows, 100);
    let amount = back.batches[0]
        .column(1)
        .as_any()
        .downcast_ref::<Decimal128Array>()
        .unwrap();
    assert_eq!(amount.data_type(), &DataType::Decimal128(12, 2));
    assert!(amount.is_null(0));
    assert_eq!(amount.value(1), 125);
    assert_eq!(back.batches[0], batch(0, 100));

    let marker = success(&dir);
    assert_eq!(marker["pipeline"], "orders");
    assert_eq!(marker["files"], 1);
    assert_eq!(marker["rows"], 100);
    let finished = marker["finished_at"].as_str().unwrap();
    assert!(
        chrono::DateTime::parse_from_rfc3339(finished).is_ok(),
        "{finished}"
    );
    assert!(finished.ends_with('Z'));
    assert_eq!(entries(&dir), ["_SUCCESS", "part-00000.parquet"]);
}

#[tokio::test]
async fn row_groups_respect_the_row_limit_and_compression() {
    let dir = temp_dir("rowgroups");
    let sink = ParquetSink::new(
        &dir,
        ParquetOptions {
            max_row_group_rows: 1000,
            ..options("rg")
        },
    );
    let mut w = sink.open(schema(), 3).await.unwrap();
    for i in 0..5 {
        w.write(batch(i * 500, 500)).await.unwrap();
    }
    let stats = w.close().await.unwrap();
    assert_eq!((stats.rows, stats.batches), (2500, 5));
    sink.commit().await.unwrap();

    let path = dir.join("part-00003.parquet");
    assert_eq!(read_file(&path).row_groups, 3);
    let reader = SerializedFileReader::new(std::fs::File::open(&path).unwrap()).unwrap();
    let codec = reader.metadata().row_group(0).column(0).compression();
    assert!(format!("{codec:?}").starts_with("ZSTD"), "{codec:?}");
}

#[tokio::test]
async fn snappy_and_none_are_applied() {
    for (c, expected) in [
        (Compression::Snappy, "SNAPPY"),
        (Compression::None, "UNCOMPRESSED"),
    ] {
        let dir = temp_dir("codec");
        let sink = ParquetSink::new(
            &dir,
            ParquetOptions {
                compression: c,
                ..options("c")
            },
        );
        load(&sink, 1, 10).await;
        let reader =
            SerializedFileReader::new(std::fs::File::open(dir.join("part-00000.parquet")).unwrap())
                .unwrap();
        let codec = reader.metadata().row_group(0).column(0).compression();
        assert_eq!(format!("{codec:?}"), expected);
    }
}

#[tokio::test]
async fn concurrent_writers() {
    let dir = temp_dir("concurrent");
    let sink = Arc::new(ParquetSink::new(&dir, options("c8")));
    let mut tasks = tokio::task::JoinSet::new();
    for p in 0..8 {
        let sink = sink.clone();
        tasks.spawn(async move {
            let mut w = sink.open(schema(), p).await.unwrap();
            for i in 0..4 {
                w.write(batch((p * 1000 + i * 250) as i64, 250))
                    .await
                    .unwrap();
            }
            w.close().await.unwrap()
        });
    }
    while let Some(r) = tasks.join_next().await {
        assert_eq!(r.unwrap().rows, 1000);
    }
    sink.commit().await.unwrap();
    assert_eq!(part_files(&dir).len(), 8);
    assert_eq!(total_rows(&dir), 8000);
    assert_eq!(success(&dir)["rows"], 8000);
}

#[tokio::test]
async fn empty_partition_leaves_no_file() {
    let dir = temp_dir("empty");
    let sink = ParquetSink::new(&dir, options("vazia"));
    let w = sink.open(schema(), 0).await.unwrap();
    let stats = w.close().await.unwrap();
    assert_eq!((stats.rows, stats.batches), (0, 0));
    assert_eq!(entries(&dir.join("_staging")), [".lock"]);
    sink.commit().await.unwrap();
    assert_eq!(entries(&dir), ["_SUCCESS"]);
    let marker = success(&dir);
    assert_eq!(
        (marker["files"].as_u64(), marker["rows"].as_u64()),
        (Some(0), Some(0))
    );
}

#[tokio::test]
async fn commit_without_open_creates_an_empty_load() {
    let dir = temp_dir("noopen").join("novo");
    let sink = ParquetSink::new(&dir, options("zero"));
    sink.commit().await.unwrap();
    assert_eq!(entries(&dir), ["_SUCCESS"]);
}

#[tokio::test]
async fn commit_replaces_the_previous_load_and_keeps_other_files() {
    let dir = temp_dir("replace");
    load(&ParquetSink::new(&dir, options("a")), 16, 10).await;
    assert_eq!(part_files(&dir).len(), 16);
    std::fs::write(dir.join("LEIA-ME.txt"), b"nao apagar").unwrap();

    load(&ParquetSink::new(&dir, options("b")), 12, 7).await;
    assert_eq!(part_files(&dir).len(), 12);
    assert_eq!(total_rows(&dir), 84);
    assert_eq!(
        std::fs::read(dir.join("LEIA-ME.txt")).unwrap(),
        b"nao apagar"
    );
    assert!(!dir.join("_staging").exists());
    assert_eq!(success(&dir)["pipeline"], "b");
}

#[tokio::test]
async fn abort_keeps_the_previous_load_byte_for_byte() {
    let dir = temp_dir("abort");
    load(&ParquetSink::new(&dir, options("a")), 3, 50).await;
    let before = snapshot(&dir);

    let sink = ParquetSink::new(&dir, options("b"));
    let mut w = sink.open(schema(), 0).await.unwrap();
    w.write(batch(0, 999)).await.unwrap();
    w.close().await.unwrap();
    assert!(dir.join("_staging/part-00000.parquet").exists());
    sink.abort().await.unwrap();

    assert!(!dir.join("_staging").exists());
    assert_eq!(snapshot(&dir), before);
}

#[tokio::test]
async fn leftovers_in_staging_are_removed_on_first_open() {
    let dir = temp_dir("leftover");
    std::fs::create_dir_all(dir.join("_staging/sub")).unwrap();
    std::fs::write(dir.join("_staging/part-00007.parquet"), b"lixo").unwrap();
    let sink = ParquetSink::new(&dir, options("x"));
    let _w = sink.open(schema(), 0).await.unwrap();
    assert_eq!(entries(&dir.join("_staging")), [".lock"]);
}

#[tokio::test]
async fn live_lock_is_refused_and_stale_lock_is_removed() {
    // PID 1 always exists: the directory is in use.
    let dir = temp_dir("lock");
    std::fs::create_dir_all(dir.join("_staging")).unwrap();
    std::fs::write(dir.join("_staging/.lock"), b"1").unwrap();
    std::fs::write(
        dir.join("_staging/part-00000.parquet"),
        b"do outro processo",
    )
    .unwrap();
    let sink = ParquetSink::new(&dir, options("x"));
    let msg = sink.open(schema(), 0).await.err().unwrap().to_string();
    assert!(msg.contains("diretório em uso pelo processo 1"), "{msg}");
    // Refused runs must not delete the other run's staging.
    sink.abort().await.unwrap();
    assert!(dir.join("_staging/part-00000.parquet").exists());

    // A PID above the kernel's maximum never exists: the lock is stale.
    std::fs::write(dir.join("_staging/.lock"), b"999999999").unwrap();
    let sink = ParquetSink::new(&dir, options("x"));
    let _w = sink.open(schema(), 0).await.unwrap();
    let pid = std::fs::read_to_string(dir.join("_staging/.lock")).unwrap();
    assert_eq!(pid, std::process::id().to_string());
}

#[tokio::test]
async fn second_sink_on_the_same_dir_is_refused() {
    let dir = temp_dir("twice");
    let first = ParquetSink::new(&dir, options("a"));
    let _w = first.open(schema(), 0).await.unwrap();
    let second = ParquetSink::new(&dir, options("b"));
    let msg = second.open(schema(), 0).await.err().unwrap().to_string();
    assert!(
        msg.contains(&format!("processo {}", std::process::id())),
        "{msg}"
    );
}

#[tokio::test]
async fn path_that_is_a_file_is_refused() {
    let dir = temp_dir("isfile").join("arquivo");
    std::fs::write(&dir, b"x").unwrap();
    let sink = ParquetSink::new(&dir, options("x"));
    let msg = sink.open(schema(), 0).await.err().unwrap().to_string();
    assert!(
        msg.starts_with("sink 'parquet': ") && msg.ends_with("não é um diretório"),
        "{msg}"
    );
}

#[test]
fn defaults() {
    let o = ParquetOptions::default();
    assert_eq!(o.compression, Compression::Zstd);
    assert_eq!(o.max_row_group_rows, 131_072);
    assert_eq!(o.max_row_group_bytes, 64 * 1024 * 1024);
}
