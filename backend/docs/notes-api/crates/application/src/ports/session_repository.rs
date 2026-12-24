use async_trait::async_trait;
use chrono::{DateTime, TimeDelta, Utc};
use domain::user::UserId;

use super::{RepositoryError, SecretHash};

/// Bản băm kèm hạn dùng, đủ để lưu vào database.
#[derive(Clone, Copy)]
pub struct StoredSecret {
    pub hash: SecretHash,
    pub expires_at: DateTime<Utc>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RefreshOutcome {
    /// Token cũ đã đổi lấy token mới.
    Rotated(UserId),
    /// Token không tồn tại, hết hạn, hoặc phiên đã bị đăng xuất.
    Invalid,
    /// Token đã đổi từ lâu mà nay lại xuất hiện: có thể đã bị đánh cắp. Cả phiên bị hủy.
    ReuseDetected(UserId),
}

/// Một phiên là một lần đăng nhập trên một thiết bị.
#[async_trait]
pub trait SessionRepository: Send + Sync {
    async fn create(
        &self,
        user_id: UserId,
        refresh_token: StoredSecret,
    ) -> Result<(), RepositoryError>;

    /// Đổi refresh token cũ lấy token mới, trong một transaction.
    ///
    /// Trong khoảng `grace` sau lần đổi đầu, token cũ vẫn đổi được thêm lần nữa: mạng di động
    /// hay rớt đúng lúc nhận response, app buộc phải gửi lại token cũ.
    async fn rotate(
        &self,
        old: SecretHash,
        new: StoredSecret,
        grace: TimeDelta,
        now: DateTime<Utc>,
    ) -> Result<RefreshOutcome, RepositoryError>;

    /// Đăng xuất phiên chứa token này. Token lạ thì bỏ qua.
    async fn revoke(&self, token: SecretHash) -> Result<(), RepositoryError>;
}
