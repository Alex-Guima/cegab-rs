//! End-to-end fixtures: a PostgreSQL table per test, temp dirs, YAML files and the
//! `etl` binary. Tests skip themselves when `ETL_TEST_PG_URL` is not set.

#![allow(dead_code)]

use std::path::{Path, PathBuf};
use std::process::{Command, Output};
use std::sync::atomic::{AtomicUsize, Ordering};

use tokio_postgres::NoTls;

static COUNTER: AtomicUsize = AtomicUsize::new(0);

/// A segredo de mascaramento válido (32+ caracteres) para os testes.
pub const SECRET: &str = "segredo-de-teste-com-mais-de-32-caracteres";

/// `ETL_TEST_PG_URL`, or `None` (and a note on stderr) to skip the test.
pub fn pg_url() -> Option<String> {
    match std::env::var("ETL_TEST_PG_URL") {
        Ok(url) if !url.is_empty() => Some(url),
        _ => {
            eprintln!("ETL_TEST_PG_URL não definida; teste ignorado");
            None
        }
    }
}

fn unique(tag: &str) -> String {
    let n = COUNTER.fetch_add(1, Ordering::SeqCst);
    format!("{tag}_{}_{n}", std::process::id())
}

/// A fresh, empty directory, unique per call and process.
pub fn temp_dir(tag: &str) -> PathBuf {
    let dir = std::env::temp_dir().join(format!("etl-e2e-{}", unique(tag)));
    let _ = std::fs::remove_dir_all(&dir);
    std::fs::create_dir_all(&dir).unwrap();
    dir
}

/// Creates a table with `rows` rows and returns its (unique) name.
///
/// Columns: `id int8 primary key`, `customer_id int8`, `amount numeric(12,2)` (null when
/// `id % 10 = 0`, otherwise `id % 300`), `created_at timestamptz`, `cpf`, `email`,
/// `telefone` (text; `cpf` is null when `id % 7 = 0`).
///
/// The `numeric(12,2)` cast wraps the whole `CASE`: a `CASE` drops the type modifier of its
/// branches, so a cast inside it would leave `amount` as unconstrained `numeric` (read as Utf8).
pub async fn create_orders(url: &str, rows: i64) -> String {
    let table = unique("etl_e2e_orders");
    let client = connect(url).await;
    client
        .batch_execute(&format!(
            "CREATE TABLE {table} AS
             SELECT g::int8 AS id,
                    (g % 1000)::int8 AS customer_id,
                    (CASE WHEN g % 10 = 0 THEN NULL ELSE g % 300 END)::numeric(12,2) AS amount,
                    timestamptz '2026-01-01 00:00:00+00' + g * interval '1 second' AS created_at,
                    CASE WHEN g % 7 = 0 THEN NULL ELSE lpad((g % 1000)::text, 11, '0') END AS cpf,
                    'user' || g || '@exemplo.com' AS email,
                    '+55 11 9' || lpad(g::text, 8, '0') AS telefone
             FROM generate_series(1, {rows}) AS g;
             ALTER TABLE {table} ADD PRIMARY KEY (id);"
        ))
        .await
        .unwrap();
    table
}

pub async fn drop_table(url: &str, table: &str) {
    let client = connect(url).await;
    client
        .batch_execute(&format!("DROP TABLE IF EXISTS {table}"))
        .await
        .unwrap();
}

/// Rows of `table` matching `where_clause` (for example, `amount > 100`).
pub async fn count(url: &str, table: &str, where_clause: &str) -> i64 {
    let client = connect(url).await;
    let row = client
        .query_one(
            &format!("SELECT count(*) FROM {table} WHERE {where_clause}"),
            &[],
        )
        .await
        .unwrap();
    row.get(0)
}

async fn connect(url: &str) -> tokio_postgres::Client {
    let (client, connection) = tokio_postgres::connect(url, NoTls).await.unwrap();
    tokio::spawn(async move {
        let _ = connection.await;
    });
    client
}

/// Writes `content` to `<dir>/<name>` and returns the path.
pub fn write_yaml(dir: &Path, name: &str, content: &str) -> PathBuf {
    let path = dir.join(name);
    std::fs::write(&path, content).unwrap();
    path
}

/// A pipeline over `table` that keeps `amount > 100` and writes to `out` (relative).
pub fn orders_yaml(table: &str, extra_columns: &str) -> String {
    format!(
        "name: e2e_orders
execution:
  parallelism: 4
  memory_limit_mb: 64
  progress_interval_secs: 1
source:
  type: postgres
  url: ${{ETL_E2E_DB_URL}}
  query: SELECT id, customer_id, amount, created_at{extra_columns} FROM {table}
  partition_column: id
  batch_size: 1000
transforms:
  - type: filter
    predicate: \"amount > 100\"
sink:
  type: parquet
  path: out
"
    )
}

pub fn etl_bin() -> PathBuf {
    PathBuf::from(env!("CARGO_BIN_EXE_etl"))
}

/// Runs `etl <args>` with `ETL_E2E_DB_URL` and the masking secret set.
pub fn run_etl(url: &str, args: &[&str]) -> Output {
    etl_command(url, args).output().unwrap()
}

pub fn etl_command(url: &str, args: &[&str]) -> Command {
    let mut cmd = Command::new(etl_bin());
    cmd.args(args)
        .env("ETL_E2E_DB_URL", url)
        .env("ETL_MASK_SECRET", SECRET)
        .env("RUST_LOG", "info");
    cmd
}

pub fn stdout(o: &Output) -> String {
    String::from_utf8_lossy(&o.stdout).into_owned()
}

pub fn stderr(o: &Output) -> String {
    String::from_utf8_lossy(&o.stderr).into_owned()
}
