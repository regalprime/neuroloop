use std::sync::Arc;

use domain::{
    ValidationError,
    user::{Role, User, UserId},
};

use crate::{admin::authorize::require_admin, common::AppError, ports::UserRepository};

#[derive(Clone)]
pub struct ChangeRoleUseCase {
    users: Arc<dyn UserRepository>,
}

impl ChangeRoleUseCase {
    pub fn new(users: Arc<dyn UserRepository>) -> Self {
        Self { users }
    }

    pub async fn execute(
        &self,
        actor: UserId,
        target: UserId,
        role: &str,
    ) -> Result<User, AppError> {
        require_admin(&*self.users, actor).await?;
        let role = Role::parse(role)?;
        // Admin tự gỡ quyền của mình có thể khiến hệ thống không còn admin nào.
        if actor == target {
            return Err(ValidationError::new("role", "không thể tự đổi quyền của mình").into());
        }
        self.users
            .set_role(target, role)
            .await?
            .ok_or(AppError::UserNotFound)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeUserRepository, new_user};

    #[tokio::test]
    async fn only_admins_can_change_roles_and_never_their_own() {
        let users = Arc::new(FakeUserRepository::default());
        let admin = users.add("admin@example.com", "x", true);
        let member = users.add("an@example.com", "x", true);
        users.set_role(admin, Role::Admin).await.unwrap();
        let change_role = ChangeRoleUseCase::new(users);

        assert!(matches!(
            change_role.execute(member, member, "admin").await,
            Err(AppError::Forbidden)
        ));
        assert!(matches!(
            change_role.execute(admin, admin, "user").await,
            Err(AppError::Validation(_))
        ));
        assert!(matches!(
            change_role.execute(admin, new_user(), "admin").await,
            Err(AppError::UserNotFound)
        ));
        let promoted = change_role.execute(admin, member, "admin").await.unwrap();
        assert!(promoted.is_admin());
    }
}
