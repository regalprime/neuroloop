use std::sync::Arc;

use super::TokenPair;
use crate::{
    auth::limits::{REFRESH_REUSE_GRACE, REFRESH_TOKEN_TTL},
    common::AppError,
    ports::{
        AccessTokenService, Clock, RefreshOutcome, SecretService, SessionRepository, StoredSecret,
    },
};

#[derive(Clone)]
pub struct RefreshSessionUseCase {
    pub sessions: Arc<dyn SessionRepository>,
    pub access_tokens: Arc<dyn AccessTokenService>,
    pub secrets: Arc<dyn SecretService>,
    pub clock: Arc<dyn Clock>,
}

impl RefreshSessionUseCase {
    /// Mỗi refresh token chỉ dùng một lần, đổi xong nhận token mới (refresh token rotation).
    pub async fn execute(&self, refresh_token: &str) -> Result<TokenPair, AppError> {
        let now = self.clock.now();
        let new = self.secrets.generate().map_err(AppError::Internal)?;
        let outcome = self
            .sessions
            .rotate(
                self.secrets.hash(refresh_token),
                StoredSecret {
                    hash: new.hash,
                    expires_at: now + REFRESH_TOKEN_TTL,
                },
                REFRESH_REUSE_GRACE,
                now,
            )
            .await?;

        match outcome {
            RefreshOutcome::Rotated(user_id) => Ok(TokenPair {
                access: self
                    .access_tokens
                    .issue(user_id)
                    .map_err(AppError::Internal)?,
                refresh_token: new.raw,
            }),
            RefreshOutcome::Invalid | RefreshOutcome::ReuseDetected(_) => {
                Err(AppError::InvalidRefreshToken)
            }
        }
    }
}
