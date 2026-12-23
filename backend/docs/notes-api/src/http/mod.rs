//! Cửa ngoài cùng: đọc request, gọi service, đổi kết quả thành response.

mod auth;
mod error;
mod extract;
mod health;
mod notes;

use std::{any::Any, sync::Arc, time::Duration};

use axum::{
    Router,
    extract::{DefaultBodyLimit, Request},
    http::StatusCode,
    response::Response,
};
use tower_http::{
    catch_panic::CatchPanicLayer,
    request_id::{MakeRequestUuid, PropagateRequestIdLayer, RequestId, SetRequestIdLayer},
    timeout::TimeoutLayer,
    trace::{DefaultOnResponse, TraceLayer},
};
use tracing::{Level, Span};

use crate::application::{
    auth_service::AuthService, note_service::NoteService, ports::ReadinessCheck,
};
use error::ApiError;

/// Dư cho 10000 ký tự nội dung, kể cả khi JSON viết ký tự dạng \uXXXX.
const MAX_BODY_BYTES: usize = 256 * 1024;
const REQUEST_TIMEOUT: Duration = Duration::from_secs(15);

/// Những thứ handler được dùng. Clone rẻ vì bên trong đều là `Arc`.
#[derive(Clone)]
pub struct AppState {
    pub auth: AuthService,
    pub notes: NoteService,
    pub readiness: Arc<dyn ReadinessCheck>,
}

pub fn router(state: AppState) -> Router {
    // Có /v1 để sau này đổi định dạng thì mở /v2, app bản cũ trên máy người dùng vẫn chạy.
    let v1 = Router::new().merge(auth::routes()).merge(notes::routes());

    Router::new()
        .nest("/api/v1", v1)
        .merge(health::routes())
        .fallback(|| async { ApiError::RouteNotFound })
        .method_not_allowed_fallback(|| async { ApiError::MethodNotAllowed })
        .with_state(state)
        // Layer viết SAU nằm NGOÀI hơn: request đi từ dưới lên trên.
        .layer(DefaultBodyLimit::max(MAX_BODY_BYTES))
        .layer(CatchPanicLayer::custom(panic_response))
        .layer(TimeoutLayer::with_status_code(
            StatusCode::REQUEST_TIMEOUT,
            REQUEST_TIMEOUT,
        ))
        .layer(
            TraceLayer::new_for_http()
                .make_span_with(request_span)
                .on_response(DefaultOnResponse::new().level(Level::INFO)),
        )
        // Trả lại x-request-id cho app, để đối chiếu với log khi người dùng báo lỗi.
        .layer(PropagateRequestIdLayer::x_request_id())
        .layer(SetRequestIdLayer::x_request_id(MakeRequestUuid))
}

/// Chỉ ghi path, không ghi query: `?q=...` là nội dung riêng tư của người dùng.
fn request_span(request: &Request) -> Span {
    let request_id = request
        .extensions()
        .get::<RequestId>()
        .and_then(|id| id.header_value().to_str().ok())
        .unwrap_or("-");
    tracing::info_span!(
        "request",
        id = %request_id,
        method = %request.method(),
        path = %request.uri().path(),
    )
}

fn panic_response(_: Box<dyn Any + Send>) -> Response {
    use axum::response::IntoResponse;
    ApiError::Panicked.into_response()
}
