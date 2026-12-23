use std::sync::Arc;

use super::error::AppError;
use crate::domain::{
    error::ValidationError,
    note::{NewNote, Note, NoteBody, NoteChanges, NoteCursor, NoteId, NoteQuery, NoteTitle},
    repository::NoteRepository,
    user::UserId,
};

const DEFAULT_PAGE_SIZE: u32 = 20;
const MAX_PAGE_SIZE: u32 = 100;
const MAX_SEARCH_CHARS: usize = 100;

pub struct CreateNote {
    pub title: String,
    pub body: String,
}

pub struct UpdateNote {
    pub title: Option<String>,
    pub body: Option<String>,
}

#[derive(Default)]
pub struct ListNotes {
    pub search: Option<String>,
    pub after: Option<NoteCursor>,
    pub limit: Option<u32>,
}

#[derive(Debug)]
pub struct NotePage {
    pub items: Vec<Note>,
    /// `None` nghĩa là đã tới trang cuối.
    pub next: Option<NoteCursor>,
}

#[derive(Clone)]
pub struct NoteService {
    notes: Arc<dyn NoteRepository>,
}

impl NoteService {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn create(&self, owner_id: UserId, input: CreateNote) -> Result<Note, AppError> {
        let note = NewNote {
            owner_id,
            title: NoteTitle::parse(&input.title)?,
            body: NoteBody::parse(input.body)?,
        };
        Ok(self.notes.create(note).await?)
    }

    pub async fn list(&self, owner_id: UserId, input: ListNotes) -> Result<NotePage, AppError> {
        let limit = input.limit.unwrap_or(DEFAULT_PAGE_SIZE);
        if !(1..=MAX_PAGE_SIZE).contains(&limit) {
            return Err(ValidationError::new("limit", "limit phải từ 1 đến 100").into());
        }

        // Xin dư 1 dòng: có dòng dư nghĩa là còn trang sau, khỏi phải chạy thêm COUNT(*).
        let mut items = self
            .notes
            .list(NoteQuery {
                owner_id,
                search: normalize_search(input.search)?,
                after: input.after,
                limit: limit + 1,
            })
            .await?;

        let has_more = items.len() > limit as usize;
        items.truncate(limit as usize);
        let next = if has_more {
            items.last().map(NoteCursor::from)
        } else {
            None
        };
        Ok(NotePage { items, next })
    }

    pub async fn get(&self, owner_id: UserId, id: NoteId) -> Result<Note, AppError> {
        self.notes
            .find(owner_id, id)
            .await?
            .ok_or(AppError::NoteNotFound)
    }

    pub async fn update(
        &self,
        owner_id: UserId,
        id: NoteId,
        input: UpdateNote,
    ) -> Result<Note, AppError> {
        let changes = NoteChanges {
            // `transpose` đổi Option<Result<..>> thành Result<Option<..>> để dùng được `?`.
            title: input.title.as_deref().map(NoteTitle::parse).transpose()?,
            body: input.body.map(NoteBody::parse).transpose()?,
        };
        if changes.is_empty() {
            return Err(ValidationError::new("title", "cần gửi ít nhất title hoặc body").into());
        }
        self.notes
            .update(owner_id, id, changes)
            .await?
            .ok_or(AppError::NoteNotFound)
    }

    pub async fn delete(&self, owner_id: UserId, id: NoteId) -> Result<(), AppError> {
        if self.notes.delete(owner_id, id).await? {
            Ok(())
        } else {
            Err(AppError::NoteNotFound)
        }
    }
}

/// Ô tìm kiếm trống được coi như không tìm.
fn normalize_search(raw: Option<String>) -> Result<Option<String>, ValidationError> {
    let Some(search) = raw.map(|s| s.trim().to_owned()).filter(|s| !s.is_empty()) else {
        return Ok(None);
    };
    if search.chars().count() > MAX_SEARCH_CHARS || search.contains('\0') {
        return Err(ValidationError::new(
            "q",
            "từ khóa không hợp lệ hoặc dài quá 100 ký tự",
        ));
    }
    Ok(Some(search))
}

#[cfg(test)]
mod tests {
    use std::sync::Mutex;

    use async_trait::async_trait;
    use chrono::{DateTime, Utc};
    use uuid::Uuid;

    use super::*;
    use crate::domain::repository::RepositoryError;

    /// Repository giả trong RAM: test nghiệp vụ mà không cần Docker.
    #[derive(Default)]
    struct FakeNotes(Mutex<Vec<Note>>);

    #[async_trait]
    impl NoteRepository for FakeNotes {
        async fn create(&self, new: NewNote) -> Result<Note, RepositoryError> {
            let mut notes = self.0.lock().unwrap();
            // Mỗi ghi chú mới hơn ghi chú trước đúng 1 giây, để thứ tự trong test cố định.
            let now: DateTime<Utc> =
                DateTime::from_timestamp(1_700_000_000 + notes.len() as i64, 0).unwrap();
            let note = Note {
                id: NoteId(Uuid::new_v4()),
                owner_id: new.owner_id,
                title: new.title,
                body: new.body,
                created_at: now,
                updated_at: now,
            };
            notes.push(note.clone());
            Ok(note)
        }

        async fn list(&self, query: NoteQuery) -> Result<Vec<Note>, RepositoryError> {
            let notes = self.0.lock().unwrap();
            Ok(notes
                .iter()
                .rev()
                .filter(|n| n.owner_id == query.owner_id)
                .filter(|n| {
                    query
                        .after
                        .is_none_or(|c| (n.created_at, n.id) < (c.created_at, c.id))
                })
                .take(query.limit as usize)
                .cloned()
                .collect())
        }

        async fn find(&self, owner: UserId, id: NoteId) -> Result<Option<Note>, RepositoryError> {
            let notes = self.0.lock().unwrap();
            Ok(notes
                .iter()
                .find(|n| n.id == id && n.owner_id == owner)
                .cloned())
        }

        async fn update(
            &self,
            owner: UserId,
            id: NoteId,
            changes: NoteChanges,
        ) -> Result<Option<Note>, RepositoryError> {
            let mut notes = self.0.lock().unwrap();
            let Some(note) = notes.iter_mut().find(|n| n.id == id && n.owner_id == owner) else {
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

        async fn delete(&self, owner: UserId, id: NoteId) -> Result<bool, RepositoryError> {
            let mut notes = self.0.lock().unwrap();
            let before = notes.len();
            notes.retain(|n| !(n.id == id && n.owner_id == owner));
            Ok(notes.len() < before)
        }
    }

    fn setup() -> (NoteService, UserId) {
        (
            NoteService::new(Arc::new(FakeNotes::default())),
            UserId(Uuid::new_v4()),
        )
    }

    fn input(title: &str) -> CreateNote {
        CreateNote {
            title: title.into(),
            body: "nội dung".into(),
        }
    }

    #[tokio::test]
    async fn pages_cover_every_note_exactly_once() {
        let (service, owner) = setup();
        for i in 1..=5 {
            service
                .create(owner, input(&format!("n{i}")))
                .await
                .unwrap();
        }

        let mut titles = Vec::new();
        let mut page_sizes = Vec::new();
        let mut after = None;
        loop {
            let page = service
                .list(
                    owner,
                    ListNotes {
                        after,
                        limit: Some(2),
                        ..Default::default()
                    },
                )
                .await
                .unwrap();
            page_sizes.push(page.items.len());
            titles.extend(page.items.iter().map(|n| n.title.as_str().to_owned()));
            after = page.next;
            if after.is_none() {
                break;
            }
        }
        assert_eq!(titles, ["n5", "n4", "n3", "n2", "n1"]);
        assert_eq!(page_sizes, [2, 2, 1]);
    }

    #[tokio::test]
    async fn exactly_full_page_has_no_next() {
        let (service, owner) = setup();
        service.create(owner, input("a")).await.unwrap();
        service.create(owner, input("b")).await.unwrap();
        let page = service
            .list(
                owner,
                ListNotes {
                    limit: Some(2),
                    ..Default::default()
                },
            )
            .await
            .unwrap();
        assert_eq!(page.items.len(), 2);
        assert!(page.next.is_none());
    }

    #[tokio::test]
    async fn limit_out_of_range_is_rejected() {
        let (service, owner) = setup();
        for limit in [0, 101] {
            let result = service
                .list(
                    owner,
                    ListNotes {
                        limit: Some(limit),
                        ..Default::default()
                    },
                )
                .await;
            assert!(matches!(result, Err(AppError::Validation(e)) if e.field == "limit"));
        }
    }

    #[tokio::test]
    async fn update_changes_only_sent_fields() {
        let (service, owner) = setup();
        let note = service.create(owner, input("cũ")).await.unwrap();
        let updated = service
            .update(
                owner,
                note.id,
                UpdateNote {
                    title: Some("mới".into()),
                    body: None,
                },
            )
            .await
            .unwrap();
        assert_eq!(updated.title.as_str(), "mới");
        assert_eq!(updated.body.as_str(), "nội dung");
    }

    #[tokio::test]
    async fn empty_update_is_rejected() {
        let (service, owner) = setup();
        let note = service.create(owner, input("a")).await.unwrap();
        let empty = UpdateNote {
            title: None,
            body: None,
        };
        assert!(matches!(
            service.update(owner, note.id, empty).await,
            Err(AppError::Validation(_))
        ));
    }

    #[tokio::test]
    async fn other_users_note_looks_like_missing() {
        let (service, owner) = setup();
        let note = service.create(owner, input("của A")).await.unwrap();
        let stranger = UserId(Uuid::new_v4());
        assert!(matches!(
            service.get(stranger, note.id).await,
            Err(AppError::NoteNotFound)
        ));
        assert!(matches!(
            service.delete(stranger, note.id).await,
            Err(AppError::NoteNotFound)
        ));
        assert!(service.get(owner, note.id).await.is_ok());
    }
}
