use std::sync::Arc;

use crate::{
    common::AppError,
    ports::{SecretService, SessionRepository},
};

#[derive(Clone)]
pub struct LogoutUseCase {
    pub sessions: Arc<dyn SessionRepository>,
    pub secrets: Arc<dyn SecretService>,
}

impl LogoutUseCase {
    /// Access token đã phát vẫn dùng được cho tới khi hết hạn (15 phút),
    /// nên app phải tự xóa cả hai token khi đăng xuất.
    pub async fn execute(&self, refresh_token: &str) -> Result<(), AppError> {
        self.sessions
            .revoke(self.secrets.hash(refresh_token))
            .await?;
        Ok(())
    }
}
