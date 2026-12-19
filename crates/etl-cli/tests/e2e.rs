//! End-to-end tests of the `etl` binary. Tests that need PostgreSQL skip themselves
//! when `ETL_TEST_PG_URL` is not set; the error-path tests run everywhere.

mod support;

use std::fs::File;
use std::path::Path;

use etl_core::arrow::array::{Array, StringArray};
use parquet::arrow::arrow_reader::ParquetRecordBatchReaderBuilder;
use support::*;

const BAD_PASSWORD: &str = "senha-super-secreta-do-teste";

fn part_files(dir: &Path) -> Vec<std::path::PathBuf> {
    let mut files: Vec<_> = std::fs::read_dir(dir)
        .unwrap()
        .map(|e| e.unwrap().path())
        .filter(|p| {
            let n = p.file_name().unwrap().to_string_lossy();
            n.starts_with("part-") && n.ends_with(".parquet")
        })
        .collect();
    files.sort();
    files
}

/// Every value of the Utf8 column `name` across the files of `dir`.
fn column_values(dir: &Path, name: &str) -> Vec<Option<String>> {
    let mut out = Vec::new();
    for file in part_files(dir) {
        let reader = ParquetRecordBatchReaderBuilder::try_new(File::open(file).unwrap())
            .unwrap()
            .build()
            .unwrap();
        for batch in reader {
            let batch = batch.unwrap();
            let col = batch
                .column_by_name(name)
                .unwrap()
                .as_any()
                .downcast_ref::<StringArray>()
                .unwrap()
                .clone();
            out.extend(col.iter().map(|v| v.map(str::to_string)));
        }
    }
    out
}

fn success(dir: &Path) -> serde_json::Value {
    serde_json::from_slice(&std::fs::read(dir.join("_SUCCESS")).unwrap()).unwrap()
}

fn is_digest(v: &str) -> bool {
    v.len() == 64 && v.chars().all(|c| matches!(c, '0'..='9' | 'a'..='f'))
}

#[tokio::test]
async fn validate_prints_schema_and_masked_columns() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 100).await;
    let dir = temp_dir("validate");
    let yaml = write_yaml(
        &dir,
        "p.yaml",
        &orders_yaml(&table, ", cpf, email, telefone"),
    );

    let out = run_etl(&url, &["validate", yaml.to_str().unwrap()]);
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    let text = stdout(&out);
    for column in [
        "id",
        "customer_id",
        "amount",
        "created_at",
        "Decimal128(12, 2)",
    ] {
        assert!(text.contains(column), "{column} ausente em:\n{text}");
    }
    assert!(
        text.contains("colunas mascaradas: cpf, email, telefone"),
        "{text}"
    );

    let out = run_etl(
        &url,
        &["validate", yaml.to_str().unwrap(), "--format", "json"],
    );
    assert_eq!(out.status.code(), Some(0));
    let report: serde_json::Value = serde_json::from_str(&stdout(&out)).unwrap();
    assert_eq!(report["pipeline"], "e2e_orders");
    assert_eq!(
        report["masked_columns"],
        serde_json::json!(["cpf", "email", "telefone"])
    );
    assert_eq!(report["schema"][4]["type"], "Utf8");
    assert_eq!(report["execution"]["parallelism"], 4);
    // validate writes nothing.
    assert!(!dir.join("out").exists());
    drop_table(&url, &table).await;
}

#[tokio::test]
async fn run_loads_every_matching_row_and_masks_personal_data() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 20_000).await;
    let dir = temp_dir("run");
    let yaml = write_yaml(
        &dir,
        "p.yaml",
        &orders_yaml(&table, ", cpf, email, telefone"),
    );

    let out = run_etl(&url, &["run", yaml.to_str().unwrap(), "--format", "json"]);
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    let report: serde_json::Value = serde_json::from_str(&stdout(&out)).unwrap();
    let expected = count(&url, &table, "amount > 100").await;
    assert_eq!(report["status"], "ok");
    assert_eq!(report["rows_read"], 20_000);
    assert_eq!(report["rows_written"], expected);
    assert!(report["peak_memory_bytes"].as_u64().unwrap() <= 64 * 1024 * 1024);

    let out_dir = dir.join("out");
    assert!(!out_dir.join("_staging").exists());
    let marker = success(&out_dir);
    assert_eq!(marker["rows"], expected);
    assert_eq!(marker["pipeline"], "e2e_orders");
    assert_eq!(
        marker["files"].as_u64().unwrap() as usize,
        part_files(&out_dir).len()
    );

    // Personal data: 64 hex characters, nulls preserved, no clear value left.
    let cpf = column_values(&out_dir, "cpf");
    assert_eq!(cpf.len() as i64, expected);
    let nulls = count(&url, &table, "amount > 100 AND cpf IS NULL").await;
    assert_eq!(cpf.iter().filter(|v| v.is_none()).count() as i64, nulls);
    assert!(cpf.iter().flatten().all(|v| is_digest(v)));
    for name in ["email", "telefone"] {
        let values = column_values(&out_dir, name);
        assert!(
            values.iter().all(|v| v.as_deref().is_some_and(is_digest)),
            "{name}"
        );
        assert!(
            !values
                .iter()
                .flatten()
                .any(|v| v.contains('@') || v.starts_with('+'))
        );
    }
    // Same input, same digest: cpf repeats every 1000 ids, so there are at most 1000
    // distinct digests (determinism itself is covered by the mask unit tests).
    let distinct: std::collections::HashSet<_> = cpf.iter().flatten().collect();
    assert!(distinct.len() <= 1000, "{}", distinct.len());
    drop_table(&url, &table).await;
}

#[tokio::test]
async fn run_text_summary_and_json_logs() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 2_000).await;
    let dir = temp_dir("logs");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml(&table, ""));

    let out = run_etl(
        &url,
        &["run", yaml.to_str().unwrap(), "--log-format", "json"],
    );
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    assert!(stdout(&out).contains("status: ok"));
    let logs = stderr(&out);
    assert!(!logs.trim().is_empty());
    for line in logs.lines() {
        serde_json::from_str::<serde_json::Value>(line)
            .unwrap_or_else(|e| panic!("linha não é JSON ({e}): {line}"));
    }
    assert!(logs.contains("\"pipeline\":\"e2e_orders\""));

    let out = run_etl(&url, &["run", yaml.to_str().unwrap(), "--quiet"]);
    assert_eq!(out.status.code(), Some(0));
    assert!(!stderr(&out).contains("INFO"), "{}", stderr(&out));
    drop_table(&url, &table).await;
}

#[tokio::test]
async fn empty_source_commits_an_empty_load() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 0).await;
    let dir = temp_dir("empty");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml(&table, ""));
    let out = run_etl(&url, &["run", yaml.to_str().unwrap(), "--format", "json"]);
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    let marker = success(&dir.join("out"));
    assert_eq!(
        (marker["rows"].as_u64(), marker["files"].as_u64()),
        (Some(0), Some(0))
    );
    drop_table(&url, &table).await;
}

#[tokio::test]
async fn missing_secret_with_personal_columns_exits_2() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 10).await;
    let dir = temp_dir("nosecret");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml(&table, ", cpf"));
    let out = etl_command(&url, &["validate", yaml.to_str().unwrap()])
        .env_remove("ETL_MASK_SECRET")
        .output()
        .unwrap();
    assert_eq!(out.status.code(), Some(2));
    assert!(stderr(&out).contains("ETL_MASK_SECRET"), "{}", stderr(&out));

    // Without personal columns the secret is not needed.
    let yaml = write_yaml(&dir, "q.yaml", &orders_yaml(&table, ""));
    let out = etl_command(&url, &["validate", yaml.to_str().unwrap()])
        .env_remove("ETL_MASK_SECRET")
        .output()
        .unwrap();
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    drop_table(&url, &table).await;
}

#[tokio::test]
async fn destination_in_use_is_refused() {
    let Some(url) = pg_url() else { return };
    let table = create_orders(&url, 100).await;
    let dir = temp_dir("inuse");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml(&table, ""));
    // Another live process (PID 1 always exists) holds the destination.
    std::fs::create_dir_all(dir.join("out/_staging")).unwrap();
    std::fs::write(dir.join("out/_staging/.lock"), "1").unwrap();
    let out = run_etl(&url, &["run", yaml.to_str().unwrap()]);
    assert_eq!(out.status.code(), Some(1));
    assert!(
        stderr(&out).contains("diretório em uso pelo processo 1"),
        "{}",
        stderr(&out)
    );
    assert!(
        dir.join("out/_staging/.lock").exists(),
        "a trava alheia não pode ser apagada"
    );
    drop_table(&url, &table).await;
}

// ─── Error paths that need no database ───

#[test]
fn invalid_yaml_exits_2() {
    let dir = temp_dir("badyaml");
    let yaml = write_yaml(&dir, "p.yaml", "name: x\nexecution:\n  paralelism: 4\n");
    let out = run_etl(
        "postgres://u:p@127.0.0.1:1/x",
        &["validate", yaml.to_str().unwrap()],
    );
    assert_eq!(out.status.code(), Some(2));
    let err = stderr(&out);
    assert!(
        err.starts_with("erro: ") && err.contains("execution.paralelism"),
        "{err}"
    );
    assert!(stdout(&out).is_empty());

    let out = run_etl(
        "x",
        &["validate", dir.join("nao-existe.yaml").to_str().unwrap()],
    );
    assert_eq!(out.status.code(), Some(2));
    assert!(stderr(&out).contains("não foi possível ler"));

    let out = run_etl("x", &["run", "--formato", "x"]);
    assert_eq!(out.status.code(), Some(2));
}

#[test]
fn missing_variable_exits_2() {
    let dir = temp_dir("novar");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml("orders", ""));
    let out = etl_command("x", &["run", yaml.to_str().unwrap()])
        .env_remove("ETL_E2E_DB_URL")
        .output()
        .unwrap();
    assert_eq!(out.status.code(), Some(2));
    assert!(stderr(&out).contains("ETL_E2E_DB_URL"), "{}", stderr(&out));
}

#[test]
fn unreachable_database_exits_3_without_leaking_the_password() {
    let dir = temp_dir("nodb");
    let yaml = write_yaml(&dir, "p.yaml", &orders_yaml("orders", ""));
    let url = format!("postgres://etl:{BAD_PASSWORD}@127.0.0.1:1/vendas");
    for args in [
        vec!["validate", yaml.to_str().unwrap()],
        vec!["run", yaml.to_str().unwrap(), "--format", "json"],
        vec!["run", yaml.to_str().unwrap(), "--log-format", "json"],
    ] {
        let out = run_etl(&url, &args);
        assert_eq!(out.status.code(), Some(3), "{args:?}: {}", stderr(&out));
        assert!(
            stderr(&out).contains("erro: fonte 'postgres'"),
            "{}",
            stderr(&out)
        );
        assert!(!stdout(&out).contains(BAD_PASSWORD));
        assert!(!stderr(&out).contains(BAD_PASSWORD));
    }
    assert!(!dir.join("out").exists());
}
