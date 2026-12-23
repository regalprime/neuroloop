use super::ports::BoxError;
use crate::domain::{error::ValidationError, repository::RepositoryError};

/// Mọi cách một use case có thể thất bại. Tầng `http` đổi chúng thành mã trạng thái.
#[derive(Debug, thiserror::Error)]
pub enum AppError {
    #[error(transparent)]
    Validation(#[from] ValidationError),
    #[error("không tìm thấy ghi chú")]
    NoteNotFound,
    #[error("email đã được đăng ký")]
    EmailTaken,
    #[error("email hoặc mật khẩu không đúng")]
    InvalidCredentials,
    #[error("cần đăng nhập")]
    Unauthorized,
    #[error("lỗi hệ thống")]
    Internal(#[source] BoxError),
}

impl From<RepositoryError> for AppError {
    fn from(error: RepositoryError) -> Self {
        // Use case nào hiểu `AlreadyExists` thì tự xử lý trước. Lọt tới đây là ngoài dự kiến.
        Self::Internal(error.into())
    }
}
