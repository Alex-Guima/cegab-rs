//! Filter rows by a predicate such as `amount > 100`.
//!
//! The predicate language is described in [`crate::predicate`]. It is parsed and bound
//! to the input schema in [`Transform::output_schema`], so syntax errors, unknown
//! columns and bad literals fail before any data moves.

use std::sync::{Arc, RwLock};

use etl_core::arrow::compute::filter_record_batch;
use etl_core::{EtlError, RecordBatch, Result, SchemaRef, Transform};

use crate::predicate::{self, Bound};

pub struct Filter {
    pub predicate: String,
    bound: RwLock<Option<Arc<Bound>>>,
}

impl Filter {
    pub fn new(predicate: impl Into<String>) -> Self {
        Self {
            predicate: predicate.into(),
            bound: RwLock::new(None),
        }
    }
}

impl std::fmt::Debug for Filter {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("Filter")
            .field("predicate", &self.predicate)
            .finish()
    }
}

impl Transform for Filter {
    fn name(&self) -> &str {
        "filter"
    }

    fn output_schema(&self, input: &SchemaRef) -> Result<SchemaRef> {
        let expr = predicate::parse(&self.predicate)?;
        let bound = predicate::bind(&expr, input)?;
        *self.bound.write().unwrap() = Some(Arc::new(bound));
        Ok(input.clone())
    }

    fn apply(&self, batch: RecordBatch) -> Result<Option<RecordBatch>> {
        if batch.num_rows() == 0 {
            return Ok(None);
        }
        let bound = self.bound.read().unwrap().clone().ok_or_else(|| {
            EtlError::transform("filter", "output_schema não foi chamado antes de apply")
        })?;
        let mask = predicate::evaluate(&bound, &batch)?;
        // `filter_record_batch` drops rows whose mask entry is null (unknown), as SQL does.
        let out = filter_record_batch(&batch, &mask)?;
        Ok((out.num_rows() > 0).then_some(out))
    }
}

#[cfg(test)]
mod tests {
    use std::sync::Arc;

    use etl_core::arrow::array::{Array, Decimal128Array, Int64Array};
    use etl_core::arrow::datatypes::{DataType, Field, Schema};

    use super::*;

    fn input() -> (SchemaRef, RecordBatch) {
        let schema = Arc::new(Schema::new(vec![
            Field::new("id", DataType::Int64, false),
            Field::new("amount", DataType::Decimal128(12, 2), true),
        ]));
        let batch = RecordBatch::try_new(
            schema.clone(),
            vec![
                Arc::new(Int64Array::from(vec![1, 2, 3])),
                Arc::new(
                    Decimal128Array::from(vec![Some(5000), Some(15000), None])
                        .with_precision_and_scale(12, 2)
                        .unwrap(),
                ),
            ],
        )
        .unwrap();
        (schema, batch)
    }

    #[test]
    fn keeps_matching_rows_and_drops_nulls() {
        let (schema, batch) = input();
        let f = Filter::new("amount > 100");
        assert_eq!(f.output_schema(&schema).unwrap(), schema);
        let out = f.apply(batch).unwrap().unwrap();
        let ids = out.column(0).as_any().downcast_ref::<Int64Array>().unwrap();
        assert_eq!(ids.values(), &[2]);
    }

    #[test]
    fn nothing_left_is_none() {
        let (schema, batch) = input();
        let f = Filter::new("amount > 1000");
        f.output_schema(&schema).unwrap();
        assert!(f.apply(batch).unwrap().is_none());
    }

    #[test]
    fn empty_batch_is_none() {
        let (schema, batch) = input();
        let f = Filter::new("amount > 1");
        f.output_schema(&schema).unwrap();
        assert!(f.apply(batch.slice(0, 0)).unwrap().is_none());
    }

    #[test]
    fn configuration_errors_fail_in_output_schema() {
        let (schema, _) = input();
        let msg = Filter::new("valor > 1")
            .output_schema(&schema)
            .unwrap_err()
            .to_string();
        assert!(
            msg.contains("transform 'filter'") && msg.contains("valor"),
            "{msg}"
        );
        assert!(Filter::new("amount >> 1").output_schema(&schema).is_err());
    }

    #[test]
    fn apply_before_output_schema_is_an_error() {
        let (_, batch) = input();
        assert!(Filter::new("amount > 1").apply(batch).is_err());
    }

    #[test]
    fn null_rows_pass_is_null() {
        let (schema, batch) = input();
        let f = Filter::new("amount IS NULL");
        f.output_schema(&schema).unwrap();
        let out = f.apply(batch).unwrap().unwrap();
        assert_eq!(out.num_rows(), 1);
        assert!(out.column(1).is_null(0));
    }
}
