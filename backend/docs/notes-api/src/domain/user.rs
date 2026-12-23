use std::fmt;

use uuid::Uuid;

use super::error::ValidationError;

/// Bọc `Uuid` trong kiểu riêng để compiler chặn việc truyền nhầm `NoteId` vào chỗ cần `UserId`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub struct UserId(pub Uuid);

#[derive(Debug, Clone)]
pub struct User {
    pub id: UserId,
    pub email: Email,
    pub password_hash: PasswordHash,
}

/// Email đã cắt khoảng trắng và đổi về chữ thường, nên `An@X.com` và `an@x.com` là một.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Email(String);

impl Email {
    const MAX_LEN: usize = 254;

    pub fn parse(raw: &str) -> Result<Self, ValidationError> {
        let email = raw.trim().to_lowercase();
        // Chỉ kiểm tra hình dạng cơ bản. Muốn chắc email có thật thì phải gửi thư xác nhận.
        let well_formed = email
            .split_once('@')
            .is_some_and(|(local, domain)| !local.is_empty() && domain.contains('.'))
            && !email.contains(char::is_whitespace);

        if !well_formed || email.len() > Self::MAX_LEN {
            return Err(ValidationError::new("email", "email không hợp lệ"));
        }
        Ok(Self(email))
    }

    /// Dùng khi đọc từ database: dữ liệu đã được kiểm tra lúc ghi vào.
    pub fn from_trusted(value: String) -> Self {
        Self(value)
    }

    pub fn as_str(&self) -> &str {
        &self.0
    }
}

/// Mật khẩu gốc người dùng gõ vào. Không in ra log được vì `Debug` đã bị che.
#[derive(Clone)]
pub struct Password(String);

impl Password {
    const MIN_CHARS: usize = 8;
    const MAX_CHARS: usize = 128;

    /// Kiểm tra độ mạnh, dùng khi ĐĂNG KÝ.
    pub fn parse_new(raw: String) -> Result<Self, ValidationError> {
        if !(Self::MIN_CHARS..=Self::MAX_CHARS).contains(&raw.chars().count()) {
            return Err(ValidationError::new(
                "password",
                "mật khẩu phải dài từ 8 đến 128 ký tự",
            ));
        }
        Ok(Self(raw))
    }

    /// Dùng khi ĐĂNG NHẬP: không kiểm tra độ mạnh, chỉ đem so với hash.
    pub fn from_login(raw: String) -> Self {
        Self(raw)
    }

    pub fn expose(&self) -> &str {
        &self.0
    }
}

impl fmt::Debug for Password {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str("Password(***)")
    }
}

/// Kết quả băm mật khẩu, thứ duy nhất được lưu vào database.
#[derive(Clone)]
pub struct PasswordHash(pub String);

impl fmt::Debug for PasswordHash {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str("PasswordHash(***)")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn email_is_normalized() {
        assert_eq!(
            Email::parse("  An@Example.COM ").unwrap().as_str(),
            "an@example.com"
        );
    }

    #[test]
    fn malformed_email_is_rejected() {
        for raw in ["", "an", "@x.com", "an@", "an@localhost", "a n@x.com"] {
            assert!(Email::parse(raw).is_err(), "phải từ chối: {raw:?}");
        }
    }

    #[test]
    fn password_length_is_enforced_and_never_printed() {
        assert!(Password::parse_new("1234567".into()).is_err());
        assert!(Password::parse_new("a".repeat(129)).is_err());
        let password = Password::parse_new("12345678".into()).unwrap();
        assert!(!format!("{password:?}").contains("12345678"));
    }
}
