//! Những việc kỹ thuật mà use case cần nhờ bên ngoài làm giúp.

use async_trait::async_trait;

use crate::domain::user::{Password, PasswordHash, UserId};

pub type BoxError = Box<dyn std::error::Error + Send + Sync>;

#[async_trait]
pub trait PasswordHasher: Send + Sync {
    async fn hash(&self, password: Password) -> Result<PasswordHash, BoxError>;
    async fn verify(&self, password: Password, hash: PasswordHash) -> Result<bool, BoxError>;
}

#[derive(Debug)]
pub struct AccessToken {
    pub value: String,
    pub expires_in_secs: u64,
}

pub trait TokenService: Send + Sync {
    fn issue(&self, user_id: UserId) -> Result<AccessToken, BoxError>;
    /// `None` nếu token giả, bị sửa hoặc hết hạn.
    fn verify(&self, token: &str) -> Option<UserId>;
}

/// Cho `/health/ready` biết các hệ thống phía sau (database) còn dùng được không.
#[async_trait]
pub trait ReadinessCheck: Send + Sync {
    async fn check(&self) -> Result<(), BoxError>;
}
