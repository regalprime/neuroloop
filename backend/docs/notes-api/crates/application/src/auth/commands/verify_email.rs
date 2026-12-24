use std::sync::Arc;

use crate::{
    common::AppError,
    ports::{Clock, SecretService, UserRepository},
};

#[derive(Clone)]
pub struct VerifyEmailUseCase {
    pub users: Arc<dyn UserRepository>,
    pub secrets: Arc<dyn SecretService>,
    pub clock: Arc<dyn Clock>,
}

impl VerifyEmailUseCase {
    pub async fn execute(&self, token: &str) -> Result<(), AppError> {
        let hash = self.secrets.hash(token);
        if self.users.verify_email(hash, self.clock.now()).await? {
            Ok(())
        } else {
            Err(AppError::InvalidEmailToken)
        }
    }
}
