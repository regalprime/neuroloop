//! Hình dạng JSON gửi và nhận. Đây là hợp đồng với app: đổi tên field là làm hỏng app cũ.

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::{
    application::note_service::{CreateNote, ListNotes, NotePage, UpdateNote},
    domain::{
        error::ValidationError,
        note::{Note, NoteCursor, NoteId},
    },
};

#[derive(Deserialize)]
pub struct CreateNoteRequest {
    title: String,
    #[serde(default)]
    body: String,
}

impl From<CreateNoteRequest> for CreateNote {
    fn from(request: CreateNoteRequest) -> Self {
        Self {
            title: request.title,
            body: request.body,
        }
    }
}

/// Field nào không gửi thì giữ nguyên.
#[derive(Deserialize)]
pub struct UpdateNoteRequest {
    title: Option<String>,
    body: Option<String>,
}

impl From<UpdateNoteRequest> for UpdateNote {
    fn from(request: UpdateNoteRequest) -> Self {
        Self {
            title: request.title,
            body: request.body,
        }
    }
}

#[derive(Deserialize)]
pub struct ListNotesParams {
    q: Option<String>,
    cursor: Option<String>,
    limit: Option<u32>,
}

impl TryFrom<ListNotesParams> for ListNotes {
    type Error = ValidationError;

    fn try_from(params: ListNotesParams) -> Result<Self, Self::Error> {
        Ok(Self {
            search: params.q,
            after: params.cursor.as_deref().map(decode_cursor).transpose()?,
            limit: params.limit,
        })
    }
}

#[derive(Serialize)]
pub struct NoteResponse {
    id: Uuid,
    title: String,
    body: String,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

impl From<Note> for NoteResponse {
    fn from(note: Note) -> Self {
        Self {
            id: note.id.0,
            title: note.title.as_str().to_owned(),
            body: note.body.as_str().to_owned(),
            created_at: note.created_at,
            updated_at: note.updated_at,
        }
    }
}

#[derive(Serialize)]
pub struct NotePageResponse {
    items: Vec<NoteResponse>,
    /// Gửi lại nguyên văn ở `?cursor=` để lấy trang sau. `null` nghĩa là hết.
    next_cursor: Option<String>,
}

impl From<NotePage> for NotePageResponse {
    fn from(page: NotePage) -> Self {
        Self {
            items: page.items.into_iter().map(NoteResponse::from).collect(),
            next_cursor: page.next.map(encode_cursor),
        }
    }
}

/// Ghép thời gian (micro giây, đúng độ chính xác của Postgres) với id.
fn encode_cursor(cursor: NoteCursor) -> String {
    format!("{}_{}", cursor.created_at.timestamp_micros(), cursor.id.0)
}

fn decode_cursor(raw: &str) -> Result<NoteCursor, ValidationError> {
    fn parse(raw: &str) -> Option<NoteCursor> {
        let (micros, id) = raw.split_once('_')?;
        Some(NoteCursor {
            created_at: DateTime::from_timestamp_micros(micros.parse().ok()?)?,
            id: NoteId(id.parse().ok()?),
        })
    }
    parse(raw).ok_or(ValidationError::new("cursor", "cursor không hợp lệ"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cursor_survives_round_trip() {
        let cursor = NoteCursor {
            created_at: DateTime::from_timestamp_micros(1_700_000_000_123_456).unwrap(),
            id: NoteId(Uuid::new_v4()),
        };
        assert_eq!(decode_cursor(&encode_cursor(cursor)), Ok(cursor));
    }

    #[test]
    fn broken_cursor_is_rejected() {
        for raw in ["", "abc", "123", "123_abc", "_"] {
            assert!(decode_cursor(raw).is_err(), "phải từ chối: {raw:?}");
        }
    }
}
