//! `etl validate <file>` and `etl run <file>`.
//!
//! stdout carries only the result (text or one JSON object); logs, warnings and the
//! final `erro: <message>` line go to stderr. Exit codes: 0 ok, 1 execution failure,
//! 2 usage or configuration error, 3 could not reach the source while planning,
//! 130 SIGINT, 143 SIGTERM.

mod report;

use std::path::{Path, PathBuf};
use std::process::ExitCode;
use std::time::{Duration, Instant};

use clap::{Parser, Subcommand, ValueEnum};
use etl_config::PipelineSpec;
use etl_core::{EtlError, Pipeline, SchemaRef};
use report::{RunReport, Status, ValidateReport, json, print_stderr, print_stdout};
use tokio::signal::unix::{SignalKind, signal};

#[derive(Parser)]
#[command(
    name = "etl",
    version,
    about = "Motor ETL: batch pipelines on Apache Arrow"
)]
struct Cli {
    /// Log format on stderr.
    #[arg(long, value_enum, default_value_t = Format::Text, global = true)]
    log_format: Format,
    #[command(subcommand)]
    command: Command,
}

#[derive(Subcommand)]
enum Command {
    /// Run a pipeline.
    Run {
        pipeline: PathBuf,
        /// Result format on stdout.
        #[arg(long, value_enum, default_value_t = Format::Text)]
        format: Format,
        /// Only warnings and errors in the logs.
        #[arg(long)]
        quiet: bool,
    },
    /// Check a pipeline file and print its output schema without moving data.
    Validate {
        pipeline: PathBuf,
        /// Result format on stdout.
        #[arg(long, value_enum, default_value_t = Format::Text)]
        format: Format,
    },
}

#[derive(Clone, Copy, PartialEq, Eq, ValueEnum)]
enum Format {
    Text,
    Json,
}

const EXIT_EXECUTION: u8 = 1;
const EXIT_CONFIG: u8 = 2;
const EXIT_CONNECT: u8 = 3;
const EXIT_SIGINT: u8 = 130;
const EXIT_SIGTERM: u8 = 143;

/// A failure, with the exit code it maps to and a message already scrubbed of secrets.
struct Failure {
    code: u8,
    message: String,
}

fn init_logs(format: Format, quiet: bool) {
    use tracing_subscriber::EnvFilter;
    let filter = if quiet {
        EnvFilter::new("warn")
    } else {
        EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info"))
    };
    // Colors only on a terminal: schedulers keep stderr in plain log files.
    let builder = tracing_subscriber::fmt()
        .with_env_filter(filter)
        .with_ansi(std::io::IsTerminal::is_terminal(&std::io::stderr()))
        .with_writer(std::io::stderr);
    match format {
        Format::Json => builder.json().init(),
        Format::Text => builder.init(),
    }
}

/// User-facing text of an error, in Portuguese and without the URL password.
fn describe(e: &EtlError, secrets: &[String]) -> String {
    let text = match e {
        EtlError::Config(m) | EtlError::Execution(m) => m.clone(),
        EtlError::Source { name, message } => format!("fonte '{name}': {message}"),
        EtlError::Transform { name, message } => format!("transform '{name}': {message}"),
        EtlError::Sink { name, message } => format!("destino '{name}': {message}"),
        other => other.to_string(),
    };
    scrub(text, secrets)
}

fn scrub(mut text: String, secrets: &[String]) -> String {
    for s in secrets.iter().filter(|s| !s.is_empty()) {
        text = text.replace(s.as_str(), "***");
    }
    text
}

fn absolute(path: &Path) -> PathBuf {
    std::fs::canonicalize(path).unwrap_or_else(|_| path.to_path_buf())
}

fn load(path: &Path) -> Result<PipelineSpec, Failure> {
    PipelineSpec::from_file(path).map_err(|e| Failure {
        code: EXIT_CONFIG,
        message: describe(&e, &[]),
    })
}

/// Builds and plans (no rows read): what `validate` does and `run` does first.
async fn prepare(spec: &PipelineSpec) -> Result<(Pipeline, SchemaRef), Failure> {
    let secrets = spec.secrets();
    let pipeline = spec.build().map_err(|e| Failure {
        code: EXIT_CONFIG,
        message: describe(&e, &secrets),
    })?;
    let schema = pipeline.plan().await.map_err(|e| Failure {
        // Reaching the database fails as a source error; anything else in the plan
        // (unknown column, bad literal, missing secret) is configuration.
        code: if matches!(e, EtlError::Source { .. }) {
            EXIT_CONNECT
        } else {
            EXIT_CONFIG
        },
        message: describe(&e, &secrets),
    })?;
    Ok((pipeline, schema))
}

async fn validate(path: &Path, format: Format) -> Result<(), Failure> {
    let spec = load(path)?;
    let (_pipeline, schema) = prepare(&spec).await?;
    let report = ValidateReport::new(&spec, &schema);
    for w in &report.warnings {
        print_stderr(&format!("aviso: {w}\n"));
    }
    match format {
        Format::Text => print_stdout(&report.text()),
        Format::Json => print_stdout(&json(&report)),
    }
    Ok(())
}

async fn run(path: &Path, format: Format) -> u8 {
    let started = Instant::now();
    let emit = |report: RunReport| match format {
        Format::Text => print_stdout(&report.text()),
        Format::Json => print_stdout(&json(&report)),
    };
    let fail = |name: &str, f: Failure, status: Status| {
        if format == Format::Json {
            emit(RunReport::failed(
                name,
                status,
                started.elapsed().as_secs_f64(),
                f.message.clone(),
            ));
        }
        print_stderr(&format!("erro: {}\n", f.message));
        f.code
    };

    let (mut sigint, mut sigterm) = match (
        signal(SignalKind::interrupt()),
        signal(SignalKind::terminate()),
    ) {
        (Ok(i), Ok(t)) => (i, t),
        (Err(e), _) | (_, Err(e)) => {
            let f = Failure {
                code: EXIT_EXECUTION,
                message: format!("não foi possível instalar os tratadores de sinal: {e}"),
            };
            return fail(&path.display().to_string(), f, Status::Error);
        }
    };

    let spec = match load(path) {
        Ok(s) => s,
        Err(f) => return fail(&path.display().to_string(), f, Status::Error),
    };
    let name = spec.name.clone();
    tracing::info!(
        arquivo = %absolute(path).display(),
        pipeline = %name,
        versao = env!("CARGO_PKG_VERSION"),
        "etl run"
    );
    let prepared = tokio::select! {
        r = prepare(&spec) => r,
        _ = sigint.recv() => return interrupted(&name, None, EXIT_SIGINT, format, started).await,
        _ = sigterm.recv() => return interrupted(&name, None, EXIT_SIGTERM, format, started).await,
    };
    let (pipeline, _schema) = match prepared {
        Ok(p) => p,
        Err(f) => return fail(&name, f, Status::Error),
    };
    for w in spec.warnings() {
        tracing::warn!("{w}");
    }
    let secrets = spec.secrets();

    // Dropping the `run` future (a signal won the select) aborts every partition task.
    let outcome = tokio::select! {
        r = pipeline.run() => r,
        _ = sigint.recv() => {
            return interrupted(&spec.name, Some(&pipeline), EXIT_SIGINT, format, started).await
        }
        _ = sigterm.recv() => {
            return interrupted(&spec.name, Some(&pipeline), EXIT_SIGTERM, format, started).await
        }
    };
    match outcome {
        Ok(stats) => {
            emit(RunReport::ok(&spec.name, &stats));
            0
        }
        Err(e) => {
            let f = Failure {
                code: EXIT_EXECUTION,
                message: describe(&e, &secrets),
            };
            fail(&spec.name, f, Status::Error)
        }
    }
}

/// Cleans up after a signal: discards the staged output and leaves the previous load.
/// A second signal while this runs exits at once with the same code.
async fn interrupted(
    name: &str,
    pipeline: Option<&Pipeline>,
    code: u8,
    format: Format,
    started: Instant,
) -> u8 {
    tracing::warn!(codigo = code, "sinal recebido; cancelando a carga");
    tokio::spawn(async move {
        let mut sigint = signal(SignalKind::interrupt()).ok();
        let mut sigterm = signal(SignalKind::terminate()).ok();
        tokio::select! {
            _ = async { if let Some(s) = sigint.as_mut() { s.recv().await } else { std::future::pending().await } } => {}
            _ = async { if let Some(s) = sigterm.as_mut() { s.recv().await } else { std::future::pending().await } } => {}
        }
        print_stderr("erro: segundo sinal recebido; saindo sem concluir a limpeza\n");
        std::process::exit(code as i32);
    });

    if let Some(pipeline) = pipeline {
        // Aborted tasks stop at their next await; a blocking write already running
        // finishes first. Give them a moment so the staging directory stays empty.
        tokio::time::sleep(Duration::from_millis(200)).await;
        let mut result = pipeline.sink.abort().await;
        if result.is_err() {
            tokio::time::sleep(Duration::from_millis(500)).await;
            result = pipeline.sink.abort().await;
        }
        if let Err(e) = result {
            tracing::error!(error = %e, "falha ao descartar a saída em preparação");
        }
    }
    let signal_name = if code == EXIT_SIGINT {
        "SIGINT"
    } else {
        "SIGTERM"
    };
    let message = format!("execução interrompida por {signal_name}");
    if format == Format::Json {
        print_stdout(&json(&RunReport::failed(
            name,
            Status::Interrupted,
            started.elapsed().as_secs_f64(),
            message.clone(),
        )));
    }
    print_stderr(&format!("erro: {message}\n"));
    code
}

fn main() -> ExitCode {
    let cli = Cli::parse();
    let quiet = matches!(cli.command, Command::Run { quiet: true, .. });
    init_logs(cli.log_format, quiet);
    let runtime = match tokio::runtime::Builder::new_multi_thread()
        .enable_all()
        .build()
    {
        Ok(r) => r,
        Err(e) => {
            print_stderr(&format!("erro: não foi possível iniciar o runtime: {e}\n"));
            return ExitCode::from(EXIT_EXECUTION);
        }
    };
    let code = runtime.block_on(async {
        match cli.command {
            Command::Validate { pipeline, format } => match validate(&pipeline, format).await {
                Ok(()) => 0,
                Err(f) => {
                    print_stderr(&format!("erro: {}\n", f.message));
                    f.code
                }
            },
            Command::Run {
                pipeline, format, ..
            } => run(&pipeline, format).await,
        }
    });
    // Blocking threads still finishing a write must not delay the exit.
    runtime.shutdown_timeout(Duration::from_secs(5));
    ExitCode::from(code)
}
