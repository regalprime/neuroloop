//! "Ổ cắm" (port): use case nói cần gì, crate `infrastructure` cắm công nghệ thật vào.
//! Giống `abstract class ...Repository` bên Flutter.

mod access_token_service;
mod clock;
mod email_outbox;
mod email_sender;
mod housekeeping;
mod note_repository;
mod password_hasher;
mod rate_limiter;
mod readiness_check;
mod secret_service;
mod session_repository;
mod user_repository;

pub use access_token_service::{AccessToken, AccessTokenService};
pub use clock::Clock;
pub use email_outbox::{EmailOutbox, OutgoingEmail, QueuedEmail};
pub use email_sender::EmailSender;
pub use housekeeping::Housekeeping;
pub use note_repository::{NewNote, NoteChanges, NoteFilter, NoteRepository};
pub use password_hasher::PasswordHasher;
pub use rate_limiter::{RateDecision, RateLimit, RateLimiter};
pub use readiness_check::ReadinessCheck;
pub use secret_service::{Secret, SecretHash, SecretService};
pub use session_repository::{RefreshOutcome, SessionRepository, StoredSecret};
pub use user_repository::{EmailTokenPurpose, NewEmailToken, RegisterOutcome, UserRepository};

/// Lỗi kỹ thuật bất kỳ. Use case không cần biết chi tiết, chỉ chuyển ra ngoài để ghi log.
pub type BoxError = Box<dyn std::error::Error + Send + Sync>;

/// Database hỏng, mất kết nối, SQL sai... Giữ lỗi gốc để ghi log, không gửi cho client.
///
/// "Không tìm thấy" hay "đã tồn tại" không nằm ở đây: đó là kết quả bình thường,
/// được thể hiện bằng `Option`, `bool` hoặc enum riêng của từng hàm.
#[derive(Debug, thiserror::Error)]
#[error("lỗi lưu trữ")]
pub struct RepositoryError(#[source] pub BoxError);
