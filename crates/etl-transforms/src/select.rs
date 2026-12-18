//! Keep, reorder and rename columns.

use std::collections::HashSet;
use std::sync::Arc;

use etl_core::arrow::array::{ArrayRef, RecordBatchOptions};
use etl_core::arrow::datatypes::{Field, Schema};
use etl_core::{EtlError, RecordBatch, Result, SchemaRef, Transform};

/// Keeps the listed columns, in the listed order, under their output names.
///
/// A source column may appear more than once under different output names. Types,
/// nullability and metadata are kept. No data is copied: the output batch shares
/// the input's arrays.
pub struct Select {
    /// `(source column, output name)`
    pub columns: Vec<(String, String)>,
}

impl Select {
    pub fn new(columns: Vec<(String, String)>) -> Self {
        Self { columns }
    }

    fn err(&self, message: impl ToString) -> EtlError {
        EtlError::transform(self.name(), message)
    }

    /// The input column index of each selected column, and the output schema.
    fn resolve(&self, input: &Schema) -> Result<(Vec<usize>, SchemaRef)> {
        if self.columns.is_empty() {
            return Err(self.err("no columns selected"));
        }
        let mut indices = Vec::with_capacity(self.columns.len());
        let mut fields = Vec::with_capacity(self.columns.len());
        let mut seen = HashSet::with_capacity(self.columns.len());
        for (source, output) in &self.columns {
            let index = input.index_of(source).map_err(|_| {
                let available: Vec<&str> =
                    input.fields().iter().map(|f| f.name().as_str()).collect();
                self.err(format!(
                    "unknown column '{source}' (available: {})",
                    available.join(", ")
                ))
            })?;
            if !seen.insert(output.as_str()) {
                return Err(self.err(format!("duplicate output column '{output}'")));
            }
            indices.push(index);
            fields.push(Arc::new(
                Field::clone(&input.fields()[index]).with_name(output),
            ));
        }
        let schema = Schema::new_with_metadata(fields, input.metadata().clone());
        Ok((indices, Arc::new(schema)))
    }
}

impl Transform for Select {
    fn name(&self) -> &str {
        "select"
    }

    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        Ok(self.resolve(input)?.1)
    }

    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        let (indices, schema) = self.resolve(batch.schema_ref())?;
        let columns: Vec<ArrayRef> = indices
            .iter()
            .map(|&i| Arc::clone(batch.column(i)))
            .collect();
        let options = RecordBatchOptions::new().with_row_count(Some(batch.num_rows()));
        let out = RecordBatch::try_new_with_options(schema, columns, &options)?;
        Ok(Some(out))
    }
}

#[cfg(test)]
mod tests {
    use std::collections::HashMap;

    use etl_core::arrow::array::{Array, Int64Array, StringArray};
    use etl_core::arrow::datatypes::DataType;

    use super::*;

    fn input() -> RecordBatch {
        let schema = Schema::new(vec![
            Field::new("id", DataType::Int64, false),
            Field::new("name", DataType::Utf8, true)
                .with_metadata(HashMap::from([("k".into(), "v".into())])),
            Field::new("amount", DataType::Int64, true),
        ])
        .with_metadata(HashMap::from([("table".into(), "orders".into())]));
        RecordBatch::try_new(
            Arc::new(schema),
            vec![
                Arc::new(Int64Array::from(vec![1, 2, 3])),
                Arc::new(StringArray::from(vec![Some("a"), None, Some("c")])),
                Arc::new(Int64Array::from(vec![Some(10), Some(200), None])),
            ],
        )
        .unwrap()
    }

    fn select(cols: &[(&str, &str)]) -> Select {
        Select::new(
            cols.iter()
                .map(|(s, o)| (s.to_string(), o.to_string()))
                .collect(),
        )
    }

    fn names(schema: &Schema) -> Vec<&str> {
        schema.fields().iter().map(|f| f.name().as_str()).collect()
    }

    #[test]
    fn keeps_reorders_and_renames() {
        let s = select(&[("amount", "total"), ("id", "id")]);
        let out = s.apply(input()).unwrap().unwrap();
        assert_eq!(names(out.schema_ref()), vec!["total", "id"]);
        assert_eq!(out.num_rows(), 3);
        let total = out.column(0).as_any().downcast_ref::<Int64Array>().unwrap();
        assert_eq!(total.value(1), 200);
        assert!(total.is_null(2));
        // Shares the input's arrays instead of copying them.
        let batch = input();
        let out = s.apply(batch.clone()).unwrap().unwrap();
        assert!(Arc::ptr_eq(out.column(1), batch.column(0)));
    }

    #[test]
    fn output_schema_matches_the_batches() {
        let s = select(&[("name", "customer"), ("id", "id")]);
        let batch = input();
        let planned = s.output_schema(batch.schema_ref()).unwrap();
        let out = s.apply(batch).unwrap().unwrap();
        assert_eq!(out.schema(), planned);
    }

    #[test]
    fn keeps_types_nullability_and_metadata() {
        let s = select(&[("name", "customer"), ("id", "key")]);
        let schema = s.output_schema(input().schema_ref()).unwrap();
        let customer = schema.field(0);
        assert_eq!(customer.data_type(), &DataType::Utf8);
        assert!(customer.is_nullable());
        assert_eq!(customer.metadata().get("k").map(String::as_str), Some("v"));
        assert!(!schema.field(1).is_nullable());
        assert_eq!(
            schema.metadata().get("table").map(String::as_str),
            Some("orders")
        );
    }

    #[test]
    fn same_column_twice_under_different_names() {
        let s = select(&[("id", "a"), ("id", "b")]);
        let out = s.apply(input()).unwrap().unwrap();
        assert_eq!(names(out.schema_ref()), vec!["a", "b"]);
    }

    #[test]
    fn rejects_unknown_column() {
        let err = select(&[("missing", "x")])
            .output_schema(input().schema_ref())
            .unwrap_err()
            .to_string();
        assert!(err.contains("unknown column 'missing'"), "{err}");
        assert!(err.contains("id, name, amount"), "{err}");
    }

    #[test]
    fn rejects_duplicate_output_names() {
        let err = select(&[("id", "x"), ("amount", "x")])
            .output_schema(input().schema_ref())
            .unwrap_err()
            .to_string();
        assert!(err.contains("duplicate output column 'x'"), "{err}");
    }

    #[test]
    fn rejects_empty_selection() {
        assert!(select(&[]).output_schema(input().schema_ref()).is_err());
    }

    #[test]
    fn empty_batch_keeps_its_schema() {
        let batch = input().slice(0, 0);
        let out = select(&[("id", "id")]).apply(batch).unwrap().unwrap();
        assert_eq!(out.num_rows(), 0);
        assert_eq!(names(out.schema_ref()), vec!["id"]);
    }
}
