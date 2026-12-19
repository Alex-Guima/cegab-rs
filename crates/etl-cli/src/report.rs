//! What `etl` prints on stdout: the result of `validate` and `run`, as text or JSON.

use std::io::Write;

use etl_config::{ALWAYS_MASKED, PipelineSpec};
use etl_core::{RunStats, SchemaRef};
use serde::Serialize;

#[derive(Serialize)]
pub struct ColumnReport {
    pub name: String,
    #[serde(rename = "type")]
    pub data_type: String,
    pub nullable: bool,
}

#[derive(Serialize)]
pub struct ExecutionReport {
    pub parallelism: usize,
    pub memory_limit_mb: usize,
    pub channel_capacity: usize,
    pub progress_interval_secs: u64,
    pub partition_column: Option<String>,
    pub batch_size: usize,
}

#[derive(Serialize)]
pub struct ValidateReport {
    pub pipeline: String,
    pub execution: ExecutionReport,
    pub schema: Vec<ColumnReport>,
    pub masked_columns: Vec<String>,
    pub warnings: Vec<String>,
}

impl ValidateReport {
    pub fn new(spec: &PipelineSpec, schema: &SchemaRef) -> Self {
        let mut masked_names: Vec<String> = ALWAYS_MASKED.iter().map(|s| s.to_string()).collect();
        masked_names.extend(spec.masking.columns.iter().map(|c| c.0.to_lowercase()));
        let e = &spec.execution;
        Self {
            pipeline: spec.name.clone(),
            execution: ExecutionReport {
                parallelism: e.parallelism,
                memory_limit_mb: e.memory_limit_mb,
                channel_capacity: e.channel_capacity,
                progress_interval_secs: e.progress_interval_secs,
                partition_column: spec.source.partition_column.clone(),
                batch_size: spec.source.batch_size,
            },
            schema: schema
                .fields()
                .iter()
                .map(|f| ColumnReport {
                    name: f.name().clone(),
                    data_type: f.data_type().to_string(),
                    nullable: f.is_nullable(),
                })
                .collect(),
            masked_columns: schema
                .fields()
                .iter()
                .map(|f| f.name().clone())
                .filter(|n| masked_names.contains(&n.to_lowercase()))
                .collect(),
            warnings: spec.warnings(),
        }
    }

    pub fn text(&self) -> String {
        let e = &self.execution;
        let mut s = format!(
            "pipeline: {}\nexecução: parallelism={}, memory_limit_mb={}, channel_capacity={}, \
             partition_column={}, batch_size={}\nschema de saída:\n",
            self.pipeline,
            e.parallelism,
            e.memory_limit_mb,
            e.channel_capacity,
            e.partition_column.as_deref().unwrap_or("(nenhuma)"),
            e.batch_size
        );
        let width = self.schema.iter().map(|c| c.name.len()).max().unwrap_or(0);
        let type_width = self
            .schema
            .iter()
            .map(|c| c.data_type.len())
            .max()
            .unwrap_or(0);
        for c in &self.schema {
            s.push_str(&format!(
                "  {:width$}  {:type_width$}  {}\n",
                c.name,
                c.data_type,
                if c.nullable { "nulável" } else { "não nulo" }
            ));
        }
        if !self.masked_columns.is_empty() {
            s.push_str(&format!(
                "colunas mascaradas: {}\n",
                self.masked_columns.join(", ")
            ));
        }
        s
    }
}

#[derive(Serialize, Clone, Copy, PartialEq, Eq, Debug)]
#[serde(rename_all = "lowercase")]
pub enum Status {
    Ok,
    Error,
    Interrupted,
}

#[derive(Serialize)]
pub struct RunReport {
    pub pipeline: String,
    pub status: Status,
    pub partitions: usize,
    pub rows_read: u64,
    pub rows_written: u64,
    pub elapsed_secs: f64,
    pub peak_memory_bytes: usize,
    pub error: Option<String>,
}

impl RunReport {
    pub fn ok(pipeline: &str, stats: &RunStats) -> Self {
        Self {
            pipeline: pipeline.to_string(),
            status: Status::Ok,
            partitions: stats.partitions,
            rows_read: stats.rows_read,
            rows_written: stats.rows_written,
            elapsed_secs: (stats.elapsed.as_secs_f64() * 1000.0).round() / 1000.0,
            peak_memory_bytes: stats.peak_memory_bytes,
            error: None,
        }
    }

    pub fn failed(pipeline: &str, status: Status, elapsed_secs: f64, error: String) -> Self {
        Self {
            pipeline: pipeline.to_string(),
            status,
            partitions: 0,
            rows_read: 0,
            rows_written: 0,
            elapsed_secs: (elapsed_secs * 1000.0).round() / 1000.0,
            peak_memory_bytes: 0,
            error: Some(error),
        }
    }

    pub fn text(&self) -> String {
        let status = match self.status {
            Status::Ok => "ok",
            Status::Error => "erro",
            Status::Interrupted => "interrompida",
        };
        let mut s = format!("pipeline: {}\nstatus: {status}\n", self.pipeline);
        if self.status == Status::Ok {
            s.push_str(&format!(
                "partições: {}\nlinhas lidas: {}\nlinhas gravadas: {}\nduração: {:.1} s\n\
                 pico de memória: {} bytes ({:.1} MiB)\n",
                self.partitions,
                self.rows_read,
                self.rows_written,
                self.elapsed_secs,
                self.peak_memory_bytes,
                self.peak_memory_bytes as f64 / (1024.0 * 1024.0)
            ));
        } else {
            s.push_str(&format!("duração: {:.1} s\n", self.elapsed_secs));
        }
        s
    }
}

/// Writes to stdout, ignoring errors: a closed pipe (`etl run x | head -1`) must not
/// change the outcome of the load.
pub fn print_stdout(text: &str) {
    let mut out = std::io::stdout().lock();
    let _ = out.write_all(text.as_bytes());
    let _ = out.flush();
}

/// Same for stderr.
pub fn print_stderr(text: &str) {
    let mut err = std::io::stderr().lock();
    let _ = err.write_all(text.as_bytes());
    let _ = err.flush();
}

pub fn json<T: Serialize>(value: &T) -> String {
    let mut s = serde_json::to_string(value).expect("report serializes");
    s.push('\n');
    s
}
