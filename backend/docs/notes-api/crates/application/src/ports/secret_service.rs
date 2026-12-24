use super::BoxError;

/// Bản băm của một mã bí mật. Database chỉ lưu bản này: lộ database cũng không dùng được mã.
#[derive(Clone, Copy, PartialEq, Eq, Hash)]
pub struct SecretHash(pub [u8; 32]);

/// Mã ngẫu nhiên vừa tạo. `raw` chỉ đưa cho người dùng đúng một lần.
pub struct Secret {
    pub raw: String,
    pub hash: SecretHash,
}

/// Tạo refresh token và mã gửi qua email.
pub trait SecretService: Send + Sync {
    fn generate(&self) -> Result<Secret, BoxError>;
    /// Băm mã người dùng gửi lên để tìm trong database.
    fn hash(&self, raw: &str) -> SecretHash;
}
