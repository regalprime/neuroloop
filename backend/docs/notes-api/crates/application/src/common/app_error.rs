use chrono::TimeDelta;
use domain::ValidationError;

use crate::ports::{BoxError, RepositoryError};

/// Mọi cách một use case có thể thất bại. Crate `api` đổi chúng thành mã HTTP.
#[derive(Debug, thiserror::Error)]
pub enum AppError {
    #[error(transparent)]
    Validation(#[from] ValidationError),
    #[error("không tìm thấy ghi chú")]
    NoteNotFound,
    #[error("không tìm thấy người dùng")]
    UserNotFound,

    #[error("cần đăng nhập")]
    Unauthenticated,
    #[error("bạn không có quyền làm việc này")]
    Forbidden,
    #[error("email hoặc mật khẩu không đúng")]
    InvalidCredentials,
    #[error("hãy xác nhận email trước khi đăng nhập")]
    EmailNotVerified,
    #[error("phiên đăng nhập đã hết hạn")]
    InvalidRefreshToken,
    /// Mã trong email xác nhận hoặc đặt lại mật khẩu.
    #[error("liên kết không đúng hoặc đã hết hạn")]
    InvalidEmailToken,
    #[error("bạn thử quá nhiều lần, hãy đợi một lát")]
    TooManyRequests { retry_after: TimeDelta },

    #[error("lỗi hệ thống")]
    Internal(#[source] BoxError),
}

impl From<RepositoryError> for AppError {
    fn from(error: RepositoryError) -> Self {
        Self::Internal(Box::new(error))
    }
}
