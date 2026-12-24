use application::ports::{
    RefreshOutcome, RepositoryError, SecretHash, SessionRepository, StoredSecret,
};
use async_trait::async_trait;
use chrono::{DateTime, TimeDelta, Utc};
use domain::user::UserId;
use sqlx::{PgExecutor, PgPool};
use uuid::Uuid;

use super::error::db_error;

pub struct PgSessionRepository {
    pool: PgPool,
}

impl PgSessionRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn try_create(&self, user_id: UserId, token: StoredSecret) -> Result<(), sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        let session_id: Uuid =
            sqlx::query_scalar("INSERT INTO sessions (user_id) VALUES ($1) RETURNING id")
                .bind(user_id.0)
                .fetch_one(&mut *tx)
                .await?;
        insert_token(&mut *tx, session_id, token).await?;
        tx.commit().await
    }

    async fn try_rotate(
        &self,
        old: SecretHash,
        new: StoredSecret,
        grace: TimeDelta,
        now: DateTime<Utc>,
    ) -> Result<RefreshOutcome, sqlx::Error> {
        let mut tx = self.pool.begin().await?;

        // FOR UPDATE khóa cả hai dòng: hai request đổi cùng một token phải xếp hàng,
        // request sau sẽ thấy `used_at` mà request trước vừa ghi.
        let row: Option<(Uuid, Uuid, Option<DateTime<Utc>>)> = sqlx::query_as(
            "SELECT s.id, s.user_id, t.used_at
             FROM refresh_tokens t
             JOIN sessions s ON s.id = t.session_id
             WHERE t.token_hash = $1 AND t.expires_at > $2
             FOR UPDATE",
        )
        .bind(&old.0[..])
        .bind(now)
        .fetch_optional(&mut *tx)
        .await?;
        let Some((session_id, user_id, used_at)) = row else {
            return Ok(RefreshOutcome::Invalid);
        };
        let user_id = UserId(user_id);

        if used_at.is_some_and(|used_at| now - used_at > grace) {
            sqlx::query("DELETE FROM sessions WHERE id = $1")
                .bind(session_id)
                .execute(&mut *tx)
                .await?;
            tx.commit().await?;
            tracing::warn!(user_id = %user_id.0, "refresh token cũ bị dùng lại, đã hủy phiên");
            return Ok(RefreshOutcome::ReuseDetected(user_id));
        }

        sqlx::query(
            "UPDATE refresh_tokens SET used_at = COALESCE(used_at, $2) WHERE token_hash = $1",
        )
        .bind(&old.0[..])
        .bind(now)
        .execute(&mut *tx)
        .await?;
        insert_token(&mut *tx, session_id, new).await?;
        tx.commit().await?;
        Ok(RefreshOutcome::Rotated(user_id))
    }
}

async fn insert_token(
    executor: impl PgExecutor<'_>,
    session_id: Uuid,
    token: StoredSecret,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "INSERT INTO refresh_tokens (token_hash, session_id, expires_at) VALUES ($1, $2, $3)",
    )
    .bind(&token.hash.0[..])
    .bind(session_id)
    .bind(token.expires_at)
    .execute(executor)
    .await?;
    Ok(())
}

#[async_trait]
impl SessionRepository for PgSessionRepository {
    async fn create(
        &self,
        user_id: UserId,
        refresh_token: StoredSecret,
    ) -> Result<(), RepositoryError> {
        self.try_create(user_id, refresh_token)
            .await
            .map_err(db_error)
    }

    async fn rotate(
        &self,
        old: SecretHash,
        new: StoredSecret,
        grace: TimeDelta,
        now: DateTime<Utc>,
    ) -> Result<RefreshOutcome, RepositoryError> {
        self.try_rotate(old, new, grace, now)
            .await
            .map_err(db_error)
    }

    async fn revoke(&self, token: SecretHash) -> Result<(), RepositoryError> {
        sqlx::query(
            "DELETE FROM sessions
             WHERE id = (SELECT session_id FROM refresh_tokens WHERE token_hash = $1)",
        )
        .bind(&token.0[..])
        .execute(&self.pool)
        .await
        .map_err(db_error)?;
        Ok(())
    }
}
