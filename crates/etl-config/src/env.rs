//! `${VAR}` expansion for text fields of the pipeline file.
//!
//! Expansion happens while deserializing each field, so a missing variable is reported
//! with the field's path and the line of its value. `$${` produces a literal `${`;
//! a `$` not followed by `{` is kept as is.

use serde::{Deserialize, Deserializer};

/// Expands `${NAME}` with `lookup`. Errors name the missing variable.
pub fn expand_with(text: &str, lookup: impl Fn(&str) -> Option<String>) -> Result<String, String> {
    let mut out = String::with_capacity(text.len());
    let mut rest = text;
    while let Some(i) = rest.find('$') {
        out.push_str(&rest[..i]);
        let tail = &rest[i..];
        if let Some(after) = tail.strip_prefix("$${") {
            out.push_str("${");
            rest = after;
        } else if let Some(after) = tail.strip_prefix("${") {
            let end = after
                .find('}')
                .ok_or_else(|| "'${' sem '}' correspondente".to_string())?;
            let name = &after[..end];
            if !valid_name(name) {
                return Err(format!(
                    "nome de variável inválido '{name}' em '${{{name}}}'; use letras, dígitos e _"
                ));
            }
            let value =
                lookup(name).ok_or_else(|| format!("variável de ambiente {name} não definida"))?;
            out.push_str(&value);
            rest = &after[end + 1..];
        } else {
            out.push('$');
            rest = &tail[1..];
        }
    }
    out.push_str(rest);
    Ok(out)
}

fn valid_name(name: &str) -> bool {
    let mut chars = name.chars();
    matches!(chars.next(), Some(c) if c.is_ascii_alphabetic() || c == '_')
        && chars.all(|c| c.is_ascii_alphanumeric() || c == '_')
}

/// Expands with the process environment.
pub fn expand(text: &str) -> Result<String, String> {
    expand_with(text, |name| std::env::var(name).ok())
}

/// Visitor that expands a string and then runs `check` on it. Errors are raised inside
/// the scalar's own deserialization, which is what makes serde_yaml_ng attach the
/// value's line and the full field path to them.
pub struct TextVisitor<F>(pub F);

impl<'de, F> serde::de::Visitor<'de> for TextVisitor<F>
where
    F: FnOnce(String) -> Result<String, String>,
{
    type Value = String;

    fn expecting(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str("texto")
    }

    fn visit_str<E: serde::de::Error>(self, v: &str) -> Result<String, E> {
        let expanded = expand(v).map_err(E::custom)?;
        (self.0)(expanded).map_err(E::custom)
    }
}

/// Deserializes a string, expands it and checks it with `check`.
pub fn checked<'de, D, F>(d: D, check: F) -> Result<String, D::Error>
where
    D: Deserializer<'de>,
    F: FnOnce(String) -> Result<String, String>,
{
    d.deserialize_str(TextVisitor(check))
}

/// `deserialize_with` helper for `String` fields.
pub fn string<'de, D: Deserializer<'de>>(d: D) -> Result<String, D::Error> {
    checked(d, Ok)
}

/// `deserialize_with` helper for `Option<String>` fields.
pub fn opt_string<'de, D: Deserializer<'de>>(d: D) -> Result<Option<String>, D::Error> {
    struct Opt;
    impl<'de> serde::de::Visitor<'de> for Opt {
        type Value = Option<String>;
        fn expecting(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
            f.write_str("texto")
        }
        fn visit_none<E: serde::de::Error>(self) -> Result<Self::Value, E> {
            Ok(None)
        }
        fn visit_unit<E: serde::de::Error>(self) -> Result<Self::Value, E> {
            Ok(None)
        }
        fn visit_some<D: Deserializer<'de>>(self, d: D) -> Result<Self::Value, D::Error> {
            string(d).map(Some)
        }
    }
    d.deserialize_option(Opt)
}

/// A `String` expanded on deserialization, for use inside collections.
#[derive(Clone, PartialEq, Eq)]
pub struct Expanded(pub String);

impl<'de> Deserialize<'de> for Expanded {
    fn deserialize<D: Deserializer<'de>>(d: D) -> Result<Self, D::Error> {
        string(d).map(Expanded)
    }
}

impl std::fmt::Debug for Expanded {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        self.0.fmt(f)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn env(name: &str) -> Option<String> {
        match name {
            "DB" => Some("postgres://u:p@h/db".into()),
            "VAZIA" => Some(String::new()),
            _ => None,
        }
    }

    #[test]
    fn expands_variables() {
        assert_eq!(expand_with("${DB}", env).unwrap(), "postgres://u:p@h/db");
        assert_eq!(
            expand_with("a-${DB}-b", env).unwrap(),
            "a-postgres://u:p@h/db-b"
        );
        assert_eq!(expand_with("x${VAZIA}y", env).unwrap(), "xy");
        assert_eq!(expand_with("sem variáveis", env).unwrap(), "sem variáveis");
    }

    #[test]
    fn escapes_and_lone_dollars() {
        assert_eq!(expand_with("$${DB}", env).unwrap(), "${DB}");
        assert_eq!(expand_with("custa $5 ou $", env).unwrap(), "custa $5 ou $");
        // Read left to right: a lone `$`, then the `$${` escape.
        assert_eq!(expand_with("$$${DB}", env).unwrap(), "$${DB}");
    }

    #[test]
    fn errors() {
        let e = expand_with("${ORDERS_DB_URL}", env).unwrap_err();
        assert_eq!(e, "variável de ambiente ORDERS_DB_URL não definida");
        assert!(expand_with("${DB", env).unwrap_err().contains("sem '}'"));
        assert!(expand_with("${1A}", env).unwrap_err().contains("inválido"));
        assert!(expand_with("${}", env).is_err());
    }
}
