# 14. Kiến trúc phân lớp

> **Mục tiêu:** biết mỗi đoạn code nên nằm ở đâu.

App Flutter của bạn đã dùng clean architecture với bloc và get_it. Backend dùng lại đúng tư duy đó.

## 1. Bốn tầng

```text
HTTP request
    │
    ▼
┌─────────────────────────────────────────────┐
│ http/          handler, DTO, đổi lỗi -> mã  │  ~ UI + bloc
├─────────────────────────────────────────────┤
│ application/   service: các bước nghiệp vụ  │  ~ use case
├─────────────────────────────────────────────┤
│ domain/        entity, luật, trait repo     │  ~ domain
└─────────────────────────────────────────────┘
        ▲ impl trait NoteRepository
┌─────────────────────────────────────────────┐
│ infra/         SQLx, gọi API bên ngoài      │  ~ data
└─────────────────────────────────────────────┘
```

**Luật phụ thuộc:** mũi tên luôn hướng vào `domain`. Domain không biết HTTP hay Postgres tồn tại. Kiểm tra nhanh: trong `domain/` không được có `use axum` hoặc `use sqlx`.

| Tầng | Được làm | Không được làm |
|---|---|---|
| `http` | Đọc request, gọi service, trả response | Viết SQL, chứa luật nghiệp vụ |
| `application` | Phối hợp các bước, kiểm tra quyền | Biết về `StatusCode`, `Json` |
| `domain` | Kiểm tra dữ liệu, định nghĩa kiểu | Gọi mạng, gọi database |
| `infra` | Chạy SQL, đổi dòng thành entity | Quyết định luật nghiệp vụ |

## 2. Một ghi chú, ba hình dạng

| Kiểu | Tầng | Vì sao tách |
|---|---|---|
| `NoteRequest`, `NoteResponse` | http | Đổi JSON mà không ảnh hưởng nghiệp vụ, tránh lộ field nhạy cảm |
| `Note`, `NoteDraft` | domain | Khái niệm thật của bài toán |
| `NoteRow` | infra | Khớp với cột trong bảng |

Đổi qua lại bằng `impl From<A> for B`, giống `toEntity()` / `fromEntity()` bạn viết trong Flutter.

## 3. "Parse, don't validate"

Thay vì kiểm tra rồi **hy vọng** mọi nơi đều nhớ kiểm tra, hãy tạo một kiểu mà chỉ dữ liệu đúng mới tồn tại được:

```rust
pub struct NoteDraft { title: String, body: String }   // field private

impl NoteDraft {
    pub fn new(title: &str, body: &str) -> Result<Self, DomainError> { /* kiểm tra */ }
}
```

Hàm repository nhận `NoteDraft` thì chắc chắn dữ liệu đã hợp lệ. Compiler đảm bảo điều đó, không phải trí nhớ của bạn.

## 4. Lỗi đi ngược lên

```text
sqlx::Error ──From──▶ RepoError ──From──▶ ServiceError ──From──▶ ApiError ──▶ 500 + log
DomainError ─────────────From────────────▶ ServiceError ──From──▶ ApiError ──▶ 422
```

Mỗi mũi tên là một `impl From` (hoặc `#[from]`), nên trong code chỉ thấy dấu `?`.

**Nguyên tắc:** lỗi 5xx thì ghi chi tiết vào **log**, còn client chỉ nhận thông báo chung. Nội dung lỗi SQL có thể tiết lộ cấu trúc database.

## 5. Dependency injection

```rust
let repo = Arc::new(PgNoteRepository::new(pool));   // getIt.registerSingleton<NoteRepository>(...)
let service = NoteService::new(repo);
let app = http::router(service);
```

Không cần thư viện DI. `main.rs` là nơi duy nhất biết đang dùng Postgres.

## 6. Khi nào cần chia tầng như vậy?

Không phải lúc nào cũng cần. Với API nhỏ, vài file phẳng và handler gọi SQL trực tiếp là **hoàn toàn ổn**.

| | Phẳng | Phân lớp (bài 20, `notes-api`) |
|---|---|---|
| Số file | Ít, đọc nhanh | Nhiều hơn |
| Test không cần database | Khó | Dễ |
| Hợp với | Dự án nhỏ, thử nghiệm | Dự án lớn dần, nhiều luật |

## 7. Từ bản học tới bản doanh nghiệp

Bài 20 chỉ có một tính năng nên mỗi tầng là một **thư mục** trong cùng một crate. [`notes-api`](../notes-api/README.md) lớn hơn nên mỗi tầng là một **crate** riêng, theo cách của Microsoft và các dự án Rust lớn (README của nó có link nguồn).

Lợi ích chính: compiler giữ luật phụ thuộc. `domain/Cargo.toml` không khai báo `sqlx` thì viết `use sqlx` trong domain là không biên dịch được.

| Bài 20 | `notes-api`, trong `crates/` |
|---|---|
| `domain/note.rs` | `domain/src/note/`, mỗi khái niệm một file |
| `domain/error.rs` | `domain/src/validation_error.rs` và `application/src/common/app_error.rs` |
| `domain/repository.rs` | `application/src/ports/note_repository.rs` |
| `application/note_service.rs` | `application/src/notes/commands/` và `queries/`, mỗi việc một file |
| `infra/` | `infrastructure/` |
| `http/` | `api/` |

Trait repository đặt ở `domain` hay `application` đều gặp trong thực tế. `notes-api` đặt ở `application` cùng với các trait khác (gửi mail, băm mật khẩu), vì chính use case là bên cần chúng.

Đọc phần "Năm crate" và "Đọc code theo thứ tự này" trong README của `notes-api`.

## Tự kiểm tra

<details><summary>1. Luật "tối đa 100 ghi chú mỗi người" đặt ở tầng nào?</summary>
Application (service): cần hỏi repository đang có bao nhiêu rồi mới quyết định.
</details>
<details><summary>2. Vì sao <code>NoteResponse</code> tách khỏi <code>Note</code>?</summary>
Để đổi định dạng JSON hoặc ẩn field mà không ảnh hưởng domain, và ngược lại.
</details>

➡️ Tiếp theo: [15. Xác thực và bảo mật](15-xac-thuc-bao-mat.md)
