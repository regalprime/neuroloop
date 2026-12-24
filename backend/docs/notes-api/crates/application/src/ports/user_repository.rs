use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::user::{Email, PasswordHash, Role, User, UserId};

use super::{OutgoingEmail, RepositoryError, SecretHash, StoredSecret};
use crate::common::PageRequest;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EmailTokenPurpose {
    VerifyEmail,
    ResetPassword,
}

/// Mã dùng một lần, kèm email sẽ mang nó tới người dùng.
#[derive(Clone)]
pub struct NewEmailToken {
    pub purpose: EmailTokenPurpose,
    pub secret: StoredSecret,
    pub message: OutgoingEmail,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RegisterOutcome {
    Registered,
    /// Email đã thuộc về một tài khoản xác nhận rồi. Không có gì thay đổi.
    AlreadyVerified,
}

/// Hàm nào ghi nhiều bảng thì làm trong MỘT transaction: hoặc xong hết, hoặc không gì cả.
/// Use case không thấy chữ "transaction", đó là chuyện của `infrastructure`.
#[async_trait]
pub trait UserRepository: Send + Sync {
    async fn find_by_id(&self, id: UserId) -> Result<Option<User>, RepositoryError>;

    async fn find_by_email(&self, email: &Email) -> Result<Option<User>, RepositoryError>;

    /// Mới nhất trước, tối đa `page.fetch_limit()` dòng.
    async fn list(&self, page: PageRequest) -> Result<Vec<User>, RepositoryError>;

    /// Tạo tài khoản chưa xác nhận, lưu mã và xếp email vào hàng đợi.
    ///
    /// Email đã đăng ký nhưng CHƯA xác nhận thì thay mật khẩu và hủy mã cũ. Nếu giữ mật khẩu
    /// cũ, kẻ xấu có thể đăng ký trước bằng email của bạn rồi chờ bạn xác nhận hộ.
    async fn register(
        &self,
        email: Email,
        password_hash: PasswordHash,
        token: NewEmailToken,
    ) -> Result<RegisterOutcome, RepositoryError>;

    /// Lưu mã mới, hủy mã cũ cùng loại, xếp email vào hàng đợi.
    async fn replace_email_token(
        &self,
        user_id: UserId,
        token: NewEmailToken,
    ) -> Result<(), RepositoryError>;

    /// Dùng mã để xác nhận email. `false` nếu mã sai, hết hạn hoặc đã dùng.
    async fn verify_email(
        &self,
        token: SecretHash,
        now: DateTime<Utc>,
    ) -> Result<bool, RepositoryError>;

    /// Dùng mã để đổi mật khẩu, đồng thời đăng xuất mọi thiết bị.
    /// Trả về email của tài khoản, `None` nếu mã không dùng được.
    async fn reset_password(
        &self,
        token: SecretHash,
        password_hash: PasswordHash,
        now: DateTime<Utc>,
    ) -> Result<Option<Email>, RepositoryError>;

    /// `None` nếu không có người dùng này.
    async fn set_role(&self, id: UserId, role: Role) -> Result<Option<User>, RepositoryError>;
}
