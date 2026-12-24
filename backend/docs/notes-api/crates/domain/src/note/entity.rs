use chrono::{DateTime, Utc};

use super::{NoteBody, NoteId, NoteTitle};
use crate::user::UserId;

/// Entity: có danh tính (`id`). Sửa tiêu đề thì vẫn là ghi chú đó.
#[derive(Debug, Clone)]
pub struct Note {
    pub id: NoteId,
    pub owner_id: UserId,
    pub title: NoteTitle,
    pub body: NoteBody,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}
