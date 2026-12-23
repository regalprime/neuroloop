# 16. Cấu hình, log, middleware

## 1. Cấu hình bằng biến môi trường

App Flutter của bạn có flavor `dev` và `prod`, mỗi bản build một file. Backend thì ngược lại: **cùng một file chạy**, khác nhau ở biến môi trường.

```rust
let url = std::env::var("DATABASE_URL").expect("thiếu DATABASE_URL");
```

| File | Commit? | Chứa |
|---|---|---|
| `.env` | **Không** | Giá trị thật trên máy bạn |
| `.env.example` | Có | Tên biến và giá trị giả để người khác biết cần gì |

`dotenvy::dotenv()` chép nội dung `.env` vào biến môi trường khi chạy dưới máy. Trên server thật thường không có `.env`, nền tảng sẽ cấp biến trực tiếp.

**Fail fast:** đọc và kiểm tra hết cấu hình ngay lúc khởi động. Chết ngay với thông báo rõ ràng tốt hơn chết lúc nửa đêm khi có request đầu tiên.

## 2. Log bằng `tracing`

Trên server không có debugger, log là mắt của bạn.

```rust
tracing::info!("server đã chạy");
tracing::warn!(user_id = %id, "đăng nhập sai nhiều lần");
tracing::error!(error = ?e, "lỗi database");
```

- `%` in kiểu `Display`, `?` in kiểu `Debug`.
- Viết dạng `tên = giá trị` để sau này tìm kiếm và lọc được, thay vì ghép hết vào một câu.

| Mức | Dùng cho |
|---|---|
| `error` | Cần người xem ngay |
| `warn` | Bất thường nhưng vẫn chạy |
| `info` | Sự kiện chính |
| `debug`, `trace` | Chi tiết khi tìm lỗi |

Chọn mức bằng biến `RUST_LOG`:

```powershell
$env:RUST_LOG = 'info,notes_crud=debug,tower_http=debug'
```

(Tên package `notes-crud` có dấu gạch ngang, nhưng trong log là `notes_crud`.)

**Không log** mật khẩu, token hay dữ liệu riêng tư.

## 3. Middleware

Giống `Interceptor` của `dio`, nhưng ở phía server: code chạy trước và sau **mọi** handler.

```text
request ─▶ Trace ─▶ Timeout ─▶ BodyLimit ─▶ handler
response ◀─ Trace ◀─ Timeout ◀─ BodyLimit ◀──┘
```

```rust
Router::new()
    .route("/notes", get(list))
    .layer(RequestBodyLimitLayer::new(64 * 1024))
    .layer(TimeoutLayer::with_status_code(StatusCode::REQUEST_TIMEOUT, Duration::from_secs(10)))
    .layer(TraceLayer::new_for_http())
```

> **Thứ tự:** `.layer()` thêm **sau** thì nằm **ngoài**, tức là chạy trước. Ở trên, `TraceLayer` chạy đầu tiên nên log được cả request bị timeout. Layer cũng chỉ áp dụng cho các route khai báo **trước** nó.

Các layer có sẵn trong `tower-http`:

| Layer | Để làm gì |
|---|---|
| `TraceLayer` | Log mỗi request |
| `TimeoutLayer` | Ngắt request quá lâu |
| `RequestBodyLimitLayer` | Chặn body quá lớn (413) |
| `CorsLayer` | Cho phép web khác tên miền |
| `SetRequestIdLayer` | Gắn ID cho mỗi request để lần theo log |

Tự viết một middleware:

```rust
use axum::{extract::Request, middleware::{self, Next}, response::Response};

async fn do_thoi_gian(req: Request, next: Next) -> Response {
    let t = std::time::Instant::now();
    let res = next.run(req).await;           // gọi phần bên trong
    tracing::info!(ms = t.elapsed().as_millis() as u64, "xong");
    res
}

// .layer(middleware::from_fn(do_thoi_gian))
```

## 4. Graceful shutdown

Khi deploy bản mới, server cũ nhận tín hiệu dừng. Tắt ngay sẽ cắt ngang request đang xử lý. `with_graceful_shutdown` ngừng nhận request mới, làm xong việc đang dở rồi mới tắt. Bài 20 có code.

## Tự kiểm tra

<details><summary>1. Vì sao không commit <code>.env</code>?</summary>
Nó chứa mật khẩu thật. Chỉ commit <code>.env.example</code>.
</details>
<details><summary>2. Muốn log cả request bị timeout thì đặt <code>TraceLayer</code> ở đâu?</summary>
Gọi <code>.layer(TraceLayer)</code> sau <code>.layer(TimeoutLayer)</code> để nó nằm ngoài cùng.
</details>

➡️ Tiếp theo: [17. Kiểm thử backend](17-kiem-thu.md)
