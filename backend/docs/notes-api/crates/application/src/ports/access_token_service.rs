use domain::user::UserId;

use super::BoxError;

// Cố ý không derive Debug để token không lọt vào log.
pub struct AccessToken {
    pub value: String,
    pub expires_in_secs: u64,
}

/// Token ngắn hạn app gửi kèm mọi request.
pub trait AccessTokenService: Send + Sync {
    fn issue(&self, user_id: UserId) -> Result<AccessToken, BoxError>;
    /// `None` nếu token giả, bị sửa hoặc hết hạn.
    fn verify(&self, token: &str) -> Option<UserId>;
}
