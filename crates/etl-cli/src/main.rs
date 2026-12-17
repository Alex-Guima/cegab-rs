use std::path::PathBuf;

use clap::{Parser, Subcommand};

#[derive(Parser)]
#[command(
    name = "etl",
    version,
    about = "Motor ETL: batch pipelines on Apache Arrow"
)]
struct Cli {
    #[command(subcommand)]
    command: Command,
}

#[derive(Subcommand)]
enum Command {
    /// Run a pipeline.
    Run { pipeline: PathBuf },
    /// Check a pipeline file and print its output schema without moving data.
    Validate { pipeline: PathBuf },
}

#[tokio::main]
async fn main() -> anyhow::Result<()> {
    tracing_subscriber::fmt().init();
    match Cli::parse().command {
        Command::Run { .. } => todo!(),
        Command::Validate { .. } => todo!(),
    }
}
