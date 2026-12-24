use domain::user::UserId;

use crate::{common::AppError, ports::UserRepository};

/// Đọc quyền từ database ở mỗi request thay vì tin vào token,
/// nên vừa bị gỡ quyền admin là mất quyền ngay.
pub async fn require_admin(users: &dyn UserRepository, actor: UserId) -> Result<(), AppError> {
    let user = users
        .find_by_id(actor)
        .await?
        .ok_or(AppError::Unauthenticated)?;
    if user.is_admin() {
        Ok(())
    } else {
        Err(AppError::Forbidden)
    }
}
