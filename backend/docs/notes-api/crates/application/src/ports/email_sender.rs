use async_trait::async_trait;

use super::{BoxError, OutgoingEmail};

#[async_trait]
pub trait EmailSender: Send + Sync {
    async fn send(&self, email: &OutgoingEmail) -> Result<(), BoxError>;
}
