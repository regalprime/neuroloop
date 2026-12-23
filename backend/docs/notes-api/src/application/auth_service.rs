use std::sync::Arc;

use super::{
    error::AppError,
    ports::{AccessToken, PasswordHasher, TokenService},
};
use crate::domain::{
    repository::{RepositoryError, UserRepository},
    user::{Email, Password, User, UserId},
};

#[derive(Clone)]
pub struct AuthService {
    users: Arc<dyn UserRepository>,
    hasher: Arc<dyn PasswordHasher>,
    tokens: Arc<dyn TokenService>,
}

impl AuthService {
    pub fn new(
        users: Arc<dyn UserRepository>,
        hasher: Arc<dyn PasswordHasher>,
        tokens: Arc<dyn TokenService>,
    ) -> Self {
        Self {
            users,
            hasher,
            tokens,
        }
    }

    pub async fn register(&self, email: &str, password: String) -> Result<User, AppError> {
        let email = Email::parse(email)?;
        let password = Password::parse_new(password)?;
        let hash = self
            .hasher
            .hash(password)
            .await
            .map_err(AppError::Internal)?;

        // Không SELECT kiểm tra trước: hai người đăng ký cùng lúc vẫn lọt qua được.
        // Để ràng buộc UNIQUE của database quyết định mới chắc chắn.
        self.users
            .create(email, hash)
            .await
            .map_err(|error| match error {
                RepositoryError::AlreadyExists => AppError::EmailTaken,
                other => other.into(),
            })
    }

    pub async fn login(&self, email: &str, password: String) -> Result<AccessToken, AppError> {
        let email = Email::parse(email).map_err(|_| AppError::InvalidCredentials)?;
        let password = Password::from_login(password);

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
            .verify(password, user.password_hash)
            .await
            .map_err(AppError::Internal)?;
        if !matches {
            return Err(AppError::InvalidCredentials);
        }
        self.tokens.issue(user.id).map_err(AppError::Internal)
    }

    /// Đổi token trong header thành id người dùng.
    pub fn authenticate(&self, token: &str) -> Result<UserId, AppError> {
        self.tokens.verify(token).ok_or(AppError::Unauthorized)
    }

    pub async fn current_user(&self, id: UserId) -> Result<User, AppError> {
        // Token còn hạn nhưng tài khoản đã bị xóa thì coi như chưa đăng nhập.
        self.users
            .find_by_id(id)
            .await?
            .ok_or(AppError::Unauthorized)
    }
}
