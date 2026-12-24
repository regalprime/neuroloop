use application::ports::{Housekeeping, RepositoryError};
use async_trait::async_trait;
use chrono::{DateTime, TimeDelta, Utc};
use sqlx::PgPool;

use super::error::db_error;

/// Giữ email gửi hỏng một tuần để còn tra nguyên nhân.
const KEEP_FAILED_EMAILS: TimeDelta = TimeDelta::days(7);

pub struct PgHousekeeping {
    pool: PgPool,
}

impl PgHousekeeping {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl Housekeeping for PgHousekeeping {
    async fn delete_expired(&self, now: DateTime<Utc>) -> Result<u64, RepositoryError> {
        let mut deleted = 0;
        for (statement, before) in [
            // Refresh token của phiên bị xóa theo nhờ ON DELETE CASCADE.
            (
                "DELETE FROM sessions s WHERE NOT EXISTS (
                     SELECT 1 FROM refresh_tokens t
                     WHERE t.session_id = s.id AND t.expires_at > $1)",
                now,
            ),
            ("DELETE FROM refresh_tokens WHERE expires_at <= $1", now),
            ("DELETE FROM email_tokens WHERE expires_at <= $1", now),
            ("DELETE FROM rate_limits WHERE resets_at <= $1", now),
            (
                "DELETE FROM email_outbox WHERE failed_at <= $1",
                now - KEEP_FAILED_EMAILS,
            ),
        ] {
            deleted += sqlx::query(statement)
                .bind(before)
                .execute(&self.pool)
                .await
                .map_err(db_error)?
                .rows_affected();
        }
        Ok(deleted)
    }
}
