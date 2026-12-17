//! Prints the schema and the first batches of a PostgreSQL query.
//!
//! cargo run -p etl-sources --example pg_preview -- \
//!     postgres://user:pass@localhost/db "SELECT * FROM orders" [partition_column] [partitions]

use etl_core::Source;
use etl_sources::postgres::{PostgresSource, PostgresSourceConfig};
use futures::StreamExt;

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [url, query, rest @ ..] = args.as_slice() else {
        eprintln!("usage: pg_preview <url> <query> [partition_column] [partitions]");
        std::process::exit(2);
    };
    let source = PostgresSource::new(PostgresSourceConfig {
        url: url.clone(),
        query: query.clone(),
        partition_column: rest.first().cloned(),
        batch_size: 8192,
    })?;
    let target = rest.get(1).map(|n| n.parse()).transpose()?.unwrap_or(4);

    println!("{:#?}", source.schema().await?);
    let mut total = 0;
    for partition in source.partitions(target).await? {
        let mut stream = source.read(&partition).await?;
        let mut rows = 0;
        while let Some(batch) = stream.next().await {
            let batch = batch?;
            if total == 0 {
                println!(
                    "{}",
                    arrow::util::pretty::pretty_format_batches(&[
                        batch.slice(0, batch.num_rows().min(10))
                    ])?
                );
            }
            rows += batch.num_rows();
            total += batch.num_rows();
        }
        println!(
            "partition {} {:?}: {rows} rows",
            partition.index, partition.range
        );
    }
    println!("total: {total} rows");
    Ok(())
}
