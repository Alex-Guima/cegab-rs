//! Transforms. Stateless ones implement `etl_core::Transform`; stateful ones
//! (aggregate, join, dedupe) will get their own trait with spilling.

pub mod filter;
pub mod mask;
pub mod predicate;
pub mod select;
