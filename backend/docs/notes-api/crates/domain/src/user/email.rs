use crate::ValidationError;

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
            && !email.contains(|c: char| c.is_whitespace() || c.is_control());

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
        for raw in [
            "",
            "an",
            "@x.com",
            "an@",
            "an@localhost",
            "a n@x.com",
            "a\0@x.com",
        ] {
            assert!(Email::parse(raw).is_err(), "phải từ chối: {raw:?}");
        }
    }
}
