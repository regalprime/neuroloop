//! Hình dạng JSON gửi và nhận. Đây là hợp đồng với app: đổi tên field là làm hỏng app cũ.

use application::{
    common::Page,
    notes::{
        commands::{CreateNoteInput, UpdateNoteInput},
        queries::ListNotesInput,
    },
};
use chrono::{DateTime, Utc};
use domain::{ValidationError, note::Note};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::routes::cursor::{decode_cursor, encode_cursor};

#[derive(Deserialize)]
pub struct CreateNoteRequest {
    title: String,
    #[serde(default)]
    body: String,
}

impl From<CreateNoteRequest> for CreateNoteInput {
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

impl From<UpdateNoteRequest> for UpdateNoteInput {
    fn from(request: UpdateNoteRequest) -> Self {
        Self {
            title: request.title,
            body: request.body,
        }
    }
}

/// Phần sau dấu `?` của `GET /notes`.
#[derive(Deserialize)]
pub struct ListNotesParams {
    q: Option<String>,
    cursor: Option<String>,
    limit: Option<u32>,
}

impl TryFrom<ListNotesParams> for ListNotesInput {
    type Error = ValidationError;

    fn try_from(params: ListNotesParams) -> Result<Self, Self::Error> {
        Ok(Self {
            search: params.q,
            after: decode_cursor(params.cursor.as_deref())?,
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

impl From<Page<Note>> for NotePageResponse {
    fn from(page: Page<Note>) -> Self {
        Self {
            items: page.items.into_iter().map(NoteResponse::from).collect(),
            next_cursor: page.next.map(encode_cursor),
        }
    }
}
