//! Mapping PostgreSQL columns to Arrow, and decoding rows (binary protocol) into
//! Arrow arrays.
//!
//! Values are read as raw bytes in PostgreSQL's binary wire format and decoded here,
//! which keeps the hot loop free of per-value allocations and avoids optional
//! `tokio-postgres` features (chrono, uuid, decimal, json).
//!
//! | PostgreSQL                     | Arrow                                  |
//! |--------------------------------|----------------------------------------|
//! | `bool`                         | `Boolean`                              |
//! | `int2` / `int4` / `int8`       | `Int16` / `Int32` / `Int64`            |
//! | `float4` / `float8`            | `Float32` / `Float64`                  |
//! | `numeric(p, s)` with `p <= 38` | `Decimal128(p, s)`                     |
//! | `numeric` (unconstrained)      | `Utf8` (exact decimal text)            |
//! | `text`, `varchar`, `bpchar`, `name` | `Utf8`                            |
//! | `json`, `jsonb`                | `Utf8`                                 |
//! | `uuid`                         | `Utf8` (hyphenated)                    |
//! | `bytea`                        | `Binary`                               |
//! | `date`                         | `Date32`                               |
//! | `time`                         | `Time64(Microsecond)`                  |
//! | `timestamp`                    | `Timestamp(Microsecond, None)`         |
//! | `timestamptz`                  | `Timestamp(Microsecond, "UTC")`        |
//!
//! Any other type fails when the schema is resolved, before data moves; cast it in
//! the query (for example `col::text`).

use std::error::Error as StdError;
use std::fmt::Write as _;
use std::sync::Arc;

use arrow::array::{
    ArrayRef, BinaryBuilder, BooleanBuilder, Date32Builder, Decimal128Builder, Float32Builder,
    Float64Builder, Int16Builder, Int32Builder, Int64Builder, StringBuilder,
    Time64MicrosecondBuilder, TimestampMicrosecondBuilder,
};
use arrow::datatypes::{DataType, Field, Schema, SchemaRef, TimeUnit};
use etl_core::{EtlError, Result};
use tokio_postgres::Row;
use tokio_postgres::types::{FromSql, Type};

/// Days from 1970-01-01 (Unix epoch) to 2000-01-01 (PostgreSQL epoch).
const PG_EPOCH_DAYS: i32 = 10_957;
/// Microseconds from the Unix epoch to the PostgreSQL epoch.
const PG_EPOCH_MICROS: i64 = PG_EPOCH_DAYS as i64 * 86_400 * 1_000_000;

/// The largest precision that fits in `Decimal128`.
const MAX_DECIMAL128_PRECISION: i32 = 38;

/// How one column is decoded.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum Kind {
    Bool,
    Int16,
    Int32,
    Int64,
    Float32,
    Float64,
    Decimal { precision: u8, scale: i8 },
    NumericText,
    Text,
    Json,
    Jsonb,
    Uuid,
    Bytea,
    Date,
    Time,
    Timestamp,
    TimestampTz,
}

impl Kind {
    pub(crate) fn from_pg(ty: &Type, type_modifier: i32) -> Option<Self> {
        Some(match *ty {
            Type::BOOL => Self::Bool,
            Type::INT2 => Self::Int16,
            Type::INT4 => Self::Int32,
            Type::INT8 => Self::Int64,
            Type::FLOAT4 => Self::Float32,
            Type::FLOAT8 => Self::Float64,
            Type::NUMERIC => numeric_kind(type_modifier),
            Type::TEXT | Type::VARCHAR | Type::BPCHAR | Type::NAME | Type::UNKNOWN => Self::Text,
            Type::JSON => Self::Json,
            Type::JSONB => Self::Jsonb,
            Type::UUID => Self::Uuid,
            Type::BYTEA => Self::Bytea,
            Type::DATE => Self::Date,
            Type::TIME => Self::Time,
            Type::TIMESTAMP => Self::Timestamp,
            Type::TIMESTAMPTZ => Self::TimestampTz,
            _ => return None,
        })
    }

    pub(crate) fn data_type(self) -> DataType {
        match self {
            Self::Bool => DataType::Boolean,
            Self::Int16 => DataType::Int16,
            Self::Int32 => DataType::Int32,
            Self::Int64 => DataType::Int64,
            Self::Float32 => DataType::Float32,
            Self::Float64 => DataType::Float64,
            Self::Decimal { precision, scale } => DataType::Decimal128(precision, scale),
            Self::NumericText | Self::Text | Self::Json | Self::Jsonb | Self::Uuid => {
                DataType::Utf8
            }
            Self::Bytea => DataType::Binary,
            Self::Date => DataType::Date32,
            Self::Time => DataType::Time64(TimeUnit::Microsecond),
            Self::Timestamp => DataType::Timestamp(TimeUnit::Microsecond, None),
            Self::TimestampTz => DataType::Timestamp(TimeUnit::Microsecond, Some("UTC".into())),
        }
    }
}

/// `numeric(p, s)` stores `((p << 16) | s) + 4` in the type modifier; `-1` means unconstrained.
fn numeric_kind(type_modifier: i32) -> Kind {
    if type_modifier < 4 {
        return Kind::NumericText;
    }
    let m = type_modifier - 4;
    let precision = (m >> 16) & 0xffff;
    // Newer servers allow a negative scale, stored as an 11-bit two's complement.
    let scale = ((m & 0x7ff) ^ 0x400) - 0x400;
    if (1..=MAX_DECIMAL128_PRECISION).contains(&precision) && (0..=precision).contains(&scale) {
        Kind::Decimal {
            precision: precision as u8,
            scale: scale as i8,
        }
    } else {
        Kind::NumericText
    }
}

/// The Arrow schema and per-column decoders for a prepared statement's output.
#[derive(Debug, Clone)]
pub(crate) struct RowLayout {
    pub schema: SchemaRef,
    pub kinds: Vec<Kind>,
}

impl RowLayout {
    pub(crate) fn from_columns(source: &str, columns: &[tokio_postgres::Column]) -> Result<Self> {
        let mut fields = Vec::with_capacity(columns.len());
        let mut kinds = Vec::with_capacity(columns.len());
        for column in columns {
            let kind = Kind::from_pg(column.type_(), column.type_modifier()).ok_or_else(|| {
                EtlError::source(
                    source,
                    format!(
                        "column '{}' has unsupported type '{}'; cast it in the query (for example ::text)",
                        column.name(),
                        column.type_()
                    ),
                )
            })?;
            // PostgreSQL does not report nullability for query results.
            fields.push(Field::new(column.name(), kind.data_type(), true));
            kinds.push(kind);
        }
        Ok(Self {
            schema: Arc::new(Schema::new(fields)),
            kinds,
        })
    }
}

/// Builds one `RecordBatch` from a slice of rows.
pub(crate) fn rows_to_batch(
    source: &str,
    layout: &RowLayout,
    rows: &[Row],
) -> Result<arrow::array::RecordBatch> {
    let columns = layout
        .kinds
        .iter()
        .enumerate()
        .map(|(i, &kind)| {
            build_column(kind, rows, i).map_err(|e| {
                EtlError::source(
                    source,
                    format!("column '{}': {e}", layout.schema.field(i).name()),
                )
            })
        })
        .collect::<Result<Vec<_>>>()?;
    Ok(arrow::array::RecordBatch::try_new(
        layout.schema.clone(),
        columns,
    )?)
}

type DecodeResult<T> = std::result::Result<T, Box<dyn StdError + Send + Sync>>;

/// A value's bytes in the binary wire format, whatever its type.
struct Raw<'a>(&'a [u8]);

impl<'a> FromSql<'a> for Raw<'a> {
    fn from_sql(_: &Type, raw: &'a [u8]) -> DecodeResult<Self> {
        Ok(Raw(raw))
    }

    fn accepts(_: &Type) -> bool {
        true
    }
}

fn raw(row: &Row, i: usize) -> DecodeResult<Option<&[u8]>> {
    Ok(row.try_get::<_, Option<Raw<'_>>>(i)?.map(|r| r.0))
}

fn fixed<const N: usize>(bytes: &[u8]) -> DecodeResult<[u8; N]> {
    bytes
        .try_into()
        .map_err(|_| format!("expected {N} bytes, got {}", bytes.len()).into())
}

macro_rules! primitive {
    ($builder:ty, $rows:expr, $i:expr, |$b:ident| $decode:expr) => {{
        let mut builder = <$builder>::with_capacity($rows.len());
        for row in $rows {
            match raw(row, $i)? {
                Some($b) => builder.append_value($decode),
                None => builder.append_null(),
            }
        }
        Arc::new(builder.finish()) as ArrayRef
    }};
}

fn build_column(kind: Kind, rows: &[Row], i: usize) -> DecodeResult<ArrayRef> {
    Ok(match kind {
        Kind::Bool => primitive!(BooleanBuilder, rows, i, |b| fixed::<1>(b)?[0] != 0),
        Kind::Int16 => primitive!(Int16Builder, rows, i, |b| i16::from_be_bytes(fixed(b)?)),
        Kind::Int32 => primitive!(Int32Builder, rows, i, |b| i32::from_be_bytes(fixed(b)?)),
        Kind::Int64 => primitive!(Int64Builder, rows, i, |b| i64::from_be_bytes(fixed(b)?)),
        Kind::Float32 => primitive!(Float32Builder, rows, i, |b| f32::from_be_bytes(fixed(b)?)),
        Kind::Float64 => primitive!(Float64Builder, rows, i, |b| f64::from_be_bytes(fixed(b)?)),
        Kind::Date => primitive!(Date32Builder, rows, i, |b| decode_date(b)?),
        Kind::Time => primitive!(Time64MicrosecondBuilder, rows, i, |b| i64::from_be_bytes(
            fixed(b)?
        )),
        Kind::Timestamp => primitive!(TimestampMicrosecondBuilder, rows, i, |b| decode_timestamp(
            b
        )?),
        Kind::TimestampTz => {
            let mut builder =
                TimestampMicrosecondBuilder::with_capacity(rows.len()).with_timezone("UTC");
            for row in rows {
                match raw(row, i)? {
                    Some(b) => builder.append_value(decode_timestamp(b)?),
                    None => builder.append_null(),
                }
            }
            Arc::new(builder.finish())
        }
        Kind::Decimal { precision, scale } => {
            let mut builder = Decimal128Builder::with_capacity(rows.len());
            for row in rows {
                match raw(row, i)? {
                    Some(b) => builder.append_value(decode_numeric_i128(b, scale)?),
                    None => builder.append_null(),
                }
            }
            Arc::new(
                builder
                    .finish()
                    .with_precision_and_scale(precision, scale)?,
            )
        }
        Kind::Bytea => {
            let mut builder = BinaryBuilder::with_capacity(rows.len(), 0);
            for row in rows {
                match raw(row, i)? {
                    Some(b) => builder.append_value(b),
                    None => builder.append_null(),
                }
            }
            Arc::new(builder.finish())
        }
        Kind::NumericText | Kind::Text | Kind::Json | Kind::Jsonb | Kind::Uuid => {
            let mut builder = StringBuilder::with_capacity(rows.len(), 0);
            let mut scratch = String::new();
            for row in rows {
                let Some(b) = raw(row, i)? else {
                    builder.append_null();
                    continue;
                };
                match kind {
                    Kind::Text | Kind::Json => builder.append_value(std::str::from_utf8(b)?),
                    Kind::Jsonb => match b.split_first() {
                        Some((1, json)) => builder.append_value(std::str::from_utf8(json)?),
                        _ => return Err("unsupported jsonb format version".into()),
                    },
                    Kind::Uuid => {
                        scratch.clear();
                        write_uuid(&mut scratch, &fixed::<16>(b)?);
                        builder.append_value(&scratch);
                    }
                    Kind::NumericText => {
                        scratch.clear();
                        write_numeric(&mut scratch, b)?;
                        builder.append_value(&scratch);
                    }
                    _ => unreachable!(),
                }
            }
            Arc::new(builder.finish())
        }
    })
}

fn decode_date(b: &[u8]) -> DecodeResult<i32> {
    let days = i32::from_be_bytes(fixed(b)?);
    if days == i32::MAX || days == i32::MIN {
        return Err("infinite dates are not supported".into());
    }
    days.checked_add(PG_EPOCH_DAYS)
        .ok_or_else(|| "date out of range".into())
}

fn decode_timestamp(b: &[u8]) -> DecodeResult<i64> {
    let micros = i64::from_be_bytes(fixed(b)?);
    if micros == i64::MAX || micros == i64::MIN {
        return Err("infinite timestamps are not supported".into());
    }
    micros
        .checked_add(PG_EPOCH_MICROS)
        .ok_or_else(|| "timestamp out of range".into())
}

fn write_uuid(out: &mut String, b: &[u8; 16]) {
    for (i, byte) in b.iter().enumerate() {
        if matches!(i, 4 | 6 | 8 | 10) {
            out.push('-');
        }
        let _ = write!(out, "{byte:02x}");
    }
}

const NUMERIC_POS: u16 = 0x0000;
const NUMERIC_NEG: u16 = 0x4000;
const NUMERIC_NAN: u16 = 0xC000;
const NUMERIC_PINF: u16 = 0xD000;
const NUMERIC_NINF: u16 = 0xF000;

/// A `numeric` in the binary format: base-10000 digits, the weight of the first
/// digit, a sign and the display scale.
struct Numeric {
    weight: i16,
    sign: u16,
    dscale: u16,
    digits: Vec<i16>,
}

fn parse_numeric(b: &[u8]) -> DecodeResult<Numeric> {
    if b.len() < 8 {
        return Err("numeric value too short".into());
    }
    let word = |i: usize| [b[i], b[i + 1]];
    let ndigits = u16::from_be_bytes(word(0)) as usize;
    if b.len() != 8 + 2 * ndigits {
        return Err("numeric value has a bad length".into());
    }
    Ok(Numeric {
        weight: i16::from_be_bytes(word(2)),
        sign: u16::from_be_bytes(word(4)),
        dscale: u16::from_be_bytes(word(6)),
        digits: (0..ndigits)
            .map(|d| i16::from_be_bytes(word(8 + 2 * d)))
            .collect(),
    })
}

/// Writes a `numeric` as exact decimal text, like PostgreSQL's own output.
fn write_numeric(out: &mut String, b: &[u8]) -> DecodeResult<()> {
    let n = parse_numeric(b)?;
    match n.sign {
        NUMERIC_NAN => {
            out.push_str("NaN");
            return Ok(());
        }
        NUMERIC_PINF => {
            out.push_str("Infinity");
            return Ok(());
        }
        NUMERIC_NINF => {
            out.push_str("-Infinity");
            return Ok(());
        }
        NUMERIC_NEG => out.push('-'),
        NUMERIC_POS => {}
        other => return Err(format!("bad numeric sign {other:#x}").into()),
    }
    let digit = |i: i32| {
        if i >= 0 {
            n.digits.get(i as usize).copied().unwrap_or(0)
        } else {
            0
        }
    };
    let weight = i32::from(n.weight);
    if weight < 0 {
        out.push('0');
    } else {
        let _ = write!(out, "{}", digit(0));
        for i in 1..=weight {
            let _ = write!(out, "{:04}", digit(i));
        }
    }
    if n.dscale > 0 {
        out.push('.');
        let start = out.len();
        let mut i = weight + 1;
        while out.len() - start < n.dscale as usize {
            let _ = write!(out, "{:04}", digit(i));
            i += 1;
        }
        out.truncate(start + n.dscale as usize);
    }
    Ok(())
}

/// Decodes a `numeric` into an unscaled `i128` at `scale` decimal places.
fn decode_numeric_i128(b: &[u8], scale: i8) -> DecodeResult<i128> {
    let n = parse_numeric(b)?;
    let negative = match n.sign {
        NUMERIC_POS => false,
        NUMERIC_NEG => true,
        _ => return Err("NaN and infinite numerics do not fit a decimal".into()),
    };
    let overflow =
        || -> Box<dyn StdError + Send + Sync> { "numeric does not fit Decimal128".into() };
    // The digits as one integer, worth value * 10000^(ndigits - 1 - weight).
    let mut value: i128 = 0;
    for &d in &n.digits {
        value = value
            .checked_mul(10_000)
            .and_then(|v| v.checked_add(d as i128))
            .ok_or_else(overflow)?;
    }
    let exp = i32::from(scale) - 4 * (n.digits.len() as i32 - 1 - i32::from(n.weight));
    if exp >= 0 {
        value = 10i128
            .checked_pow(exp as u32)
            .and_then(|p| value.checked_mul(p))
            .ok_or_else(overflow)?;
    } else {
        // Digits past the column's scale are zero: the server rounds on input.
        value = match 10i128.checked_pow((-exp) as u32) {
            Some(p) => value / p,
            None => 0,
        };
    }
    Ok(if negative { -value } else { value })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn numeric_bytes(weight: i16, sign: u16, dscale: u16, digits: &[i16]) -> Vec<u8> {
        let mut b = Vec::new();
        b.extend((digits.len() as u16).to_be_bytes());
        b.extend(weight.to_be_bytes());
        b.extend(sign.to_be_bytes());
        b.extend(dscale.to_be_bytes());
        for d in digits {
            b.extend(d.to_be_bytes());
        }
        b
    }

    fn text(b: &[u8]) -> String {
        let mut s = String::new();
        write_numeric(&mut s, b).unwrap();
        s
    }

    #[test]
    fn numeric_text() {
        // 12345.678 = [1][2345].[6780]
        assert_eq!(
            text(&numeric_bytes(1, NUMERIC_POS, 3, &[1, 2345, 6780])),
            "12345.678"
        );
        // -0.0042 = .[0042]
        assert_eq!(text(&numeric_bytes(-1, NUMERIC_NEG, 4, &[42])), "-0.0042");
        // 0.00000001 = .[0000][0001]
        assert_eq!(text(&numeric_bytes(-2, NUMERIC_POS, 8, &[1])), "0.00000001");
        // 100000000 = [1][0000][0000], trailing groups dropped by the server
        assert_eq!(text(&numeric_bytes(2, NUMERIC_POS, 0, &[1])), "100000000");
        assert_eq!(text(&numeric_bytes(0, NUMERIC_POS, 2, &[])), "0.00");
        assert_eq!(text(&numeric_bytes(0, NUMERIC_NAN, 0, &[])), "NaN");
    }

    #[test]
    fn numeric_decimal128() {
        let b = numeric_bytes(1, NUMERIC_POS, 3, &[1, 2345, 6780]);
        assert_eq!(decode_numeric_i128(&b, 3).unwrap(), 12_345_678);
        assert_eq!(decode_numeric_i128(&b, 5).unwrap(), 1_234_567_800);
        let b = numeric_bytes(-1, NUMERIC_NEG, 2, &[4200]);
        assert_eq!(decode_numeric_i128(&b, 2).unwrap(), -42);
        let b = numeric_bytes(2, NUMERIC_POS, 0, &[1]);
        assert_eq!(decode_numeric_i128(&b, 0).unwrap(), 100_000_000);
        assert!(decode_numeric_i128(&numeric_bytes(0, NUMERIC_NAN, 0, &[]), 0).is_err());
    }

    #[test]
    fn numeric_type_modifier() {
        assert_eq!(numeric_kind(-1), Kind::NumericText);
        assert_eq!(
            numeric_kind(((12 << 16) | 2) + 4),
            Kind::Decimal {
                precision: 12,
                scale: 2
            }
        );
        assert_eq!(numeric_kind(((60 << 16) | 2) + 4), Kind::NumericText);
    }

    #[test]
    fn uuid_text() {
        let mut s = String::new();
        write_uuid(
            &mut s,
            &[
                0x12, 0x34, 0x56, 0x78, 0x9a, 0xbc, 0xde, 0xf0, 0, 1, 2, 3, 4, 5, 6, 7,
            ],
        );
        assert_eq!(s, "12345678-9abc-def0-0001-020304050607");
    }

    #[test]
    fn dates_and_timestamps() {
        assert_eq!(decode_date(&0i32.to_be_bytes()).unwrap(), 10_957);
        assert_eq!(
            decode_timestamp(&0i64.to_be_bytes()).unwrap(),
            946_684_800_000_000
        );
        assert!(decode_date(&i32::MAX.to_be_bytes()).is_err());
        assert!(decode_timestamp(&i64::MIN.to_be_bytes()).is_err());
    }
}
