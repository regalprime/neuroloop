use std::sync::Arc;

use domain::{
    ValidationError,
    note::{Note, NoteBody, NoteId, NoteTitle},
    user::UserId,
};

use crate::{
    common::AppError,
    ports::{NoteChanges, NoteRepository},
};

/// Field nào là `None` thì giữ nguyên.
pub struct UpdateNoteInput {
    pub title: Option<String>,
    pub body: Option<String>,
}

#[derive(Clone)]
pub struct UpdateNoteUseCase {
    notes: Arc<dyn NoteRepository>,
}

impl UpdateNoteUseCase {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn execute(
        &self,
        owner_id: UserId,
        id: NoteId,
        input: UpdateNoteInput,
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
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeNoteRepository, new_user};

    #[tokio::test]
    async fn changes_only_the_fields_that_were_sent() {
        let repository = Arc::new(FakeNoteRepository::default());
        let owner = new_user();
        let note = repository.add(owner, "cũ");

        let updated = UpdateNoteUseCase::new(repository)
            .execute(
                owner,
                note.id,
                UpdateNoteInput {
                    title: Some("mới".into()),
                    body: None,
                },
            )
            .await
            .unwrap();
        assert_eq!(updated.title.as_str(), "mới");
        assert_eq!(updated.body, note.body);
    }

    #[tokio::test]
    async fn empty_update_is_rejected() {
        let repository = Arc::new(FakeNoteRepository::default());
        let owner = new_user();
        let note = repository.add(owner, "a");
        let empty = UpdateNoteInput {
            title: None,
            body: None,
        };
        assert!(matches!(
            UpdateNoteUseCase::new(repository)
                .execute(owner, note.id, empty)
                .await,
            Err(AppError::Validation(_))
        ));
    }
}
