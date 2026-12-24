use application::common::AppError;
use axum::{
    Json,
    http::{
        HeaderValue, StatusCode,
        header::{RETRY_AFTER, WWW_AUTHENTICATE},
    },
    response::{IntoResponse, Response},
};
use domain::ValidationError;
use serde::Serialize;

/// Định dạng lỗi chung của cả API. App dựa vào `code` để xử lý, `message` để hiển thị.
#[derive(Debug, Serialize)]
pub struct ApiError {
    #[serde(skip)]
    status: StatusCode,
    code: &'static str,
    message: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    field: Option<&'static str>,
    #[serde(skip)]
    retry_after_secs: Option<i64>,
}

impl ApiError {
    pub fn new(status: StatusCode, code: &'static str, message: impl Into<String>) -> Self {
        Self {
            status,
            code,
            message: message.into(),
            field: None,
            retry_after_secs: None,
        }
    }

    /// Request sai từ khâu đọc: JSON hỏng, thiếu field, id không phải UUID...
    pub fn invalid_request(status: StatusCode, detail: String) -> Self {
        Self::new(status, "invalid_request", detail)
    }

    pub fn internal() -> Self {
        Self::new(
            StatusCode::INTERNAL_SERVER_ERROR,
            "internal",
            "lỗi hệ thống",
        )
    }
}

/// Nơi DUY NHẤT quyết định lỗi nghiệp vụ nào ứng với mã HTTP nào.
impl From<AppError> for ApiError {
    fn from(error: AppError) -> Self {
        let message = error.to_string();
        match error {
            AppError::Validation(e) => e.into(),
            AppError::NoteNotFound => Self::new(StatusCode::NOT_FOUND, "note_not_found", message),
            AppError::UserNotFound => Self::new(StatusCode::NOT_FOUND, "user_not_found", message),
            AppError::Unauthenticated => {
                Self::new(StatusCode::UNAUTHORIZED, "unauthenticated", message)
            }
            AppError::InvalidCredentials => {
                Self::new(StatusCode::UNAUTHORIZED, "invalid_credentials", message)
            }
            AppError::InvalidRefreshToken => {
                Self::new(StatusCode::UNAUTHORIZED, "invalid_refresh_token", message)
            }
            AppError::Forbidden => Self::new(StatusCode::FORBIDDEN, "forbidden", message),
            AppError::EmailNotVerified => {
                Self::new(StatusCode::FORBIDDEN, "email_not_verified", message)
            }
            AppError::InvalidEmailToken => {
                Self::new(StatusCode::BAD_REQUEST, "invalid_email_token", message)
            }
            AppError::TooManyRequests { retry_after } => Self {
                retry_after_secs: Some(retry_after.num_seconds() + 1),
                ..Self::new(StatusCode::TOO_MANY_REQUESTS, "too_many_requests", message)
            },
            AppError::Internal(cause) => {
                // Chi tiết chỉ vào log. Client chỉ thấy "lỗi hệ thống".
                tracing::error!(error = ?cause, "lỗi không mong đợi");
                Self::internal()
            }
        }
    }
}

impl From<ValidationError> for ApiError {
    fn from(error: ValidationError) -> Self {
        Self {
            field: Some(error.field),
            ..Self::new(
                StatusCode::UNPROCESSABLE_ENTITY,
                "validation_failed",
                error.message,
            )
        }
    }
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let needs_login = self.code == "unauthenticated";
        let retry_after = self.retry_after_secs;
        let mut response = (self.status, Json(self)).into_response();
        let headers = response.headers_mut();
        if needs_login {
            headers.insert(WWW_AUTHENTICATE, HeaderValue::from_static("Bearer"));
        }
        if let Some(secs) = retry_after {
            headers.insert(RETRY_AFTER, HeaderValue::from(secs));
        }
        response
    }
}
