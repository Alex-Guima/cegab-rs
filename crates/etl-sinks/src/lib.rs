//! Sinks. File sinks stage output and move it into place on commit.
//! Planned: PostgreSQL (COPY), Kafka, Delta Lake / Iceberg.

pub mod parquet;
