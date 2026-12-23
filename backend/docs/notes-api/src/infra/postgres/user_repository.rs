use async_trait::async_trait;
use sqlx::PgPool;
use uuid::Uuid;

use super::map_error;
use crate::domain::{
    repository::{RepositoryError, UserRepository},
    user::{Email, PasswordHash, User, UserId},
};

#[derive(sqlx::FromRow)]
struct UserRow {
    id: Uuid,
    email: String,
    password_hash: String,
}

impl From<UserRow> for User {
    fn from(row: UserRow) -> Self {
        Self {
            id: UserId(row.id),
            email: Email::from_trusted(row.email),
            password_hash: PasswordHash(row.password_hash),
        }
    }
}

pub struct PgUserRepository {
    pool: PgPool,
}

impl PgUserRepository {
    pub fn new(pool: PgPool) -> Self {
        Self { pool }
    }
}

#[async_trait]
impl UserRepository for PgUserRepository {
    async fn create(
        &self,
        email: Email,
        password_hash: PasswordHash,
    ) -> Result<User, RepositoryError> {
        sqlx::query_as::<_, UserRow>(
            "INSERT INTO users (email, password_hash)
             VALUES ($1, $2)
             RETURNING id, email, password_hash",
        )
        .bind(email.as_str())
        .bind(password_hash.0)
        .fetch_one(&self.pool)
        .await
        .map(User::from)
        .map_err(map_error)
    }

    async fn find_by_email(&self, email: &Email) -> Result<Option<User>, RepositoryError> {
        sqlx::query_as::<_, UserRow>("SELECT id, email, password_hash FROM users WHERE email = $1")
            .bind(email.as_str())
            .fetch_optional(&self.pool)
            .await
            .map(|row| row.map(User::from))
            .map_err(map_error)
    }

    async fn find_by_id(&self, id: UserId) -> Result<Option<User>, RepositoryError> {
        sqlx::query_as::<_, UserRow>("SELECT id, email, password_hash FROM users WHERE id = $1")
            .bind(id.0)
            .fetch_optional(&self.pool)
            .await
            .map(|row| row.map(User::from))
            .map_err(map_error)
    }
}
