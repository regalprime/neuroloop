use application::{
    common::{Cursor, PageRequest},
    ports::{
        EmailTokenPurpose, NewEmailToken, RegisterOutcome, RepositoryError, SecretHash,
        UserRepository,
    },
};
use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::user::{Email, PasswordHash, Role, User, UserId};
use sqlx::{PgConnection, PgPool};
use uuid::Uuid;

use super::{email_outbox::insert_email, error::db_error};

/// Một dòng trong bảng `users`, tên field trùng tên cột.
#[derive(sqlx::FromRow)]
struct UserRow {
    id: Uuid,
    email: String,
    password_hash: String,
    role: String,
    email_verified_at: Option<DateTime<Utc>>,
    created_at: DateTime<Utc>,
}

impl TryFrom<UserRow> for User {
    type Error = RepositoryError;

    fn try_from(row: UserRow) -> Result<Self, Self::Error> {
        Ok(Self {
            id: UserId(row.id),
            email: Email::from_trusted(row.email),
            password_hash: PasswordHash(row.password_hash),
            role: Role::parse(&row.role).map_err(|e| RepositoryError(Box::new(e)))?,
            email_verified_at: row.email_verified_at,
            created_at: row.created_at,
        })
    }
}

fn purpose_text(purpose: EmailTokenPurpose) -> &'static str {
    match purpose {
        EmailTokenPurpose::VerifyEmail => "verify_email",
        EmailTokenPurpose::ResetPassword => "reset_password",
    }
}

pub struct PgUserRepository {
    pool: PgPool,
}

impl PgUserRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }

    async fn try_register(
        &self,
        email: Email,
        password_hash: PasswordHash,
        token: NewEmailToken,
    ) -> Result<RegisterOutcome, sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        // Tài khoản đã xác nhận thì điều kiện WHERE sai: không ghi gì và không trả dòng nào.
        let user_id: Option<Uuid> = sqlx::query_scalar(
            "INSERT INTO users (email, password_hash)
             VALUES ($1, $2)
             ON CONFLICT (email) DO UPDATE
             SET password_hash = EXCLUDED.password_hash
             WHERE users.email_verified_at IS NULL
             RETURNING id",
        )
        .bind(email.as_str())
        .bind(password_hash.0)
        .fetch_optional(&mut *tx)
        .await?;
        let Some(user_id) = user_id else {
            return Ok(RegisterOutcome::AlreadyVerified);
        };

        put_token(&mut tx, user_id, &token).await?;
        tx.commit().await?;
        Ok(RegisterOutcome::Registered)
    }

    async fn try_replace_token(
        &self,
        user_id: UserId,
        token: NewEmailToken,
    ) -> Result<(), sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        put_token(&mut tx, user_id.0, &token).await?;
        tx.commit().await
    }

    async fn try_verify_email(
        &self,
        token: SecretHash,
        now: DateTime<Utc>,
    ) -> Result<bool, sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        let Some(user_id) = take_token(&mut tx, token, EmailTokenPurpose::VerifyEmail, now).await?
        else {
            return Ok(false);
        };
        sqlx::query(
            "UPDATE users SET email_verified_at = COALESCE(email_verified_at, $2) WHERE id = $1",
        )
        .bind(user_id)
        .bind(now)
        .execute(&mut *tx)
        .await?;
        tx.commit().await?;
        Ok(true)
    }

    async fn try_reset_password(
        &self,
        token: SecretHash,
        password_hash: PasswordHash,
        now: DateTime<Utc>,
    ) -> Result<Option<Email>, sqlx::Error> {
        let mut tx = self.pool.begin().await?;
        let Some(user_id) =
            take_token(&mut tx, token, EmailTokenPurpose::ResetPassword, now).await?
        else {
            return Ok(None);
        };
        // Đọc được thư đặt lại mật khẩu cũng chứng minh là chủ email, nên xác nhận luôn.
        let email: String = sqlx::query_scalar(
            "UPDATE users
             SET password_hash = $2, email_verified_at = COALESCE(email_verified_at, $3)
             WHERE id = $1
             RETURNING email",
        )
        .bind(user_id)
        .bind(password_hash.0)
        .bind(now)
        .fetch_one(&mut *tx)
        .await?;
        // Có thể người dùng đổi mật khẩu vì bị lộ: đăng xuất mọi thiết bị.
        sqlx::query("DELETE FROM sessions WHERE user_id = $1")
            .bind(user_id)
            .execute(&mut *tx)
            .await?;
        tx.commit().await?;
        Ok(Some(Email::from_trusted(email)))
    }
}

/// Ghi mã mới đè lên mã cũ cùng loại và xếp email vào hàng đợi.
async fn put_token(
    connection: &mut PgConnection,
    user_id: Uuid,
    token: &NewEmailToken,
) -> Result<(), sqlx::Error> {
    sqlx::query(
        "INSERT INTO email_tokens (token_hash, user_id, purpose, expires_at)
         VALUES ($1, $2, $3, $4)
         ON CONFLICT (user_id, purpose) DO UPDATE
         SET token_hash = EXCLUDED.token_hash, expires_at = EXCLUDED.expires_at",
    )
    .bind(&token.secret.hash.0[..])
    .bind(user_id)
    .bind(purpose_text(token.purpose))
    .bind(token.secret.expires_at)
    .execute(&mut *connection)
    .await?;
    insert_email(connection, &token.message).await
}

/// Lấy mã ra khỏi database và trả về chủ của nó. Hai request cùng dùng một mã
/// thì chỉ một request lấy được.
async fn take_token(
    connection: &mut PgConnection,
    token: SecretHash,
    purpose: EmailTokenPurpose,
    now: DateTime<Utc>,
) -> Result<Option<Uuid>, sqlx::Error> {
    // Khóa dòng `users` trước, cùng thứ tự với `try_register`, để hai bên không khóa chéo nhau.
    sqlx::query(
        "SELECT 1 FROM users
         WHERE id = (SELECT user_id FROM email_tokens WHERE token_hash = $1)
         FOR UPDATE",
    )
    .bind(&token.0[..])
    .execute(&mut *connection)
    .await?;

    sqlx::query_scalar(
        "DELETE FROM email_tokens
         WHERE token_hash = $1 AND purpose = $2 AND expires_at > $3
         RETURNING user_id",
    )
    .bind(&token.0[..])
    .bind(purpose_text(purpose))
    .bind(now)
    .fetch_optional(connection)
    .await
}

#[async_trait]
impl UserRepository for PgUserRepository {
    async fn find_by_id(&self, id: UserId) -> Result<Option<User>, RepositoryError> {
        sqlx::query_as::<_, UserRow>("SELECT * FROM users WHERE id = $1")
            .bind(id.0)
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?
            .map(User::try_from)
            .transpose()
    }

    async fn find_by_email(&self, email: &Email) -> Result<Option<User>, RepositoryError> {
        sqlx::query_as::<_, UserRow>("SELECT * FROM users WHERE email = $1")
            .bind(email.as_str())
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?
            .map(User::try_from)
            .transpose()
    }

    async fn list(&self, page: PageRequest) -> Result<Vec<User>, RepositoryError> {
        let after: Option<Cursor> = page.after();
        sqlx::query_as::<_, UserRow>(
            "SELECT * FROM users
             WHERE $1::timestamptz IS NULL OR (created_at, id) < ($1, $2::uuid)
             ORDER BY created_at DESC, id DESC
             LIMIT $3",
        )
        .bind(after.map(|cursor| cursor.created_at))
        .bind(after.map(|cursor| cursor.id))
        .bind(i64::from(page.fetch_limit()))
        .fetch_all(&self.pool)
        .await
        .map_err(db_error)?
        .into_iter()
        .map(User::try_from)
        .collect()
    }

    async fn register(
        &self,
        email: Email,
        password_hash: PasswordHash,
        token: NewEmailToken,
    ) -> Result<RegisterOutcome, RepositoryError> {
        self.try_register(email, password_hash, token)
            .await
            .map_err(db_error)
    }

    async fn replace_email_token(
        &self,
        user_id: UserId,
        token: NewEmailToken,
    ) -> Result<(), RepositoryError> {
        self.try_replace_token(user_id, token)
            .await
            .map_err(db_error)
    }

    async fn verify_email(
        &self,
        token: SecretHash,
        now: DateTime<Utc>,
    ) -> Result<bool, RepositoryError> {
        self.try_verify_email(token, now).await.map_err(db_error)
    }

    async fn reset_password(
        &self,
        token: SecretHash,
        password_hash: PasswordHash,
        now: DateTime<Utc>,
    ) -> Result<Option<Email>, RepositoryError> {
        self.try_reset_password(token, password_hash, now)
            .await
            .map_err(db_error)
    }

    async fn set_role(&self, id: UserId, role: Role) -> Result<Option<User>, RepositoryError> {
        sqlx::query_as::<_, UserRow>("UPDATE users SET role = $2 WHERE id = $1 RETURNING *")
            .bind(id.0)
            .bind(role.as_str())
            .fetch_optional(&self.pool)
            .await
            .map_err(db_error)?
            .map(User::try_from)
            .transpose()
    }
}
