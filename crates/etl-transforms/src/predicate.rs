//! Predicate language of the `filter` transform: lexer, parser, binding to a schema
//! and vectorised evaluation with SQL three-valued logic.
//!
//! ```text
//! expr      := or
//! or        := and ( "OR" and )*
//! and       := not ( "AND" not )*
//! not       := "NOT" not | primary
//! primary   := "(" expr ")" | comparison | nullness
//! comparison:= operand op operand        (at least one side is a column)
//! nullness  := column "IS" ["NOT"] "NULL"
//! op        := "=" | "!=" | "<>" | "<" | "<=" | ">" | ">="
//! operand   := column | literal
//! column    := identifier | '"' text without double quotes '"'
//! literal   := integer | decimal | 'text' | true | false | null
//! ```
//!
//! Keywords are case-insensitive; column names are not. In text, `''` is one quote.
//! Comparisons with null yield null, and rows whose final result is null are dropped,
//! as in a SQL `WHERE`.

use std::sync::Arc;

use etl_core::arrow::array::{
    Array, ArrayRef, BooleanArray, Float32Array, Float64Array, Int8Array, Int16Array, Int32Array,
    Int64Array, RecordBatch, Scalar, StringArray, UInt8Array, UInt16Array, UInt32Array,
    UInt64Array, new_null_array,
};
use etl_core::arrow::compute::kernels::cast_utils::parse_decimal;
use etl_core::arrow::compute::kernels::cmp;
use etl_core::arrow::compute::{and_kleene, cast, is_not_null, is_null, not, or_kleene};
use etl_core::arrow::datatypes::{DataType, Decimal128Type, Schema};
use etl_core::{EtlError, Result};

const NAME: &str = "filter";

fn err(message: impl ToString) -> EtlError {
    EtlError::transform(NAME, message)
}

fn err_at(pos: usize, message: impl std::fmt::Display) -> EtlError {
    err(format!("posição {pos}: {message}"))
}

// ─── Lexer ────────────────────────────────────────────────────────────────────

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum CmpOp {
    Eq,
    NotEq,
    Lt,
    LtEq,
    Gt,
    GtEq,
}

impl CmpOp {
    /// The operator with its operands swapped (`1 < a` is `a > 1`).
    fn flipped(self) -> Self {
        match self {
            Self::Eq | Self::NotEq => self,
            Self::Lt => Self::Gt,
            Self::LtEq => Self::GtEq,
            Self::Gt => Self::Lt,
            Self::GtEq => Self::LtEq,
        }
    }
}

#[derive(Debug, Clone, PartialEq)]
enum Tok {
    Ident(String),
    Quoted(String),
    Int(String),
    Dec(String),
    Str(String),
    Op(CmpOp),
    LParen,
    RParen,
    And,
    Or,
    Not,
    Is,
    Null,
    True,
    False,
}

impl Tok {
    fn describe(&self) -> String {
        match self {
            Tok::Ident(s) | Tok::Quoted(s) => format!("coluna '{s}'"),
            Tok::Int(s) | Tok::Dec(s) => format!("número {s}"),
            Tok::Str(s) => format!("texto '{s}'"),
            Tok::Op(_) => "operador".into(),
            Tok::LParen => "'('".into(),
            Tok::RParen => "')'".into(),
            Tok::And => "AND".into(),
            Tok::Or => "OR".into(),
            Tok::Not => "NOT".into(),
            Tok::Is => "IS".into(),
            Tok::Null => "NULL".into(),
            Tok::True => "true".into(),
            Tok::False => "false".into(),
        }
    }
}

/// Tokens with their 1-based character position.
fn lex(src: &str) -> Result<Vec<(Tok, usize)>> {
    let chars: Vec<char> = src.chars().collect();
    let mut out = Vec::new();
    let mut i = 0;
    while i < chars.len() {
        let c = chars[i];
        let pos = i + 1;
        if c.is_whitespace() {
            i += 1;
        } else if c == '(' {
            out.push((Tok::LParen, pos));
            i += 1;
        } else if c == ')' {
            out.push((Tok::RParen, pos));
            i += 1;
        } else if "<>=!".contains(c) {
            let start = i;
            while i < chars.len() && "<>=!".contains(chars[i]) {
                i += 1;
            }
            let op: String = chars[start..i].iter().collect();
            let op = match op.as_str() {
                "=" => CmpOp::Eq,
                "!=" | "<>" => CmpOp::NotEq,
                "<" => CmpOp::Lt,
                "<=" => CmpOp::LtEq,
                ">" => CmpOp::Gt,
                ">=" => CmpOp::GtEq,
                other => return Err(err_at(pos, format!("operador inválido '{other}'"))),
            };
            out.push((Tok::Op(op), pos));
        } else if c == '\'' {
            let mut s = String::new();
            i += 1;
            loop {
                match chars.get(i) {
                    None => return Err(err_at(pos, "texto sem a aspa simples de fechamento")),
                    Some('\'') if chars.get(i + 1) == Some(&'\'') => {
                        s.push('\'');
                        i += 2;
                    }
                    Some('\'') => {
                        i += 1;
                        break;
                    }
                    Some(ch) => {
                        s.push(*ch);
                        i += 1;
                    }
                }
            }
            out.push((Tok::Str(s), pos));
        } else if c == '"' {
            let start = i + 1;
            i += 1;
            while i < chars.len() && chars[i] != '"' {
                i += 1;
            }
            if i >= chars.len() {
                return Err(err_at(pos, "nome de coluna sem a aspa dupla de fechamento"));
            }
            let name: String = chars[start..i].iter().collect();
            if name.is_empty() {
                return Err(err_at(pos, "nome de coluna vazio"));
            }
            out.push((Tok::Quoted(name), pos));
            i += 1;
        } else if c.is_ascii_digit()
            || (c == '-' && chars.get(i + 1).is_some_and(|d| d.is_ascii_digit()))
        {
            let start = i;
            i += 1;
            while i < chars.len() && chars[i].is_ascii_digit() {
                i += 1;
            }
            let mut decimal = false;
            if chars.get(i) == Some(&'.') && chars.get(i + 1).is_some_and(|d| d.is_ascii_digit()) {
                decimal = true;
                i += 1;
                while i < chars.len() && chars[i].is_ascii_digit() {
                    i += 1;
                }
            }
            if chars
                .get(i)
                .is_some_and(|d| d.is_alphanumeric() || *d == '_' || *d == '.')
            {
                return Err(err_at(i + 1, "número malformado"));
            }
            let text: String = chars[start..i].iter().collect();
            out.push((
                if decimal {
                    Tok::Dec(text)
                } else {
                    Tok::Int(text)
                },
                pos,
            ));
        } else if c.is_ascii_alphabetic() || c == '_' {
            let start = i;
            while i < chars.len() && (chars[i].is_ascii_alphanumeric() || chars[i] == '_') {
                i += 1;
            }
            let word: String = chars[start..i].iter().collect();
            let tok = match word.to_ascii_lowercase().as_str() {
                "and" => Tok::And,
                "or" => Tok::Or,
                "not" => Tok::Not,
                "is" => Tok::Is,
                "null" => Tok::Null,
                "true" => Tok::True,
                "false" => Tok::False,
                _ => Tok::Ident(word),
            };
            out.push((tok, pos));
        } else {
            return Err(err_at(pos, format!("caractere inesperado '{c}'")));
        }
    }
    Ok(out)
}

// ─── Parser ───────────────────────────────────────────────────────────────────

#[derive(Debug, Clone, PartialEq)]
pub enum Literal {
    Int(String),
    Dec(String),
    Str(String),
    Bool(bool),
    Null,
}

impl Literal {
    fn kind(&self) -> &'static str {
        match self {
            Literal::Int(_) => "inteiro",
            Literal::Dec(_) => "decimal",
            Literal::Str(_) => "texto",
            Literal::Bool(_) => "booleano",
            Literal::Null => "null",
        }
    }

    fn text(&self) -> String {
        match self {
            Literal::Int(s) | Literal::Dec(s) => s.clone(),
            Literal::Str(s) => format!("'{s}'"),
            Literal::Bool(b) => b.to_string(),
            Literal::Null => "null".into(),
        }
    }
}

#[derive(Debug, Clone, PartialEq)]
pub enum Operand {
    Column(String, usize),
    Literal(Literal, usize),
}

/// The parsed predicate.
#[derive(Debug, Clone, PartialEq)]
pub enum Expr {
    Or(Vec<Expr>),
    And(Vec<Expr>),
    Not(Box<Expr>),
    Cmp {
        left: Operand,
        op: CmpOp,
        right: Operand,
    },
    IsNull {
        column: String,
        negated: bool,
        pos: usize,
    },
}

struct Parser {
    toks: Vec<(Tok, usize)>,
    at: usize,
    end: usize,
}

/// Parses `src` into an [`Expr`]. Errors carry the 1-based character position.
pub fn parse(src: &str) -> Result<Expr> {
    let toks = lex(src)?;
    if toks.is_empty() {
        return Err(err("predicado vazio"));
    }
    let mut p = Parser {
        toks,
        at: 0,
        end: src.chars().count() + 1,
    };
    let expr = p.or()?;
    if let Some((tok, pos)) = p.peek() {
        return Err(err_at(
            pos,
            format!("esperado fim do predicado, encontrado {}", tok.describe()),
        ));
    }
    Ok(expr)
}

impl Parser {
    fn peek(&self) -> Option<(Tok, usize)> {
        self.toks.get(self.at).cloned()
    }

    fn next(&mut self) -> Option<(Tok, usize)> {
        let t = self.peek();
        self.at += 1;
        t
    }

    fn pos(&self) -> usize {
        self.peek().map_or(self.end, |(_, p)| p)
    }

    fn or(&mut self) -> Result<Expr> {
        let mut items = vec![self.and()?];
        while matches!(self.peek(), Some((Tok::Or, _))) {
            self.next();
            items.push(self.and()?);
        }
        Ok(if items.len() == 1 {
            items.pop().unwrap()
        } else {
            Expr::Or(items)
        })
    }

    fn and(&mut self) -> Result<Expr> {
        let mut items = vec![self.not()?];
        while matches!(self.peek(), Some((Tok::And, _))) {
            self.next();
            items.push(self.not()?);
        }
        Ok(if items.len() == 1 {
            items.pop().unwrap()
        } else {
            Expr::And(items)
        })
    }

    fn not(&mut self) -> Result<Expr> {
        if matches!(self.peek(), Some((Tok::Not, _))) {
            self.next();
            return Ok(Expr::Not(Box::new(self.not()?)));
        }
        self.primary()
    }

    fn primary(&mut self) -> Result<Expr> {
        if matches!(self.peek(), Some((Tok::LParen, _))) {
            self.next();
            let e = self.or()?;
            match self.next() {
                Some((Tok::RParen, _)) => return Ok(e),
                Some((t, pos)) => {
                    return Err(err_at(
                        pos,
                        format!("esperado ')', encontrado {}", t.describe()),
                    ));
                }
                None => return Err(err_at(self.end, "esperado ')'")),
            }
        }
        let left = self.operand()?;
        if matches!(self.peek(), Some((Tok::Is, _))) {
            let Operand::Column(column, pos) = left else {
                return Err(err_at(self.pos(), "IS NULL só se aplica a colunas"));
            };
            self.next();
            let negated = matches!(self.peek(), Some((Tok::Not, _)));
            if negated {
                self.next();
            }
            return match self.next() {
                Some((Tok::Null, _)) => Ok(Expr::IsNull {
                    column,
                    negated,
                    pos,
                }),
                Some((t, p)) => Err(err_at(
                    p,
                    format!("esperado NULL, encontrado {}", t.describe()),
                )),
                None => Err(err_at(self.end, "esperado NULL")),
            };
        }
        let op = match self.next() {
            Some((Tok::Op(op), _)) => op,
            Some((t, p)) => {
                return Err(err_at(
                    p,
                    format!(
                        "esperado operador de comparação, encontrado {}",
                        t.describe()
                    ),
                ));
            }
            None => return Err(err_at(self.end, "esperado operador de comparação")),
        };
        let right = self.operand()?;
        if let (Operand::Literal(_, pos), Operand::Literal(..)) = (&left, &right) {
            return Err(err_at(*pos, "o predicado deve citar pelo menos uma coluna"));
        }
        Ok(Expr::Cmp { left, op, right })
    }

    fn operand(&mut self) -> Result<Operand> {
        match self.next() {
            Some((Tok::Ident(s) | Tok::Quoted(s), p)) => Ok(Operand::Column(s, p)),
            Some((Tok::Int(s), p)) => Ok(Operand::Literal(Literal::Int(s), p)),
            Some((Tok::Dec(s), p)) => Ok(Operand::Literal(Literal::Dec(s), p)),
            Some((Tok::Str(s), p)) => Ok(Operand::Literal(Literal::Str(s), p)),
            Some((Tok::True, p)) => Ok(Operand::Literal(Literal::Bool(true), p)),
            Some((Tok::False, p)) => Ok(Operand::Literal(Literal::Bool(false), p)),
            Some((Tok::Null, p)) => Ok(Operand::Literal(Literal::Null, p)),
            Some((t, p)) => Err(err_at(
                p,
                format!("esperado coluna ou valor, encontrado {}", t.describe()),
            )),
            None => Err(err_at(self.end, "esperado coluna ou valor")),
        }
    }
}

// ─── Binding ──────────────────────────────────────────────────────────────────

/// A predicate resolved against a schema: column indices and typed literals.
#[derive(Debug, Clone)]
pub enum Bound {
    Or(Vec<Bound>),
    And(Vec<Bound>),
    Not(Box<Bound>),
    IsNull {
        index: usize,
        negated: bool,
    },
    ColLit {
        index: usize,
        op: CmpOp,
        value: ArrayRef,
    },
    ColCol {
        left: usize,
        op: CmpOp,
        right: usize,
    },
    /// Comparison with the `null` literal: always null.
    AlwaysNull,
}

const SUPPORTED: &str = "Int8 a Int64, UInt8 a UInt64, Float32, Float64, Decimal128, Utf8, \
                         Boolean, Date32 e Timestamp";

fn supported(dt: &DataType) -> bool {
    matches!(
        dt,
        DataType::Int8
            | DataType::Int16
            | DataType::Int32
            | DataType::Int64
            | DataType::UInt8
            | DataType::UInt16
            | DataType::UInt32
            | DataType::UInt64
            | DataType::Float32
            | DataType::Float64
            | DataType::Decimal128(_, _)
            | DataType::Utf8
            | DataType::Boolean
            | DataType::Date32
            | DataType::Timestamp(_, _)
    )
}

/// Resolves `expr` against `schema`: checks columns and types and converts literals.
pub fn bind(expr: &Expr, schema: &Schema) -> Result<Bound> {
    Ok(match expr {
        Expr::Or(items) => Bound::Or(
            items
                .iter()
                .map(|e| bind(e, schema))
                .collect::<Result<_>>()?,
        ),
        Expr::And(items) => Bound::And(
            items
                .iter()
                .map(|e| bind(e, schema))
                .collect::<Result<_>>()?,
        ),
        Expr::Not(e) => Bound::Not(Box::new(bind(e, schema)?)),
        Expr::IsNull {
            column,
            negated,
            pos,
        } => Bound::IsNull {
            index: column_index(schema, column, *pos)?,
            negated: *negated,
        },
        Expr::Cmp { left, op, right } => match (left, right) {
            (Operand::Column(l, lp), Operand::Column(r, rp)) => {
                let li = column_index(schema, l, *lp)?;
                let ri = column_index(schema, r, *rp)?;
                let (lt, rt) = (schema.field(li).data_type(), schema.field(ri).data_type());
                if lt != rt {
                    return Err(err_at(
                        *lp,
                        format!("colunas '{l}' ({lt}) e '{r}' ({rt}) têm tipos diferentes"),
                    ));
                }
                Bound::ColCol {
                    left: li,
                    op: *op,
                    right: ri,
                }
            }
            (Operand::Column(c, cp), Operand::Literal(lit, lp)) => {
                bind_col_lit(schema, c, *cp, *op, lit, *lp)?
            }
            (Operand::Literal(lit, lp), Operand::Column(c, cp)) => {
                bind_col_lit(schema, c, *cp, op.flipped(), lit, *lp)?
            }
            (Operand::Literal(_, p), Operand::Literal(..)) => {
                return Err(err_at(*p, "o predicado deve citar pelo menos uma coluna"));
            }
        },
    })
}

fn column_index(schema: &Schema, name: &str, pos: usize) -> Result<usize> {
    let index = schema.index_of(name).map_err(|_| {
        let available: Vec<&str> = schema.fields().iter().map(|f| f.name().as_str()).collect();
        err_at(
            pos,
            format!(
                "coluna '{name}' inexistente; disponíveis: {}",
                available.join(", ")
            ),
        )
    })?;
    let dt = schema.field(index).data_type();
    if !supported(dt) {
        return Err(err_at(
            pos,
            format!(
                "coluna '{name}' tem tipo {dt}, não suportado no filtro; suportados: {SUPPORTED}"
            ),
        ));
    }
    Ok(index)
}

fn bind_col_lit(
    schema: &Schema,
    column: &str,
    cpos: usize,
    op: CmpOp,
    lit: &Literal,
    lpos: usize,
) -> Result<Bound> {
    let index = column_index(schema, column, cpos)?;
    if *lit == Literal::Null {
        tracing::warn!(
            column,
            "comparação com null sempre resulta em nulo e descarta todas as linhas; use IS NULL"
        );
        return Ok(Bound::AlwaysNull);
    }
    let dt = schema.field(index).data_type();
    let value = literal_array(dt, lit).map_err(|why| {
        err_at(
            lpos,
            format!(
                "valor {} ({}) incompatível com a coluna '{column}' ({dt}): {why}",
                lit.text(),
                lit.kind()
            ),
        )
    })?;
    Ok(Bound::ColLit { index, op, value })
}

/// A one-element array of type `dt` holding `lit`, or why it cannot be built without loss.
fn literal_array(dt: &DataType, lit: &Literal) -> std::result::Result<ArrayRef, String> {
    use DataType as D;
    let int = |lit: &Literal| -> std::result::Result<i128, String> {
        match lit {
            Literal::Int(s) => s.parse::<i128>().map_err(|_| "fora da faixa".to_string()),
            Literal::Dec(s) => {
                let (whole, frac) = s.split_once('.').unwrap();
                if frac.chars().all(|c| c == '0') {
                    whole
                        .parse::<i128>()
                        .map_err(|_| "fora da faixa".to_string())
                } else {
                    Err("o valor tem casas decimais".into())
                }
            }
            _ => Err("esperado número".into()),
        }
    };
    macro_rules! int_array {
        ($arr:ty, $native:ty) => {{
            let v = int(lit)?;
            let v = <$native>::try_from(v).map_err(|_| "fora da faixa do tipo".to_string())?;
            Arc::new(<$arr>::from(vec![v])) as ArrayRef
        }};
    }
    Ok(match dt {
        D::Int8 => int_array!(Int8Array, i8),
        D::Int16 => int_array!(Int16Array, i16),
        D::Int32 => int_array!(Int32Array, i32),
        D::Int64 => int_array!(Int64Array, i64),
        D::UInt8 => int_array!(UInt8Array, u8),
        D::UInt16 => int_array!(UInt16Array, u16),
        D::UInt32 => int_array!(UInt32Array, u32),
        D::UInt64 => int_array!(UInt64Array, u64),
        D::Float32 | D::Float64 => {
            let s = match lit {
                Literal::Int(s) | Literal::Dec(s) => s,
                _ => return Err("esperado número".into()),
            };
            let v: f64 = s.parse().map_err(|_| "número inválido".to_string())?;
            if matches!(dt, D::Float32) {
                let f = v as f32;
                if !f.is_finite() {
                    return Err("fora da faixa do tipo".into());
                }
                Arc::new(Float32Array::from(vec![f])) as ArrayRef
            } else {
                Arc::new(Float64Array::from(vec![v])) as ArrayRef
            }
        }
        D::Decimal128(precision, scale) => {
            let s = match lit {
                Literal::Int(s) | Literal::Dec(s) => s,
                _ => return Err("esperado número".into()),
            };
            if let Some((_, frac)) = s.split_once('.') {
                let excess = frac.chars().skip((*scale).max(0) as usize);
                if excess.clone().any(|c| c != '0') {
                    return Err(format!("mais de {scale} casas decimais"));
                }
            }
            let v = parse_decimal::<Decimal128Type>(s, *precision, *scale)
                .map_err(|_| format!("não cabe em Decimal128({precision}, {scale})"))?;
            let arr = etl_core::arrow::array::Decimal128Array::from(vec![v])
                .with_precision_and_scale(*precision, *scale)
                .map_err(|e| e.to_string())?;
            Arc::new(arr) as ArrayRef
        }
        D::Utf8 => match lit {
            Literal::Str(s) => Arc::new(StringArray::from(vec![s.as_str()])) as ArrayRef,
            _ => return Err("esperado texto entre aspas simples".into()),
        },
        D::Boolean => match lit {
            Literal::Bool(b) => Arc::new(BooleanArray::from(vec![*b])) as ArrayRef,
            _ => return Err("esperado true ou false".into()),
        },
        D::Date32 | D::Timestamp(_, _) => match lit {
            Literal::Str(s) => {
                let text = StringArray::from(vec![s.as_str()]);
                let options = etl_core::arrow::compute::CastOptions {
                    safe: false,
                    ..Default::default()
                };
                // Parse as a naive timestamp (read as UTC) and attach the column's time
                // zone afterwards: casting straight to a named zone such as "UTC" needs
                // the `chrono-tz` feature of arrow, which the workspace does not enable.
                let (target, tz) = match dt {
                    D::Timestamp(unit, tz) => (D::Timestamp(*unit, None), tz.clone()),
                    other => (other.clone(), None),
                };
                let out = etl_core::arrow::compute::cast_with_options(&text, &target, &options)
                    .map_err(|_| match dt {
                        D::Date32 => "esperado 'YYYY-MM-DD'".to_string(),
                        _ => "esperado 'YYYY-MM-DD' ou 'YYYY-MM-DD HH:MM:SS'".to_string(),
                    })?;
                if out.is_null(0) {
                    return Err("data inválida".into());
                }
                match tz {
                    Some(tz) => with_timezone(&out, tz),
                    None => out,
                }
            }
            _ => return Err("esperado data entre aspas simples".into()),
        },
        other => return Err(format!("tipo {other} não suportado")),
    })
}

/// Same values, with the time zone metadata set to `tz` (no conversion).
fn with_timezone(array: &ArrayRef, tz: Arc<str>) -> ArrayRef {
    use etl_core::arrow::array::{
        TimestampMicrosecondArray, TimestampMillisecondArray, TimestampNanosecondArray,
        TimestampSecondArray,
    };
    let any = array.as_any();
    if let Some(a) = any.downcast_ref::<TimestampMicrosecondArray>() {
        Arc::new(a.clone().with_timezone(tz))
    } else if let Some(a) = any.downcast_ref::<TimestampMillisecondArray>() {
        Arc::new(a.clone().with_timezone(tz))
    } else if let Some(a) = any.downcast_ref::<TimestampNanosecondArray>() {
        Arc::new(a.clone().with_timezone(tz))
    } else if let Some(a) = any.downcast_ref::<TimestampSecondArray>() {
        Arc::new(a.clone().with_timezone(tz))
    } else {
        array.clone()
    }
}

// ─── Evaluation ───────────────────────────────────────────────────────────────

/// Evaluates the bound predicate over `batch`. Null entries mean "unknown".
pub fn evaluate(bound: &Bound, batch: &RecordBatch) -> Result<BooleanArray> {
    Ok(match bound {
        Bound::Or(items) => fold(items, batch, or_kleene)?,
        Bound::And(items) => fold(items, batch, and_kleene)?,
        Bound::Not(e) => not(&evaluate(e, batch)?)?,
        Bound::IsNull { index, negated } => {
            let col = batch.column(*index);
            if *negated {
                is_not_null(col.as_ref())?
            } else {
                is_null(col.as_ref())?
            }
        }
        Bound::ColLit { index, op, value } => {
            let col = batch.column(*index);
            compare(col, &Scalar::new(value.clone()), *op)?
        }
        Bound::ColCol { left, op, right } => {
            compare(batch.column(*left), batch.column(*right), *op)?
        }
        Bound::AlwaysNull => {
            let nulls = new_null_array(&DataType::Boolean, batch.num_rows());
            cast(&nulls, &DataType::Boolean)?
                .as_any()
                .downcast_ref::<BooleanArray>()
                .unwrap()
                .clone()
        }
    })
}

fn fold(
    items: &[Bound],
    batch: &RecordBatch,
    f: fn(
        &BooleanArray,
        &BooleanArray,
    ) -> std::result::Result<BooleanArray, etl_core::arrow::error::ArrowError>,
) -> Result<BooleanArray> {
    let mut acc = evaluate(&items[0], batch)?;
    for item in &items[1..] {
        acc = f(&acc, &evaluate(item, batch)?)?;
    }
    Ok(acc)
}

fn compare(
    l: &dyn etl_core::arrow::array::Datum,
    r: &dyn etl_core::arrow::array::Datum,
    op: CmpOp,
) -> Result<BooleanArray> {
    Ok(match op {
        CmpOp::Eq => cmp::eq(l, r)?,
        CmpOp::NotEq => cmp::neq(l, r)?,
        CmpOp::Lt => cmp::lt(l, r)?,
        CmpOp::LtEq => cmp::lt_eq(l, r)?,
        CmpOp::Gt => cmp::gt(l, r)?,
        CmpOp::GtEq => cmp::gt_eq(l, r)?,
    })
}

#[cfg(test)]
mod tests {
    use etl_core::arrow::array::{Date32Array, Decimal128Array, TimestampMicrosecondArray};
    use etl_core::arrow::datatypes::{Field, TimeUnit};

    use super::*;

    fn pos_of(e: EtlError) -> String {
        e.to_string()
    }

    #[test]
    fn parses_precedence() {
        let e = parse("a = 1 OR b = 2 AND NOT c IS NULL").unwrap();
        let Expr::Or(items) = e else { panic!() };
        assert_eq!(items.len(), 2);
        assert!(matches!(&items[1], Expr::And(v) if v.len() == 2));
    }

    #[test]
    fn keywords_are_case_insensitive() {
        assert!(parse("a = 1 and b is not null Or not c = true").is_ok());
    }

    #[test]
    fn invalid_operator_reports_its_position() {
        let msg = pos_of(parse("amount >> 100").unwrap_err());
        assert!(msg.contains("posição 8"), "{msg}");
    }

    #[test]
    fn syntax_errors() {
        for (src, needle) in [
            ("amount >", "esperado coluna ou valor"),
            ("(amount > 1", "esperado ')'"),
            ("amount = 'abc", "aspa simples"),
            ("1 = 1", "pelo menos uma coluna"),
            ("", "vazio"),
            ("a = 1 b", "esperado fim"),
            ("a = 1.2.3", "malformado"),
            ("a ~ 1", "caractere inesperado"),
            ("1 IS NULL", "só se aplica a colunas"),
        ] {
            let msg = pos_of(parse(src).unwrap_err());
            assert!(msg.contains(needle), "{src}: {msg}");
        }
    }

    #[test]
    fn quoted_identifiers_and_escaped_quotes() {
        let e = parse(r#""Valor Total" > 0 AND nome = 'D''Ávila'"#).unwrap();
        let Expr::And(items) = e else { panic!() };
        assert!(
            matches!(&items[0], Expr::Cmp { left: Operand::Column(c, _), .. } if c == "Valor Total")
        );
        assert!(
            matches!(&items[1], Expr::Cmp { right: Operand::Literal(Literal::Str(s), _), .. } if s == "D'Ávila")
        );
    }

    fn schema() -> Schema {
        Schema::new(vec![
            Field::new("id", DataType::Int64, false),
            Field::new("tiny", DataType::Int8, true),
            Field::new("amount", DataType::Decimal128(12, 2), true),
            Field::new("paid", DataType::Decimal128(12, 2), true),
            Field::new("status", DataType::Utf8, true),
            Field::new("ok", DataType::Boolean, true),
            Field::new("day", DataType::Date32, true),
            Field::new(
                "at",
                DataType::Timestamp(TimeUnit::Microsecond, Some("UTC".into())),
                true,
            ),
            Field::new("blob", DataType::Binary, true),
            Field::new("ratio", DataType::Float64, true),
        ])
    }

    fn bind_str(src: &str) -> Result<Bound> {
        bind(&parse(src)?, &schema())
    }

    #[test]
    fn binding_errors() {
        for (src, needles) in [
            ("valor > 1", vec!["valor", "disponíveis: id, tiny"]),
            ("id = 1.5", vec!["id", "Int64", "casas decimais"]),
            ("tiny = 300", vec!["tiny", "Int8", "fora da faixa"]),
            ("status > 10", vec!["status", "Utf8", "inteiro"]),
            ("blob = 'x'", vec!["blob", "não suportado"]),
            ("id = 99999999999999999999", vec!["fora da faixa"]),
            ("amount = 1.005", vec!["mais de 2 casas"]),
            ("day = 'ontem'", vec!["YYYY-MM-DD"]),
            ("amount = status", vec!["tipos diferentes"]),
        ] {
            let msg = bind_str(src).unwrap_err().to_string();
            for n in needles {
                assert!(msg.contains(n), "{src}: {msg}");
            }
        }
    }

    #[test]
    fn binding_accepts_valid_literals() {
        for src in [
            "id = 1",
            "id = 2.00",
            "id >= -5",
            "amount > 100",
            "amount <= 99.9",
            "ratio > 0.5",
            "status = 'pago'",
            "ok = true",
            "day >= '2026-01-01'",
            "at >= '2026-01-01 10:00:00'",
            "at < '2026-01-01'",
            "paid < amount",
            "100 < amount",
        ] {
            assert!(bind_str(src).is_ok(), "{src}: {:?}", bind_str(src).err());
        }
    }

    fn batch() -> RecordBatch {
        let s = Arc::new(schema());
        let n = 3;
        RecordBatch::try_new(
            s,
            vec![
                Arc::new(Int64Array::from(vec![1, 2, 3])),
                Arc::new(Int8Array::from(vec![Some(1), None, Some(3)])),
                Arc::new(
                    Decimal128Array::from(vec![Some(5000), Some(15000), None])
                        .with_precision_and_scale(12, 2)
                        .unwrap(),
                ),
                Arc::new(
                    Decimal128Array::from(vec![Some(5000), Some(1000), Some(1)])
                        .with_precision_and_scale(12, 2)
                        .unwrap(),
                ),
                Arc::new(StringArray::from(vec![Some("pago"), Some("aberto"), None])),
                Arc::new(BooleanArray::from(vec![Some(true), Some(false), None])),
                Arc::new(Date32Array::from(vec![20454, 20455, 20453])), // 2026-01-01 = 20454
                Arc::new(
                    TimestampMicrosecondArray::from(vec![
                        1_767_225_600_000_000, // 2026-01-01 00:00:00 UTC
                        1_767_225_599_000_000,
                        1_767_312_000_000_000,
                    ])
                    .with_timezone("UTC"),
                ),
                Arc::new(etl_core::arrow::array::BinaryArray::from(vec![
                    b"a".as_ref(),
                    b"b",
                    b"c",
                ])),
                Arc::new(Float64Array::from(vec![0.1, 0.6, 0.9])),
            ],
        )
        .inspect(|b| assert_eq!(b.num_rows(), n))
        .unwrap()
    }

    fn eval(src: &str) -> Vec<Option<bool>> {
        evaluate(&bind_str(src).unwrap(), &batch())
            .unwrap()
            .iter()
            .collect()
    }

    #[test]
    fn evaluates_comparisons() {
        assert_eq!(eval("amount > 100"), vec![Some(false), Some(true), None]);
        assert_eq!(eval("100 < amount"), vec![Some(false), Some(true), None]);
        assert_eq!(eval("status = 'pago'"), vec![Some(true), Some(false), None]);
        assert_eq!(
            eval("status <> 'pago'"),
            vec![Some(false), Some(true), None]
        );
        assert_eq!(eval("ok = true"), vec![Some(true), Some(false), None]);
        assert_eq!(
            eval("day >= '2026-01-01'"),
            vec![Some(true), Some(true), Some(false)]
        );
        assert_eq!(
            eval("at >= '2026-01-01'"),
            vec![Some(true), Some(false), Some(true)]
        );
        assert_eq!(eval("paid < amount"), vec![Some(false), Some(true), None]);
        assert_eq!(
            eval("ratio > 0.5"),
            vec![Some(false), Some(true), Some(true)]
        );
    }

    #[test]
    fn three_valued_logic() {
        assert_eq!(
            eval("NOT amount > 100"),
            vec![Some(true), Some(false), None]
        );
        assert_eq!(
            eval("amount IS NULL"),
            vec![Some(false), Some(false), Some(true)]
        );
        assert_eq!(
            eval("amount IS NOT NULL"),
            vec![Some(true), Some(true), Some(false)]
        );
        assert_eq!(
            eval("amount > 100 OR id = 3"),
            vec![Some(false), Some(true), Some(true)]
        );
        assert_eq!(
            eval("amount > 100 AND id = 3"),
            vec![Some(false), Some(false), None]
        );
        assert_eq!(eval("amount = null"), vec![None, None, None]);
        assert_eq!(
            eval("(id = 1 OR id = 2) AND tiny IS NOT NULL"),
            vec![Some(true), Some(false), Some(false)]
        );
    }
}
