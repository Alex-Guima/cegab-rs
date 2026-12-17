//! PostgreSQL source.
//!
//! * The query's schema comes from preparing it, so type errors show up before any
//!   data moves (the `types` module has the type mapping).
//! * With a `partition_column` (an integer column), the source reads its min and max
//!   and splits the range into key ranges, each read on its own connection.
//! * Each partition streams through a server-side cursor (an extended-protocol portal
//!   inside a read-only transaction), fetching `batch_size` rows at a time. A small
//!   buffer between the cursor and the consumer keeps the next fetch in flight.
//!
//! Later: binary `COPY`, TLS, and one exported snapshot shared by all partitions
//! (today each partition has its own snapshot).

mod types;

use std::sync::Arc;

use async_trait::async_trait;
use etl_core::{BatchStream, EtlError, KeyRange, Partition, Result, SchemaRef, Source};
use tokio::sync::mpsc;
use tokio_postgres::types::{ToSql, Type};
use tokio_postgres::{Client, IsolationLevel, NoTls};
use tracing::{debug, warn};

use self::types::{RowLayout, rows_to_batch};

/// Batches fetched ahead of the consumer, per partition.
const PREFETCH_BATCHES: usize = 2;

#[derive(Debug, Clone)]
pub struct PostgresSourceConfig {
    /// A `postgres://` URL or a `key=value` connection string.
    pub url: String,
    /// Any `SELECT`. It is wrapped as a subquery when partitioned.
    pub query: String,
    /// An integer column to split the query on. `None` reads it in one partition.
    pub partition_column: Option<String>,
    /// Rows per fetch, and so per `RecordBatch`.
    pub batch_size: usize,
}

pub struct PostgresSource {
    pub config: PostgresSourceConfig,
}

impl PostgresSource {
    pub fn new(config: PostgresSourceConfig) -> Result<Self> {
        if config.batch_size == 0 || config.batch_size > i32::MAX as usize {
            return Err(EtlError::Config(format!(
                "postgres batch_size must be between 1 and {}, got {}",
                i32::MAX,
                config.batch_size
            )));
        }
        Ok(Self { config })
    }

    fn err(&self, message: impl ToString) -> EtlError {
        EtlError::source(self.name(), message)
    }

    async fn connect(&self) -> Result<Client> {
        let (client, connection) = tokio_postgres::connect(&self.config.url, NoTls)
            .await
            .map_err(|e| self.err(e))?;
        tokio::spawn(async move {
            if let Err(e) = connection.await {
                warn!(error = %e, "postgres connection closed with an error");
            }
        });
        Ok(client)
    }

    /// The SQL and parameters that read one partition.
    fn partition_query(&self, partition: &Partition) -> (String, Vec<i64>) {
        let Some(range) = &partition.range else {
            return (self.config.query.clone(), Vec::new());
        };
        let column = quote_ident(&range.column);
        let mut conditions = Vec::new();
        let mut params = Vec::new();
        if range.start != i64::MIN {
            params.push(range.start);
            conditions.push(format!("{column} >= ${}::int8", params.len()));
        }
        if let Some(end) = range.end {
            params.push(end);
            conditions.push(format!("{column} < ${}::int8", params.len()));
        }
        let mut filter = match conditions.is_empty() {
            true => "true".to_string(),
            false => conditions.join(" AND "),
        };
        // The lowest range also takes rows whose key is NULL, so none are lost.
        if range.start == i64::MIN {
            filter = format!("({filter}) OR {column} IS NULL");
        }
        (
            format!(
                "SELECT * FROM ({}) AS etl_src WHERE {filter}",
                self.config.query
            ),
            params,
        )
    }
}

#[async_trait]
impl Source for PostgresSource {
    fn name(&self) -> &str {
        "postgres"
    }

    async fn schema(&self) -> Result<SchemaRef> {
        let client = self.connect().await?;
        let statement = client
            .prepare(&self.config.query)
            .await
            .map_err(|e| self.err(e))?;
        Ok(RowLayout::from_columns(self.name(), statement.columns())?.schema)
    }

    async fn partitions(&self, target: usize) -> Result<Vec<Partition>> {
        let Some(column) = &self.config.partition_column else {
            return Ok(vec![Partition::whole()]);
        };
        if target <= 1 {
            return Ok(vec![Partition::whole()]);
        }
        let client = self.connect().await?;
        let quoted = quote_ident(column);
        let sql = format!(
            "SELECT min({quoted})::int8, max({quoted})::int8 FROM ({}) AS etl_src",
            self.config.query
        );
        // Check the column's type first, for a clear error instead of a failed cast.
        let probe = client
            .prepare(&format!(
                "SELECT {quoted} FROM ({}) AS etl_src",
                self.config.query
            ))
            .await
            .map_err(|e| self.err(format!("partition column '{column}': {e}")))?;
        let ty = probe.columns()[0].type_();
        if ![Type::INT2, Type::INT4, Type::INT8].contains(ty) {
            return Err(self.err(format!(
                "partition column '{column}' must be int2, int4 or int8, not {ty}"
            )));
        }
        let row = client.query_one(&sql, &[]).await.map_err(|e| self.err(e))?;
        let (Some(min), Some(max)) = (row.get::<_, Option<i64>>(0), row.get::<_, Option<i64>>(1))
        else {
            // No non-null keys: one partition reads everything there is.
            return Ok(vec![Partition::whole()]);
        };
        let partitions = split_range(column, min, max, target);
        debug!(
            column,
            min,
            max,
            partitions = partitions.len(),
            "postgres partitions"
        );
        Ok(partitions)
    }

    async fn read(&self, partition: &Partition) -> Result<BatchStream> {
        let (sql, params) = self.partition_query(partition);
        let client = self.connect().await?;
        let statement = client.prepare(&sql).await.map_err(|e| self.err(e))?;
        let layout = Arc::new(RowLayout::from_columns(self.name(), statement.columns())?);
        let batch_size = self.config.batch_size as i32;
        let name = self.name().to_string();
        let index = partition.index;

        let (tx, rx) = mpsc::channel::<Result<etl_core::RecordBatch>>(PREFETCH_BATCHES);
        tokio::spawn(async move {
            let err = |e: tokio_postgres::Error| EtlError::source(&name, e);
            let result: Result<()> = async {
                let mut client = client;
                let transaction = client
                    .build_transaction()
                    .read_only(true)
                    .isolation_level(IsolationLevel::RepeatableRead)
                    .start()
                    .await
                    .map_err(err)?;
                let params: Vec<&(dyn ToSql + Sync)> =
                    params.iter().map(|p| p as &(dyn ToSql + Sync)).collect();
                let portal = transaction.bind(&statement, &params).await.map_err(err)?;
                let mut rows_read = 0usize;
                loop {
                    let rows = transaction
                        .query_portal(&portal, batch_size)
                        .await
                        .map_err(err)?;
                    if rows.is_empty() {
                        break;
                    }
                    let done = rows.len() < batch_size as usize;
                    rows_read += rows.len();
                    let batch = rows_to_batch(&name, &layout, &rows)?;
                    if tx.send(Ok(batch)).await.is_err() {
                        // The consumer went away; dropping the transaction rolls it back.
                        return Ok(());
                    }
                    if done {
                        break;
                    }
                }
                transaction.commit().await.map_err(err)?;
                debug!(
                    partition = index,
                    rows = rows_read,
                    "postgres partition read"
                );
                Ok(())
            }
            .await;
            if let Err(e) = result {
                let _ = tx.send(Err(e)).await;
            }
        });

        Ok(Box::pin(futures::stream::unfold(rx, |mut rx| async move {
            rx.recv().await.map(|item| (item, rx))
        })))
    }
}

/// Splits `[min, max]` into at most `target` contiguous key ranges. The first range
/// is open below and the last open above, so keys outside the bounds seen when
/// planning still land in a partition.
fn split_range(column: &str, min: i64, max: i64, target: usize) -> Vec<Partition> {
    let span = i128::from(max) - i128::from(min) + 1;
    let count = (target as i128).min(span).max(1);
    let step = (span + count - 1) / count;
    (0..count)
        .map(|i| {
            let start = if i == 0 {
                i64::MIN
            } else {
                (i128::from(min) + i * step) as i64
            };
            let end = if i == count - 1 {
                None
            } else {
                Some((i128::from(min) + (i + 1) * step) as i64)
            };
            Partition {
                index: i as usize,
                range: Some(KeyRange {
                    column: column.to_string(),
                    start,
                    end,
                }),
            }
        })
        .collect()
}

/// Quotes an identifier, so any column name is safe to put in SQL.
fn quote_ident(name: &str) -> String {
    format!("\"{}\"", name.replace('"', "\"\""))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn bounds(p: &[Partition]) -> Vec<(i64, Option<i64>)> {
        p.iter()
            .map(|p| p.range.as_ref().map(|r| (r.start, r.end)).unwrap())
            .collect()
    }

    #[test]
    fn splits_evenly() {
        let p = split_range("id", 1, 100, 4);
        assert_eq!(
            bounds(&p),
            vec![
                (i64::MIN, Some(26)),
                (26, Some(51)),
                (51, Some(76)),
                (76, None)
            ]
        );
        assert_eq!(
            p.iter().map(|p| p.index).collect::<Vec<_>>(),
            vec![0, 1, 2, 3]
        );
    }

    #[test]
    fn never_more_partitions_than_keys() {
        assert_eq!(
            bounds(&split_range("id", 5, 7, 16)),
            vec![(i64::MIN, Some(6)), (6, Some(7)), (7, None)]
        );
        assert_eq!(bounds(&split_range("id", 5, 5, 16)), vec![(i64::MIN, None)]);
    }

    #[test]
    fn handles_the_full_i64_range() {
        let p = split_range("id", i64::MIN, i64::MAX, 2);
        assert_eq!(bounds(&p), vec![(i64::MIN, Some(0)), (0, None)]);
    }

    #[test]
    fn quotes_identifiers() {
        assert_eq!(quote_ident("id"), "\"id\"");
        assert_eq!(quote_ident("we\"ird"), "\"we\"\"ird\"");
    }

    #[test]
    fn partition_sql() {
        let source = PostgresSource::new(PostgresSourceConfig {
            url: String::new(),
            query: "SELECT * FROM t".into(),
            partition_column: Some("id".into()),
            batch_size: 10,
        })
        .unwrap();
        let range = |start, end| Partition {
            index: 0,
            range: Some(KeyRange {
                column: "id".into(),
                start,
                end,
            }),
        };
        assert_eq!(
            source.partition_query(&range(i64::MIN, Some(10))),
            ("SELECT * FROM (SELECT * FROM t) AS etl_src WHERE (\"id\" < $1::int8) OR \"id\" IS NULL".into(), vec![10])
        );
        assert_eq!(
            source.partition_query(&range(10, None)),
            (
                "SELECT * FROM (SELECT * FROM t) AS etl_src WHERE \"id\" >= $1::int8".into(),
                vec![10]
            )
        );
        assert_eq!(
            source.partition_query(&Partition::whole()),
            ("SELECT * FROM t".into(), vec![])
        );
    }

    #[test]
    fn rejects_zero_batch_size() {
        let config = PostgresSourceConfig {
            url: String::new(),
            query: String::new(),
            partition_column: None,
            batch_size: 0,
        };
        assert!(PostgresSource::new(config).is_err());
    }
}
