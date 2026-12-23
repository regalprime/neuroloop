# 05. Option, Result và xử lý lỗi

> **Mục tiêu:** xử lý "không có giá trị" và "có lỗi" mà không cần null hay try/catch.
> **Chạy kèm:** `cargo run --example v05_loi` ([xem code](bai-tap/examples/v05_loi.rs))

## 1. Rust không có null, cũng không có exception

Cả hai được thay bằng enum bình thường của thư viện chuẩn:

```rust
enum Option<T> { Some(T), None }        // có hoặc không có
enum Result<T, E> { Ok(T), Err(E) }     // thành công hoặc lỗi
```

| Dart | Rust |
|---|---|
| `String?` | `Option<String>` |
| `Future<User>` có thể ném lỗi | `Result<User, LoiGiDo>` |

Trong Dart, nhìn `Future<User> getUser()` bạn **không biết** nó ném lỗi gì. Trong Rust, lỗi nằm ngay trong kiểu trả về. Gói `dartz`/`fpdart` với `Either<Failure, User>` chính là mượn ý tưởng này.

## 2. Làm việc với Option

| Dart | Rust |
|---|---|
| `x ?? 'mặc định'` | `x.unwrap_or("mặc định")` |
| `x?.length` | `x.map(\|s\| s.len())` |
| `x!` | `x.unwrap()` |
| `if (x != null)` | `if let Some(v) = x` |
| `x ?? (throw Loi())` | `x.ok_or(Loi)?` |

`unwrap_or(...)` luôn tính sẵn giá trị mặc định. Nếu tính tốn kém thì dùng `unwrap_or_else(|| ...)`.

## 3. Làm việc với Result

```rust
match "25".parse::<u32>() {
    Ok(n) => println!("số {n}"),
    Err(e) => println!("lỗi: {e}"),
}
```

### Toán tử `?`

Dùng nhiều nhất trong code backend:

```rust
let tuoi: u32 = s.parse()?;
```

Tương đương:

```rust
let tuoi: u32 = match s.parse() {
    Ok(v) => v,
    Err(e) => return Err(e.into()),   // thoát hàm, đổi kiểu lỗi nếu cần
};
```

Nhờ `?`, code đọc thẳng một mạch như có exception, nhưng vẫn thấy rõ dòng nào có thể lỗi.

`?` chỉ dùng được trong hàm trả về `Result` hoặc `Option`. Dùng sai chỗ sẽ gặp `E0277: the ? operator can only be used in a function that returns Result or Option`.

## 4. Tự định nghĩa lỗi bằng `thiserror`

```rust
#[derive(Debug, thiserror::Error)]
enum LoiTuoi {
    #[error("tuổi không phải là số")]
    KhongPhaiSo(#[from] std::num::ParseIntError),
    #[error("tuổi {0} nằm ngoài khoảng 1-120")]
    NgoaiKhoang(u32),
}
```

- `#[error("...")]`: câu hiện ra khi in lỗi bằng `{}`.
- `#[from]`: sinh `impl From<ParseIntError> for LoiTuoi`. Nhờ vậy `?` **tự đổi** `ParseIntError` thành `LoiTuoi`.

Đây là cách các tầng trong backend chuyển lỗi cho nhau: `sqlx::Error` → `RepoError` → `ServiceError` → mã HTTP (bài 14).

Đổi lỗi thủ công thì dùng `map_err`:

```rust
let n = s.parse::<u16>().map_err(|_| LoiCauHinh::CongSai(s.to_string()))?;
```

## 5. Panic, `unwrap`, `expect`

`panic!` là lỗi không cứu được, dừng luồng đang chạy. `unwrap()` sẽ panic nếu gặp `None` hoặc `Err`.

| Tình huống | Nên dùng |
|---|---|
| Dữ liệu từ người dùng, mạng, database | `Result` và `?`, **không** unwrap |
| Khởi động server mà thiếu cấu hình | `expect("thiếu DATABASE_URL")` là hợp lý |
| Trong test, ví dụ | `unwrap()` thoải mái |
| Chắc chắn không thể lỗi | `expect("lý do vì sao chắc chắn")` |

Nếu một handler panic, kết nối của request đó bị ngắt đột ngột, client không nhận được mã lỗi tử tế.

> Các file `main.rs` ở đây dùng `unwrap()`/`expect()` lúc khởi động là có chủ ý: server không chạy được thì nên chết ngay và nói rõ lý do.

## Bài tập

[`src/bai_04.rs`](bai-tap/src/bai_04.rs)

```powershell
cargo test --test bai_04
```

## Tự kiểm tra

<details><summary>1. <code>?</code> làm gì khi gặp <code>Err</code>?</summary>
Thoát khỏi hàm ngay và trả lỗi về, đồng thời đổi kiểu lỗi bằng <code>From</code> nếu cần.
</details>
<details><summary>2. Khi nào nên trả Option, khi nào nên trả Result?</summary>
Option khi "không có" là chuyện bình thường (tìm theo id). Result khi thất bại và người gọi cần biết lý do.
</details>
<details><summary>3. Vì sao không nên unwrap dữ liệu người dùng gửi lên?</summary>
Ai cũng có thể gửi dữ liệu sai để làm handler panic. Hãy trả lỗi 4xx.
</details>

➡️ Tiếp theo: [06. Collection, closure, iterator](06-collection-iterator.md)
