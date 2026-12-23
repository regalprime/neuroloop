# 11. Viết API bằng axum

> **Mục tiêu:** tự viết CRUD chạy trong RAM.
> **Chạy kèm:** `cargo run --example v11_axum_bo_nho` ([xem code](bai-tap/examples/v11_axum_bo_nho.rs)), gọi thử bằng [`goi-thu.http`](bai-tap/goi-thu.http)

axum có ba khái niệm chính: **router**, **handler**, **extractor**.

## 1. Router: bảng chỉ đường

```rust
let app = Router::new()
    .route("/notes", get(list).post(create))
    .route("/notes/{id}", get(get_one).delete(remove))
    .with_state(state);
```

Giống khai báo route trong `go_router`, nhưng mỗi đường dẫn còn chia theo method.

> Từ axum 0.8, tham số viết là `{id}`. Nhiều bài trên mạng còn dùng `:id` của bản cũ, chạy với 0.8 sẽ panic lúc khởi động.

## 2. Handler: một hàm async

```rust
async fn hello() -> &'static str { "xin chào" }
```

Nhận **extractor** làm tham số, trả về bất cứ thứ gì đổi được thành response (`IntoResponse`).

## 3. Extractor: khai báo cần gì, axum lấy cho

```rust
async fn create(
    State(st): State<AppState>,       // dữ liệu dùng chung
    Json(input): Json<NoteInput>,     // body JSON
) -> Result<(StatusCode, Json<Note>), ApiError> { ... }
```

| Extractor | Lấy từ | Khi sai, axum tự trả |
|---|---|---|
| `Path<Uuid>` | `/notes/{id}` | 400 |
| `Query<T>` | `?limit=20` | 400 |
| `Json<T>` | Body | 400, 415 hoặc 422 |
| `HeaderMap` | Tất cả header | |
| `State<T>` | `.with_state(...)` | |

Cú pháp `Json(input): Json<NoteInput>` là **tách** (destructuring) ngay ở tham số: `Json` là struct bọc một giá trị, ta lấy luôn phần ruột.

**Quy tắc:** extractor đọc body (`Json`, `String`, `Bytes`) phải nằm **cuối cùng**, vì body chỉ đọc được một lần. Đặt sai thứ tự sẽ gặp lỗi khó hiểu `the trait bound ... Handler<_, _> is not satisfied`.

> **Mẹo:** gặp lỗi `Handler` khó hiểu, gắn `#[axum::debug_handler]` lên trên hàm để có thông báo rõ hơn. `Cargo.toml` của bạn đã bật feature `macros` cho việc này.

## 4. Trả response

```rust
"text"                                  // 200, text/plain
Json(note)                              // 200, application/json
StatusCode::NO_CONTENT                  // 204
(StatusCode::CREATED, Json(note))       // 201 + JSON
```

## 5. State: dữ liệu dùng chung

```rust
#[derive(Clone, Default)]
struct AppState {
    notes: Arc<RwLock<HashMap<Uuid, Note>>>,
}
```

- axum **clone** state cho mỗi request, nên state phải rẻ khi clone. `Arc` giải quyết việc đó.
- Khi có database, chỗ này là `PgPool` hoặc service, thay cho `RwLock<HashMap>`.
- State giống các singleton bạn đăng ký trong `get_it`, nhưng được truyền tường minh.

## 6. Lỗi

Cho handler trả `Result<T, ApiError>` rồi dạy axum đổi `ApiError` thành response:

```rust
impl IntoResponse for ApiError {
    fn into_response(self) -> Response {
        let (status, msg) = match self {
            ApiError::NotFound => (StatusCode::NOT_FOUND, "không tìm thấy"),
            ApiError::Validation(m) => (StatusCode::UNPROCESSABLE_ENTITY, m),
        };
        (status, Json(json!({ "error": msg }))).into_response()
    }
}
```

Từ đó mọi handler dùng `?` thoải mái, và quy tắc "lỗi nào ra mã nào" nằm ở **một chỗ duy nhất**.

## 7. Thử nghiệm

Chạy ví dụ rồi lần lượt làm:

1. Tạo hai ghi chú, lấy danh sách. Để ý thứ tự có thể lộn xộn vì `HashMap`.
2. Gửi thiếu `title`. Ai trả lỗi: code của bạn hay axum?
3. Gọi `/notes/abc`. Mã gì?
4. Dừng server, chạy lại, lấy danh sách. Mất hết: đó là lý do cần database.
5. **Tự thêm** `PUT /notes/{id}` vào ví dụ. Gợi ý: `get_mut(&id)`, rồi so với bài 20.

## Tự kiểm tra

<details><summary>1. Vì sao <code>Json</code> phải là tham số cuối?</summary>
Nó tiêu thụ body của request, mà body chỉ đọc được một lần.
</details>
<details><summary>2. Vì sao state bọc trong <code>Arc</code>?</summary>
axum clone state cho mỗi request. <code>Arc</code> giúp mọi bản clone cùng trỏ tới một dữ liệu.
</details>

➡️ Tiếp theo: [12. SQL và PostgreSQL](12-sql-postgres.md)
