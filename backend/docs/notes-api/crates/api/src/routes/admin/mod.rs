//! Đường dẫn chỉ dành cho admin. Việc kiểm tra quyền nằm trong use case, không nằm ở đây,
//! nên không thể quên khi thêm đường dẫn mới gọi cùng use case.

mod dto;
mod handlers;

use axum::{
    Router,
    routing::{get, patch},
};

use crate::state::AppState;

pub fn routes() -> Router<AppState> {
    Router::new()
        .route("/admin/users", get(handlers::list_users))
        .route("/admin/users/{id}/role", patch(handlers::change_role))
}
