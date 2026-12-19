//! Helpers for the Parquet sink tests: unique temp dirs and reading files back.

#![allow(dead_code)]

use std::fs::File;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicUsize, Ordering};

use etl_core::RecordBatch;
use etl_core::arrow::datatypes::SchemaRef;
use parquet::arrow::arrow_reader::ParquetRecordBatchReaderBuilder;

static COUNTER: AtomicUsize = AtomicUsize::new(0);

/// A fresh, empty directory under the system temp dir, unique per call and process.
pub fn temp_dir(tag: &str) -> PathBuf {
    let n = COUNTER.fetch_add(1, Ordering::SeqCst);
    let dir = std::env::temp_dir().join(format!("etl-sinks-{tag}-{}-{n}", std::process::id()));
    let _ = std::fs::remove_dir_all(&dir);
    std::fs::create_dir_all(&dir).unwrap();
    dir
}

/// One Parquet file read back.
pub struct ReadBack {
    pub schema: SchemaRef,
    pub row_groups: usize,
    pub rows: usize,
    pub batches: Vec<RecordBatch>,
}

pub fn read_file(path: &Path) -> ReadBack {
    let builder = ParquetRecordBatchReaderBuilder::try_new(File::open(path).unwrap()).unwrap();
    let schema = builder.schema().clone();
    let row_groups = builder.metadata().num_row_groups();
    let batches: Vec<RecordBatch> = builder.build().unwrap().map(|b| b.unwrap()).collect();
    let rows = batches.iter().map(|b| b.num_rows()).sum();
    ReadBack {
        schema,
        row_groups,
        rows,
        batches,
    }
}

/// Sorted names of the entries directly under `dir`.
pub fn entries(dir: &Path) -> Vec<String> {
    let mut names: Vec<String> = std::fs::read_dir(dir)
        .unwrap()
        .map(|e| e.unwrap().file_name().to_string_lossy().into_owned())
        .collect();
    names.sort();
    names
}

/// `part-*.parquet` files under `dir`, sorted.
pub fn part_files(dir: &Path) -> Vec<PathBuf> {
    entries(dir)
        .into_iter()
        .filter(|n| n.starts_with("part-") && n.ends_with(".parquet"))
        .map(|n| dir.join(n))
        .collect()
}

/// Total rows across every `part-*.parquet` file of `dir`.
pub fn total_rows(dir: &Path) -> usize {
    part_files(dir).iter().map(|p| read_file(p).rows).sum()
}

/// Byte-for-byte snapshot of every file under `dir` (recursive), for "unchanged" checks.
pub fn snapshot(dir: &Path) -> Vec<(String, Vec<u8>)> {
    let mut out = Vec::new();
    fn walk(base: &Path, dir: &Path, out: &mut Vec<(String, Vec<u8>)>) {
        for e in std::fs::read_dir(dir).unwrap() {
            let p = e.unwrap().path();
            if p.is_dir() {
                walk(base, &p, out);
            } else {
                let rel = p.strip_prefix(base).unwrap().to_string_lossy().into_owned();
                out.push((rel, std::fs::read(&p).unwrap()));
            }
        }
    }
    walk(dir, dir, &mut out);
    out.sort();
    out
}
