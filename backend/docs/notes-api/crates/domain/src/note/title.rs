use crate::ValidationError;

/// Tiêu đề luôn hợp lệ: field private nên cách duy nhất để tạo từ dữ liệu client là `parse`.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NoteTitle(String);

impl NoteTitle {
    const MAX_CHARS: usize = 200;

    pub fn parse(raw: &str) -> Result<Self, ValidationError> {
        let title = raw.trim();
        // `chars().count()` đếm ký tự, `len()` đếm byte. "ộ" là 1 ký tự nhưng 3 byte.
        if title.is_empty() || title.chars().count() > Self::MAX_CHARS {
            return Err(ValidationError::new(
                "title",
                "tiêu đề phải dài từ 1 đến 200 ký tự",
            ));
        }
        // Postgres không lưu được ký tự NUL. Chặn ở đây để client nhận 422 thay vì 500.
        if title.contains('\0') {
            return Err(ValidationError::new("title", "chứa ký tự không hợp lệ"));
        }
        Ok(Self(title.to_owned()))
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
    fn title_is_trimmed() {
        assert_eq!(
            NoteTitle::parse("  Học Rust ").unwrap().as_str(),
            "Học Rust"
        );
    }

    #[test]
    fn length_counts_characters_not_bytes() {
        assert!(NoteTitle::parse("   ").is_err());
        assert!(NoteTitle::parse(&"ộ".repeat(200)).is_ok());
        assert!(NoteTitle::parse(&"ộ".repeat(201)).is_err());
    }

    #[test]
    fn nul_character_is_rejected() {
        assert!(NoteTitle::parse("a\0b").is_err());
    }
}
