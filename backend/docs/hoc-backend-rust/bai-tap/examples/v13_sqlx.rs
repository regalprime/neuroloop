//! Cần Postgres đang chạy và biến môi trường DATABASE_URL.
//! cargo run --example v13_sqlx
//!
//! Chỉ dùng bảng TẠM (temporary table) nên không đụng tới dữ liệu thật.

use chrono::{DateTime, Utc};
use sqlx::{Connection, FromRow, PgConnection};
use uuid::Uuid;

#[derive(Debug, FromRow)]
struct Note {
    id: Uuid,
    title: String,
    created_at: DateTime<Utc>,
}

#[tokio::main]
async fn main() -> Result<(), sqlx::Error> {
    let url = std::env::var("DATABASE_URL").expect("chưa đặt DATABASE_URL");
    let mut db = PgConnection::connect(&url).await?;

    sqlx::query(
        "CREATE TEMPORARY TABLE notes_tam (
            id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
            title TEXT NOT NULL UNIQUE,
            created_at TIMESTAMPTZ NOT NULL DEFAULT now()
        )",
    )
    .execute(&mut db)
    .await?;

    // fetch_one: đúng 1 dòng
    let note: Note = sqlx::query_as("INSERT INTO notes_tam (title) VALUES ($1) RETURNING *")
        .bind("Học SQLx")
        .fetch_one(&mut db)
        .await?;
    println!(
        "vừa tạo: {} | {} | {}",
        note.id, note.title, note.created_at
    );

    // fetch_optional: 0 hoặc 1 dòng -> Option
    let khong_co: Option<Note> = sqlx::query_as("SELECT * FROM notes_tam WHERE title = $1")
        .bind("không tồn tại")
        .fetch_optional(&mut db)
        .await?;
    println!("tìm: {khong_co:?}");

    // Transaction: chưa commit mà bị drop -> tự rollback
    {
        let mut tx = db.begin().await?;
        sqlx::query("INSERT INTO notes_tam (title) VALUES ('sẽ bị hủy')")
            .execute(&mut *tx)
            .await?;
    }

    // fetch_all: danh sách
    let ds: Vec<Note> = sqlx::query_as("SELECT * FROM notes_tam ORDER BY created_at")
        .fetch_all(&mut db)
        .await?;
    println!("số dòng sau rollback: {}", ds.len());

    // Lỗi UNIQUE
    let loi = sqlx::query("INSERT INTO notes_tam (title) VALUES ($1)")
        .bind("Học SQLx")
        .execute(&mut db)
        .await
        .unwrap_err();
    let trung = loi
        .as_database_error()
        .is_some_and(|e| e.is_unique_violation());
    println!("bị trùng? {trung}");
    Ok(())
}
