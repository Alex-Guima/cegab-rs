//! Pipeline definitions in YAML (see `examples/pipeline.yaml`), built into an
//! `etl_core::Pipeline`. `${VAR}` will expand environment variables for credentials.

use etl_core::{Pipeline, Result};
use serde::Deserialize;

#[derive(Debug, Deserialize)]
pub struct PipelineSpec {
    pub name: String,
    // TODO: execution, source, transforms, sink
}

impl PipelineSpec {
    pub fn from_file(_path: impl AsRef<std::path::Path>) -> Result<Self> {
        todo!()
    }

    pub fn build(&self) -> Result<Pipeline> {
        todo!()
    }
}
