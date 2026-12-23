mod note_repository;
mod user_repository;

use std::time::Duration;

use async_trait::async_trait;
use sqlx::{PgPool, postgres::PgPoolOptions};

pub use note_repository::PgNoteRepository;
pub use user_repository::PgUserRepository;

use crate::{
    application::ports::{BoxError, ReadinessCheck},
    domain::repository::RepositoryError,
};

pub async fn connect(database_url: &str, max_connections: u32) -> Result<PgPool, sqlx::Error> {
    PgPoolOptions::new()
        .max_connections(max_connections)
        // Hết kết nối rảnh thì báo lỗi sau 5 giây, thay vì để request chờ mãi.
        .acquire_timeout(Duration::from_secs(5))
        .connect(database_url)
        .await
}

pub async fn migrate(pool: &PgPool) -> Result<(), sqlx::migrate::MigrateError> {
    sqlx::migrate!("./migrations").run(pool).await
}

/// Nơi duy nhất dịch lỗi của SQLx sang lỗi mà domain hiểu.
fn map_error(error: sqlx::Error) -> RepositoryError {
    match &error {
        sqlx::Error::Database(db) if db.is_unique_violation() => RepositoryError::AlreadyExists,
        _ => RepositoryError::Unexpected(Box::new(error)),
    }
}

pub struct PgReadiness {
    pool: PgPool,
}

impl PgReadiness {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl ReadinessCheck for PgReadiness {
    async fn check(&self) -> Result<(), BoxError> {
        sqlx::query("SELECT 1").execute(&self.pool).await?;
        Ok(())
    }
}
