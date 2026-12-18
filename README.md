# cegab-rs

Motor ETL: an ETL engine in Rust on Apache Arrow, with its own execution engine
(no DataFusion or Polars). Batch first; streaming later.

## Status

| Piece | State |
|---|---|
| PostgreSQL source | Working: schema from the query, key-range partitions, server-side cursor, Arrow batches |
| Memory pool | Working: byte budget with backpressure, FIFO waiters, oversized requests clamped |
| Select | Working: keep, reorder and rename columns without copying data |
| Runtime | Signatures only (`todo!()`) |
| Filter | Signatures only |
| Parquet sink | Signatures only |
| YAML config, CLI | Signatures only |

Implementation plan (Portuguese): [docs/PLANO_IMPLEMENTACAO.md](docs/PLANO_IMPLEMENTACAO.md).

## Crates

| Crate | Role |
|---|---|
| `etl-core` | `Source`, `Transform`, `Sink`/`SinkWriter` traits, errors, memory pool, runtime |
| `etl-sources` | PostgreSQL (first), MySQL, Kafka, files (behind features) |
| `etl-transforms` | Filter, select; later aggregate, join, dedupe |
| `etl-sinks` | Parquet; later databases, Kafka, Delta/Iceberg |
| `etl-config` | YAML pipeline definitions |
| `etl-cli` | `etl run` / `etl validate` |

## Data flow

```
Source ──partitions──▶ reader task (transforms) ──bounded channel──▶ writer task ──▶ Sink
```

Batches are Arrow `RecordBatch`es. Partitions run in parallel; a memory pool caps
in-flight bytes so slow sinks push back on fast sources. Batch first; Kafka streaming
reuses the same stream interface with checkpoints.

## PostgreSQL source

```rust
let source = PostgresSource::new(PostgresSourceConfig {
    url: "postgres://user:pass@localhost/db".into(),
    query: "SELECT id, customer_id, amount, created_at FROM orders".into(),
    partition_column: Some("id".into()), // integer column; None reads in one partition
    batch_size: 8192,                     // rows per RecordBatch
})?;
for partition in source.partitions(8).await? {
    let mut batches = source.read(&partition).await?; // Stream<Item = Result<RecordBatch>>
}
```

Types: bool, int2/4/8, float4/8, numeric (`Decimal128` when `numeric(p, s)` with
p ≤ 38, exact text otherwise), text/varchar/char/name, json/jsonb, uuid (text), bytea,
date, time, timestamp, timestamptz. Other types fail at schema time; cast them in the
query (`col::text`). The query must not end with `;`, since it is wrapped as a subquery.

Try it on a database:

```sh
cargo run -p etl-sources --example pg_preview -- \
    postgres://user:pass@localhost/db "SELECT * FROM orders" id 4
```

## Development

```sh
cargo build --workspace
cargo test --workspace   # PostgreSQL tests are skipped unless ETL_TEST_PG_URL is set
ETL_TEST_PG_URL=postgres://postgres:postgres@localhost/etl_test cargo test --workspace
```

CI runs fmt, clippy and the tests against PostgreSQL 16.
