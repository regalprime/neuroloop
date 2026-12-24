use application::auth::commands::{LoginInput, RegisterInput, ResetPasswordInput, TokenPair};
use domain::user::User;
use serde::{Deserialize, Serialize};
use uuid::Uuid;

// Cố ý không derive Debug cho các struct ở đây: tránh lỡ tay ghi mật khẩu hay token vào log.

#[derive(Deserialize)]
pub struct RegisterRequest {
    email: String,
    password: String,
}

impl From<RegisterRequest> for RegisterInput {
    fn from(request: RegisterRequest) -> Self {
        Self {
            email: request.email,
            password: request.password,
        }
    }
}

/// Giống `RegisterRequest` lúc này, nhưng tách riêng vì hai bên sẽ thay đổi độc lập
/// (đăng ký có thể cần thêm tên, đăng nhập có thể cần mã OTP).
#[derive(Deserialize)]
pub struct LoginRequest {
    email: String,
    password: String,
}

impl From<LoginRequest> for LoginInput {
    fn from(request: LoginRequest) -> Self {
        Self {
            email: request.email,
            password: request.password,
        }
    }
}

#[derive(Deserialize)]
pub struct EmailRequest {
    pub email: String,
}

#[derive(Deserialize)]
pub struct EmailTokenRequest {
    pub token: String,
}

#[derive(Deserialize)]
pub struct RefreshTokenRequest {
    pub refresh_token: String,
}

#[derive(Deserialize)]
pub struct ResetPasswordRequest {
    token: String,
    password: String,
}

impl From<ResetPasswordRequest> for ResetPasswordInput {
    fn from(request: ResetPasswordRequest) -> Self {
        Self {
            token: request.token,
            password: request.password,
        }
    }
}

#[derive(Serialize)]
pub struct TokenResponse {
    access_token: String,
    refresh_token: String,
    token_type: &'static str,
    /// Số giây access token còn hiệu lực.
    expires_in: u64,
}

impl From<TokenPair> for TokenResponse {
    fn from(pair: TokenPair) -> Self {
        Self {
            access_token: pair.access.value,
            refresh_token: pair.refresh_token,
            token_type: "Bearer",
            expires_in: pair.access.expires_in_secs,
        }
    }
}

/// Không có `password_hash`, nên không thể lỡ trả nó ra ngoài.
#[derive(Serialize)]
pub struct MeResponse {
    id: Uuid,
    email: String,
    role: &'static str,
}

impl From<User> for MeResponse {
    fn from(user: User) -> Self {
        Self {
            id: user.id.0,
            email: user.email.as_str().to_owned(),
            role: user.role.as_str(),
        }
    }
}
