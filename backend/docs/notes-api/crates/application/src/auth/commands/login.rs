use std::sync::Arc;

use domain::user::{Email, Password};

use super::TokenPair;
use crate::{
    auth::limits::{REFRESH_TOKEN_TTL, check_login, login_key},
    common::AppError,
    ports::{
        AccessTokenService, Clock, PasswordHasher, RateLimiter, SecretService, SessionRepository,
        StoredSecret, UserRepository,
    },
};

pub struct LoginInput {
    pub email: String,
    pub password: String,
}

#[derive(Clone)]
pub struct LoginUseCase {
    pub users: Arc<dyn UserRepository>,
    pub sessions: Arc<dyn SessionRepository>,
    pub hasher: Arc<dyn PasswordHasher>,
    pub access_tokens: Arc<dyn AccessTokenService>,
    pub secrets: Arc<dyn SecretService>,
    pub limiter: Arc<dyn RateLimiter>,
    pub clock: Arc<dyn Clock>,
}

impl LoginUseCase {
    pub async fn execute(&self, input: LoginInput) -> Result<TokenPair, AppError> {
        let email = Email::parse(&input.email).map_err(|_| AppError::InvalidCredentials)?;
        let password = Password::from_login(input.password);
        let now = self.clock.now();
        check_login(&*self.limiter, &email, now).await?;

        let Some(user) = self.users.find_by_email(&email).await? else {
            // Vẫn băm một lần cho tốn thời gian tương đương. Nếu trả lời ngay lập tức,
            // kẻ xấu đo thời gian là đoán được email nào đã đăng ký.
            self.hasher
                .hash(password)
                .await
                .map_err(AppError::Internal)?;
            return Err(AppError::InvalidCredentials);
        };

        let matches = self
            .hasher
            .verify(password, user.password_hash.clone())
            .await
            .map_err(AppError::Internal)?;
        if !matches {
            return Err(AppError::InvalidCredentials);
        }
        // Chỉ báo "chưa xác nhận" sau khi đúng mật khẩu, để người lạ không dò được.
        if !user.is_verified() {
            return Err(AppError::EmailNotVerified);
        }

        let refresh = self.secrets.generate().map_err(AppError::Internal)?;
        self.sessions
            .create(
                user.id,
                StoredSecret {
                    hash: refresh.hash,
                    expires_at: now + REFRESH_TOKEN_TTL,
                },
            )
            .await?;
        self.limiter.clear(&login_key(&email)).await?;

        Ok(TokenPair {
            access: self
                .access_tokens
                .issue(user.id)
                .map_err(AppError::Internal)?,
            refresh_token: refresh.raw,
        })
    }
}

#[cfg(test)]
mod tests {
    use chrono::TimeDelta;

    use super::*;
    use crate::test_support::{
        FakeAccessTokens, FakeClock, FakePasswordHasher, FakeRateLimiter, FakeSecrets,
        FakeSessions, FakeUserRepository,
    };

    struct Setup {
        login: LoginUseCase,
        hasher: Arc<FakePasswordHasher>,
        clock: Arc<FakeClock>,
    }

    fn setup() -> Setup {
        let users = Arc::new(FakeUserRepository::default());
        users.add("an@example.com", "dung", true);
        users.add("moi@example.com", "dung", false);
        let hasher = Arc::new(FakePasswordHasher::default());
        let clock = Arc::new(FakeClock::default());
        Setup {
            login: LoginUseCase {
                users,
                sessions: Arc::new(FakeSessions),
                hasher: hasher.clone(),
                access_tokens: Arc::new(FakeAccessTokens),
                secrets: Arc::new(FakeSecrets),
                limiter: Arc::new(FakeRateLimiter::default()),
                clock: clock.clone(),
            },
            hasher,
            clock,
        }
    }

    async fn attempt(setup: &Setup, email: &str, password: &str) -> Result<TokenPair, AppError> {
        setup
            .login
            .execute(LoginInput {
                email: email.into(),
                password: password.into(),
            })
            .await
    }

    #[tokio::test]
    async fn wrong_password_and_unknown_email_cost_the_same_work() {
        for (email, password) in [("an@example.com", "sai"), ("la@example.com", "dung")] {
            let s = setup();
            let result = attempt(&s, email, password).await;
            assert!(matches!(result, Err(AppError::InvalidCredentials)));
            assert_eq!(s.hasher.calls(), 1, "{email}");
        }
    }

    #[tokio::test]
    async fn unverified_is_only_revealed_to_who_knows_the_password() {
        let s = setup();
        assert!(matches!(
            attempt(&s, "moi@example.com", "sai").await,
            Err(AppError::InvalidCredentials)
        ));
        assert!(matches!(
            attempt(&s, "moi@example.com", "dung").await,
            Err(AppError::EmailNotVerified)
        ));
    }

    #[tokio::test]
    async fn sixth_wrong_attempt_is_blocked_until_the_window_ends() {
        let s = setup();
        for _ in 0..5 {
            assert!(matches!(
                attempt(&s, "an@example.com", "sai").await,
                Err(AppError::InvalidCredentials)
            ));
        }
        // Đúng mật khẩu cũng bị chặn, nếu không kẻ xấu vẫn thử tiếp được.
        assert!(matches!(
            attempt(&s, "an@example.com", "dung").await,
            Err(AppError::TooManyRequests { retry_after }) if retry_after == TimeDelta::minutes(15)
        ));

        s.clock.advance(TimeDelta::minutes(15));
        assert!(attempt(&s, "an@example.com", "dung").await.is_ok());
    }

    #[tokio::test]
    async fn successful_login_resets_the_counter() {
        let s = setup();
        for _ in 0..3 {
            for _ in 0..4 {
                let _ = attempt(&s, "an@example.com", "sai").await;
            }
            assert!(attempt(&s, "an@example.com", "dung").await.is_ok());
        }
    }
}
