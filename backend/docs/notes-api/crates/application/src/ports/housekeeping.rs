use async_trait::async_trait;
use chrono::{DateTime, Utc};

use super::RepositoryError;

/// Dọn dữ liệu hết hạn: token cũ, phiên cũ, bộ đếm cũ.
#[async_trait]
pub trait Housekeeping: Send + Sync {
    /// Trả về số dòng đã xóa.
    async fn delete_expired(&self, now: DateTime<Utc>) -> Result<u64, RepositoryError>;
}
