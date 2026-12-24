# 13. Nối Rust với database bằng SQLx

> **Mục tiêu:** chạy SQL từ Rust an toàn và đổi kết quả thành struct.
> **Chạy kèm:** ví dụ [`v13_sqlx`](bai-tap/examples/v13_sqlx.rs) (chỉ dùng bảng tạm, không đụng dữ liệu thật)

SQLx **không phải ORM**: bạn viết SQL thật, nó lo gửi đi và đổi kết quả thành struct. Khác với `drift`, nơi bạn mô tả bảng bằng Dart.

Đặt `DATABASE_URL` cho cửa sổ PowerShell hiện tại (thay mật khẩu trong `.env` của bạn), rồi chạy trong `bai-tap`:

```powershell
$env:DATABASE_URL = 'postgres://postgres:MAT_KHAU@localhost:5432/notes'
```

```powershell
cargo run --example v13_sqlx
```

## 1. Chuỗi kết nối

```text
postgres://user:mật_khẩu@host:cổng/tên_database
```

Mật khẩu có ký tự như `@`, `:`, `/`, `#` thì phải mã hóa kiểu URL (`@` thành `%40`).

## 2. Connection pool

Mở một kết nối database tốn thời gian (bắt tay, đăng nhập). **Pool** giữ sẵn vài kết nối, cho mượn rồi thu lại.

```rust
let pool = PgPoolOptions::new().max_connections(5).connect(&url).await?;
```

Tạo **một** pool lúc khởi động rồi clone đi khắp nơi. Đừng tạo pool trong từng handler.

## 3. Truy vấn

```rust
#[derive(sqlx::FromRow)]
struct NoteRow { id: Uuid, title: String, created_at: DateTime<Utc> }

let note: NoteRow = sqlx::query_as("SELECT id, title, created_at FROM notes WHERE id = $1")
    .bind(id)              // điền vào $1
    .fetch_one(&pool)
    .await?;
```

| Hàm | Trả về | Dùng khi |
|---|---|---|
| `fetch_one` | `T`, không có dòng nào thì `Err(RowNotFound)` | Chắc chắn có đúng một dòng |
| `fetch_optional` | `Option<T>` | Tìm theo id |
| `fetch_all` | `Vec<T>` | Danh sách |
| `execute` | Số dòng bị tác động | `UPDATE`, `DELETE` không cần kết quả |

`FromRow` ghép theo **tên cột**. Cột có thể `NULL` thì field phải là `Option<T>`, nếu không sẽ lỗi lúc chạy.

## 4. SQL injection: luôn dùng `$1` và `.bind()`

```rust
// ❌ CỰC KỲ NGUY HIỂM
let sql = format!("SELECT * FROM users WHERE email = '{email}'");
```

Nếu `email` là `' OR '1'='1` thì câu lệnh thành "lấy tất cả user". Với `.bind()`, giá trị được gửi **tách khỏi** câu lệnh nên không bao giờ bị hiểu là SQL.

SQLx 0.9 còn chặn giúp: hàm `query` chỉ nhận chuỗi viết sẵn trong code, đưa kết quả của `format!` vào sẽ không biên dịch.

## 5. Transaction

```rust
let mut tx = pool.begin().await?;
sqlx::query("...").execute(&mut *tx).await?;
sqlx::query("...").execute(&mut *tx).await?;   // lỗi ở đây: ? thoát hàm, tx bị drop -> rollback
tx.commit().await?;
```

Nhờ ownership, quên `commit` thì tự rollback.

## 6. Phân biệt lỗi

```rust
match loi {
    sqlx::Error::RowNotFound => /* 404 */,
    sqlx::Error::Database(e) if e.is_unique_violation() => /* 409 */,
    _ => /* 500, ghi log */,
}
```

Xem thực tế trong [`user_repository.rs`](../notes-api/crates/infrastructure/src/postgres/user_repository.rs) của `notes-api`: ở đó email trùng được xử lý ngay trong câu SQL bằng `ON CONFLICT`.

## 7. `query_as` hay `query_as!`?

- `query_as(...)`: hàm thường. SQL sai thì lúc **chạy** mới biết.
- `query_as!(...)`: macro, kết nối database lúc **biên dịch** để kiểm tra SQL. An toàn hơn nhưng cần `DATABASE_URL` khi build.

Bộ này dùng bản hàm cho dễ bắt đầu. Khi quen, hãy tìm hiểu bản macro và lệnh `cargo sqlx prepare`.

## 8. Chạy migration

```rust
sqlx::migrate!("./migrations").run(&pool).await?;
```

Macro **nhúng** các file SQL vào file chạy lúc biên dịch. SQLx ghi các file đã chạy vào bảng `_sqlx_migrations`.

## Tự kiểm tra

<details><summary>1. Tìm ghi chú theo id nên dùng fetch nào?</summary>
<code>fetch_optional</code>: không thấy là chuyện bình thường, xử lý thành 404.
</details>
<details><summary>2. Vì sao không ghép giá trị vào SQL bằng <code>format!</code>?</summary>
Vì SQL injection. Dùng <code>$1</code> và <code>.bind()</code>.
</details>

➡️ Tiếp theo: [14. Kiến trúc phân lớp](14-kien-truc-phan-lop.md)
