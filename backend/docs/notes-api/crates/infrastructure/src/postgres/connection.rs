use std::time::Duration;

use sqlx::{
    PgPool,
    migrate::{MigrateError, Migrator},
    postgres::PgPoolOptions,
};

pub static MIGRATOR: Migrator = sqlx::migrate!("../../migrations");

pub async fn connect(database_url: &str, max_connections: u32) -> Result<PgPool, sqlx::Error> {
    PgPoolOptions::new()
        .max_connections(max_connections)
        // Hết kết nối rảnh thì báo lỗi sau 5 giây, thay vì để request chờ mãi.
        .acquire_timeout(Duration::from_secs(5))
        .connect(database_url)
        .await
}

/// Chạy những migration còn thiếu. Nhiều tiến trình gọi cùng lúc vẫn an toàn vì SQLx có khóa.
pub async fn migrate(pool: &PgPool) -> Result<(), MigrateError> {
    MIGRATOR.run(pool).await
}
