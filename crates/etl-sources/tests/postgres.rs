//! Integration tests against a real PostgreSQL server.
//!
//! They run only when `ETL_TEST_PG_URL` is set, for example
//! `ETL_TEST_PG_URL=postgres://postgres:postgres@localhost/etl_test cargo test`.
//! Each test works in its own schema, so they can run in parallel.

#![cfg(feature = "postgres")]

use arrow::array::{
    Array, BinaryArray, BooleanArray, Date32Array, Decimal128Array, Float64Array, Int32Array,
    Int64Array, StringArray, TimestampMicrosecondArray,
};
use arrow::datatypes::{DataType, TimeUnit};
use etl_core::{RecordBatch, Source};
use etl_sources::postgres::{PostgresSource, PostgresSourceConfig};
use futures::TryStreamExt;
use tokio_postgres::NoTls;

fn test_url() -> Option<String> {
    let url = std::env::var("ETL_TEST_PG_URL")
        .ok()
        .filter(|u| !u.is_empty());
    if url.is_none() {
        eprintln!("skipping: ETL_TEST_PG_URL is not set");
    }
    url
}

/// Creates a fresh schema, runs `setup` in it and returns a URL whose search_path points at it.
async fn fixture(url: &str, schema: &str, setup: &str) -> String {
    let (client, connection) = tokio_postgres::connect(url, NoTls).await.unwrap();
    tokio::spawn(connection);
    client
        .batch_execute(&format!(
            "DROP SCHEMA IF EXISTS {schema} CASCADE; CREATE SCHEMA {schema}; SET search_path TO {schema}; {setup}"
        ))
        .await
        .unwrap();
    let separator = if url.contains('?') { '&' } else { '?' };
    format!("{url}{separator}options=-csearch_path%3D{schema}")
}

fn source(
    url: String,
    query: &str,
    partition_column: Option<&str>,
    batch_size: usize,
) -> PostgresSource {
    PostgresSource::new(PostgresSourceConfig {
        url,
        query: query.into(),
        partition_column: partition_column.map(Into::into),
        batch_size,
    })
    .unwrap()
}

async fn read_all(source: &PostgresSource, target: usize) -> Vec<RecordBatch> {
    let mut batches = Vec::new();
    for partition in source.partitions(target).await.unwrap() {
        let stream = source.read(&partition).await.unwrap();
        batches.extend(stream.try_collect::<Vec<_>>().await.unwrap());
    }
    batches
}

#[tokio::test]
async fn reads_every_supported_type() {
    let Some(url) = test_url() else { return };
    let url = fixture(
        &url,
        "etl_types",
        "CREATE TABLE t (
            id int4, flag bool, big int8, ratio float8, amount numeric(12, 2), free numeric,
            name text, code varchar(8), doc jsonb, uid uuid, blob bytea,
            day date, at timestamp, at_tz timestamptz
        );
        INSERT INTO t VALUES
          (1, true, 9000000000, 0.5, 1234.56, -0.000123, 'ação', 'AB', '{\"a\": 1}',
           '12345678-9abc-def0-0001-020304050607', '\\x0102', '2024-02-29',
           '2024-02-29 12:34:56.789', '2024-02-29 12:34:56+03'),
          (2, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL);",
    )
    .await;
    let source = source(url, "SELECT * FROM t ORDER BY id", None, 100);

    let schema = source.schema().await.unwrap();
    let types: Vec<_> = schema
        .fields()
        .iter()
        .map(|f| f.data_type().clone())
        .collect();
    assert_eq!(
        types,
        vec![
            DataType::Int32,
            DataType::Boolean,
            DataType::Int64,
            DataType::Float64,
            DataType::Decimal128(12, 2),
            DataType::Utf8,
            DataType::Utf8,
            DataType::Utf8,
            DataType::Utf8,
            DataType::Utf8,
            DataType::Binary,
            DataType::Date32,
            DataType::Timestamp(TimeUnit::Microsecond, None),
            DataType::Timestamp(TimeUnit::Microsecond, Some("UTC".into())),
        ]
    );

    let batches = read_all(&source, 1).await;
    assert_eq!(batches.len(), 1);
    let b = &batches[0];
    assert_eq!(b.schema(), schema);
    assert_eq!(b.num_rows(), 2);
    macro_rules! col {
        ($i:expr, $t:ty) => {
            b.column($i).as_any().downcast_ref::<$t>().unwrap()
        };
    }
    assert_eq!(col!(0, Int32Array).values(), &[1, 2]);
    assert!(col!(1, BooleanArray).value(0));
    assert_eq!(col!(2, Int64Array).value(0), 9_000_000_000);
    assert_eq!(col!(3, Float64Array).value(0), 0.5);
    assert_eq!(col!(4, Decimal128Array).value(0), 123_456);
    assert_eq!(col!(5, StringArray).value(0), "-0.000123");
    assert_eq!(col!(6, StringArray).value(0), "ação");
    assert_eq!(col!(7, StringArray).value(0), "AB");
    assert_eq!(col!(8, StringArray).value(0), "{\"a\": 1}");
    assert_eq!(
        col!(9, StringArray).value(0),
        "12345678-9abc-def0-0001-020304050607"
    );
    assert_eq!(col!(10, BinaryArray).value(0), &[1, 2]);
    assert_eq!(col!(11, Date32Array).value(0), 19_782); // 2024-02-29
    assert_eq!(
        col!(12, TimestampMicrosecondArray).value(0),
        1_709_210_096_789_000
    );
    assert_eq!(
        col!(13, TimestampMicrosecondArray).value(0),
        1_709_199_296_000_000
    ); // 09:34:56 UTC
    for i in 1..b.num_columns() {
        assert!(b.column(i).is_null(1), "column {i} should be null in row 2");
    }
}

#[tokio::test]
async fn splits_into_batches_and_partitions_without_losing_rows() {
    let Some(url) = test_url() else { return };
    let url = fixture(
        &url,
        "etl_partitions",
        "CREATE TABLE orders AS
           SELECT g AS id, (g % 7)::numeric(10, 2) AS amount FROM generate_series(1, 10000) g;
         INSERT INTO orders VALUES (NULL, 1), (NULL, 2);",
    )
    .await;
    let source = source(url, "SELECT id, amount FROM orders", Some("id"), 1000);

    let partitions = source.partitions(4).await.unwrap();
    assert_eq!(partitions.len(), 4);

    let batches = read_all(&source, 4).await;
    assert!(batches.iter().all(|b| b.num_rows() <= 1000));
    let rows: usize = batches.iter().map(RecordBatch::num_rows).sum();
    assert_eq!(rows, 10_002);

    let mut ids: Vec<i32> = batches
        .iter()
        .flat_map(|b| {
            let ids = b.column(0).as_any().downcast_ref::<Int32Array>().unwrap();
            ids.iter().flatten().collect::<Vec<_>>()
        })
        .collect();
    ids.sort_unstable();
    assert_eq!(ids, (1..=10_000).collect::<Vec<_>>());
}

#[tokio::test]
async fn empty_result_and_clear_errors() {
    let Some(url) = test_url() else { return };
    let url = fixture(
        &url,
        "etl_errors",
        "CREATE TABLE t (id int8, label text, spot point);",
    )
    .await;

    let empty = source(url.clone(), "SELECT id, label FROM t", Some("id"), 10);
    assert_eq!(empty.partitions(8).await.unwrap().len(), 1);
    assert!(read_all(&empty, 8).await.is_empty());

    let unsupported = source(url.clone(), "SELECT spot FROM t", None, 10);
    let err = unsupported.schema().await.unwrap_err().to_string();
    assert!(err.contains("unsupported type 'point'"), "{err}");

    let bad_key = source(url, "SELECT id, label FROM t", Some("label"), 10);
    let err = bad_key.partitions(4).await.unwrap_err().to_string();
    assert!(err.contains("must be int2, int4 or int8"), "{err}");
}
