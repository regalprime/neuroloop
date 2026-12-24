use std::sync::Arc;

use domain::user::Password;

use crate::{
    auth::limits::login_key,
    common::AppError,
    ports::{Clock, PasswordHasher, RateLimiter, SecretService, UserRepository},
};

pub struct ResetPasswordInput {
    pub token: String,
    pub password: String,
}

#[derive(Clone)]
pub struct ResetPasswordUseCase {
    pub users: Arc<dyn UserRepository>,
    pub hasher: Arc<dyn PasswordHasher>,
    pub secrets: Arc<dyn SecretService>,
    pub limiter: Arc<dyn RateLimiter>,
    pub clock: Arc<dyn Clock>,
}

impl ResetPasswordUseCase {
    pub async fn execute(&self, input: ResetPasswordInput) -> Result<(), AppError> {
        let password = Password::parse_new(input.password)?;
        let password_hash = self
            .hasher
            .hash(password)
            .await
            .map_err(AppError::Internal)?;

        let email = self
            .users
            .reset_password(
                self.secrets.hash(&input.token),
                password_hash,
                self.clock.now(),
            )
            .await?
            .ok_or(AppError::InvalidEmailToken)?;

        // Vừa chứng minh là chủ email nên được đăng nhập ngay, dù trước đó gõ sai nhiều lần.
        self.limiter.clear(&login_key(&email)).await?;
        Ok(())
    }
}
