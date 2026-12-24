mod login;
mod logout;
mod refresh_session;
mod register;
mod request_password_reset;
mod resend_verification;
mod reset_password;
mod verify_email;

pub use login::{LoginInput, LoginUseCase};
pub use logout::LogoutUseCase;
pub use refresh_session::RefreshSessionUseCase;
pub use register::{RegisterInput, RegisterUseCase};
pub use request_password_reset::RequestPasswordResetUseCase;
pub use resend_verification::ResendVerificationUseCase;
pub use reset_password::{ResetPasswordInput, ResetPasswordUseCase};
pub use verify_email::VerifyEmailUseCase;

use crate::ports::AccessToken;

/// Kết quả đăng nhập hoặc làm mới phiên.
pub struct TokenPair {
    pub access: AccessToken,
    pub refresh_token: String,
}
