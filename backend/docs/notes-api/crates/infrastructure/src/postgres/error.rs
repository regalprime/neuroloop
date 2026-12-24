use application::ports::RepositoryError;

/// Đổi lỗi của SQLx thành lỗi mà use case hiểu.
pub fn db_error(error: sqlx::Error) -> RepositoryError {
    RepositoryError(Box::new(error))
}
