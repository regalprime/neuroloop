use application::ports::{RateDecision, RateLimit, RateLimiter, RepositoryError};
use async_trait::async_trait;
use chrono::{DateTime, Utc};
use sqlx::PgPool;

use super::error::db_error;

/// Bộ đếm trong database nên đúng cả khi chạy nhiều bản API cùng lúc.
pub struct PgRateLimiter {
    pool: PgPool,
}

impl PgRateLimiter {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl RateLimiter for PgRateLimiter {
    async fn hit(
        &self,
        key: &str,
        limit: RateLimit,
        now: DateTime<Utc>,
    ) -> Result<RateDecision, RepositoryError> {
        // Tăng và đọc trong cùng một câu lệnh. Nếu đọc trước rồi mới ghi thì 100 request
        // gửi cùng lúc đều thấy "còn lượt".
        let (hits, resets_at): (i32, DateTime<Utc>) = sqlx::query_as(
            "INSERT INTO rate_limits AS r (key, hits, resets_at)
             VALUES ($1, 1, $2)
             ON CONFLICT (key) DO UPDATE
             SET hits = CASE WHEN r.resets_at <= $3 THEN 1 ELSE r.hits + 1 END,
                 resets_at = CASE WHEN r.resets_at <= $3 THEN $2 ELSE r.resets_at END
             RETURNING hits, resets_at",
        )
        .bind(key)
        .bind(now + limit.window)
        .bind(now)
        .fetch_one(&self.pool)
        .await
        .map_err(db_error)?;

        Ok(if i64::from(hits) > i64::from(limit.max) {
            RateDecision::Blocked { until: resets_at }
        } else {
            RateDecision::Allowed
        })
    }

    async fn clear(&self, key: &str) -> Result<(), RepositoryError> {
        sqlx::query("DELETE FROM rate_limits WHERE key = $1")
            .bind(key)
            .execute(&self.pool)
            .await
            .map_err(db_error)?;
        Ok(())
    }
}
