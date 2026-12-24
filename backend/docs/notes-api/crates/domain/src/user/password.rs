use std::fmt;

use crate::ValidationError;

/// Mật khẩu gốc người dùng gõ vào. Không in ra log được vì `Debug` đã bị che.
#[derive(Clone)]
pub struct Password(String);

impl Password {
    const MIN_CHARS: usize = 8;
    const MAX_CHARS: usize = 128;

    /// Kiểm tra độ dài, dùng khi ĐĂNG KÝ.
    pub fn parse_new(raw: String) -> Result<Self, ValidationError> {
        if !(Self::MIN_CHARS..=Self::MAX_CHARS).contains(&raw.chars().count()) {
            return Err(ValidationError::new(
                "password",
                "mật khẩu phải dài từ 8 đến 128 ký tự",
            ));
        }
        Ok(Self(raw))
    }

    /// Dùng khi ĐĂNG NHẬP: không kiểm tra độ dài, chỉ đem so với hash.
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn length_is_enforced() {
        assert!(Password::parse_new("1234567".into()).is_err());
        assert!(Password::parse_new("12345678".into()).is_ok());
        assert!(Password::parse_new("a".repeat(129)).is_err());
    }

    #[test]
    fn password_is_never_printed() {
        let password = Password::from_login("12345678".into());
        assert_eq!(format!("{password:?}"), "Password(***)");
    }
}
