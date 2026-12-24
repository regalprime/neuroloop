use std::{sync::Arc, thread::available_parallelism};

use application::ports::{BoxError, PasswordHasher};
use argon2::{
    Argon2,
    password_hash::{Error, PasswordHasher as _, PasswordVerifier, phc},
};
use async_trait::async_trait;
use domain::user::{Password, PasswordHash};
use tokio::{sync::Semaphore, task::spawn_blocking};

/// Argon2 cố tình chậm, mỗi lần băm chiếm một nhân CPU và khoảng 19 MB RAM.
///
/// - Chạy trong `spawn_blocking` để các request khác không bị đứng chờ.
/// - `Semaphore` giới hạn số lần băm cùng lúc bằng số nhân CPU. Không có nó thì vài trăm
///   request đăng nhập dồn dập là đủ làm server hết RAM.
pub struct Argon2PasswordHasher {
    slots: Arc<Semaphore>,
}

impl Default for Argon2PasswordHasher {
    fn default() -> Self {
        let cores = available_parallelism().map_or(1, |n| n.get());
        Self {
            slots: Arc::new(Semaphore::new(cores)),
        }
    }
}

impl Argon2PasswordHasher {
    async fn run<T: Send + 'static>(
        &self,
        work: impl FnOnce() -> Result<T, BoxError> + Send + 'static,
    ) -> Result<T, BoxError> {
        let slot = self.slots.clone().acquire_owned().await?;
        spawn_blocking(move || {
            // Giữ chỗ tới khi băm xong, kể cả khi client đã bỏ đi giữa chừng.
            let _slot = slot;
            work()
        })
        .await?
    }
}

#[async_trait]
impl PasswordHasher for Argon2PasswordHasher {
    async fn hash(&self, password: Password) -> Result<PasswordHash, BoxError> {
        self.run(move || {
            Argon2::default()
                .hash_password(password.expose().as_bytes())
                .map(|hash| PasswordHash(hash.to_string()))
                .map_err(|e| BoxError::from(e.to_string()))
        })
        .await
    }

    async fn verify(&self, password: Password, hash: PasswordHash) -> Result<bool, BoxError> {
        self.run(move || {
            let parsed =
                phc::PasswordHash::new(&hash.0).map_err(|e| BoxError::from(e.to_string()))?;
            match Argon2::default().verify_password(password.expose().as_bytes(), &parsed) {
                Ok(()) => Ok(true),
                Err(Error::PasswordInvalid) => Ok(false),
                Err(e) => Err(BoxError::from(e.to_string())),
            }
        })
        .await
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn verifies_only_the_right_password() {
        let hasher = Argon2PasswordHasher::default();
        let right = Password::from_login("mat-khau-dung".into());
        let wrong = Password::from_login("mat-khau-sai".into());
        let hash = hasher.hash(right.clone()).await.unwrap();

        assert!(hasher.verify(right, hash.clone()).await.unwrap());
        assert!(!hasher.verify(wrong, hash).await.unwrap());
    }
}
