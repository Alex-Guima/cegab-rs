# cegab-rs

Motor ETL: an ETL engine in Rust on Apache Arrow, with its own execution engine
(no DataFusion or Polars). Batch first; streaming later.

## Status

| Piece | State |
|---|---|
| PostgreSQL source | Working: schema from the query, key-range partitions, server-side cursor, Arrow batches |
| Runtime, memory pool | Working: partitions in parallel, bounded channels, byte budget with back-pressure, progress logs |
| Filter, select, masking | Working: SQL-like predicates with three-valued logic, zero-copy select, LGPD masking |
| Parquet sink | Working: one file per partition, staged until commit, `_SUCCESS` marker |
| YAML config, CLI | Working: `etl validate`, `etl run`, exit codes, text or JSON output |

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

## Running a pipeline

```sh
export ORDERS_DB_URL=postgres://user:pass@localhost/db
export ETL_MASK_SECRET=...            # at least 32 characters; see "Masking" below
etl validate examples/pipeline.yaml   # checks the file and prints the output schema
etl run examples/pipeline.yaml        # runs it and prints a summary
```

The file format is described in `examples/pipeline.yaml` and in
`_solucao_forward/001-mvp-motor-etl/interfaces/pipeline-yaml.md`. `${VAR}` in text
fields expands environment variables (`$${` is a literal `${`); unknown fields are errors,
reported as `<file>:<line>:<column>: <field>: <message>`.

Options: `--format text|json` (stdout of `validate` and `run`), `--log-format text|json`
(logs on stderr, level from `RUST_LOG`, default `info`) and `--quiet` (`run`: warnings and
errors only). stdout carries only the result; logs and the final `erro: ...` line go to
stderr.

| Exit code | Meaning |
|---|---|
| 0 | Success |
| 1 | Execution failure (source while reading, transform, sink, runtime) |
| 2 | Usage or configuration error (arguments, YAML, schema, masking secret) |
| 3 | Could not reach the source while validating or planning |
| 130 / 143 | Interrupted by SIGINT / SIGTERM: the staged output is discarded |

### Masking (LGPD)

Columns named `cpf`, `email` and `telefone` (any case) are always masked when they reach
the output, after every other transform; `masking.columns` adds more. Each non-null value
becomes the lowercase hex HMAC-SHA-256 of its text (64 characters), keyed by the
`ETL_MASK_SECRET` environment variable; nulls stay null. The same value and secret give
the same digest, so joins and counts still work. Without the secret (or with fewer than
32 characters), validation fails with code 2 when there is a column to mask.

### Destination layout

```
out/orders/
  part-00000.parquet   one file per partition that produced rows
  part-00001.parquet
  _SUCCESS             JSON: pipeline, finished_at, files, rows (written last)
  _staging/            only while a run is in progress (with a .lock holding the PID)
```

A successful run replaces the previous `part-*.parquet` files; a failed or interrupted
run deletes `_staging` and leaves the previous load untouched. Readers should check for
`_SUCCESS` first. A second run on the same directory while one is in progress is refused.

**Security note:** the PostgreSQL connection does not use TLS yet (planned as feature
`002-tls-postgres`); use it only on a trusted network. The URL password is masked in
every message.

## Development

```sh
cargo build --workspace
cargo test --workspace   # PostgreSQL tests are skipped unless ETL_TEST_PG_URL is set
ETL_TEST_PG_URL=postgres://postgres:postgres@localhost/etl_test cargo test --workspace
```

CI runs fmt, clippy and the tests against PostgreSQL 16.
