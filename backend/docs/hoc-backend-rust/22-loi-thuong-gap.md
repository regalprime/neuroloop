# 22. Lỗi thường gặp

Dùng Ctrl+F để tìm mã lỗi. Muốn giải thích đầy đủ: `rustc --explain E0382`.

## Lỗi biên dịch

| Mã | Thông báo | Nguyên nhân | Cách sửa | Bài |
|---|---|---|---|---|
| E0382 | borrow of moved value | Dùng lại biến đã chuyển quyền sở hữu | Truyền `&x`, đổi thứ tự, hoặc `.clone()` | 03 |
| E0502 | cannot borrow as mutable because it is also borrowed as immutable | Vừa đọc vừa sửa | Dùng xong tham chiếu đọc rồi mới sửa | 03 |
| E0384 | cannot assign twice to immutable variable | Quên `mut` | `let mut x` | 02 |
| E0515 | cannot return reference to local variable | Trả tham chiếu tới thứ sắp bị hủy | Trả `String` thay vì `&str` | 03 |
| E0106 | missing lifetime specifier | Compiler không biết kết quả mượn từ đâu | Trả kiểu sở hữu, hoặc thêm `'a` | 07 |
| E0308 | mismatched types | Sai kiểu, hay do thừa `;` ở dòng cuối hoặc lẫn `&str` với `String` | Bỏ `;`, `.to_string()`, `&s` | 02 |
| E0004 | non-exhaustive patterns | `match` thiếu nhánh | Thêm nhánh | 04 |
| E0277 | the `?` operator can only be used in a function that returns `Result` or `Option` | Dùng `?` trong hàm trả `()` | Đổi kiểu trả về | 05 |
| E0277 | cannot be sent between threads safely | Dùng `Rc` giữa các thread | Đổi sang `Arc` | 09 |
| E0373 | closure may outlive the current function | Thiếu `move` | `move \|\| ...`, `async move { ... }` | 06 |
| E0038 | the trait is not dyn compatible | `async fn` trong trait dùng với `dyn` | Gắn `#[async_trait]` lên trait và impl | 07 |

**`the trait bound ... Handler<_, _> is not satisfied`** (axum). Kiểm tra lần lượt:
1. `Json` có phải tham số cuối không?
2. Kiểu trả về có `IntoResponse` không? Struct phải bọc trong `Json(...)` và có `Serialize`.
3. Kiểu trong `State<T>` có khớp với `.with_state(...)` không?
4. Vẫn bí thì gắn `#[axum::debug_handler]` lên hàm.

## Lỗi lúc chạy

| Hiện tượng | Nguyên nhân | Cách sửa |
|---|---|---|
| Không mở được cổng, `os error 10048` | Cổng 3000 đang bị chiếm, thường là server cũ | Tắt cửa sổ cũ, hoặc đặt `PORT=3001` |
| `failed to remove file ...exe`, `Access is denied (os error 5)` khi build | Server cũ vẫn chạy nên Windows khóa file | Ctrl+C server cũ rồi build lại |
| `thiếu DATABASE_URL` | Chưa có `.env`, hoặc chạy từ thư mục khác | Chạy trong thư mục `backend` |
| Không kết nối được database | Docker chưa bật | Mở Docker Desktop, `docker compose up -d` |
| `password authentication failed` | Mật khẩu ở `DATABASE_URL` khác `POSTGRES_PASSWORD`, **hoặc** đổi mật khẩu sau khi volume đã tạo | Xem bên dưới |
| `migration 1 was previously applied but has been modified` | Sửa migration đã chạy | Trả file về như cũ, viết migration mới |
| Panic lúc khởi động: `Path segments must not start with :` | Cú pháp axum cũ | Đổi `:id` thành `{id}` |

### Đổi mật khẩu Postgres mà vẫn sai

Postgres chỉ đọc `POSTGRES_PASSWORD` **lần đầu tạo volume**. Cách sửa không mất dữ liệu là đổi mật khẩu bên trong database:

```powershell
docker exec -it notes-db psql -U postgres -c "ALTER USER postgres PASSWORD 'mat-khau-moi'"
```

> ⚠️ `docker compose down -v` cũng giải quyết được nhưng **xóa toàn bộ dữ liệu**. Chỉ dùng khi không cần giữ gì.

## Gọi API bị lỗi

| Mã | Nghĩa ở dự án này |
|---|---|
| 400 | `id` không phải UUID, hoặc JSON hỏng cú pháp |
| 404 không có body | Sai đường dẫn, chưa có route |
| 404 có JSON | Route đúng, nhưng ghi chú không tồn tại |
| 405 | Đúng đường dẫn, sai method |
| 413 | Body quá 64 KB |
| 415 | Thiếu `Content-Type: application/json` |
| 422 dạng chữ | JSON thiếu field hoặc sai kiểu (axum trả) |
| 422 dạng JSON | Không qua được luật trong domain |
| 500 | Xem log ở terminal server |

## Quy trình khi bí

1. Đọc **lỗi đầu tiên**, đọc cả dòng `help:`.
2. `rustc --explain <mã>`.
3. Thu nhỏ: bớt code tới khi còn vài dòng vẫn lỗi.
4. Thử nhanh trên [Rust Playground](https://play.rust-lang.org).
5. Khi hỏi người khác hoặc AI: đưa **đủ** thông báo lỗi và đoạn code liên quan, và hỏi "vì sao" chứ không chỉ "sửa thế nào".
