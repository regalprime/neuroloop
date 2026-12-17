use axum::{
    Json, Router,
    extract::{Path, State},
    http::StatusCode,
    routing::{get, post},
};
use uuid::Uuid;

use crate::{
    AppState,
    auth::{AuthUser, create_token, hash_password, verify_password},
    error::AppError,
    models::{Credentials, Note, NoteInput, TokenResponse, User, UserResponse},
};

pub fn router() -> Router<AppState> {
    Router::new()
        .route("/auth/register", post(register))
        .route("/auth/login", post(login))
        .route("/me", get(me))
        .route("/notes", get(list_notes).post(create_note))
        .route(
            "/notes/{id}",
            get(get_note).put(update_note).delete(delete_note),
        )
}

// ---------- Xác thực ----------

async fn register(
    State(state): State<AppState>,
    Json(input): Json<Credentials>,
) -> Result<(StatusCode, Json<UserResponse>), AppError> {
    input.validate()?;
    let email = input.email.trim().to_lowercase();

    // Argon2 tốn CPU nên chạy ở thread riêng, không chặn runtime async.
    let password = input.password;
    let hash = tokio::task::spawn_blocking(move || hash_password(&password))
        .await
        .map_err(|_| AppError::Internal)??;

    let user = sqlx::query_as::<_, User>(
        "INSERT INTO users (email, password_hash) VALUES ($1, $2)
         RETURNING id, email, password_hash",
    )
    .bind(&email)
    .bind(&hash)
    .fetch_one(&state.db)
    .await?; // email trùng -> From<sqlx::Error> -> AppError::Conflict

    Ok((
        StatusCode::CREATED,
        Json(UserResponse {
            id: user.id,
            email: user.email,
        }),
    ))
}

async fn login(
    State(state): State<AppState>,
    Json(input): Json<Credentials>,
) -> Result<Json<TokenResponse>, AppError> {
    let email = input.email.trim().to_lowercase();

    let user =
        sqlx::query_as::<_, User>("SELECT id, email, password_hash FROM users WHERE email = $1")
            .bind(&email)
            .fetch_optional(&state.db)
            .await?
            .ok_or(AppError::Unauthorized)?; // cùng một lỗi cho "sai email" và "sai mật khẩu"

    let password = input.password;
    let hash = user.password_hash.clone();
    let ok = tokio::task::spawn_blocking(move || verify_password(&password, &hash))
        .await
        .map_err(|_| AppError::Internal)?;
    if !ok {
        return Err(AppError::Unauthorized);
    }

    let token = create_token(user.id, &state.jwt_secret)?;
    Ok(Json(TokenResponse { token }))
}

async fn me(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
) -> Result<Json<UserResponse>, AppError> {
    let user =
        sqlx::query_as::<_, User>("SELECT id, email, password_hash FROM users WHERE id = $1")
            .bind(user_id)
            .fetch_one(&state.db)
            .await?;
    Ok(Json(UserResponse {
        id: user.id,
        email: user.email,
    }))
}

// ---------- CRUD ghi chú (mọi truy vấn đều lọc theo user_id) ----------

async fn create_note(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
    Json(input): Json<NoteInput>,
) -> Result<(StatusCode, Json<Note>), AppError> {
    input.validate()?;
    let note = sqlx::query_as::<_, Note>(
        "INSERT INTO notes (user_id, title, body) VALUES ($1, $2, $3)
         RETURNING id, title, body, created_at, updated_at",
    )
    .bind(user_id)
    .bind(input.title.trim())
    .bind(&input.body)
    .fetch_one(&state.db)
    .await?;
    Ok((StatusCode::CREATED, Json(note)))
}

async fn list_notes(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
) -> Result<Json<Vec<Note>>, AppError> {
    let notes = sqlx::query_as::<_, Note>(
        "SELECT id, title, body, created_at, updated_at FROM notes
         WHERE user_id = $1 ORDER BY created_at DESC",
    )
    .bind(user_id)
    .fetch_all(&state.db)
    .await?;
    Ok(Json(notes))
}

async fn get_note(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
    Path(id): Path<Uuid>,
) -> Result<Json<Note>, AppError> {
    let note = sqlx::query_as::<_, Note>(
        "SELECT id, title, body, created_at, updated_at FROM notes
         WHERE id = $1 AND user_id = $2",
    )
    .bind(id)
    .bind(user_id)
    .fetch_one(&state.db) // không có dòng -> RowNotFound -> 404
    .await?;
    Ok(Json(note))
}

async fn update_note(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
    Path(id): Path<Uuid>,
    Json(input): Json<NoteInput>,
) -> Result<Json<Note>, AppError> {
    input.validate()?;
    let note = sqlx::query_as::<_, Note>(
        "UPDATE notes SET title = $1, body = $2, updated_at = now()
         WHERE id = $3 AND user_id = $4
         RETURNING id, title, body, created_at, updated_at",
    )
    .bind(input.title.trim())
    .bind(&input.body)
    .bind(id)
    .bind(user_id)
    .fetch_one(&state.db)
    .await?;
    Ok(Json(note))
}

async fn delete_note(
    State(state): State<AppState>,
    AuthUser(user_id): AuthUser,
    Path(id): Path<Uuid>,
) -> Result<StatusCode, AppError> {
    let result = sqlx::query("DELETE FROM notes WHERE id = $1 AND user_id = $2")
        .bind(id)
        .bind(user_id)
        .execute(&state.db)
        .await?;
    if result.rows_affected() == 0 {
        return Err(AppError::NotFound);
    }
    Ok(StatusCode::NO_CONTENT)
}
