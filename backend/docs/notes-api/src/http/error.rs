use axum::{
    Json,
    http::{HeaderValue, StatusCode, header::WWW_AUTHENTICATE},
    response::{IntoResponse, Response},
};
use serde::Serialize;

use crate::application::error::AppError;

/// Mọi lỗi mà API trả về. Đây là nơi DUY NHẤT quyết định mã trạng thái HTTP.
#[derive(Debug)]
pub enum ApiError {
    App(AppError),
    /// Request sai từ khâu đọc: JSON hỏng, thiếu field, id không phải UUID...
    InvalidRequest {
        status: StatusCode,
        detail: String,
    },
    RouteNotFound,
    MethodNotAllowed,
    NotReady,
    Panicked,
}

impl From<AppError> for ApiError {
    fn from(error: AppError) -> Self {
        Self::App(error)
    }
}

/// Định dạng lỗi chung. App dựa vào `code` để xử lý, `message` để hiển thị.
#[derive(Serialize)]
struct ErrorBody {
    code: &'static str,
    message: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    field: Option<&'static str>,
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let mut field = None;
        let mut unauthorized = false;

        let (status, code, message) = match self {
            Self::App(error) => {
                // Lấy trước vì `match` bên dưới chỉ mượn `error`.
                let message = error.to_string();
                match &error {
                    AppError::Validation(e) => {
                        field = Some(e.field);
                        (
                            StatusCode::UNPROCESSABLE_ENTITY,
                            "validation_failed",
                            e.message.to_owned(),
                        )
                    }
                    AppError::NoteNotFound => (StatusCode::NOT_FOUND, "note_not_found", message),
                    AppError::EmailTaken => (StatusCode::CONFLICT, "email_taken", message),
                    AppError::InvalidCredentials => {
                        (StatusCode::UNAUTHORIZED, "invalid_credentials", message)
                    }
                    AppError::Unauthorized => {
                        unauthorized = true;
                        (StatusCode::UNAUTHORIZED, "unauthorized", message)
                    }
                    AppError::Internal(source) => {
                        // Chi tiết chỉ vào log. Client chỉ thấy "lỗi hệ thống".
                        tracing::error!(error = ?source, "lỗi không mong đợi");
                        (StatusCode::INTERNAL_SERVER_ERROR, "internal", message)
                    }
                }
            }
            Self::InvalidRequest { status, detail } => (status, "invalid_request", detail),
            Self::RouteNotFound => (
                StatusCode::NOT_FOUND,
                "route_not_found",
                "đường dẫn không tồn tại".to_owned(),
            ),
            Self::MethodNotAllowed => (
                StatusCode::METHOD_NOT_ALLOWED,
                "method_not_allowed",
                "phương thức không được hỗ trợ".to_owned(),
            ),
            Self::NotReady => (
                StatusCode::SERVICE_UNAVAILABLE,
                "not_ready",
                "hệ thống chưa sẵn sàng".to_owned(),
            ),
            Self::Panicked => (
                StatusCode::INTERNAL_SERVER_ERROR,
                "internal",
                "lỗi hệ thống".to_owned(),
            ),
        };

        let body = ErrorBody {
            code,
            message,
            field,
        };
        let mut response = (status, Json(body)).into_response();
        if unauthorized {
            response
                .headers_mut()
                .insert(WWW_AUTHENTICATE, HeaderValue::from_static("Bearer"));
        }
        response
    }
}
