use arrow::error::ArrowError;

pub type Result<T, E = EtlError> = std::result::Result<T, E>;

#[derive(Debug, thiserror::Error)]
pub enum EtlError {
    #[error("arrow: {0}")]
    Arrow(#[from] ArrowError),

    #[error("io: {0}")]
    Io(#[from] std::io::Error),

    #[error("config: {0}")]
    Config(String),

    #[error("source '{name}': {message}")]
    Source { name: String, message: String },

    #[error("transform '{name}': {message}")]
    Transform { name: String, message: String },

    #[error("sink '{name}': {message}")]
    Sink { name: String, message: String },

    #[error("execution: {0}")]
    Execution(String),
}

impl EtlError {
    pub fn source(name: impl Into<String>, message: impl ToString) -> Self {
        Self::Source {
            name: name.into(),
            message: message.to_string(),
        }
    }

    pub fn transform(name: impl Into<String>, message: impl ToString) -> Self {
        Self::Transform {
            name: name.into(),
            message: message.to_string(),
        }
    }

    pub fn sink(name: impl Into<String>, message: impl ToString) -> Self {
        Self::Sink {
            name: name.into(),
            message: message.to_string(),
        }
    }
}
