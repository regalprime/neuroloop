use application::ports::{EmailOutbox, OutgoingEmail, QueuedEmail, RepositoryError};
use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::user::Email;
use sqlx::{PgExecutor, PgPool};
use uuid::Uuid;

use super::error::db_error;

/// Nhận pool hoặc transaction đều được. `user_repository` gọi hàm này bên trong transaction
/// để dữ liệu và email cùng được ghi, hoặc cùng không.
pub async fn insert_email(
    executor: impl PgExecutor<'_>,
    email: &OutgoingEmail,
) -> Result<(), sqlx::Error> {
    sqlx::query("INSERT INTO email_outbox (recipient, subject, body) VALUES ($1, $2, $3)")
        .bind(email.to.as_str())
        .bind(&email.subject)
        .bind(&email.body)
        .execute(executor)
        .await?;
    Ok(())
}

#[derive(sqlx::FromRow)]
struct OutboxRow {
    id: Uuid,
    recipient: String,
    subject: String,
    body: String,
    attempts: i32,
}

impl From<OutboxRow> for QueuedEmail {
    fn from(row: OutboxRow) -> Self {
        Self {
            id: row.id,
            email: OutgoingEmail {
                to: Email::from_trusted(row.recipient),
                subject: row.subject,
                body: row.body,
            },
            attempt: row.attempts.unsigned_abs(),
        }
    }
}

pub struct PgEmailOutbox {
    pool: PgPool,
}

impl PgEmailOutbox {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl EmailOutbox for PgEmailOutbox {
    async fn enqueue(&self, email: OutgoingEmail) -> Result<(), RepositoryError> {
        insert_email(&self.pool, &email).await.map_err(db_error)
    }

    async fn claim(
        &self,
        limit: u32,
        now: DateTime<Utc>,
        lease_until: DateTime<Utc>,
    ) -> Result<Vec<QueuedEmail>, RepositoryError> {
        // SKIP LOCKED: dòng worker khác đang giữ thì bỏ qua, không đứng chờ.
        let rows = sqlx::query_as::<_, OutboxRow>(
            "UPDATE email_outbox
             SET attempts = attempts + 1, next_attempt_at = $3
             WHERE id IN (
                 SELECT id FROM email_outbox
                 WHERE failed_at IS NULL AND next_attempt_at <= $2
                 ORDER BY next_attempt_at
                 LIMIT $1
                 FOR UPDATE SKIP LOCKED)
             RETURNING id, recipient, subject, body, attempts",
        )
        .bind(i64::from(limit))
        .bind(now)
        .bind(lease_until)
        .fetch_all(&self.pool)
        .await
        .map_err(db_error)?;
        Ok(rows.into_iter().map(QueuedEmail::from).collect())
    }

    async fn mark_sent(&self, id: Uuid) -> Result<(), RepositoryError> {
        // Xóa hẳn: nội dung chứa mã bí mật, không nên giữ lại.
        sqlx::query("DELETE FROM email_outbox WHERE id = $1")
            .bind(id)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }

    async fn retry_at(&self, id: Uuid, at: DateTime<Utc>) -> Result<(), RepositoryError> {
        sqlx::query("UPDATE email_outbox SET next_attempt_at = $2 WHERE id = $1")
            .bind(id)
            .bind(at)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }

    async fn give_up(&self, id: Uuid, now: DateTime<Utc>) -> Result<(), RepositoryError> {
        sqlx::query("UPDATE email_outbox SET failed_at = $2 WHERE id = $1")
            .bind(id)
            .bind(now)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}
