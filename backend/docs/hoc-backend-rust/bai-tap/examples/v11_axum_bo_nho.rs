//! API ghi chú lưu trong RAM, chưa cần database.
//! cargo run --example v11_axum_bo_nho

use std::{
    collections::HashMap,
    sync::{Arc, RwLock},
};

use axum::{
    Json, Router,
    extract::{Path, Query, State},
    http::StatusCode,
    response::{IntoResponse, Response},
    routing::get,
};
use serde::{Deserialize, Serialize};
use serde_json::json;
use uuid::Uuid;

// ---- Dữ liệu ----

#[derive(Debug, Clone, Serialize)]
struct Note {
    id: Uuid,
    title: String,
    body: String,
}

#[derive(Debug, Deserialize)]
struct NoteInput {
    title: String,
    #[serde(default)] // client không gửi body thì lấy chuỗi rỗng
    body: String,
}

#[derive(Debug, Deserialize)]
struct ListParams {
    q: Option<String>,
}

// ---- State dùng chung cho mọi request ----

#[derive(Clone, Default)]
struct AppState {
    notes: Arc<RwLock<HashMap<Uuid, Note>>>,
}

// ---- Lỗi ----

enum ApiError {
    NotFound,
    Validation(&'static str),
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let (status, msg) = match self {
            ApiError::NotFound => (StatusCode::NOT_FOUND, "không tìm thấy"),
            ApiError::Validation(m) => (StatusCode::UNPROCESSABLE_ENTITY, m),
        };
        (status, Json(json!({ "error": msg }))).into_response()
    }
}

// ---- Handler ----

async fn list(State(st): State<AppState>, Query(p): Query<ListParams>) -> Json<Vec<Note>> {
    let notes = st.notes.read().unwrap();
    let kq = notes
        .values()
        .filter(|n| p.q.as_ref().is_none_or(|q| n.title.contains(q.as_str())))
        .cloned()
        .collect();
    Json(kq)
}

async fn create(
    State(st): State<AppState>,
    Json(input): Json<NoteInput>,
) -> Result<(StatusCode, Json<Note>), ApiError> {
    if input.title.trim().is_empty() {
        return Err(ApiError::Validation("title không được rỗng"));
    }
    let note = Note {
        id: Uuid::new_v4(),
        title: input.title,
        body: input.body,
    };
    st.notes.write().unwrap().insert(note.id, note.clone());
    Ok((StatusCode::CREATED, Json(note)))
}

async fn get_one(State(st): State<AppState>, Path(id): Path<Uuid>) -> Result<Json<Note>, ApiError> {
    let notes = st.notes.read().unwrap();
    notes.get(&id).cloned().map(Json).ok_or(ApiError::NotFound)
}

async fn remove(State(st): State<AppState>, Path(id): Path<Uuid>) -> Result<StatusCode, ApiError> {
    match st.notes.write().unwrap().remove(&id) {
        Some(_) => Ok(StatusCode::NO_CONTENT),
        None => Err(ApiError::NotFound),
    }
}

#[tokio::main]
async fn main() {
    let app = Router::new()
        .route("/notes", get(list).post(create))
        .route("/notes/{id}", get(get_one).delete(remove))
        .with_state(AppState::default());

    let listener = tokio::net::TcpListener::bind("127.0.0.1:3000")
        .await
        .expect("cổng 3000 đang bị chiếm");
    println!("http://127.0.0.1:3000/notes  (Ctrl+C để dừng)");
    axum::serve(listener, app).await.unwrap();
}
