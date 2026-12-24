use application::ports::{NewNote, NoteChanges, NoteFilter, NoteRepository, RepositoryError};
use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::{
    note::{Note, NoteBody, NoteId, NoteTitle},
    user::UserId,
};
use sqlx::PgPool;
use uuid::Uuid;

use super::error::db_error;

/// Một dòng trong bảng `notes`, tên field trùng tên cột.
/// Tách khỏi `Note` để domain không dính tới SQLx.
#[derive(sqlx::FromRow)]
struct NoteRow {
    id: Uuid,
    user_id: Uuid,
    title: String,
    body: String,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

impl From<NoteRow> for Note {
    fn from(row: NoteRow) -> Self {
        Self {
            id: NoteId(row.id),
            owner_id: UserId(row.user_id),
            title: NoteTitle::from_trusted(row.title),
            body: NoteBody::from_trusted(row.body),
            created_at: row.created_at,
            updated_at: row.updated_at,
        }
    }
}

pub struct PgNoteRepository {
    pool: PgPool,
}

impl PgNoteRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl NoteRepository for PgNoteRepository {
    async fn create(&self, note: NewNote) -> Result<Note, RepositoryError> {
        sqlx::query_as::<_, NoteRow>(
            "INSERT INTO notes (user_id, title, body)
             VALUES ($1, $2, $3)
             RETURNING id, user_id, title, body, created_at, updated_at",
        )
        .bind(note.owner_id.0)
        .bind(note.title.as_str())
        .bind(note.body.as_str())
        .fetch_one(&self.pool)
        .await
        .map(Note::from)
        .map_err(db_error)
    }

    async fn list(&self, filter: NoteFilter) -> Result<Vec<Note>, RepositoryError> {
        let after = filter.page.after();
        // `$2 IS NULL OR ...`: điều kiện tự tắt khi không truyền giá trị,
        // nhờ vậy câu SQL cố định, không phải ghép chuỗi.
        //
        // Dùng strpos thay cho LIKE để `%` và `_` người dùng gõ vào chỉ là ký tự thường.
        let rows = sqlx::query_as::<_, NoteRow>(
            "SELECT id, user_id, title, body, created_at, updated_at
             FROM notes
             WHERE user_id = $1
               AND ($2::text IS NULL
                    OR strpos(lower(title), lower($2)) > 0
                    OR strpos(lower(body), lower($2)) > 0)
               AND ($3::timestamptz IS NULL OR (created_at, id) < ($3, $4::uuid))
             ORDER BY created_at DESC, id DESC
             LIMIT $5",
        )
        .bind(filter.owner_id.0)
        .bind(filter.search)
        .bind(after.map(|cursor| cursor.created_at))
        .bind(after.map(|cursor| cursor.id))
        .bind(i64::from(filter.page.fetch_limit()))
        .fetch_all(&self.pool)
        .await
        .map_err(db_error)?;

        Ok(rows.into_iter().map(Note::from).collect())
    }

    async fn find(&self, owner_id: UserId, id: NoteId) -> Result<Option<Note>, RepositoryError> {
        sqlx::query_as::<_, NoteRow>(
            "SELECT id, user_id, title, body, created_at, updated_at
             FROM notes
             WHERE id = $1 AND user_id = $2",
        )
        .bind(id.0)
        .bind(owner_id.0)
        .fetch_optional(&self.pool)
        .await
        .map(|row| row.map(Note::from))
        .map_err(db_error)
    }

    async fn update(
        &self,
        owner_id: UserId,
        id: NoteId,
        changes: NoteChanges,
    ) -> Result<Option<Note>, RepositoryError> {
        // COALESCE($1, title): không gửi giá trị mới thì giữ giá trị cũ.
        // Gộp vào một câu UPDATE nên hai request sửa cùng lúc không ghi đè field của nhau.
        sqlx::query_as::<_, NoteRow>(
            "UPDATE notes
             SET title = COALESCE($1, title),
                 body = COALESCE($2, body),
                 updated_at = now()
             WHERE id = $3 AND user_id = $4
             RETURNING id, user_id, title, body, created_at, updated_at",
        )
        .bind(changes.title.as_ref().map(NoteTitle::as_str))
        .bind(changes.body.as_ref().map(NoteBody::as_str))
        .bind(id.0)
        .bind(owner_id.0)
        .fetch_optional(&self.pool)
        .await
        .map(|row| row.map(Note::from))
        .map_err(db_error)
    }

    async fn delete(&self, owner_id: UserId, id: NoteId) -> Result<bool, RepositoryError> {
        sqlx::query("DELETE FROM notes WHERE id = $1 AND user_id = $2")
            .bind(id.0)
            .bind(owner_id.0)
            .execute(&self.pool)
            .await
            .map(|result| result.rows_affected() > 0)
            .map_err(db_error)
    }
}
