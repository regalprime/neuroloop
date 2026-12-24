use async_trait::async_trait;
use chrono::{DateTime, TimeDelta, Utc};

use super::RepositoryError;

/// Tối đa `max` lần trong mỗi khoảng `window`.
#[derive(Debug, Clone, Copy)]
pub struct RateLimit {
    pub max: u32,
    pub window: TimeDelta,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RateDecision {
    Allowed,
    Blocked { until: DateTime<Utc> },
}

#[async_trait]
pub trait RateLimiter: Send + Sync {
    /// Ghi nhận một lần thử rồi cho biết có được làm tiếp không.
    async fn hit(
        &self,
        key: &str,
        limit: RateLimit,
        now: DateTime<Utc>,
    ) -> Result<RateDecision, RepositoryError>;

    async fn clear(&self, key: &str) -> Result<(), RepositoryError>;
}
