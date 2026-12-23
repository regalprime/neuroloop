use argon2::{
    Argon2,
    password_hash::{Error, PasswordHasher as _, PasswordVerifier, phc},
};
use async_trait::async_trait;
use tokio::task::spawn_blocking;

use crate::{
    application::ports::{BoxError, PasswordHasher},
    domain::user::{Password, PasswordHash},
};

/// Argon2 cố tình chậm và tốn CPU, nên phải chạy trong `spawn_blocking`
/// để các request khác không bị đứng chờ.
pub struct Argon2Hasher;

#[async_trait]
impl PasswordHasher for Argon2Hasher {
    async fn hash(&self, password: Password) -> Result<PasswordHash, BoxError> {
        spawn_blocking(move || {
            Argon2::default()
                .hash_password(password.expose().as_bytes())
                .map(|hash| PasswordHash(hash.to_string()))
                .map_err(|e| BoxError::from(e.to_string()))
        })
        .await?
    }

    async fn verify(&self, password: Password, hash: PasswordHash) -> Result<bool, BoxError> {
        spawn_blocking(move || {
            let parsed =
                phc::PasswordHash::new(&hash.0).map_err(|e| BoxError::from(e.to_string()))?;
            match Argon2::default().verify_password(password.expose().as_bytes(), &parsed) {
                Ok(()) => Ok(true),
                Err(Error::PasswordInvalid) => Ok(false),
                Err(e) => Err(BoxError::from(e.to_string())),
            }
        })
        .await?
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn verifies_only_the_right_password() {
        let right = Password::from_login("mat-khau-dung".into());
        let wrong = Password::from_login("mat-khau-sai".into());
        let hash = Argon2Hasher.hash(right.clone()).await.unwrap();

        assert!(Argon2Hasher.verify(right, hash.clone()).await.unwrap());
        assert!(!Argon2Hasher.verify(wrong, hash).await.unwrap());
    }
}
