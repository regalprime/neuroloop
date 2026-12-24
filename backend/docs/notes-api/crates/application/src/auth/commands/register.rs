use std::sync::Arc;

use domain::user::{Email, Password};

use crate::{
    auth::{
        emails::{AppLinks, already_registered},
        limits::{VERIFY_EMAIL_TTL, check_email},
    },
    common::AppError,
    ports::{
        Clock, EmailOutbox, EmailTokenPurpose, NewEmailToken, PasswordHasher, RateLimiter,
        RegisterOutcome, SecretService, StoredSecret, UserRepository,
    },
};

pub struct RegisterInput {
    pub email: String,
    pub password: String,
}

#[derive(Clone)]
pub struct RegisterUseCase {
    pub users: Arc<dyn UserRepository>,
    pub outbox: Arc<dyn EmailOutbox>,
    pub hasher: Arc<dyn PasswordHasher>,
    pub secrets: Arc<dyn SecretService>,
    pub limiter: Arc<dyn RateLimiter>,
    pub clock: Arc<dyn Clock>,
    pub links: AppLinks,
}

impl RegisterUseCase {
    /// Luôn thành công như nhau dù email đã có tài khoản hay chưa. Nếu báo "email đã tồn tại",
    /// ai cũng dò được người khác có dùng app không. Chủ email được báo riêng qua thư.
    pub async fn execute(&self, input: RegisterInput) -> Result<(), AppError> {
        let email = Email::parse(&input.email)?;
        let password = Password::parse_new(input.password)?;
        let now = self.clock.now();
        check_email(&*self.limiter, &email, now).await?;

        let hash = self
            .hasher
            .hash(password)
            .await
            .map_err(AppError::Internal)?;
        let secret = self.secrets.generate().map_err(AppError::Internal)?;
        let token = NewEmailToken {
            purpose: EmailTokenPurpose::VerifyEmail,
            message: self.links.verify_email(&email, &secret),
            secret: StoredSecret {
                hash: secret.hash,
                expires_at: now + VERIFY_EMAIL_TTL,
            },
        };

        match self.users.register(email.clone(), hash, token).await? {
            RegisterOutcome::Registered => {}
            RegisterOutcome::AlreadyVerified => {
                self.outbox.enqueue(already_registered(&email)).await?;
            }
        }
        Ok(())
    }
}
