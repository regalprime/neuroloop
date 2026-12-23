use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::{application::ports::AccessToken, domain::user::User};

// Cố ý không derive Debug: tránh lỡ tay ghi mật khẩu hay token vào log.
#[derive(Deserialize)]
pub struct CredentialsRequest {
    pub email: String,
    pub password: String,
}

/// Không có `password_hash`, nên không thể lỡ trả nó ra ngoài.
#[derive(Serialize)]
pub struct UserResponse {
    id: Uuid,
    email: String,
}

impl From<User> for UserResponse {
    fn from(user: User) -> Self {
        Self {
            id: user.id.0,
            email: user.email.as_str().to_owned(),
        }
    }
}

#[derive(Serialize)]
pub struct TokenResponse {
    access_token: String,
    token_type: &'static str,
    /// Số giây còn hiệu lực.
    expires_in: u64,
}

impl From<AccessToken> for TokenResponse {
    fn from(token: AccessToken) -> Self {
        Self {
            access_token: token.value,
            token_type: "Bearer",
            expires_in: token.expires_in_secs,
        }
    }
}
