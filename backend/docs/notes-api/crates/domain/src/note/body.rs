use crate::ValidationError;

/// Nội dung có thể rỗng. Giữ nguyên khoảng trắng và xuống dòng người dùng đã gõ.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NoteBody(String);

impl NoteBody {
    const MAX_CHARS: usize = 10_000;

    pub fn parse(raw: String) -> Result<Self, ValidationError> {
        if raw.chars().count() > Self::MAX_CHARS {
            return Err(ValidationError::new("body", "nội dung tối đa 10000 ký tự"));
        }
        if raw.contains('\0') {
            return Err(ValidationError::new("body", "chứa ký tự không hợp lệ"));
        }
        Ok(Self(raw))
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
    fn body_may_be_empty_but_not_too_long() {
        assert!(NoteBody::parse(String::new()).is_ok());
        assert!(NoteBody::parse("a".repeat(10_000)).is_ok());
        assert!(NoteBody::parse("a".repeat(10_001)).is_err());
    }

    #[test]
    fn nul_character_is_rejected() {
        assert!(NoteBody::parse("a\0b".into()).is_err());
    }
}
