//! Pipeline file tests (`sdd/config-yaml.md`, `interfaces/pipeline-yaml.md`).

use std::path::{Path, PathBuf};
use std::sync::Once;

use etl_config::{CompressionSpec, PipelineSpec, TransformSpec};
use etl_core::EtlError;

const SECRET: &str = "segredo-de-teste-com-pelo-menos-32-caracteres";
const URL: &str = "postgres://etl:s3nh4-secreta@127.0.0.1:1/vendas";

/// Environment shared by every test, set once (tests run in parallel threads).
fn setup() {
    static ONCE: Once = Once::new();
    ONCE.call_once(|| {
        // SAFETY: set once, before any test reads the environment.
        unsafe {
            std::env::set_var("ORDERS_DB_URL", URL);
            std::env::set_var("ETL_CFG_TEST_URL", URL);
        }
    });
}

fn example() -> PathBuf {
    Path::new(env!("CARGO_MANIFEST_DIR")).join("../../examples/pipeline.yaml")
}

fn minimal(extra: &str) -> String {
    format!(
        "name: minima\n\
         source:\n  type: postgres\n  url: ${{ETL_CFG_TEST_URL}}\n  query: SELECT id FROM t\n\
         sink:\n  type: parquet\n  path: out\n{extra}"
    )
}

fn parse(yaml: &str) -> Result<PipelineSpec, String> {
    setup();
    PipelineSpec::from_yaml_str(yaml, "teste.yaml").map_err(|e| {
        assert!(matches!(e, EtlError::Config(_)), "{e:?}");
        e.to_string()
    })
}

#[test]
fn example_file_is_accepted() {
    setup();
    let spec = PipelineSpec::from_file(example()).unwrap();
    assert_eq!(spec.name, "orders_daily");
    assert_eq!(spec.execution.parallelism, 8);
    assert_eq!(spec.source.url, URL);
    assert_eq!(spec.source.partition_column.as_deref(), Some("id"));
    assert_eq!(spec.transforms.len(), 2);
    assert!(
        spec.sink_path().ends_with("examples/out/orders"),
        "{:?}",
        spec.sink_path()
    );
    assert!(spec.warnings().is_empty());
}

#[test]
fn defaults_are_applied() {
    let spec = parse(&minimal("")).unwrap();
    let e = &spec.execution;
    assert_eq!(
        (
            e.parallelism,
            e.memory_limit_mb,
            e.channel_capacity,
            e.progress_interval_secs
        ),
        (4, 1024, 4, 30)
    );
    assert_eq!(spec.source.batch_size, 8192);
    assert_eq!(spec.source.partition_column, None);
    assert_eq!(spec.sink.compression, CompressionSpec::Zstd);
    assert_eq!(
        (spec.sink.max_row_group_rows, spec.sink.max_row_group_mb),
        (131_072, 64)
    );
    assert!(spec.transforms.is_empty() && spec.masking.columns.is_empty());
}

#[test]
fn unknown_field_reports_path_line_and_suggestions() {
    let yaml = "name: x\nexecution:\n  paralelism: 4\n".to_string() + &minimal("")[8..];
    let msg = parse(&yaml).unwrap_err();
    assert!(msg.contains("teste.yaml:3:"), "{msg}");
    assert!(msg.contains("execution.paralelism"), "{msg}");
    assert!(
        msg.contains("parallelism, memory_limit_mb, channel_capacity, progress_interval_secs"),
        "{msg}"
    );
}

#[test]
fn out_of_range_values() {
    let msg = parse(&minimal("execution:\n  memory_limit_mb: 0\n")).unwrap_err();
    assert!(msg.contains("teste.yaml:10:"), "{msg}");
    assert!(msg.contains("execution.memory_limit_mb"), "{msg}");
    assert!(
        msg.contains("1 a 65536") && msg.contains("recebido 0"),
        "{msg}"
    );

    let msg = parse(&minimal("execution:\n  parallelism: abc\n")).unwrap_err();
    assert!(msg.contains("execution.parallelism"), "{msg}");
}

#[test]
fn missing_variable_names_it_and_the_field() {
    let yaml = minimal("").replace("ETL_CFG_TEST_URL", "ETL_CFG_TEST_AUSENTE");
    let msg = parse(&yaml).unwrap_err();
    assert!(
        msg.contains("source.url") && msg.contains("ETL_CFG_TEST_AUSENTE"),
        "{msg}"
    );
    assert!(msg.contains("teste.yaml:4:"), "{msg}");
}

#[test]
fn escaped_dollar_brace_is_literal() {
    let yaml = minimal("").replace("SELECT id FROM t", "SELECT id, '$${x}' AS y FROM t");
    assert_eq!(
        parse(&yaml).unwrap().source.query,
        "SELECT id, '${x}' AS y FROM t"
    );
}

#[test]
fn sink_path_is_relative_to_the_yaml_file() {
    setup();
    let dir = std::env::temp_dir().join(format!("etl-config-{}", std::process::id()));
    std::fs::create_dir_all(&dir).unwrap();
    let file = dir.join("orders.yaml");
    // BOM at the start must be accepted.
    std::fs::write(&file, format!("\u{feff}{}", minimal(""))).unwrap();
    let spec = PipelineSpec::from_file(&file).unwrap();
    assert_eq!(spec.sink_path(), dir.join("out"));
    let abs = minimal("").replace("path: out", "path: /var/etl/out");
    assert_eq!(
        parse(&abs).unwrap().sink_path(),
        PathBuf::from("/var/etl/out")
    );
    std::fs::remove_dir_all(&dir).unwrap();
}

#[test]
fn missing_file() {
    let msg = PipelineSpec::from_file("/nao/existe.yaml")
        .unwrap_err()
        .to_string();
    assert!(
        msg.contains("não foi possível ler /nao/existe.yaml"),
        "{msg}"
    );
}

#[test]
fn masking_exclude_and_secret_env_are_refused() {
    let msg = parse(&minimal("masking:\n  exclude: [cpf]\n")).unwrap_err();
    assert!(msg.contains("masking.exclude"), "{msg}");
    assert!(msg.contains("sempre mascarados"), "{msg}");
    let msg = parse(&minimal("masking:\n  secret_env: OUTRA\n")).unwrap_err();
    assert!(
        msg.contains("masking.secret_env") && msg.contains("ETL_MASK_SECRET"),
        "{msg}"
    );
}

#[test]
fn missing_or_short_secret_with_declared_columns() {
    let spec = parse(&minimal("masking:\n  columns: [nome_mae]\n")).unwrap();
    for secret in [None, Some("curto".to_string())] {
        let Err(err) = spec.build_with_secret(secret) else {
            panic!("build deveria falhar");
        };
        assert!(matches!(err, EtlError::Config(_)));
        assert!(err.to_string().contains("ETL_MASK_SECRET"), "{err}");
    }
    assert!(spec.build_with_secret(Some(SECRET.into())).is_ok());
}

#[test]
fn debug_hides_the_password() {
    let spec = parse(&minimal("")).unwrap();
    let debug = format!("{spec:?}");
    assert!(!debug.contains("s3nh4-secreta"), "{debug}");
    assert!(
        debug.contains("postgres://etl:***@127.0.0.1:1/vendas"),
        "{debug}"
    );
    assert_eq!(spec.secrets(), ["s3nh4-secreta"]);
}

#[test]
fn build_does_not_connect() {
    // Port 1 has nothing listening: build must still succeed.
    let spec = parse(&minimal(
        "execution:\n  memory_limit_mb: 512\n  progress_interval_secs: 5\n\
         transforms:\n  - type: filter\n    predicate: \"id > 1\"\n  - type: select\n    columns: [id as codigo]\n",
    ))
    .unwrap();
    let pipeline = spec.build_with_secret(Some(SECRET.into())).unwrap();
    assert_eq!(pipeline.name, "minima");
    let names: Vec<&str> = pipeline.transforms.iter().map(|t| t.name()).collect();
    assert_eq!(names, ["filter", "select", "mask"]);
    assert_eq!(pipeline.config.memory_limit_bytes, 512 * 1024 * 1024);
    assert_eq!(pipeline.config.progress_interval.as_secs(), 5);
    assert_eq!(pipeline.sink.name(), "parquet");
    // Without a secret and no declared columns, build passes; planning decides.
    assert!(spec.build_with_secret(None).is_ok());
}

#[test]
fn select_entries() {
    let spec = parse(&minimal(
        "transforms:\n  - type: select\n    columns: [id, amount AS total, '  name   as  nome ']\n",
    ))
    .unwrap();
    let TransformSpec::Select { columns } = &spec.transforms[0] else {
        panic!()
    };
    let pairs: Vec<_> = columns
        .iter()
        .map(|c| etl_config::parse_column(&c.0).unwrap())
        .collect();
    assert_eq!(
        pairs,
        [
            ("id".into(), "id".into()),
            ("amount".into(), "total".into()),
            ("name".into(), "nome".into())
        ]
    );
}

#[test]
fn malformed_select_entries_are_all_reported() {
    let msg = parse(&minimal(
        "transforms:\n  - type: filter\n    predicate: \"id > 1\"\n  - type: select\n    columns: [id, x, amount as, as total]\n",
    ))
    .unwrap_err();
    assert!(
        msg.contains("transforms[1].columns[2]") && msg.contains("'amount as'"),
        "{msg}"
    );
    assert!(
        msg.contains("transforms[1].columns[3]") && msg.contains("'as total'"),
        "{msg}"
    );
}

#[test]
fn source_checks() {
    let msg = parse(&minimal("").replace("FROM t", "FROM t;")).unwrap_err();
    assert!(
        msg.contains("source.query") && msg.contains("remova o ';' final"),
        "{msg}"
    );

    let msg = parse(&minimal("").replace("type: postgres", "type: mysql")).unwrap_err();
    assert!(
        msg.contains("source.type") && msg.contains("'mysql' não suportado; aceitos: postgres"),
        "{msg}"
    );

    let msg = parse(&minimal("transforms:\n  - type: join\n")).unwrap_err();
    assert!(
        msg.contains("transforms[0].type") && msg.contains("filter, select"),
        "{msg}"
    );

    let msg = parse(&minimal("").replace("${ETL_CFG_TEST_URL}", "mysql://u@h/db")).unwrap_err();
    assert!(
        msg.contains("source.url") && msg.contains("postgres://"),
        "{msg}"
    );

    let msg = parse(&minimal("").replace("  query: SELECT id FROM t\n", "")).unwrap_err();
    assert!(
        msg.contains("source.query") && msg.contains("obrigatório"),
        "{msg}"
    );

    let msg = parse(&minimal("").replace("name: minima", "name: 'com espaço'")).unwrap_err();
    assert!(msg.contains("name") && msg.contains("1 a 64"), "{msg}");
}

#[test]
fn invalid_yaml_has_line_and_column() {
    let msg = parse("name: x\nsource: [\n").unwrap_err();
    let msg = msg.strip_prefix("config: ").unwrap_or(&msg);
    assert!(msg.starts_with("teste.yaml:2:"), "{msg}");
    assert!(
        msg.split(':').nth(2).unwrap().parse::<u32>().is_ok(),
        "{msg}"
    );
}

#[test]
fn memory_warning() {
    let spec = parse(&minimal(
        "execution:\n  memory_limit_mb: 6000\n  parallelism: 4\n",
    ))
    .unwrap();
    let w = spec.warnings();
    assert_eq!(w.len(), 1);
    assert!(w[0].contains("6256 MB"), "{}", w[0]);
}
