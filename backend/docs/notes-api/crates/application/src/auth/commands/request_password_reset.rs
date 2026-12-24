use std::sync::Arc;

use domain::user::Email;

use crate::{
    auth::{
        emails::AppLinks,
        limits::{RESET_PASSWORD_TTL, check_email},
    },
    common::AppError,
    ports::{
        Clock, EmailTokenPurpose, NewEmailToken, RateLimiter, SecretService, StoredSecret,
        UserRepository,
    },
};

#[derive(Clone)]
pub struct RequestPasswordResetUseCase {
    pub users: Arc<dyn UserRepository>,
    pub secrets: Arc<dyn SecretService>,
    pub limiter: Arc<dyn RateLimiter>,
    pub clock: Arc<dyn Clock>,
    pub links: AppLinks,
}

impl RequestPasswordResetUseCase {
    /// Im lặng bỏ qua email lạ, để không lộ email nào có tài khoản.
    pub async fn execute(&self, email: &str) -> Result<(), AppError> {
        let email = Email::parse(email)?;
        let now = self.clock.now();
        check_email(&*self.limiter, &email, now).await?;

        let Some(user) = self.users.find_by_email(&email).await? else {
            return Ok(());
        };

        let secret = self.secrets.generate().map_err(AppError::Internal)?;
        self.users
            .replace_email_token(
                user.id,
                NewEmailToken {
                    purpose: EmailTokenPurpose::ResetPassword,
                    message: self.links.reset_password(&email, &secret),
                    secret: StoredSecret {
                        hash: secret.hash,
                        expires_at: now + RESET_PASSWORD_TTL,
                    },
                },
            )
            .await?;
        Ok(())
    }
}
