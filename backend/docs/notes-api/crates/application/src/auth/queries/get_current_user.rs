use std::sync::Arc;

use domain::user::{User, UserId};

use crate::{common::AppError, ports::UserRepository};

#[derive(Clone)]
pub struct GetCurrentUserUseCase {
    users: Arc<dyn UserRepository>,
}

impl GetCurrentUserUseCase {
    pub fn new(users: Arc<dyn UserRepository>) -> Self {
        Self { users }
    }

    pub async fn execute(&self, id: UserId) -> Result<User, AppError> {
        // Token còn hạn nhưng tài khoản không còn thì coi như chưa đăng nhập.
        self.users
            .find_by_id(id)
            .await?
            .ok_or(AppError::Unauthenticated)
    }
}
