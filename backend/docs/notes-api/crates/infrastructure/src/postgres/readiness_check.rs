use application::ports::{BoxError, ReadinessCheck};
use async_trait::async_trait;
use sqlx::PgPool;

pub struct PgReadinessCheck {
    pool: PgPool,
}

impl PgReadinessCheck {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl ReadinessCheck for PgReadinessCheck {
    async fn check(&self) -> Result<(), BoxError> {
        sqlx::query("SELECT 1").execute(&self.pool).await?;
        Ok(())
    }
}
