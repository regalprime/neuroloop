use async_trait::async_trait;

use super::BoxError;

/// Cho `/health/ready` biết hệ thống phía sau (database) còn dùng được không.
#[async_trait]
pub trait ReadinessCheck: Send + Sync {
    async fn check(&self) -> Result<(), BoxError>;
}
