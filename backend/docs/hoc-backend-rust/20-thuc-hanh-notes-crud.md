# 20. Dự án: viết tiếp notes-crud của bạn

> **Đích đến:** API ghi chú phân lớp, lưu vào PostgreSQL, có test, viết ngay trong `backend/src`.
> **Cần đọc trước:** 03, 04, 05, 07, 11, 13, 14.

Bạn đã có sẵn: `Cargo.toml` đủ thư viện, hai migration, `docker-compose.yml`, và `src/domain/error.rs`. Dự án này xây tiếp từ đó.

**Hãy tự gõ.** Sau mỗi bước có lệnh kiểm tra. Chưa qua thì đừng sang bước sau. Nên commit sau mỗi bước.

Trong lúc làm bước 1 và 2, bạn sẽ thấy cảnh báo `is never used`. Đó là bình thường: code viết xong nhưng chưa có ai gọi. Hết bước 4 thì hết cảnh báo.

Cây thư mục cuối cùng:

```text
src/
├── main.rs
├── config.rs
├── domain/        mod.rs  error.rs  note.rs  repository.rs
├── application/   mod.rs  note_service.rs
├── infra/         mod.rs  memory_note_repository.rs  pg_note_repository.rs
└── http/          mod.rs  error.rs  notes.rs  tests.rs
```

---

## Bước 1. Domain: thế nào là một ghi chú hợp lệ?

`src/domain/error.rs` bạn đã viết rồi, giữ nguyên.

**`src/domain/note.rs`**

```rust
use chrono::{DateTime, Utc};
use uuid::Uuid;

use super::error::DomainError;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Note {
    pub id: Uuid,
    pub title: String,
    pub body: String,
    pub created_at: DateTime<Utc>,
    pub updated_at: DateTime<Utc>,
}

/// Dữ liệu đã được kiểm tra. Hai field là private nên ở module khác,
/// cách DUY NHẤT để có một `NoteDraft` là đi qua `NoteDraft::new`.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct NoteDraft {
    title: String,
    body: String,
}

impl NoteDraft {
    pub fn new(title: &str, body: &str) -> Result<Self, DomainError> {
        let title = title.trim();
        if !(1..=200).contains(&title.chars().count()) {
            return Err(DomainError::Validation {
                field: "title",
                message: "phải dài từ 1 đến 200 ký tự".to_string(),
            });
        }
        if body.chars().count() > 10_000 {
            return Err(DomainError::Validation {
                field: "body",
                message: "tối đa 10000 ký tự".to_string(),
            });
        }
        Ok(Self {
            title: title.to_string(),
            body: body.to_string(),
        })
    }

    pub fn title(&self) -> &str {
        &self.title
    }

    pub fn body(&self) -> &str {
        &self.body
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cat_khoang_trang_o_tieu_de() {
        let d = NoteDraft::new("  Học Rust  ", "").unwrap();
        assert_eq!(d.title(), "Học Rust");
    }

    #[test]
    fn tieu_de_rong_hoac_qua_dai_thi_loi() {
        assert!(NoteDraft::new("   ", "").is_err());
        assert!(NoteDraft::new(&"a".repeat(201), "").is_err());
        // 200 ký tự có dấu: nhiều hơn 200 byte nhưng vẫn hợp lệ
        assert!(NoteDraft::new(&"ộ".repeat(200), "").is_ok());
    }
}
```

Để ý:
- `chars().count()` đếm **ký tự**, còn `len()` đếm **byte**. Chữ "ộ" là 1 ký tự nhưng 3 byte. Postgres `char_length` cũng đếm ký tự, nên hai bên khớp nhau.
- Hai field của `NoteDraft` là private, nên không ai bỏ qua được bước kiểm tra.

**`src/domain/mod.rs`** (tạm thời)

```rust
pub mod error;
pub mod note;
```

Rồi thêm vào **dòng đầu** của `src/main.rs`:

```rust
mod domain;
```

Từ lúc này `error.rs` mới thật sự được biên dịch.

✅ **Kiểm tra** (phải thấy `2 passed`):

```powershell
cargo test
```

---

## Bước 2. Repository và service

**`src/domain/repository.rs`**

```rust
use async_trait::async_trait;
use uuid::Uuid;

use super::note::{Note, NoteDraft};

/// Lỗi của tầng lưu trữ. Domain không biết bên dưới là Postgres hay RAM.
#[derive(Debug, thiserror::Error)]
#[error("lỗi lưu trữ: {0}")]
pub struct RepoError(pub String);

#[async_trait]
pub trait NoteRepository: Send + Sync {
    async fn create(&self, draft: NoteDraft) -> Result<Note, RepoError>;
    async fn list(&self, limit: i64, offset: i64) -> Result<Vec<Note>, RepoError>;
    async fn find(&self, id: Uuid) -> Result<Option<Note>, RepoError>;
    async fn update(&self, id: Uuid, draft: NoteDraft) -> Result<Option<Note>, RepoError>;
    /// `true` nếu có xóa, `false` nếu id không tồn tại.
    async fn delete(&self, id: Uuid) -> Result<bool, RepoError>;
}
```

- `Send + Sync`: bắt buộc, vì nhiều thread cùng dùng một repository.
- `find` trả `Option`: "không thấy" không phải là lỗi của database.

Cập nhật **`src/domain/mod.rs`**:

```rust
pub mod error;
pub mod note;
pub mod repository;
```

**`src/application/mod.rs`**

```rust
pub mod note_service;
```

**`src/application/note_service.rs`**

```rust
use std::sync::Arc;

use uuid::Uuid;

use crate::domain::{
    error::DomainError,
    note::{Note, NoteDraft},
    repository::{NoteRepository, RepoError},
};

#[derive(Debug, thiserror::Error)]
pub enum ServiceError {
    #[error("không tìm thấy ghi chú")]
    NotFound,
    #[error(transparent)]
    Domain(#[from] DomainError),
    #[error(transparent)]
    Repo(#[from] RepoError),
}

#[derive(Clone)]
pub struct NoteService {
    repo: Arc<dyn NoteRepository>,
}

impl NoteService {
    pub fn new(repo: Arc<dyn NoteRepository>) -> Self {
        Self { repo }
    }

    pub async fn create(&self, title: &str, body: &str) -> Result<Note, ServiceError> {
        let draft = NoteDraft::new(title, body)?; // DomainError -> ServiceError nhờ #[from]
        Ok(self.repo.create(draft).await?) // RepoError -> ServiceError
    }

    pub async fn list(&self, limit: i64, offset: i64) -> Result<Vec<Note>, ServiceError> {
        // Không tin client: chặn trên để không ai xin 1 triệu dòng một lần.
        Ok(self.repo.list(limit.clamp(1, 100), offset.max(0)).await?)
    }

    pub async fn get(&self, id: Uuid) -> Result<Note, ServiceError> {
        self.repo.find(id).await?.ok_or(ServiceError::NotFound)
    }

    pub async fn update(&self, id: Uuid, title: &str, body: &str) -> Result<Note, ServiceError> {
        let draft = NoteDraft::new(title, body)?;
        self.repo
            .update(id, draft)
            .await?
            .ok_or(ServiceError::NotFound)
    }

    pub async fn delete(&self, id: Uuid) -> Result<(), ServiceError> {
        if self.repo.delete(id).await? {
            Ok(())
        } else {
            Err(ServiceError::NotFound)
        }
    }
}
```

`?` xuất hiện hai lần trong `create`, mỗi lần đổi một kiểu lỗi khác nhau thành `ServiceError` nhờ `#[from]`.

**`src/infra/memory_note_repository.rs`**: bản giả để test.

```rust
use std::sync::Mutex;

use async_trait::async_trait;
use chrono::Utc;
use uuid::Uuid;

use crate::domain::{
    note::{Note, NoteDraft},
    repository::{NoteRepository, RepoError},
};

/// Bản giả chạy trong RAM, dùng cho test (giống Fake repository bên Flutter).
#[derive(Default)]
pub struct MemoryNoteRepository {
    notes: Mutex<Vec<Note>>,
}

#[async_trait]
impl NoteRepository for MemoryNoteRepository {
    async fn create(&self, draft: NoteDraft) -> Result<Note, RepoError> {
        let now = Utc::now();
        let note = Note {
            id: Uuid::new_v4(),
            title: draft.title().to_string(),
            body: draft.body().to_string(),
            created_at: now,
            updated_at: now,
        };
        self.notes.lock().unwrap().push(note.clone());
        Ok(note)
    }

    async fn list(&self, limit: i64, offset: i64) -> Result<Vec<Note>, RepoError> {
        let notes = self.notes.lock().unwrap();
        Ok(notes
            .iter()
            .rev() // mới nhất trước
            .skip(offset as usize)
            .take(limit as usize)
            .cloned()
            .collect())
    }

    async fn find(&self, id: Uuid) -> Result<Option<Note>, RepoError> {
        let notes = self.notes.lock().unwrap();
        Ok(notes.iter().find(|n| n.id == id).cloned())
    }

    async fn update(&self, id: Uuid, draft: NoteDraft) -> Result<Option<Note>, RepoError> {
        let mut notes = self.notes.lock().unwrap();
        let Some(note) = notes.iter_mut().find(|n| n.id == id) else {
            return Ok(None);
        };
        note.title = draft.title().to_string();
        note.body = draft.body().to_string();
        note.updated_at = Utc::now();
        Ok(Some(note.clone()))
    }

    async fn delete(&self, id: Uuid) -> Result<bool, RepoError> {
        let mut notes = self.notes.lock().unwrap();
        let truoc = notes.len();
        notes.retain(|n| n.id != id);
        Ok(notes.len() < truoc)
    }
}
```

Không có `.await` nào trong lúc giữ khóa, nên dùng `std::sync::Mutex` là đúng (bài 09).

**`src/infra/mod.rs`** (tạm thời)

```rust
#[cfg(test)]
pub mod memory_note_repository;
```

Phần đầu `src/main.rs` lúc này:

```rust
mod application;
mod domain;
mod infra;
```

✅ **Kiểm tra** (vẫn `2 passed`, không có lỗi biên dịch):

```powershell
cargo test
```

---

## Bước 3. HTTP

**`src/http/error.rs`**

```rust
use axum::{
    Json,
    http::StatusCode,
    response::{IntoResponse, Response},
};
use serde_json::json;

use crate::{application::note_service::ServiceError, domain::error::DomainError};

/// Vỏ bọc để impl `IntoResponse`: nơi DUY NHẤT đổi lỗi nghiệp vụ thành mã HTTP.
pub struct ApiError(ServiceError);

impl From<ServiceError> for ApiError {
    fn from(e: ServiceError) -> Self {
        Self(e)
    }
}

impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        match self.0 {
            ServiceError::NotFound => (
                StatusCode::NOT_FOUND,
                Json(json!({ "code": "not_found", "message": "không tìm thấy ghi chú" })),
            ),
            ServiceError::Domain(DomainError::Validation { field, message }) => (
                StatusCode::UNPROCESSABLE_ENTITY,
                Json(json!({ "code": "validation", "field": field, "message": message })),
            ),
            ServiceError::Repo(e) => {
                // Chi tiết chỉ ghi vào log. Client chỉ nhận thông báo chung.
                tracing::error!(error = %e, "lỗi database");
                (
                    StatusCode::INTERNAL_SERVER_ERROR,
                    Json(json!({ "code": "internal", "message": "lỗi hệ thống" })),
                )
            }
        }
        .into_response()
    }
}
```

Vì sao cần `ApiError` bọc ngoài `ServiceError`? Để giữ tầng application không biết gì về HTTP.

**`src/http/notes.rs`**

```rust
use axum::{
    Json,
    extract::{Path, Query, State},
    http::StatusCode,
};
use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use super::error::ApiError;
use crate::{application::note_service::NoteService, domain::note::Note};

// ---- DTO: hình dạng JSON gửi và nhận ----

#[derive(Debug, Deserialize)]
pub struct NoteRequest {
    title: String,
    #[serde(default)]
    body: String,
}

#[derive(Debug, Serialize)]
pub struct NoteResponse {
    id: Uuid,
    title: String,
    body: String,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

impl From<Note> for NoteResponse {
    fn from(n: Note) -> Self {
        Self {
            id: n.id,
            title: n.title,
            body: n.body,
            created_at: n.created_at,
            updated_at: n.updated_at,
        }
    }
}

#[derive(Debug, Deserialize)]
pub struct PageParams {
    limit: Option<i64>,
    offset: Option<i64>,
}

// ---- Handler: lấy dữ liệu ra, gọi service, gói kết quả lại ----

pub async fn create(
    State(service): State<NoteService>,
    Json(req): Json<NoteRequest>,
) -> Result<(StatusCode, Json<NoteResponse>), ApiError> {
    let note = service.create(&req.title, &req.body).await?;
    Ok((StatusCode::CREATED, Json(note.into())))
}

pub async fn list(
    State(service): State<NoteService>,
    Query(p): Query<PageParams>,
) -> Result<Json<Vec<NoteResponse>>, ApiError> {
    let notes = service
        .list(p.limit.unwrap_or(20), p.offset.unwrap_or(0))
        .await?;
    Ok(Json(notes.into_iter().map(NoteResponse::from).collect()))
}

pub async fn get_one(
    State(service): State<NoteService>,
    Path(id): Path<Uuid>,
) -> Result<Json<NoteResponse>, ApiError> {
    Ok(Json(service.get(id).await?.into()))
}

pub async fn update(
    State(service): State<NoteService>,
    Path(id): Path<Uuid>,
    Json(req): Json<NoteRequest>,
) -> Result<Json<NoteResponse>, ApiError> {
    let note = service.update(id, &req.title, &req.body).await?;
    Ok(Json(note.into()))
}

pub async fn delete(
    State(service): State<NoteService>,
    Path(id): Path<Uuid>,
) -> Result<StatusCode, ApiError> {
    service.delete(id).await?;
    Ok(StatusCode::NO_CONTENT)
}
```

Mỗi handler chỉ 2 đến 3 dòng. Handler dài ra là dấu hiệu có logic đang nằm sai tầng.

**`src/http/mod.rs`**

```rust
mod error;
mod notes;
#[cfg(test)]
mod tests;

use std::time::Duration;

use axum::{Router, http::StatusCode, routing::get};
use tower_http::{limit::RequestBodyLimitLayer, timeout::TimeoutLayer, trace::TraceLayer};

use crate::application::note_service::NoteService;

pub fn router(service: NoteService) -> Router {
    Router::new()
        .route("/health", get(|| async { "ok" }))
        .route("/notes", get(notes::list).post(notes::create))
        .route(
            "/notes/{id}",
            get(notes::get_one).put(notes::update).delete(notes::delete),
        )
        .layer(RequestBodyLimitLayer::new(64 * 1024)) // body tối đa 64 KB
        .layer(TimeoutLayer::with_status_code(
            StatusCode::REQUEST_TIMEOUT,
            Duration::from_secs(10),
        ))
        .layer(TraceLayer::new_for_http()) // log mỗi request
        .with_state(service)
}
```

**`src/http/tests.rs`**

```rust
use std::sync::Arc;

use axum::{
    Router,
    body::Body,
    http::{Request, StatusCode, header},
};
use http_body_util::BodyExt;
use serde_json::{Value, json};
use tower::ServiceExt; // cho phép gọi `oneshot`

use crate::{
    application::note_service::NoteService, infra::memory_note_repository::MemoryNoteRepository,
};

fn app() -> Router {
    super::router(NoteService::new(Arc::new(MemoryNoteRepository::default())))
}

/// Gửi một request giả vào router, không cần mở cổng mạng.
async fn call(app: &Router, method: &str, uri: &str, body: Option<Value>) -> (StatusCode, Value) {
    let req = Request::builder()
        .method(method)
        .uri(uri)
        .header(header::CONTENT_TYPE, "application/json")
        .body(body.map_or(Body::empty(), |b| Body::from(b.to_string())))
        .unwrap();
    let res = app.clone().oneshot(req).await.unwrap();
    let status = res.status();
    let bytes = res.into_body().collect().await.unwrap().to_bytes();
    (
        status,
        serde_json::from_slice(&bytes).unwrap_or(Value::Null),
    )
}

#[tokio::test]
async fn vong_doi_mot_ghi_chu() {
    let app = app();

    let (s, note) = call(&app, "POST", "/notes", Some(json!({ "title": "Học axum" }))).await;
    assert_eq!(s, StatusCode::CREATED);
    let uri = format!("/notes/{}", note["id"].as_str().unwrap());

    let (s, got) = call(&app, "GET", &uri, None).await;
    assert_eq!((s, &got["title"]), (StatusCode::OK, &json!("Học axum")));

    let (s, upd) = call(&app, "PUT", &uri, Some(json!({ "title": "Mới" }))).await;
    assert_eq!((s, &upd["title"]), (StatusCode::OK, &json!("Mới")));

    let (s, list) = call(&app, "GET", "/notes?limit=10", None).await;
    assert_eq!((s, list.as_array().unwrap().len()), (StatusCode::OK, 1));

    assert_eq!(
        call(&app, "DELETE", &uri, None).await.0,
        StatusCode::NO_CONTENT
    );
    assert_eq!(call(&app, "GET", &uri, None).await.0, StatusCode::NOT_FOUND);
}

#[tokio::test]
async fn tieu_de_rong_tra_422() {
    let (s, body) = call(&app(), "POST", "/notes", Some(json!({ "title": "  " }))).await;
    assert_eq!(s, StatusCode::UNPROCESSABLE_ENTITY);
    assert_eq!(body["field"], "title");
}
```

Thêm `mod http;` vào `src/main.rs`.

✅ **Kiểm tra** (phải thấy `4 passed`, chưa cần Docker):

```powershell
cargo test
```

Bạn vừa có một API CRUD chạy đúng mà chưa cần tới database.

---

## Bước 4. Nối PostgreSQL và lắp ráp

**`src/infra/pg_note_repository.rs`**

```rust
use async_trait::async_trait;
use chrono::{DateTime, Utc};
use sqlx::PgPool;
use uuid::Uuid;

use crate::domain::{
    note::{Note, NoteDraft},
    repository::{NoteRepository, RepoError},
};

/// Hình dạng một dòng trong bảng `notes`. Tách khỏi `Note` để domain không dính tới sqlx.
#[derive(sqlx::FromRow)]
struct NoteRow {
    id: Uuid,
    title: String,
    body: String,
    created_at: DateTime<Utc>,
    updated_at: DateTime<Utc>,
}

impl From<NoteRow> for Note {
    fn from(r: NoteRow) -> Self {
        Note {
            id: r.id,
            title: r.title,
            body: r.body,
            created_at: r.created_at,
            updated_at: r.updated_at,
        }
    }
}

impl From<sqlx::Error> for RepoError {
    fn from(e: sqlx::Error) -> Self {
        RepoError(e.to_string())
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
    async fn create(&self, draft: NoteDraft) -> Result<Note, RepoError> {
        let row: NoteRow = sqlx::query_as(
            "INSERT INTO notes (title, body) VALUES ($1, $2)
             RETURNING id, title, body, created_at, updated_at",
        )
        .bind(draft.title())
        .bind(draft.body())
        .fetch_one(&self.pool)
        .await?;
        Ok(row.into())
    }

    async fn list(&self, limit: i64, offset: i64) -> Result<Vec<Note>, RepoError> {
        let rows: Vec<NoteRow> = sqlx::query_as(
            "SELECT id, title, body, created_at, updated_at FROM notes
             ORDER BY created_at DESC, id
             LIMIT $1 OFFSET $2",
        )
        .bind(limit)
        .bind(offset)
        .fetch_all(&self.pool)
        .await?;
        Ok(rows.into_iter().map(Note::from).collect())
    }

    async fn find(&self, id: Uuid) -> Result<Option<Note>, RepoError> {
        let row: Option<NoteRow> = sqlx::query_as(
            "SELECT id, title, body, created_at, updated_at FROM notes WHERE id = $1",
        )
        .bind(id)
        .fetch_optional(&self.pool)
        .await?;
        Ok(row.map(Note::from))
    }

    async fn update(&self, id: Uuid, draft: NoteDraft) -> Result<Option<Note>, RepoError> {
        let row: Option<NoteRow> = sqlx::query_as(
            "UPDATE notes SET title = $1, body = $2, updated_at = now()
             WHERE id = $3
             RETURNING id, title, body, created_at, updated_at",
        )
        .bind(draft.title())
        .bind(draft.body())
        .bind(id)
        .fetch_optional(&self.pool)
        .await?;
        Ok(row.map(Note::from))
    }

    async fn delete(&self, id: Uuid) -> Result<bool, RepoError> {
        let kq = sqlx::query("DELETE FROM notes WHERE id = $1")
            .bind(id)
            .execute(&self.pool)
            .await?;
        Ok(kq.rows_affected() > 0)
    }
}
```

**`src/infra/mod.rs`**

```rust
#[cfg(test)]
pub mod memory_note_repository;
pub mod pg_note_repository;
```

**`src/config.rs`**

```rust
use std::env;

pub struct Config {
    pub database_url: String,
    pub host: String,
    pub port: u16,
}

impl Config {
    /// Thiếu cấu hình thì dừng ngay lúc khởi động, đừng đợi tới khi có request.
    pub fn from_env() -> Self {
        dotenvy::dotenv().ok(); // đọc file .env nếu có
        Self {
            database_url: env::var("DATABASE_URL").expect("thiếu DATABASE_URL"),
            // Trong Docker phải đặt HOST=0.0.0.0 thì bên ngoài mới gọi vào được
            host: env::var("HOST").unwrap_or_else(|_| "127.0.0.1".to_string()),
            port: env::var("PORT")
                .unwrap_or_else(|_| "3000".to_string())
                .parse()
                .expect("PORT phải là số từ 0 đến 65535"),
        }
    }
}
```

**`src/main.rs`**: thay toàn bộ. Hai route thử nghiệm `/` và `/goodBye` kết thúc nhiệm vụ ở đây.

```rust
mod application;
mod config;
mod domain;
mod http;
mod infra;

use std::sync::Arc;

use sqlx::postgres::PgPoolOptions;
use tracing_subscriber::EnvFilter;

use crate::{
    application::note_service::NoteService, config::Config,
    infra::pg_note_repository::PgNoteRepository,
};

#[tokio::main]
async fn main() {
    let config = Config::from_env();
    tracing_subscriber::fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env().unwrap_or_else(|_| "info,tower_http=debug".into()),
        )
        .init();

    let pool = PgPoolOptions::new()
        .max_connections(5)
        .connect(&config.database_url)
        .await
        .expect("không kết nối được database (Docker đã chạy chưa?)");
    sqlx::migrate!("./migrations")
        .run(&pool)
        .await
        .expect("migration thất bại");

    // Lắp ráp các tầng, giống file injection.dart dùng get_it
    let repo = Arc::new(PgNoteRepository::new(pool));
    let service = NoteService::new(repo);
    let app = http::router(service);

    let listener = tokio::net::TcpListener::bind((config.host.as_str(), config.port))
        .await
        .expect("không mở được cổng");
    tracing::info!("server chạy tại http://{}", listener.local_addr().unwrap());
    axum::serve(listener, app)
        .with_graceful_shutdown(async {
            tokio::signal::ctrl_c().await.ok();
        })
        .await
        .unwrap();
}
```

Kiểm tra `.env` có đủ các biến như `.env.example`, và mật khẩu trong `DATABASE_URL` **trùng** với `POSTGRES_PASSWORD`. Bật Docker Desktop rồi:

```powershell
docker compose up -d
```

```powershell
cargo run
```

✅ **Kiểm tra:** thấy dòng `server chạy tại http://127.0.0.1:3000`. Mở cửa sổ PowerShell khác:

```powershell
Invoke-RestMethod http://127.0.0.1:3000/health
```

```powershell
Invoke-RestMethod -Method Post http://127.0.0.1:3000/notes -ContentType 'application/json' -Body '{"title":"ghi chu dau tien"}'
```

```powershell
Invoke-RestMethod http://127.0.0.1:3000/notes
```

Rồi **tắt server và chạy lại**: ghi chú vẫn còn. Thử thêm các trường hợp lỗi bằng [`goi-thu.http`](bai-tap/goi-thu.http).

Cuối cùng:

```powershell
cargo clippy --all-targets
```

---

## Lần theo một request

`PUT /notes/{id}` với tiêu đề rỗng đi qua:

1. `http/mod.rs`: ba layer, rồi route tới `notes::update`.
2. `http/notes.rs`: axum lấy `id` và JSON, gọi `service.update(...)`.
3. `application/note_service.rs`: gọi `NoteDraft::new`.
4. `domain/note.rs`: trả `Err(DomainError::Validation)`.
5. Dấu `?` đổi thành `ServiceError::Domain`, dấu `?` tiếp theo đổi thành `ApiError`.
6. `http/error.rs`: thành 422 kèm JSON.

Database chưa hề được gọi. Hãy tự lần theo trường hợp thành công.

## Bài tập mở rộng

Từ dễ tới khó. Mỗi bài: viết test trước, rồi mới viết code.

1. **Tìm kiếm:** `GET /notes?q=rust` bằng `ILIKE`.
2. **Ghim:** thêm cột `pinned BOOLEAN NOT NULL DEFAULT false` trong migration `0003`, ghi chú ghim lên đầu.
3. **Tổng số:** trả `{ "items": [...], "total": 57 }`.
4. **PATCH:** chỉ sửa field được gửi lên. Gợi ý: DTO toàn `Option<T>`.
5. **Test với Postgres thật** cho `PgNoteRepository` bằng `#[sqlx::test]`.
6. **Đăng nhập:** thêm bảng `users`, mang phần JWT từ [`notes-api`](../notes-api/) sang. Mọi truy vấn phải lọc theo `user_id`.
7. **Tính năng mới của NeuroLoop:** API cho habit và habit log, dùng bảng ở bài 12.

➡️ Tiếp theo: [21. Gọi API từ Flutter](21-ket-noi-flutter.md)
