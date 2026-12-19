//! Parquet sink: one file per partition, staged in `<dir>/_staging` until commit.
//!
//! Layout of the destination directory:
//!
//! ```text
//! <dir>/
//!   part-00000.parquet   one file per partition that produced rows
//!   part-00001.parquet
//!   _SUCCESS             JSON written last by the commit
//!   _staging/            only while a run is in progress
//!     .lock              PID of the process running the load
//! ```
//!
//! The first `open` of a run prepares `_staging`: it takes the lock (a stale lock, whose
//! process no longer exists, is removed), then deletes whatever an earlier crashed run
//! left there. `commit` replaces the `part-*.parquet` files of `<dir>` with the staged
//! ones and writes `_SUCCESS`; `abort` deletes `_staging` and leaves everything else.
//! Files of `<dir>` that are neither `part-*.parquet` nor `_SUCCESS` are never touched.

use std::fs::{self, File};
use std::io::{ErrorKind, Write as _};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::sync::atomic::{AtomicU64, Ordering};

use async_trait::async_trait;
use etl_core::{EtlError, RecordBatch, Result, SchemaRef, Sink, SinkWriter, WriteStats};
use parquet::arrow::ArrowWriter;
use parquet::basic::{Compression as ParquetCompression, ZstdLevel};
use parquet::file::properties::WriterProperties;
use serde::Serialize;
use tokio::sync::OnceCell;

const STAGING: &str = "_staging";
const LOCK: &str = ".lock";
const SUCCESS: &str = "_SUCCESS";

/// Compression applied to every column.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq)]
pub enum Compression {
    #[default]
    Zstd,
    Snappy,
    None,
}

impl Compression {
    fn to_parquet(self) -> ParquetCompression {
        match self {
            Compression::Zstd => ParquetCompression::ZSTD(ZstdLevel::default()),
            Compression::Snappy => ParquetCompression::SNAPPY,
            Compression::None => ParquetCompression::UNCOMPRESSED,
        }
    }
}

#[derive(Debug, Clone)]
pub struct ParquetOptions {
    pub compression: Compression,
    /// A row group is closed when it reaches this many rows...
    pub max_row_group_rows: usize,
    /// ...or this many bytes buffered in memory, whichever comes first.
    pub max_row_group_bytes: usize,
    /// Pipeline name recorded in `_SUCCESS`.
    pub pipeline_name: String,
}

impl Default for ParquetOptions {
    fn default() -> Self {
        Self {
            compression: Compression::Zstd,
            max_row_group_rows: 131_072,
            max_row_group_bytes: 64 * 1024 * 1024,
            pipeline_name: String::new(),
        }
    }
}

/// Counters shared by the writers of one run.
#[derive(Debug, Default)]
struct Totals {
    files: AtomicU64,
    rows: AtomicU64,
}

pub struct ParquetSink {
    pub dir: PathBuf,
    options: ParquetOptions,
    props: Arc<WriterProperties>,
    /// Set once `_staging` is prepared and the lock is ours.
    prepared: OnceCell<()>,
    totals: Arc<Totals>,
}

fn err(message: impl ToString) -> EtlError {
    EtlError::sink("parquet", message)
}

fn io_err(path: &Path, e: impl std::fmt::Display) -> EtlError {
    err(format!("{}: {e}", path.display()))
}

#[derive(Serialize)]
struct SuccessMarker<'a> {
    pipeline: &'a str,
    finished_at: String,
    files: u64,
    rows: u64,
}

impl ParquetSink {
    pub fn new(dir: impl Into<PathBuf>, options: ParquetOptions) -> Self {
        let props = WriterProperties::builder()
            .set_compression(options.compression.to_parquet())
            .set_max_row_group_row_count(Some(options.max_row_group_rows.max(1)))
            .set_max_row_group_bytes(Some(options.max_row_group_bytes.max(1)))
            .build();
        Self {
            dir: dir.into(),
            options,
            props: Arc::new(props),
            prepared: OnceCell::new(),
            totals: Arc::new(Totals::default()),
        }
    }

    pub fn options(&self) -> &ParquetOptions {
        &self.options
    }

    fn staging(&self) -> PathBuf {
        self.dir.join(STAGING)
    }

    /// Runs once per run, before the first writer: check `<dir>`, create `_staging`,
    /// take the lock and clear what an earlier run left behind.
    async fn prepare(&self) -> Result<()> {
        self.prepared
            .get_or_try_init(|| {
                let dir = self.dir.clone();
                async move {
                    tokio::task::spawn_blocking(move || prepare_dir(&dir))
                        .await
                        .map_err(|e| err(format!("tarefa de preparação falhou: {e}")))?
                }
            })
            .await
            .map(|_| ())
    }
}

fn prepare_dir(dir: &Path) -> Result<()> {
    if dir.exists() && !dir.is_dir() {
        return Err(err(format!("{} não é um diretório", dir.display())));
    }
    let staging = dir.join(STAGING);
    fs::create_dir_all(&staging).map_err(|e| io_err(&staging, e))?;
    acquire_lock(&staging.join(LOCK))?;
    for entry in fs::read_dir(&staging).map_err(|e| io_err(&staging, e))? {
        let entry = entry.map_err(|e| io_err(&staging, e))?;
        if entry.file_name() == LOCK {
            continue;
        }
        let path = entry.path();
        let removed = if entry.file_type().map(|t| t.is_dir()).unwrap_or(false) {
            fs::remove_dir_all(&path)
        } else {
            fs::remove_file(&path)
        };
        removed.map_err(|e| io_err(&path, e))?;
    }
    Ok(())
}

fn acquire_lock(lock: &Path) -> Result<()> {
    for _ in 0..2 {
        match File::create_new(lock) {
            Ok(mut f) => {
                write!(f, "{}", std::process::id()).map_err(|e| io_err(lock, e))?;
                return Ok(());
            }
            Err(e) if e.kind() == ErrorKind::AlreadyExists => {
                let content = fs::read_to_string(lock).unwrap_or_default();
                match content.trim().parse::<u32>() {
                    Ok(pid) if process_alive(pid) => {
                        let dir = lock.parent().and_then(Path::parent).unwrap_or(lock);
                        return Err(err(format!(
                            "{}: diretório em uso pelo processo {pid}",
                            dir.display()
                        )));
                    }
                    // Stale (dead process) or unreadable lock: remove it and try again.
                    _ => {
                        tracing::warn!(lock = %lock.display(), conteudo = %content.trim(), "removendo trava órfã");
                        match fs::remove_file(lock) {
                            Ok(()) => {}
                            Err(e) if e.kind() == ErrorKind::NotFound => {}
                            Err(e) => return Err(io_err(lock, e)),
                        }
                    }
                }
            }
            Err(e) => return Err(io_err(lock, e)),
        }
    }
    Err(err(format!(
        "{}: não foi possível obter a trava",
        lock.display()
    )))
}

#[cfg(target_os = "linux")]
fn process_alive(pid: u32) -> bool {
    Path::new("/proc").join(pid.to_string()).exists()
}

#[cfg(not(target_os = "linux"))]
fn process_alive(_pid: u32) -> bool {
    // Without /proc there is no cheap check: assume the lock is held.
    true
}

fn is_part_file(name: &str) -> bool {
    name.starts_with("part-") && name.ends_with(".parquet")
}

fn commit_dir(dir: &Path, pipeline: &str, rows: u64) -> Result<u64> {
    let staging = dir.join(STAGING);
    // 1. A missing _SUCCESS tells readers the directory is being replaced.
    let success = dir.join(SUCCESS);
    match fs::remove_file(&success) {
        Ok(()) => {}
        Err(e) if e.kind() == ErrorKind::NotFound => {}
        Err(e) => return Err(io_err(&success, e)),
    }
    // 2. Remove the previous load.
    for entry in fs::read_dir(dir).map_err(|e| io_err(dir, e))? {
        let entry = entry.map_err(|e| io_err(dir, e))?;
        let name = entry.file_name();
        if is_part_file(&name.to_string_lossy())
            && entry.file_type().map(|t| t.is_file()).unwrap_or(false)
        {
            let path = entry.path();
            fs::remove_file(&path).map_err(|e| io_err(&path, e))?;
        }
    }
    // 3. Move the new files in.
    let mut staged: Vec<PathBuf> = fs::read_dir(&staging)
        .map_err(|e| io_err(&staging, e))?
        .filter_map(|e| e.ok())
        .map(|e| e.path())
        .filter(|p| {
            p.file_name()
                .map(|n| is_part_file(&n.to_string_lossy()))
                .unwrap_or(false)
        })
        .collect();
    staged.sort();
    for from in &staged {
        let to = dir.join(from.file_name().unwrap());
        fs::rename(from, &to).map_err(|e| io_err(&to, e))?;
    }
    // 4. Drop the staging area, lock included.
    fs::remove_dir_all(&staging).map_err(|e| io_err(&staging, e))?;
    // 5. Mark the load complete (written aside and renamed, so readers never see half).
    let marker = SuccessMarker {
        pipeline,
        finished_at: chrono::Utc::now().to_rfc3339_opts(chrono::SecondsFormat::Secs, true),
        files: staged.len() as u64,
        rows,
    };
    let json = serde_json::to_vec_pretty(&marker).map_err(|e| err(e.to_string()))?;
    let tmp = dir.join(format!("{SUCCESS}.tmp"));
    fs::write(&tmp, json).map_err(|e| io_err(&tmp, e))?;
    fs::rename(&tmp, &success).map_err(|e| io_err(&success, e))?;
    Ok(staged.len() as u64)
}

#[async_trait]
impl Sink for ParquetSink {
    fn name(&self) -> &str {
        "parquet"
    }

    async fn open(&self, schema: SchemaRef, partition: usize) -> Result<Box<dyn SinkWriter>> {
        self.prepare().await?;
        // Fail on unsupported column types now, before any data is read: building a
        // writer over an in-memory buffer runs the same schema conversion.
        ArrowWriter::try_new(
            Vec::<u8>::new(),
            schema.clone(),
            Some((*self.props).clone()),
        )
        .map_err(|e| err(format!("schema não suportado pelo Parquet: {e}")))?;
        Ok(Box::new(ParquetWriter {
            path: self.staging().join(format!("part-{partition:05}.parquet")),
            schema,
            props: self.props.clone(),
            writer: None,
            stats: WriteStats::default(),
            totals: self.totals.clone(),
        }))
    }

    async fn commit(&self) -> Result<()> {
        // A run with no partitions never called `open`: prepare now, so the commit
        // still produces an empty load with its _SUCCESS.
        self.prepare().await?;
        let dir = self.dir.clone();
        let pipeline = self.options.pipeline_name.clone();
        let rows = self.totals.rows.load(Ordering::Relaxed);
        let files = tokio::task::spawn_blocking(move || commit_dir(&dir, &pipeline, rows))
            .await
            .map_err(|e| err(format!("tarefa de commit falhou: {e}")))??;
        tracing::debug!(dir = %self.dir.display(), files, rows, "carga publicada");
        Ok(())
    }

    async fn abort(&self) -> Result<()> {
        // Only the run that holds the lock owns `_staging`: a run refused because the
        // directory is in use must not delete the other run's files.
        if !self.prepared.initialized() {
            return Ok(());
        }
        let staging = self.staging();
        tokio::task::spawn_blocking(move || match fs::remove_dir_all(&staging) {
            Ok(()) => Ok(()),
            Err(e) if e.kind() == ErrorKind::NotFound => Ok(()),
            Err(e) => Err(io_err(&staging, e)),
        })
        .await
        .map_err(|e| err(format!("tarefa de abort falhou: {e}")))?
    }
}

pub struct ParquetWriter {
    path: PathBuf,
    schema: SchemaRef,
    props: Arc<WriterProperties>,
    /// Created on the first write, so a partition without rows leaves no file.
    writer: Option<ArrowWriter<File>>,
    stats: WriteStats,
    totals: Arc<Totals>,
}

#[async_trait]
impl SinkWriter for ParquetWriter {
    async fn write(&mut self, batch: RecordBatch) -> Result<()> {
        if batch.num_rows() == 0 {
            return Ok(());
        }
        let rows = batch.num_rows() as u64;
        let writer = self.writer.take();
        let path = self.path.clone();
        let schema = self.schema.clone();
        let props = self.props.clone();
        let writer = tokio::task::spawn_blocking(move || -> Result<ArrowWriter<File>> {
            let mut writer = match writer {
                Some(w) => w,
                None => {
                    let file = File::create(&path).map_err(|e| io_err(&path, e))?;
                    ArrowWriter::try_new(file, schema, Some((*props).clone()))
                        .map_err(|e| io_err(&path, e))?
                }
            };
            writer.write(&batch).map_err(|e| io_err(&path, e))?;
            Ok(writer)
        })
        .await
        .map_err(|e| err(format!("tarefa de escrita falhou: {e}")))??;
        self.writer = Some(writer);
        self.stats.rows += rows;
        self.stats.batches += 1;
        Ok(())
    }

    async fn close(self: Box<Self>) -> Result<WriteStats> {
        let Some(writer) = self.writer else {
            return Ok(self.stats);
        };
        let path = self.path.clone();
        tokio::task::spawn_blocking(move || writer.close().map_err(|e| io_err(&path, e)))
            .await
            .map_err(|e| err(format!("tarefa de fechamento falhou: {e}")))??;
        self.totals.files.fetch_add(1, Ordering::Relaxed);
        self.totals
            .rows
            .fetch_add(self.stats.rows, Ordering::Relaxed);
        Ok(self.stats)
    }
}
