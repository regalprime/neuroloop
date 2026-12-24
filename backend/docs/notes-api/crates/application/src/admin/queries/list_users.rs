use std::sync::Arc;

use domain::user::{User, UserId};

use crate::{
    admin::authorize::require_admin,
    common::{AppError, Cursor, Page, PageRequest},
    ports::UserRepository,
};

pub struct ListUsersInput {
    pub after: Option<Cursor>,
    pub limit: Option<u32>,
}

#[derive(Clone)]
pub struct ListUsersUseCase {
    users: Arc<dyn UserRepository>,
}

impl ListUsersUseCase {
    pub fn new(users: Arc<dyn UserRepository>) -> Self {
        Self { users }
    }

    pub async fn execute(
        &self,
        actor: UserId,
        input: ListUsersInput,
    ) -> Result<Page<User>, AppError> {
        require_admin(&*self.users, actor).await?;
        let page = PageRequest::new(input.after, input.limit)?;
        let users = self.users.list(page).await?;
        Ok(Page::from_rows(users, &page, |user| Cursor {
            created_at: user.created_at,
            id: user.id.0,
        }))
    }
}
