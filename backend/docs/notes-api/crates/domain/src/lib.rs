//! Tầng trong cùng: khái niệm và luật của bài toán.
//!
//! Crate này chỉ phụ thuộc chrono, uuid, thiserror. Không HTTP, không SQL, không JSON, không async.

pub mod note;
pub mod user;
mod validation_error;

pub use validation_error::ValidationError;
