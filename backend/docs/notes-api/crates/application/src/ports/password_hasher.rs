use async_trait::async_trait;
use domain::user::{Password, PasswordHash};

use super::BoxError;

#[async_trait]
pub trait PasswordHasher: Send + Sync {
    async fn hash(&self, password: Password) -> Result<PasswordHash, BoxError>;
    async fn verify(&self, password: Password, hash: PasswordHash) -> Result<bool, BoxError>;
}
