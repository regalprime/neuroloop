use chrono::{DateTime, Utc};
use uuid::Uuid;

use super::{error::ValidationError, user::UserId};

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub struct NoteId(pub Uuid);

#[derive(Debug, Clone)]
pub struct Note {
    pub id: NoteId,
    pub owner_id: UserId,
    pub title: NoteTitle,
    pub body: NoteBody,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}

/// Tiêu đề luôn hợp lệ: field private nên cách duy nhất để tạo từ dữ liệu client là `parse`.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NoteTitle(String);

impl NoteTitle {
    pub const MAX_CHARS: usize = 200;

    pub fn parse(raw: &str) -> Result<Self, ValidationError> {
        let title = raw.trim();
        // `chars().count()` đếm ký tự, `len()` đếm byte. "ộ" là 1 ký tự nhưng 3 byte.
        if title.is_empty() || title.chars().count() > Self::MAX_CHARS {
            return Err(ValidationError::new(
                "title",
                "tiêu đề phải dài từ 1 đến 200 ký tự",
            ));
        }
        reject_nul("title", title)?;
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

/// Nội dung có thể rỗng. Giữ nguyên khoảng trắng và xuống dòng người dùng đã gõ.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct NoteBody(String);

impl NoteBody {
    pub const MAX_CHARS: usize = 10_000;

    pub fn parse(raw: String) -> Result<Self, ValidationError> {
        if raw.chars().count() > Self::MAX_CHARS {
            return Err(ValidationError::new("body", "nội dung tối đa 10000 ký tự"));
        }
        reject_nul("body", &raw)?;
        Ok(Self(raw))
    }

    pub fn from_trusted(value: String) -> Self {
        Self(value)
    }

    pub fn as_str(&self) -> &str {
        &self.0
    }
}

/// Postgres không lưu được ký tự NUL trong TEXT. Chặn ở đây để client nhận 422 thay vì 500.
fn reject_nul(field: &'static str, value: &str) -> Result<(), ValidationError> {
    if value.contains('\0') {
        return Err(ValidationError::new(field, "chứa ký tự không hợp lệ"));
    }
    Ok(())
}

/// Dữ liệu để tạo ghi chú. Chưa có `id` và thời gian vì database sẽ sinh ra.
#[derive(Debug, Clone)]
pub struct NewNote {
    pub owner_id: UserId,
    pub title: NoteTitle,
    pub body: NoteBody,
}

/// Các thay đổi khi sửa. `None` nghĩa là giữ nguyên field đó.
#[derive(Debug, Clone, Default)]
pub struct NoteChanges {
    pub title: Option<NoteTitle>,
    pub body: Option<NoteBody>,
}

impl NoteChanges {
    pub fn is_empty(&self) -> bool {
        self.title.is_none() && self.body.is_none()
    }
}

/// Vị trí của ghi chú cuối cùng ở trang trước. Trang sau bắt đầu ngay sau vị trí này.
///
/// Có thêm `id` để thứ tự vẫn rõ ràng khi hai ghi chú được tạo cùng một thời điểm.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct NoteCursor {
    pub created_at: DateTime<Utc>,
    pub id: NoteId,
}

impl From<&Note> for NoteCursor {
    fn from(note: &Note) -> Self {
        Self {
            created_at: note.created_at,
            id: note.id,
        }
    }
}

/// Điều kiện lấy danh sách, đã kiểm tra xong, gửi xuống repository.
#[derive(Debug, Clone)]
pub struct NoteQuery {
    pub owner_id: UserId,
    pub search: Option<String>,
    pub after: Option<NoteCursor>,
    pub limit: u32,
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
    fn title_length_counts_characters_not_bytes() {
        assert!(NoteTitle::parse("   ").is_err());
        assert!(NoteTitle::parse(&"ộ".repeat(200)).is_ok());
        assert!(NoteTitle::parse(&"ộ".repeat(201)).is_err());
    }

    #[test]
    fn body_may_be_empty_but_not_too_long() {
        assert!(NoteBody::parse(String::new()).is_ok());
        assert!(NoteBody::parse("a".repeat(10_000)).is_ok());
        assert!(NoteBody::parse("a".repeat(10_001)).is_err());
    }

    #[test]
    fn nul_character_is_rejected() {
        assert!(NoteTitle::parse("a\0b").is_err());
        assert!(NoteBody::parse("a\0b".into()).is_err());
    }
}
