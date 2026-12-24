use std::sync::Arc;

use domain::user::Email;

use crate::{
    auth::{
        emails::AppLinks,
        limits::{VERIFY_EMAIL_TTL, check_email},
    },
    common::AppError,
    ports::{
        Clock, EmailTokenPurpose, NewEmailToken, RateLimiter, SecretService, StoredSecret,
        UserRepository,
    },
};

#[derive(Clone)]
pub struct ResendVerificationUseCase {
    pub users: Arc<dyn UserRepository>,
    pub secrets: Arc<dyn SecretService>,
    pub limiter: Arc<dyn RateLimiter>,
    pub clock: Arc<dyn Clock>,
    pub links: AppLinks,
}

impl ResendVerificationUseCase {
    /// Im lặng bỏ qua email lạ hoặc đã xác nhận, để không lộ email nào có tài khoản.
    pub async fn execute(&self, email: &str) -> Result<(), AppError> {
        let email = Email::parse(email)?;
        let now = self.clock.now();
        check_email(&*self.limiter, &email, now).await?;

        let Some(user) = self
            .users
            .find_by_email(&email)
            .await?
            .filter(|user| !user.is_verified())
        else {
            return Ok(());
        };

        let secret = self.secrets.generate().map_err(AppError::Internal)?;
        self.users
            .replace_email_token(
                user.id,
                NewEmailToken {
                    purpose: EmailTokenPurpose::VerifyEmail,
                    message: self.links.verify_email(&email, &secret),
                    secret: StoredSecret {
                        hash: secret.hash,
                        expires_at: now + VERIFY_EMAIL_TTL,
                    },
                },
            )
            .await?;
        Ok(())
    }
}
