use std::sync::Arc;

use domain::{
    note::{Note, NoteBody, NoteTitle},
    user::UserId,
};

use crate::{
    common::AppError,
    ports::{NewNote, NoteRepository},
};

pub struct CreateNoteInput {
    pub title: String,
    pub body: String,
}

#[derive(Clone)]
pub struct CreateNoteUseCase {
    notes: Arc<dyn NoteRepository>,
}

impl CreateNoteUseCase {
    pub fn new(notes: Arc<dyn NoteRepository>) -> Self {
        Self { notes }
    }

    pub async fn execute(
        &self,
        owner_id: UserId,
        input: CreateNoteInput,
    ) -> Result<Note, AppError> {
        let note = NewNote {
            owner_id,
            title: NoteTitle::parse(&input.title)?,
            body: NoteBody::parse(input.body)?,
        };
        Ok(self.notes.create(note).await?)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeNoteRepository, new_user};

    #[tokio::test]
    async fn invalid_title_never_reaches_the_repository() {
        let repository = Arc::new(FakeNoteRepository::default());
        let result = CreateNoteUseCase::new(repository.clone())
            .execute(
                new_user(),
                CreateNoteInput {
                    title: "  ".into(),
                    body: String::new(),
                },
            )
            .await;
        assert!(matches!(result, Err(AppError::Validation(e)) if e.field == "title"));
        assert_eq!(repository.count(), 0);
    }
}
