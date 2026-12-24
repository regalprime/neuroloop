use std::sync::Arc;

use domain::{note::NoteId, user::UserId};

use crate::{common::AppError, ports::NoteRepository};

#[derive(Clone)]
pub struct DeleteNoteUseCase {
    notes: Arc<dyn NoteRepository>,
}

impl DeleteNoteUseCase {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn execute(&self, owner_id: UserId, id: NoteId) -> Result<(), AppError> {
        if self.notes.delete(owner_id, id).await? {
            Ok(())
        } else {
            Err(AppError::NoteNotFound)
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeNoteRepository, new_user};

    #[tokio::test]
    async fn only_the_owner_can_delete() {
        let repository = Arc::new(FakeNoteRepository::default());
        let owner = new_user();
        let note = repository.add(owner, "của A");
        let delete_note = DeleteNoteUseCase::new(repository.clone());

        assert!(matches!(
            delete_note.execute(new_user(), note.id).await,
            Err(AppError::NoteNotFound)
        ));
        assert_eq!(repository.count(), 1);

        delete_note.execute(owner, note.id).await.unwrap();
        assert_eq!(repository.count(), 0);
    }
}
