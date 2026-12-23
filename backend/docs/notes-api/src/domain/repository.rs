//! Các "hợp đồng" lưu trữ. Domain chỉ nói cần gì, tầng `infra` quyết định làm thế nào.
//! Giống `abstract class NoteRepository` trong `domain/repositories` bên Flutter.

use async_trait::async_trait;

use super::{
    note::{NewNote, Note, NoteChanges, NoteId, NoteQuery},
    user::{Email, PasswordHash, User, UserId},
};

#[derive(Debug, thiserror::Error)]
pub enum RepositoryError {
    /// Vi phạm ràng buộc "không được trùng".
    #[error("dữ liệu đã tồn tại")]
    AlreadyExists,
    /// Mất kết nối, SQL sai... Giữ lỗi gốc để ghi log, không gửi cho client.
    #[error("lỗi lưu trữ")]
    Unexpected(#[source] Box<dyn std::error::Error + Send + Sync>),
}

/// Mọi hàm đọc, sửa, xóa đều bắt buộc có `owner_id`,
/// nên không thể vô tình đụng vào ghi chú của người khác.
///
/// "Không thấy" là kết quả bình thường (`None`, `false`), không phải lỗi.
#[async_trait]
pub trait NoteRepository: Send + Sync {
    async fn create(&self, note: NewNote) -> Result<Note, RepositoryError>;

    /// Mới nhất trước, tối đa `query.limit` ghi chú.
    async fn list(&self, query: NoteQuery) -> Result<Vec<Note>, RepositoryError>;

    async fn find(&self, owner_id: UserId, id: NoteId) -> Result<Option<Note>, RepositoryError>;

    async fn update(
        &self,
        owner_id: UserId,
        id: NoteId,
        changes: NoteChanges,
    ) -> Result<Option<Note>, RepositoryError>;

    /// `true` nếu đã xóa.
    async fn delete(&self, owner_id: UserId, id: NoteId) -> Result<bool, RepositoryError>;
}

#[async_trait]
pub trait UserRepository: Send + Sync {
    /// Trả `AlreadyExists` nếu email đã được đăng ký.
    async fn create(
        &self,
        email: Email,
        password_hash: PasswordHash,
    ) -> Result<User, RepositoryError>;

    async fn find_by_email(&self, email: &Email) -> Result<Option<User>, RepositoryError>;

    async fn find_by_id(&self, id: UserId) -> Result<Option<User>, RepositoryError>;
}
