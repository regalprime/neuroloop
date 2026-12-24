use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::user::Email;
use uuid::Uuid;

use super::RepositoryError;

// Cố ý không derive Debug: nội dung chứa mã bí mật.
#[derive(Clone)]
pub struct OutgoingEmail {
    pub to: Email,
    pub subject: String,
    pub body: String,
}

#[derive(Clone)]
pub struct QueuedEmail {
    pub id: Uuid,
    pub email: OutgoingEmail,
    /// Lần gửi này là lần thứ mấy, bắt đầu từ 1.
    pub attempt: u32,
}

/// Hàng đợi email nằm trong database (transactional outbox).
///
/// API chỉ ghi email vào bảng, cùng transaction với dữ liệu. `worker` gửi sau. Nhờ vậy
/// máy chủ mail hỏng cũng không làm hỏng việc đăng ký, và không có email nào bị mất.
#[async_trait]
pub trait EmailOutbox: Send + Sync {
    async fn enqueue(&self, email: OutgoingEmail) -> Result<(), RepositoryError>;

    /// Nhận tối đa `limit` email đến hạn. Email đã nhận được giữ riêng tới `lease_until`,
    /// nên nhiều worker chạy song song không gửi trùng. Worker chết giữa chừng thì quá hạn
    /// giữ, email tự quay lại hàng đợi.
    async fn claim(
        &self,
        limit: u32,
        now: DateTime<Utc>,
        lease_until: DateTime<Utc>,
    ) -> Result<Vec<QueuedEmail>, RepositoryError>;

    async fn mark_sent(&self, id: Uuid) -> Result<(), RepositoryError>;

    async fn retry_at(&self, id: Uuid, at: DateTime<Utc>) -> Result<(), RepositoryError>;

    /// Thử đủ số lần mà vẫn hỏng.
    async fn give_up(&self, id: Uuid, now: DateTime<Utc>) -> Result<(), RepositoryError>;
}
