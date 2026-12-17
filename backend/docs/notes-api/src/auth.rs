use std::time::{SystemTime, UNIX_EPOCH};

use argon2::{
    Argon2,
    password_hash::{PasswordHasher, PasswordVerifier, phc::PasswordHash},
};
use axum::{
    extract::FromRequestParts,
    http::{header::AUTHORIZATION, request::Parts},
};
use jsonwebtoken::{DecodingKey, EncodingKey, Header, Validation, decode, encode};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::{AppState, error::AppError};

const TOKEN_TTL_SECS: u64 = 60 * 60; // 1 giờ

pub fn hash_password(password: &str) -> Result<String, AppError> {
    Argon2::default()
        .hash_password(password.as_bytes())
        .map(|h| h.to_string())
        .map_err(|e| {
            tracing::error!(error = ?e, "hash failed");
            AppError::Internal
        })
}

pub fn verify_password(password: &str, hash: &str) -> bool {
    match PasswordHash::new(hash) {
        Ok(parsed) => Argon2::default()
            .verify_password(password.as_bytes(), &parsed)
            .is_ok(),
        Err(_) => false,
    }
}

#[derive(Debug, Serialize, Deserialize)]
struct Claims {
    sub: Uuid, // id người dùng
    exp: u64,  // thời điểm hết hạn (giây từ 1970)
}

pub fn create_token(user_id: Uuid, secret: &str) -> Result<String, AppError> {
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_err(|_| AppError::Internal)?
        .as_secs();
    let claims = Claims {
        sub: user_id,
        exp: now + TOKEN_TTL_SECS,
    };
    let internal = |e: jsonwebtoken::errors::Error| {
        tracing::error!(error = ?e, "jwt encode failed");
        AppError::Internal
    };
    let key = EncodingKey::from_secret(secret.as_bytes()).map_err(internal)?;
    encode(&Header::default(), &claims, &key).map_err(internal)
}

/// Extractor: handler nào có tham số `AuthUser` thì bắt buộc phải đăng nhập.
pub struct AuthUser(pub Uuid);

impl FromRequestParts<AppState> for AuthUser {
    type Rejection = AppError;

    async fn from_request_parts(
        parts: &mut Parts,
        state: &AppState,
    ) -> Result<Self, Self::Rejection> {
        let token = parts
            .headers
            .get(AUTHORIZATION)
            .and_then(|v| v.to_str().ok())
            .and_then(|v| v.strip_prefix("Bearer "))
            .ok_or(AppError::Unauthorized)?;

        let key = DecodingKey::from_secret(state.jwt_secret.as_bytes())
            .map_err(|_| AppError::Unauthorized)?;
        // Validation::default(): HS256 và tự kiểm tra `exp`
        let data = decode::<Claims>(token, &key, &Validation::default())
            .map_err(|_| AppError::Unauthorized)?;

        Ok(AuthUser(data.claims.sub))
    }
}
