use std::sync::Arc;

use domain::{
    note::{Note, NoteId},
    user::UserId,
};

use crate::{common::AppError, ports::NoteRepository};

#[derive(Clone)]
pub struct GetNoteUseCase {
    notes: Arc<dyn NoteRepository>,
}

impl GetNoteUseCase {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn execute(&self, owner_id: UserId, id: NoteId) -> Result<Note, AppError> {
        self.notes
            .find(owner_id, id)
            .await?
            .ok_or(AppError::NoteNotFound)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeNoteRepository, new_user};

    #[tokio::test]
    async fn other_users_note_looks_like_missing() {
        let repository = Arc::new(FakeNoteRepository::default());
        let owner = new_user();
        let note = repository.add(owner, "của A");
        let get_note = GetNoteUseCase::new(repository);

        assert!(get_note.execute(owner, note.id).await.is_ok());
        assert!(matches!(
            get_note.execute(new_user(), note.id).await,
            Err(AppError::NoteNotFound)
        ));
    }
}
