use axum::{Router, http::StatusCode};

use crate::{
    error::ApiError,
    middleware,
    routes::{admin, auth, health, notes},
    state::AppState,
};

pub fn build(state: AppState) -> Router {
    // Có /v1 để sau này đổi định dạng thì mở /v2, app bản cũ trên máy người dùng vẫn chạy.
    let v1 = Router::new()
        .merge(auth::routes())
        .merge(notes::routes())
        .merge(admin::routes());

    let router = Router::new()
        .nest("/api/v1", v1)
        .merge(health::routes())
        .fallback(route_not_found)
        .method_not_allowed_fallback(method_not_allowed)
        .with_state(state);

    middleware::apply(router)
}

async fn route_not_found() -> ApiError {
    ApiError::new(
        StatusCode::NOT_FOUND,
        "route_not_found",
        "đường dẫn không tồn tại",
    )
}

async fn method_not_allowed() -> ApiError {
    ApiError::new(
        StatusCode::METHOD_NOT_ALLOWED,
        "method_not_allowed",
        "phương thức không được hỗ trợ",
    )
}
