//! Extractor riêng của dự án.
//!
//! `Json`, `Query`, `Path` có sẵn của axum trả lỗi dạng chữ thường. Bọc lại để app
//! luôn nhận lỗi ở một định dạng JSON duy nhất.

mod api_json;
mod api_path;
mod api_query;
mod current_user;

pub use api_json::ApiJson;
pub use api_path::ApiPath;
pub use api_query::ApiQuery;
pub use current_user::CurrentUser;
