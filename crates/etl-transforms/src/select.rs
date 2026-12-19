//! Keep, reorder and rename columns.
//!
//! The output batch reuses the input arrays (an `Arc` clone each), so no buffer is
//! copied whatever the batch size.

use std::collections::HashSet;
use std::sync::Arc;

use etl_core::arrow::datatypes::{Field, Schema};
use etl_core::{EtlError, RecordBatch, Result, SchemaRef, Transform};

pub struct Select {
    /// `(source column, output name)`
    pub columns: Vec<(String, String)>,
}

fn err(message: impl ToString) -> EtlError {
    EtlError::transform("select", message)
}

impl Select {
    /// Output schema and, for each output column, the index of its source column.
    fn project(&self, input: &Schema) -> Result<(SchemaRef, Vec<usize>)> {
        if self.columns.is_empty() {
            return Err(err("a lista de colunas está vazia"));
        }
        let mut seen = HashSet::new();
        let mut fields = Vec::with_capacity(self.columns.len());
        let mut indices = Vec::with_capacity(self.columns.len());
        for (source, output) in &self.columns {
            let index = input.index_of(source).map_err(|_| {
                let available: Vec<&str> =
                    input.fields().iter().map(|f| f.name().as_str()).collect();
                err(format!(
                    "coluna '{source}' inexistente; disponíveis: {}",
                    available.join(", ")
                ))
            })?;
            if !seen.insert(output.as_str()) {
                return Err(err(format!("coluna de saída '{output}' duplicada")));
            }
            let field: &Field = input.field(index);
            fields.push(field.clone().with_name(output));
            indices.push(index);
        }
        let schema = Schema::new_with_metadata(fields, input.metadata().clone());
        Ok((Arc::new(schema), indices))
    }
}

impl Transform for Select {
    fn name(&self) -> &str {
        "select"
    }

    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        Ok(self.project(input)?.0)
    }

    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        if batch.num_rows() == 0 {
            return Ok(None);
        }
        let (schema, indices) = self.project(&batch.schema())?;
        let columns = indices.iter().map(|&i| batch.column(i).clone()).collect();
        Ok(Some(RecordBatch::try_new(schema, columns)?))
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;

    use etl_core::arrow::array::{Array, Int64Array, StringArray};
    use etl_core::arrow::datatypes::DataType;

    use super::*;

    fn cols(pairs: &[(&str, &str)]) -> Select {
        Select {
            columns: pairs
                .iter()
                .map(|(a, b)| (a.to_string(), b.to_string()))
                .collect(),
        }
    }

    fn input() -> RecordBatch {
        let mut meta = HashMap::new();
        meta.insert("origem".to_string(), "teste".to_string());
        let schema = Arc::new(Schema::new(vec![
            Field::new("id", DataType::Int64, false),
            Field::new("amount", DataType::Int64, true).with_metadata(meta),
            Field::new("name", DataType::Utf8, true),
        ]));
        RecordBatch::try_new(
            schema,
            vec![
                Arc::new(Int64Array::from(vec![1, 2])),
                Arc::new(Int64Array::from(vec![Some(10), None])),
                Arc::new(StringArray::from(vec!["a", "b"])),
            ],
        )
        .unwrap()
    }

    #[test]
    fn reorders_renames_and_keeps_field_properties() {
        let b = input();
        let s = cols(&[("amount", "total"), ("id", "id")]);
        let out_schema = s.output_schema(&b.schema()).unwrap();
        let names: Vec<&str> = out_schema
            .fields()
            .iter()
            .map(|f| f.name().as_str())
            .collect();
        assert_eq!(names, ["total", "id"]);
        let total = out_schema.field(0);
        assert_eq!(total.data_type(), &DataType::Int64);
        assert!(total.is_nullable());
        assert_eq!(
            total.metadata().get("origem").map(String::as_str),
            Some("teste")
        );
        assert!(!out_schema.field(1).is_nullable());
    }

    #[test]
    fn apply_is_zero_copy() {
        let b = input();
        let src = b.column(1).to_data().buffers()[0].as_ptr();
        let out = cols(&[("amount", "total")]).apply(b).unwrap().unwrap();
        assert_eq!(out.column(0).to_data().buffers()[0].as_ptr(), src);
        assert_eq!(out.schema().field(0).name(), "total");
    }

    #[test]
    fn same_source_twice_with_different_names() {
        let out = cols(&[("id", "id"), ("id", "id_copia")])
            .apply(input())
            .unwrap()
            .unwrap();
        assert_eq!(out.num_columns(), 2);
        assert_eq!(out.column(0).as_ref(), out.column(1).as_ref());
    }

    #[test]
    fn errors() {
        let schema = input().schema();
        let unknown = cols(&[("valor", "valor")])
            .output_schema(&schema)
            .unwrap_err()
            .to_string();
        assert!(
            unknown.contains("valor") && unknown.contains("disponíveis: id, amount, name"),
            "{unknown}"
        );
        let dup = cols(&[("id", "x"), ("amount", "x")])
            .output_schema(&schema)
            .unwrap_err()
            .to_string();
        assert!(dup.contains("'x'") && dup.contains("duplicada"), "{dup}");
        assert!(cols(&[]).output_schema(&schema).is_err());
    }

    #[test]
    fn empty_batch_is_none() {
        let b = input();
        assert!(
            cols(&[("id", "id")])
                .apply(b.slice(0, 0))
                .unwrap()
                .is_none()
        );
    }
}
