use std::sync::Arc;

use domain::{ValidationError, note::Note, user::UserId};

use crate::{
    common::{AppError, Cursor, Page, PageRequest},
    ports::{NoteFilter, NoteRepository},
};

const MAX_SEARCH_CHARS: usize = 100;

#[derive(Default)]
pub struct ListNotesInput {
    pub search: Option<String>,
    pub after: Option<Cursor>,
    pub limit: Option<u32>,
}

#[derive(Clone)]
pub struct ListNotesUseCase {
    notes: Arc<dyn NoteRepository>,
}

impl ListNotesUseCase {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn execute(
        &self,
        owner_id: UserId,
        input: ListNotesInput,
    ) -> Result<Page<Note>, AppError> {
        let page = PageRequest::new(input.after, input.limit)?;
        let notes = self
            .notes
            .list(NoteFilter {
                owner_id,
                search: normalize_search(input.search)?,
                page,
            })
            .await?;
        Ok(Page::from_rows(notes, &page, |note| Cursor {
            created_at: note.created_at,
            id: note.id.0,
        }))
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
    use super::*;
    use crate::test_support::{FakeNoteRepository, new_user};

    #[tokio::test]
    async fn pages_cover_every_note_exactly_once() {
        let repository = Arc::new(FakeNoteRepository::default());
        let owner = new_user();
        for i in 1..=5 {
            repository.add(owner, &format!("n{i}"));
        }
        let list_notes = ListNotesUseCase::new(repository);

        let mut pages = Vec::new();
        let mut after = None;
        loop {
            let input = ListNotesInput {
                limit: Some(2),
                after,
                ..Default::default()
            };
            let page = list_notes.execute(owner, input).await.unwrap();
            pages.push(
                page.items
                    .iter()
                    .map(|n| n.title.as_str().to_owned())
                    .collect::<Vec<_>>(),
            );
            after = page.next;
            if after.is_none() {
                break;
            }
        }
        assert_eq!(pages, [vec!["n5", "n4"], vec!["n3", "n2"], vec!["n1"]]);
    }

    #[test]
    fn blank_search_means_no_search() {
        assert_eq!(normalize_search(Some("  ".into())), Ok(None));
        assert_eq!(
            normalize_search(Some(" rust ".into())),
            Ok(Some("rust".into()))
        );
        assert!(normalize_search(Some("a".repeat(101))).is_err());
    }
}
