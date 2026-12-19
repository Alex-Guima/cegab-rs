//! SIGTERM in the middle of a load: fast exit, code 143, previous load untouched.
//! Skips itself when `ETL_TEST_PG_URL` is not set.

mod support;

use std::io::{BufRead, BufReader};
use std::path::Path;
use std::process::{Command, Stdio};
use std::sync::mpsc;
use std::time::{Duration, Instant};

use support::*;

/// Byte-for-byte snapshot of every file under `dir`.
fn snapshot(dir: &Path) -> Vec<(String, Vec<u8>)> {
    let mut out = Vec::new();
    for e in std::fs::read_dir(dir).unwrap() {
        let p = e.unwrap().path();
        if p.is_file() {
            out.push((
                p.file_name().unwrap().to_string_lossy().into_owned(),
                std::fs::read(&p).unwrap(),
            ));
        }
    }
    out.sort();
    out
}

#[test]
fn sigterm_aborts_and_keeps_the_previous_load() {
    let Some(url) = pg_url() else { return };
    let rt = tokio::runtime::Runtime::new().unwrap();
    let small = rt.block_on(create_orders(&url, 1_000));
    let big = rt.block_on(create_orders(&url, 1_000_000));

    let dir = temp_dir("sigterm");
    // Previous load, from the small table, into the same `out` directory.
    let first = write_yaml(&dir, "small.yaml", &orders_yaml(&small, ""));
    let out = run_etl(&url, &["run", first.to_str().unwrap()]);
    assert_eq!(out.status.code(), Some(0), "{}", stderr(&out));
    let before = snapshot(&dir.join("out"));

    let second = write_yaml(&dir, "big.yaml", &orders_yaml(&big, ""));
    let mut child = etl_command(&url, &["run", second.to_str().unwrap()])
        .stdout(Stdio::null())
        .stderr(Stdio::piped())
        .spawn()
        .unwrap();

    // Wait for the first progress line, then send SIGTERM.
    let (tx, rx) = mpsc::channel::<String>();
    let stderr = child.stderr.take().unwrap();
    std::thread::spawn(move || {
        for line in BufReader::new(stderr).lines().map_while(Result::ok) {
            if tx.send(line).is_err() {
                break;
            }
        }
    });
    let deadline = Instant::now() + Duration::from_secs(120);
    let mut seen = Vec::new();
    loop {
        let line = rx
            .recv_timeout(deadline.saturating_duration_since(Instant::now()))
            .unwrap_or_else(|_| panic!("sem log de progresso; stderr:\n{}", seen.join("\n")));
        let progress = line.contains("progresso");
        seen.push(line);
        if progress {
            break;
        }
    }
    let status = Command::new("kill")
        .args(["-TERM", &child.id().to_string()])
        .status()
        .unwrap();
    assert!(status.success());
    let sent = Instant::now();

    let code = loop {
        if let Some(status) = child.try_wait().unwrap() {
            break status.code();
        }
        assert!(
            sent.elapsed() < Duration::from_secs(30),
            "o processo não terminou em 30 s"
        );
        std::thread::sleep(Duration::from_millis(50));
    };
    assert_eq!(code, Some(143));
    let rest: Vec<String> = rx.try_iter().collect();
    assert!(
        rest.iter().any(|l| l.contains("interrompida por SIGTERM")),
        "{rest:?}"
    );

    let out_dir = dir.join("out");
    assert!(
        !out_dir.join("_staging").exists(),
        "_staging deveria ter sido removido"
    );
    assert_eq!(snapshot(&out_dir), before, "a carga anterior mudou");

    rt.block_on(drop_table(&url, &small));
    rt.block_on(drop_table(&url, &big));
}
