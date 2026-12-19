//! Sections of the pipeline file (`interfaces/pipeline-yaml.md`).
//!
//! Every struct rejects unknown fields. Ranges are checked while deserializing, so the
//! error carries the field's path and the line of the value.

use serde::{Deserialize, Deserializer};

use crate::env::{self, Expanded};

/// Visitor for an integer in `MIN..=MAX` (errors raised in the scalar, see
/// [`env::TextVisitor`]).
struct RangeVisitor<const MIN: u64, const MAX: u64>;

impl<const MIN: u64, const MAX: u64> RangeVisitor<MIN, MAX> {
    fn check<E: serde::de::Error>(v: i128) -> Result<u64, E> {
        if v < MIN as i128 || v > MAX as i128 {
            return Err(E::custom(format!(
                "esperado inteiro de {MIN} a {MAX}, recebido {v}"
            )));
        }
        Ok(v as u64)
    }
}

impl<'de, const MIN: u64, const MAX: u64> serde::de::Visitor<'de> for RangeVisitor<MIN, MAX> {
    type Value = u64;

    fn expecting(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        write!(f, "inteiro de {MIN} a {MAX}")
    }

    fn visit_i64<E: serde::de::Error>(self, v: i64) -> Result<u64, E> {
        Self::check(v as i128)
    }

    fn visit_u64<E: serde::de::Error>(self, v: u64) -> Result<u64, E> {
        Self::check(v as i128)
    }

    fn visit_i128<E: serde::de::Error>(self, v: i128) -> Result<u64, E> {
        Self::check(v)
    }

    fn visit_u128<E: serde::de::Error>(self, v: u128) -> Result<u64, E> {
        Self::check(v.min(i128::MAX as u128) as i128)
    }

    fn visit_f64<E: serde::de::Error>(self, v: f64) -> Result<u64, E> {
        Err(E::custom(format!(
            "esperado inteiro de {MIN} a {MAX}, recebido {v}"
        )))
    }

    fn visit_str<E: serde::de::Error>(self, v: &str) -> Result<u64, E> {
        Err(E::custom(format!(
            "esperado inteiro de {MIN} a {MAX}, recebido '{v}'"
        )))
    }
}

/// `deserialize_with` helper: an integer in `MIN..=MAX`.
pub fn range<'de, D: Deserializer<'de>, const MIN: u64, const MAX: u64>(
    d: D,
) -> Result<u64, D::Error> {
    d.deserialize_any(RangeVisitor::<MIN, MAX>)
}

fn range_usize<'de, D: Deserializer<'de>, const MIN: u64, const MAX: u64>(
    d: D,
) -> Result<usize, D::Error> {
    range::<D, MIN, MAX>(d).map(|v| v as usize)
}

// ─── execution ───

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(deny_unknown_fields, default)]
pub struct ExecutionSpec {
    #[serde(deserialize_with = "range_usize::<_, 1, 256>")]
    pub parallelism: usize,
    #[serde(deserialize_with = "range_usize::<_, 1, 65536>")]
    pub memory_limit_mb: usize,
    #[serde(deserialize_with = "range_usize::<_, 1, 1024>")]
    pub channel_capacity: usize,
    #[serde(deserialize_with = "range::<_, 1, 3600>")]
    pub progress_interval_secs: u64,
}

impl Default for ExecutionSpec {
    fn default() -> Self {
        Self {
            parallelism: 4,
            memory_limit_mb: 1024,
            channel_capacity: 4,
            progress_interval_secs: 30,
        }
    }
}

// ─── source ───

#[derive(Debug, Clone, Copy, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum SourceType {
    Postgres,
}

#[derive(Clone, PartialEq, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SourceSpec {
    #[serde(rename = "type")]
    pub kind: SourceType,
    #[serde(deserialize_with = "pg_url")]
    pub url: String,
    #[serde(deserialize_with = "query")]
    pub query: String,
    #[serde(default, deserialize_with = "env::opt_string")]
    pub partition_column: Option<String>,
    #[serde(
        default = "default_batch_size",
        deserialize_with = "range_usize::<_, 1, 1048576>"
    )]
    pub batch_size: usize,
}

fn default_batch_size() -> usize {
    8192
}

impl std::fmt::Debug for SourceSpec {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("SourceSpec")
            .field("kind", &self.kind)
            .field("url", &redact_url(&self.url))
            .field("query", &self.query)
            .field("partition_column", &self.partition_column)
            .field("batch_size", &self.batch_size)
            .finish()
    }
}

impl SourceSpec {
    /// The password of the URL, as written and percent-decoded, to scrub from messages.
    pub fn secrets(&self) -> Vec<String> {
        let Some(raw) = url_password(&self.url) else {
            return Vec::new();
        };
        let mut out = vec![raw.to_string()];
        let decoded = percent_decode(raw);
        if decoded != raw {
            out.push(decoded);
        }
        out.retain(|s| !s.is_empty());
        out
    }
}

/// Byte range of the authority (`user:pass@host:port`) of a `scheme://` URL.
fn authority(url: &str) -> Option<(usize, usize)> {
    let start = url.find("://")? + 3;
    let end = url[start..]
        .find(['/', '?', '#'])
        .map_or(url.len(), |i| start + i);
    Some((start, end))
}

fn url_password(url: &str) -> Option<&str> {
    let (start, end) = authority(url)?;
    let auth = &url[start..end];
    let at = auth.rfind('@')?;
    let userinfo = &auth[..at];
    let colon = userinfo.find(':')?;
    Some(&userinfo[colon + 1..])
}

/// `postgres://u:secret@h/db` → `postgres://u:***@h/db`. Other URLs are returned as is.
pub fn redact_url(url: &str) -> String {
    let Some((start, end)) = authority(url) else {
        return url.to_string();
    };
    let auth = &url[start..end];
    let Some(at) = auth.rfind('@') else {
        return url.to_string();
    };
    let userinfo = &auth[..at];
    let Some(colon) = userinfo.find(':') else {
        return url.to_string();
    };
    format!(
        "{}{}:***{}",
        &url[..start],
        &userinfo[..colon],
        &url[start + at..]
    )
}

fn percent_decode(s: &str) -> String {
    let bytes = s.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Ok(b) = u8::from_str_radix(&s[i + 1..i + 3], 16) {
                out.push(b);
                i += 3;
                continue;
            }
        }
        out.push(bytes[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

fn pg_url<'de, D: Deserializer<'de>>(d: D) -> Result<String, D::Error> {
    env::checked(d, |url| check_pg_url(&url).map(|_| url))
}

fn check_pg_url(url: &str) -> Result<(), String> {
    if !(url.starts_with("postgres://") || url.starts_with("postgresql://")) {
        return Err(format!(
            "esperada URL postgres:// ou postgresql://, recebido '{}'",
            redact_url(url)
        ));
    }
    let (start, end) = authority(url).expect("scheme checked above");
    let auth = &url[start..end];
    if auth.matches('@').count() > 1 || auth.is_empty() || auth.ends_with('@') {
        // Redact everything up to the last '@': we cannot tell where the password ends.
        let host = auth.rsplit('@').next().unwrap_or("");
        return Err(format!(
            "URL inválida ({}://***@{host}...): codifique caracteres especiais da senha \
             com percent-encoding (@ → %40, : → %3A, / → %2F)",
            &url[..start - 3]
        ));
    }
    Ok(())
}

fn query<'de, D: Deserializer<'de>>(d: D) -> Result<String, D::Error> {
    env::checked(d, |q| {
        let trimmed = q.trim();
        if trimmed.is_empty() {
            return Err("a query não pode ser vazia".into());
        }
        if trimmed.ends_with(';') {
            return Err("remova o ';' final; a query é usada como subconsulta".into());
        }
        Ok(trimmed.to_string())
    })
}

// ─── transforms ───

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(tag = "type", rename_all = "lowercase", deny_unknown_fields)]
pub enum TransformSpec {
    Filter { predicate: Expanded },
    Select { columns: Vec<Expanded> },
}

// ─── masking ───

#[derive(Debug, Clone, Default, PartialEq, Deserialize)]
#[serde(deny_unknown_fields, default)]
pub struct MaskingSpec {
    /// Columns masked on top of `cpf`, `email` and `telefone`.
    pub columns: Vec<Expanded>,
}

// ─── sink ───

#[derive(Debug, Clone, Copy, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum SinkType {
    Parquet,
}

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum CompressionSpec {
    #[default]
    Zstd,
    Snappy,
    None,
}

#[derive(Debug, Clone, PartialEq, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SinkSpec {
    #[serde(rename = "type")]
    pub kind: SinkType,
    #[serde(deserialize_with = "env::string")]
    pub path: String,
    #[serde(default)]
    pub compression: CompressionSpec,
    #[serde(
        default = "default_row_group_rows",
        deserialize_with = "range_usize::<_, 1, 16777216>"
    )]
    pub max_row_group_rows: usize,
    #[serde(
        default = "default_row_group_mb",
        deserialize_with = "range_usize::<_, 1, 1024>"
    )]
    pub max_row_group_mb: usize,
}

fn default_row_group_rows() -> usize {
    131_072
}

fn default_row_group_mb() -> usize {
    64
}

// ─── name ───

/// `deserialize_with` helper for the pipeline name.
pub fn pipeline_name<'de, D: Deserializer<'de>>(d: D) -> Result<String, D::Error> {
    env::checked(d, |name| {
        let ok = (1..=64).contains(&name.len())
            && name
                .chars()
                .all(|c| c.is_ascii_alphanumeric() || c == '_' || c == '-');
        if !ok {
            return Err(format!(
                "'{name}' inválido; use de 1 a 64 caracteres entre letras ASCII, dígitos, _ e -"
            ));
        }
        Ok(name)
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn redacts_passwords() {
        assert_eq!(redact_url("postgres://u:p@h/db"), "postgres://u:***@h/db");
        assert_eq!(
            redact_url("postgres://u:p@h:5432/db?x=1"),
            "postgres://u:***@h:5432/db?x=1"
        );
        assert_eq!(redact_url("postgres://u@h/db"), "postgres://u@h/db");
        assert_eq!(redact_url("postgres://h/db"), "postgres://h/db");
        assert_eq!(url_password("postgres://u:s%40nha@h/db"), Some("s%40nha"));
        assert_eq!(percent_decode("s%40nha%3A1"), "s@nha:1");
        assert_eq!(percent_decode("100%"), "100%");
    }

    #[test]
    fn url_checks() {
        assert!(check_pg_url("postgresql://u:p@h/db").is_ok());
        assert!(
            check_pg_url("mysql://u:p@h/db")
                .unwrap_err()
                .contains("postgres://")
        );
        let e = check_pg_url("postgres://u:p@ss@h/db").unwrap_err();
        assert!(e.contains("percent-encoding") && !e.contains("p@ss"), "{e}");
    }
}
