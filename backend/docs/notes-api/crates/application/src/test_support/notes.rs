use std::sync::Mutex;

use async_trait::async_trait;
use chrono::DateTime;
use uuid::Uuid;

use domain::{
    note::{Note, NoteBody, NoteId, NoteTitle},
    user::UserId,
};

use crate::{
    common::Cursor,
    ports::{NewNote, NoteChanges, NoteFilter, NoteRepository, RepositoryError},
};

#[derive(Default)]
pub struct FakeNoteRepository {
    notes: Mutex<Vec<Note>>,
}

impl FakeNoteRepository {
    /// Thêm sẵn một ghi chú để chuẩn bị cho test.
    pub fn add(&self, owner_id: UserId, title: &str) -> Note {
        self.insert(NewNote {
            owner_id,
            title: NoteTitle::parse(title).unwrap(),
            body: NoteBody::parse("nội dung".into()).unwrap(),
        })
    }

    pub fn count(&self) -> usize {
        self.notes.lock().unwrap().len()
    }

    fn insert(&self, new: NewNote) -> Note {
        let mut notes = self.notes.lock().unwrap();
        // Mỗi ghi chú mới hơn ghi chú trước đúng 1 giây, để thứ tự trong test cố định.
        let now = DateTime::from_timestamp(1_700_000_000 + notes.len() as i64, 0).unwrap();
        let note = Note {
            id: NoteId(Uuid::new_v4()),
            owner_id: new.owner_id,
            title: new.title,
            body: new.body,
            created_at: now,
            updated_at: now,
        };
        notes.push(note.clone());
        note
    }
}

#[async_trait]
impl NoteRepository for FakeNoteRepository {
    async fn create(&self, note: NewNote) -> Result<Note, RepositoryError> {
        Ok(self.insert(note))
    }

    async fn list(&self, filter: NoteFilter) -> Result<Vec<Note>, RepositoryError> {
        let notes = self.notes.lock().unwrap();
        Ok(notes
            .iter()
            .rev()
            .filter(|n| n.owner_id == filter.owner_id)
            .filter(|n| {
                let position = Cursor {
                    created_at: n.created_at,
                    id: n.id.0,
                };
                filter.page.after().is_none_or(|after| position < after)
            })
            .take(filter.page.fetch_limit() as usize)
            .cloned()
            .collect())
    }

    async fn find(&self, owner_id: UserId, id: NoteId) -> Result<Option<Note>, RepositoryError> {
        let notes = self.notes.lock().unwrap();
        Ok(notes
            .iter()
            .find(|n| n.id == id && n.owner_id == owner_id)
            .cloned())
    }

    async fn update(
        &self,
        owner_id: UserId,
        id: NoteId,
        changes: NoteChanges,
    ) -> Result<Option<Note>, RepositoryError> {
        let mut notes = self.notes.lock().unwrap();
        let Some(note) = notes
            .iter_mut()
            .find(|n| n.id == id && n.owner_id == owner_id)
        else {
            return Ok(None);
        };
        if let Some(title) = changes.title {
            note.title = title;
        }
        if let Some(body) = changes.body {
            note.body = body;
        }
        Ok(Some(note.clone()))
    }

    async fn delete(&self, owner_id: UserId, id: NoteId) -> Result<bool, RepositoryError> {
        let mut notes = self.notes.lock().unwrap();
        let before = notes.len();
        notes.retain(|n| !(n.id == id && n.owner_id == owner_id));
        Ok(notes.len() < before)
    }
}
