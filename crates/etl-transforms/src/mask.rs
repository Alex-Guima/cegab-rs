//! LGPD masking: replaces personal-data columns by an HMAC-SHA-256 digest before the
//! sink. `cpf`, `email` and `telefone` are always masked when present.
//!
//! Each non-null value is turned into text (Arrow's cast to `Utf8`) and replaced by the
//! lowercase hex of `HMAC-SHA-256(secret, text)`: 64 characters, the same for the same
//! input and secret, so joins and counts on the masked column still work. Nulls stay
//! null; masked columns become `Utf8` with the same name and nullability.
//!
//! The configuration appends this transform after every other one, so no later
//! `select` can bring a masked column back in clear.

use std::collections::HashSet;
use std::sync::Arc;

use etl_core::arrow::array::{Array, ArrayRef, StringArray, StringBuilder};
use etl_core::arrow::compute::{can_cast_types, cast};
use etl_core::arrow::datatypes::{DataType, Field, Schema};
use etl_core::{EtlError, RecordBatch, Result, SchemaRef, Transform};
use hmac::{Hmac, KeyInit, Mac};
use sha2::Sha256;

/// Columns masked whenever they reach the output, matched without regard to case.
pub const ALWAYS_MASKED: [&str; 3] = ["cpf", "email", "telefone"];

/// Shortest accepted secret, in bytes.
pub const MIN_SECRET_LEN: usize = 32;

type HmacSha256 = Hmac<Sha256>;

/// Name of the environment variable that holds the masking secret.
pub const SECRET_ENV: &str = "ETL_MASK_SECRET";

pub struct Mask {
    extra: Vec<String>,
    /// `None` when the secret is not configured: fine while no column needs masking.
    key: Option<HmacSha256>,
}

fn err(message: impl ToString) -> EtlError {
    EtlError::transform("mask", message)
}

impl std::fmt::Debug for Mask {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Mask")
            .field("always", &ALWAYS_MASKED)
            .field("extra", &self.extra)
            .field("secret", &"***")
            .finish()
    }
}

impl Mask {
    /// `extra` columns are masked on top of [`ALWAYS_MASKED`]. The secret must have at
    /// least [`MIN_SECRET_LEN`] bytes.
    pub fn new(extra: Vec<String>, secret: &[u8]) -> Result<Self> {
        if secret.len() < MIN_SECRET_LEN {
            return Err(err(format!(
                "o segredo de mascaramento deve ter pelo menos {MIN_SECRET_LEN} caracteres"
            )));
        }
        let key = <HmacSha256 as KeyInit>::new_from_slice(secret)
            .map_err(|e| err(format!("segredo inválido: {e}")))?;
        Ok(Self {
            extra,
            key: Some(key),
        })
    }

    /// A mask without secret. Planning fails with [`EtlError::Config`] as soon as the
    /// output has a column to mask, so a pipeline without personal data still runs.
    pub fn without_secret(extra: Vec<String>) -> Self {
        Self { extra, key: None }
    }

    fn key(&self) -> Result<&HmacSha256> {
        self.key.as_ref().ok_or_else(|| {
            EtlError::Config(format!(
                "masking: variável {SECRET_ENV} não definida ou com menos de {MIN_SECRET_LEN} caracteres"
            ))
        })
    }

    /// Indices of the columns of `schema` to mask, after checking the configuration.
    pub fn masked_indices(&self, schema: &Schema) -> Result<Vec<usize>> {
        let mut wanted: HashSet<String> = ALWAYS_MASKED.iter().map(|s| s.to_string()).collect();
        for name in &self.extra {
            let lower = name.to_lowercase();
            if !schema
                .fields()
                .iter()
                .any(|f| f.name().to_lowercase() == lower)
            {
                let available: Vec<&str> =
                    schema.fields().iter().map(|f| f.name().as_str()).collect();
                return Err(err(format!(
                    "coluna '{name}' de masking.columns não existe na saída; disponíveis: {}",
                    available.join(", ")
                )));
            }
            wanted.insert(lower);
        }
        let mut out = Vec::new();
        for (i, field) in schema.fields().iter().enumerate() {
            if !wanted.contains(&field.name().to_lowercase()) {
                continue;
            }
            let dt = field.data_type();
            let binary = matches!(
                dt,
                DataType::Binary
                    | DataType::LargeBinary
                    | DataType::FixedSizeBinary(_)
                    | DataType::BinaryView
            );
            if binary || !can_cast_types(&text_source_type(dt), &DataType::Utf8) {
                return Err(err(format!(
                    "a coluna '{}' tem tipo {dt}, que não pode ser mascarado; \
                     remova-a no select ou converta-a para texto na query",
                    field.name()
                )));
            }
            out.push(i);
        }
        Ok(out)
    }

    fn digest(key: &HmacSha256, value: &str, out: &mut String) {
        const HEX: &[u8; 16] = b"0123456789abcdef";
        let mut mac = key.clone();
        mac.update(value.as_bytes());
        let bytes = mac.finalize().into_bytes();
        out.clear();
        for b in bytes.iter() {
            out.push(HEX[(b >> 4) as usize] as char);
            out.push(HEX[(b & 0x0f) as usize] as char);
        }
    }

    fn mask_column(&self, column: &ArrayRef) -> Result<ArrayRef> {
        let key = self.key()?;
        let text = to_text(column)?;
        let text = text.as_any().downcast_ref::<StringArray>().unwrap();
        let mut builder = StringBuilder::with_capacity(text.len(), text.len() * 64);
        let mut buf = String::with_capacity(64);
        for value in text.iter() {
            match value {
                Some(v) => {
                    Self::digest(key, v, &mut buf);
                    builder.append_value(&buf);
                }
                None => builder.append_null(),
            }
        }
        Ok(Arc::new(builder.finish()))
    }
}

/// The type actually cast to text: timestamps lose their zone label first, because
/// formatting a named zone such as "UTC" needs arrow's `chrono-tz` feature. The
/// values are the same instants either way.
fn text_source_type(dt: &DataType) -> DataType {
    match dt {
        DataType::Timestamp(unit, Some(_)) => DataType::Timestamp(*unit, None),
        other => other.clone(),
    }
}

fn to_text(column: &ArrayRef) -> Result<ArrayRef> {
    let column = match column.data_type() {
        DataType::Timestamp(unit, Some(_)) => {
            let data = column
                .to_data()
                .into_builder()
                .data_type(DataType::Timestamp(*unit, None))
                .build()?;
            etl_core::arrow::array::make_array(data)
        }
        _ => column.clone(),
    };
    Ok(cast(&column, &DataType::Utf8)?)
}

impl Transform for Mask {
    fn name(&self) -> &str {
        "mask"
    }

    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        let masked = self.masked_indices(input)?;
        if !masked.is_empty() {
            self.key()?;
        }
        let fields: Vec<Field> = input
            .fields()
            .iter()
            .enumerate()
            .map(|(i, f)| {
                if masked.contains(&i) {
                    Field::new(f.name(), DataType::Utf8, f.is_nullable())
                        .with_metadata(f.metadata().clone())
                } else {
                    f.as_ref().clone()
                }
            })
            .collect();
        Ok(Arc::new(Schema::new_with_metadata(
            fields,
            input.metadata().clone(),
        )))
    }

    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        if batch.num_rows() == 0 {
            return Ok(None);
        }
        let masked = self.masked_indices(&batch.schema())?;
        if masked.is_empty() {
            return Ok(Some(batch));
        }
        let schema = self.output_schema(&batch.schema())?;
        let columns = batch
            .columns()
            .iter()
            .enumerate()
            .map(|(i, c)| {
                if masked.contains(&i) {
                    self.mask_column(c)
                } else {
                    Ok(c.clone())
                }
            })
            .collect::<Result<Vec<_>>>()?;
        Ok(Some(RecordBatch::try_new(schema, columns)?))
    }
}

#[cfg(test)]
mod tests {
    use etl_core::arrow::array::{BinaryArray, Int64Array, TimestampMicrosecondArray};
    use etl_core::arrow::datatypes::TimeUnit;

    use super::*;

    const SECRET: &[u8] = b"segredo-de-teste-com-mais-de-32-caracteres";

    fn input() -> RecordBatch {
        let schema = Arc::new(Schema::new(vec![
            Field::new("id", DataType::Int64, false),
            Field::new("CPF", DataType::Utf8, true),
            Field::new("email", DataType::Utf8, false),
            Field::new("telefone", DataType::Int64, true),
            Field::new("nome_mae", DataType::Utf8, true),
            Field::new(
                "visto",
                DataType::Timestamp(TimeUnit::Microsecond, Some("UTC".into())),
                true,
            ),
        ]));
        RecordBatch::try_new(
            schema,
            vec![
                Arc::new(Int64Array::from(vec![1, 2, 3])),
                Arc::new(StringArray::from(vec![
                    Some("00011122233"),
                    Some("00011122233"),
                    None,
                ])),
                Arc::new(StringArray::from(vec!["a@x.com", "b@x.com", "c@x.com"])),
                Arc::new(Int64Array::from(vec![Some(11999990000), None, Some(1)])),
                Arc::new(StringArray::from(vec!["Maria", "Ana", "Rita"])),
                Arc::new(
                    TimestampMicrosecondArray::from(vec![1_767_225_600_000_000, 0, 1])
                        .with_timezone("UTC"),
                ),
            ],
        )
        .unwrap()
    }

    fn strings(batch: &RecordBatch, name: &str) -> Vec<Option<String>> {
        batch
            .column_by_name(name)
            .unwrap()
            .as_any()
            .downcast_ref::<StringArray>()
            .unwrap()
            .iter()
            .map(|v| v.map(str::to_string))
            .collect()
    }

    #[test]
    fn masks_fixed_columns_case_insensitively() {
        let m = Mask::new(vec![], SECRET).unwrap();
        let out = m.apply(input()).unwrap().unwrap();
        let cpf = strings(&out, "CPF");
        assert_eq!(cpf[0], cpf[1], "same input, same digest");
        assert_eq!(cpf[2], None, "null stays null");
        let d = cpf[0].as_ref().unwrap();
        assert_eq!(d.len(), 64);
        assert!(
            d.chars()
                .all(|c| c.is_ascii_hexdigit() && !c.is_ascii_uppercase())
        );
        assert!(!d.contains("00011122233"));
        let tel = strings(&out, "telefone");
        assert_eq!(tel[1], None);
        assert_eq!(
            out.schema()
                .field_with_name("telefone")
                .unwrap()
                .data_type(),
            &DataType::Utf8
        );
        assert!(!out.schema().field_with_name("email").unwrap().is_nullable());
        assert_eq!(
            strings(&out, "nome_mae")[0].as_deref(),
            Some("Maria"),
            "not masked"
        );
    }

    #[test]
    fn known_digest_matches_hmac_sha256() {
        // RFC 4231, test case 2: key "Jefe", data "what do ya want for nothing?".
        let mut key = b"Jefe".to_vec();
        key.resize(32, 0); // HMAC pads short keys with zeros, so the digest is the same.
        let m = Mask::new(vec![], &key).unwrap();
        let mut out = String::new();
        Mask::digest(m.key().unwrap(), "what do ya want for nothing?", &mut out);
        assert_eq!(
            out,
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843"
        );
    }

    #[test]
    fn extra_columns_and_timestamps() {
        let m = Mask::new(vec!["NOME_MAE".into(), "visto".into()], SECRET).unwrap();
        let out = m.apply(input()).unwrap().unwrap();
        assert_eq!(strings(&out, "nome_mae")[0].as_ref().unwrap().len(), 64);
        assert_eq!(strings(&out, "visto")[0].as_ref().unwrap().len(), 64);
    }

    #[test]
    fn different_secrets_give_different_digests() {
        let a = Mask::new(vec![], SECRET)
            .unwrap()
            .apply(input())
            .unwrap()
            .unwrap();
        let other = b"outro-segredo-com-mais-de-32-caracteres!";
        let b = Mask::new(vec![], other)
            .unwrap()
            .apply(input())
            .unwrap()
            .unwrap();
        assert_ne!(strings(&a, "CPF")[0], strings(&b, "CPF")[0]);
    }

    #[test]
    fn configuration_errors() {
        assert!(
            Mask::new(vec![], b"curto")
                .unwrap_err()
                .to_string()
                .contains("32")
        );
        let schema = input().schema();
        let missing = Mask::new(vec!["documento".into()], SECRET)
            .unwrap()
            .output_schema(&schema)
            .unwrap_err()
            .to_string();
        assert!(
            missing.contains("documento") && missing.contains("disponíveis"),
            "{missing}"
        );
        let bin = Arc::new(Schema::new(vec![Field::new("cpf", DataType::Binary, true)]));
        let msg = Mask::new(vec![], SECRET)
            .unwrap()
            .output_schema(&bin)
            .unwrap_err()
            .to_string();
        assert!(
            msg.contains("cpf") && msg.contains("não pode ser mascarado"),
            "{msg}"
        );
        let _ = BinaryArray::from(vec![b"x".as_ref()]);
    }

    #[test]
    fn missing_secret_fails_only_with_columns_to_mask() {
        let m = Mask::without_secret(vec![]);
        let err = m.output_schema(&input().schema()).unwrap_err();
        assert!(matches!(err, EtlError::Config(_)));
        assert!(err.to_string().contains("ETL_MASK_SECRET"), "{err}");
        let plain = Arc::new(Schema::new(vec![Field::new("id", DataType::Int64, false)]));
        assert_eq!(m.output_schema(&plain).unwrap(), plain);
    }

    #[test]
    fn debug_hides_the_secret() {
        let m = Mask::new(vec![], SECRET).unwrap();
        let s = format!("{m:?}");
        assert!(!s.contains("segredo-de-teste") && s.contains("***"));
    }

    #[test]
    fn no_masked_columns_passes_batch_through() {
        let schema = Arc::new(Schema::new(vec![Field::new("id", DataType::Int64, false)]));
        let b = RecordBatch::try_new(schema, vec![Arc::new(Int64Array::from(vec![1]))]).unwrap();
        let out = Mask::new(vec![], SECRET)
            .unwrap()
            .apply(b.clone())
            .unwrap()
            .unwrap();
        assert_eq!(out, b);
    }
}
