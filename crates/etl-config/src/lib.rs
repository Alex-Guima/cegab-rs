//! Pipeline definitions in YAML (see `examples/pipeline.yaml` and
//! `interfaces/pipeline-yaml.md`), built into an `etl_core::Pipeline`.
//!
//! `${VAR}` in text fields expands environment variables, for credentials. Errors are
//! `EtlError::Config` lines in the form `<file>:<line>:<column>: <field>: <message>`.
//! The URL password never shows in `Debug` or in error messages.

pub mod env;
pub mod spec;

use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::time::Duration;

use etl_core::{EtlError, ExecConfig, Pipeline, Result, Transform};
use etl_sinks::parquet::{Compression, ParquetOptions, ParquetSink};
use etl_sources::postgres::{PostgresSource, PostgresSourceConfig};
use etl_transforms::filter::Filter;
use etl_transforms::mask::{MIN_SECRET_LEN, Mask, SECRET_ENV};
use etl_transforms::select::Select;
use serde::Deserialize;

pub use etl_transforms::mask::{ALWAYS_MASKED, SECRET_ENV as MASK_SECRET_ENV};
pub use spec::{
    CompressionSpec, ExecutionSpec, MaskingSpec, SinkSpec, SinkType, SourceSpec, SourceType,
    TransformSpec,
};

/// Memory of the target machine (PRD): above it, `warnings()` speaks up.
pub const TARGET_MACHINE_MB: usize = 6144;

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct PipelineSpec {
    #[serde(deserialize_with = "spec::pipeline_name")]
    pub name: String,
    #[serde(default)]
    pub execution: ExecutionSpec,
    pub source: SourceSpec,
    #[serde(default)]
    pub transforms: Vec<TransformSpec>,
    #[serde(default)]
    pub masking: MaskingSpec,
    pub sink: SinkSpec,
    /// Directory relative paths are resolved against: the YAML file's directory.
    #[serde(skip)]
    pub base_dir: PathBuf,
}

impl PipelineSpec {
    /// Reads and checks a pipeline file. `sink.path` is relative to its directory.
    pub fn from_file(path: impl AsRef<Path>) -> Result<Self> {
        let path = path.as_ref();
        let text = std::fs::read_to_string(path).map_err(|e| {
            EtlError::Config(format!("não foi possível ler {}: {e}", path.display()))
        })?;
        let base_dir = match path.parent() {
            Some(p) if !p.as_os_str().is_empty() => p.to_path_buf(),
            _ => PathBuf::from("."),
        };
        Self::parse(&text, &path.display().to_string(), base_dir)
    }

    /// Parses YAML text. `origin` names the text in error messages; relative paths are
    /// resolved against the current directory.
    pub fn from_yaml_str(yaml: &str, origin: &str) -> Result<Self> {
        Self::parse(yaml, origin, PathBuf::from("."))
    }

    fn parse(yaml: &str, origin: &str, base_dir: PathBuf) -> Result<Self> {
        let yaml = yaml.strip_prefix('\u{feff}').unwrap_or(yaml);
        let mut spec: PipelineSpec =
            serde_yaml_ng::from_str(yaml).map_err(|e| EtlError::Config(yaml_error(origin, &e)))?;
        spec.base_dir = base_dir;
        let errors = spec.check();
        if !errors.is_empty() {
            let lines: Vec<String> = errors
                .into_iter()
                .take(20)
                .map(|e| format!("{origin}: {e}"))
                .collect();
            return Err(EtlError::Config(lines.join("\n")));
        }
        Ok(spec)
    }

    /// Checks that need more than one field; returns every problem found.
    fn check(&self) -> Vec<String> {
        let mut errors = Vec::new();
        for (t, transform) in self.transforms.iter().enumerate() {
            if let TransformSpec::Select { columns } = transform {
                if columns.is_empty() {
                    errors.push(format!(
                        "transforms[{t}].columns: a lista não pode ser vazia"
                    ));
                }
                for (c, entry) in columns.iter().enumerate() {
                    if let Err(e) = parse_column(&entry.0) {
                        errors.push(format!("transforms[{t}].columns[{c}]: {e}"));
                    }
                }
            }
        }
        if self.sink.path.trim().is_empty() {
            errors.push("sink.path: o caminho não pode ser vazio".into());
        }
        errors
    }

    /// Non-fatal remarks, such as a memory budget above the target machine.
    pub fn warnings(&self) -> Vec<String> {
        let e = &self.execution;
        let total = e.memory_limit_mb + e.parallelism * self.sink.max_row_group_mb;
        if total > TARGET_MACHINE_MB {
            vec![format!(
                "execution.memory_limit_mb: o pool ({} MB) mais os row groups em escrita \
                 ({} × {} MB) somam {total} MB, acima dos {TARGET_MACHINE_MB} MB da máquina-alvo",
                e.memory_limit_mb, e.parallelism, self.sink.max_row_group_mb
            )]
        } else {
            Vec::new()
        }
    }

    /// Destination directory, resolved against `base_dir`.
    pub fn sink_path(&self) -> PathBuf {
        let p = Path::new(&self.sink.path);
        if p.is_absolute() {
            p.to_path_buf()
        } else {
            self.base_dir.join(p)
        }
    }

    /// Strings to scrub from any message shown to the user (the URL password).
    pub fn secrets(&self) -> Vec<String> {
        self.source.secrets()
    }

    /// Builds the pipeline without connecting to anything. The masking secret comes
    /// from `ETL_MASK_SECRET`.
    pub fn build(&self) -> Result<Pipeline> {
        self.build_with_secret(std::env::var(SECRET_ENV).ok())
    }

    /// Like [`build`](Self::build), with the secret given explicitly.
    pub fn build_with_secret(&self, secret: Option<String>) -> Result<Pipeline> {
        let source = PostgresSource::new(PostgresSourceConfig {
            url: self.source.url.clone(),
            query: self.source.query.clone(),
            partition_column: self.source.partition_column.clone(),
            batch_size: self.source.batch_size,
        })
        .map_err(|e| match e {
            EtlError::Config(m) => EtlError::Config(format!("source: {m}")),
            other => other,
        })?;

        let mut transforms: Vec<Arc<dyn Transform>> = Vec::new();
        for t in &self.transforms {
            match t {
                TransformSpec::Filter { predicate } => {
                    transforms.push(Arc::new(Filter::new(predicate.0.clone())));
                }
                TransformSpec::Select { columns } => {
                    let columns = columns
                        .iter()
                        .map(|c| parse_column(&c.0).map_err(EtlError::Config))
                        .collect::<Result<Vec<_>>>()?;
                    transforms.push(Arc::new(Select { columns }));
                }
            }
        }

        // Masking always runs last, so no transform can bring a column back in clear.
        let extra: Vec<String> = self.masking.columns.iter().map(|c| c.0.clone()).collect();
        let secret = secret.filter(|s| s.len() >= MIN_SECRET_LEN);
        let mask = match secret {
            Some(s) => Mask::new(extra, s.as_bytes())?,
            None if !extra.is_empty() => {
                return Err(EtlError::Config(format!(
                    "masking: variável {SECRET_ENV} não definida ou com menos de \
                     {MIN_SECRET_LEN} caracteres"
                )));
            }
            // cpf/email/telefone may still show up: planning fails if they do.
            None => Mask::without_secret(extra),
        };
        transforms.push(Arc::new(mask));

        let sink = ParquetSink::new(
            self.sink_path(),
            ParquetOptions {
                compression: match self.sink.compression {
                    CompressionSpec::Zstd => Compression::Zstd,
                    CompressionSpec::Snappy => Compression::Snappy,
                    CompressionSpec::None => Compression::None,
                },
                max_row_group_rows: self.sink.max_row_group_rows,
                max_row_group_bytes: self.sink.max_row_group_mb * 1024 * 1024,
                pipeline_name: self.name.clone(),
            },
        );

        Ok(Pipeline {
            name: self.name.clone(),
            source: Arc::new(source),
            transforms,
            sink: Arc::new(sink),
            config: ExecConfig {
                parallelism: self.execution.parallelism,
                channel_capacity: self.execution.channel_capacity,
                memory_limit_bytes: self.execution.memory_limit_mb * 1024 * 1024,
                progress_interval: Duration::from_secs(self.execution.progress_interval_secs),
            },
        })
    }
}

/// `origem` or `origem as destino` (`as` in any case, surrounded by spaces).
pub fn parse_column(entry: &str) -> std::result::Result<(String, String), String> {
    let words: Vec<&str> = entry.split_whitespace().collect();
    let ident = |s: &str| !s.is_empty() && !s.eq_ignore_ascii_case("as");
    match words.as_slice() {
        [name] if ident(name) => Ok((name.to_string(), name.to_string())),
        [from, kw, to] if kw.eq_ignore_ascii_case("as") && ident(from) && ident(to) => {
            Ok((from.to_string(), to.to_string()))
        }
        _ => Err(format!(
            "entrada '{entry}' inválida; use 'coluna' ou 'coluna as novo_nome'"
        )),
    }
}

/// Formats a serde_yaml_ng error as `<origin>:<line>:<column>: <field>: <message>`,
/// with the usual serde messages in Portuguese.
fn yaml_error(origin: &str, e: &serde_yaml_ng::Error) -> String {
    let mut text = e.to_string();
    let location = e.location();
    if let Some(l) = &location {
        let suffix = format!(" at line {} column {}", l.line(), l.column());
        if let Some(stripped) = text.strip_suffix(&suffix) {
            text = stripped.to_string();
        }
    }
    // "path: message", where the path has no spaces.
    let (path, message) = match text.split_once(": ") {
        Some((p, m)) if !p.contains(' ') => (Some(p.to_string()), m.to_string()),
        _ => (None, text.clone()),
    };
    let (path, message) = translate(path, &message);
    let at = match location {
        Some(l) => format!("{origin}:{}:{}", l.line(), l.column()),
        None => origin.to_string(),
    };
    match path {
        Some(p) => format!("{at}: {p}: {message}"),
        None => format!("{at}: {message}"),
    }
}

/// `` `a`, `b` or `c` `` → `a, b, c`.
fn names(list: &str) -> String {
    list.trim_start_matches("one of ")
        .replace(" or ", ", ")
        .replace('`', "")
}

fn join(path: &Option<String>, field: &str) -> String {
    match path {
        Some(p) => format!("{p}.{field}"),
        None => field.to_string(),
    }
}

fn translate(path: Option<String>, message: &str) -> (Option<String>, String) {
    if let Some(rest) = message.strip_prefix("unknown field `") {
        let (field, expected) = rest.split_once('`').unwrap_or((rest, ""));
        let expected = expected.trim_start_matches(", ");
        let full = join(&path, field);
        let hint = if let Some(list) = expected.strip_prefix("expected ") {
            format!(", esperado um de: {}", names(list))
        } else {
            String::new()
        };
        let msg = match (path.as_deref(), field) {
            (Some("masking"), "exclude") => format!(
                "campo desconhecido 'exclude': cpf, email e telefone são sempre mascarados \
                 e não podem ser retirados do mascaramento{hint}"
            ),
            (Some("masking"), "secret_env") => format!(
                "campo desconhecido 'secret_env': o segredo vem sempre da variável \
                 {SECRET_ENV}{hint}"
            ),
            _ => format!("campo desconhecido '{field}'{hint}"),
        };
        return (Some(full), msg);
    }
    if let Some(rest) = message.strip_prefix("missing field `") {
        let field = rest.trim_end_matches('`');
        return (Some(join(&path, field)), "campo obrigatório ausente".into());
    }
    if let Some(rest) = message.strip_prefix("unknown variant `") {
        let (value, expected) = rest.split_once('`').unwrap_or((rest, ""));
        let accepted = expected
            .trim_start_matches(", ")
            .strip_prefix("expected ")
            .map(names)
            .unwrap_or_default();
        // Internally tagged enums (transforms) report the variant on the parent map.
        let path = match &path {
            Some(p) if !p.ends_with(".type") && !p.ends_with("compression") => {
                Some(format!("{p}.type"))
            }
            other => other.clone(),
        };
        return (
            path,
            format!("'{value}' não suportado; aceitos: {accepted}"),
        );
    }
    if let Some(rest) = message.strip_prefix("invalid type: ") {
        let (got, expected) = rest.split_once(", expected ").unwrap_or((rest, "?"));
        return (
            path,
            format!("tipo inválido: recebido {got}, esperado {expected}"),
        );
    }
    if message.starts_with("missing field") || message == "EOF while parsing a value" {
        return (path, "documento vazio ou incompleto".into());
    }
    (path, message.to_string())
}
