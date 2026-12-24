use axum::{Router, extract::State, http::StatusCode, routing::get};

use crate::{error::ApiError, state::AppState};

pub fn routes() -> Router<AppState> {
    Router::new()
        .route("/health/live", get(live))
        .route("/health/ready", get(ready))
}

/// Tiến trình còn chạy. Hỏng thì nền tảng sẽ khởi động lại server.
async fn live() -> StatusCode {
    StatusCode::OK
}

/// Phục vụ được request, tức là database còn trả lời. Hỏng thì tạm ngừng nhận khách.
async fn ready(State(state): State<AppState>) -> Result<StatusCode, ApiError> {
    state.readiness.check().await.map_err(|error| {
        tracing::warn!(?error, "database không trả lời");
        ApiError::new(
            StatusCode::SERVICE_UNAVAILABLE,
            "not_ready",
            "hệ thống chưa sẵn sàng",
        )
    })?;
    Ok(StatusCode::OK)
}
