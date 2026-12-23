# 08. Module, crate, test

> **Mục tiêu:** chia code ra nhiều file, dùng thư viện ngoài, viết test.

## 1. Module: phải khai báo thì file mới tồn tại

Khác biệt lớn nhất với Dart: tạo file `.rs` thôi **chưa đủ**. Phải khai báo bằng `mod`.

```text
src/
├── main.rs          mod domain;
└── domain/
    ├── mod.rs       pub mod error;   pub mod note;
    ├── error.rs
    └── note.rs
```

- `mod domain;` trong `main.rs`: tìm `src/domain.rs` hoặc `src/domain/mod.rs`.
- `pub mod error;` trong `domain/mod.rs`: tìm `src/domain/error.rs`.

> **Áp dụng ngay:** `backend/src/domain/error.rs` của bạn hiện **chưa được biên dịch**, vì chưa có `domain/mod.rs` và `main.rs` chưa có `mod domain;`. Có gõ sai trong đó thì compiler cũng không báo. Bài 20 sẽ sửa việc này ở bước đầu tiên.

## 2. `use`: rút gọn đường dẫn

```rust
use crate::domain::note::Note;       // crate = gốc của project mình
use super::error::DomainError;       // super = module cha
use std::collections::HashMap;       // thư viện chuẩn
use axum::{Json, Router};            // thư viện ngoài, gộp nhiều tên
```

`mod` là "file này thuộc project". `use` chỉ là đặt tên gọi tắt.

## 3. Quyền truy cập

| Viết | Ai thấy |
|---|---|
| không ghi gì | module hiện tại và các module con |
| `pub(crate)` | cả project |
| `pub` | mọi nơi |

Field của struct cũng private mặc định. Điều này rất hữu ích: để field private và chỉ cho tạo qua `new()` thì **không ai tạo được object sai** (xem `NoteDraft` ở bài 20).

## 4. Crate và Cargo.toml

Crate là một gói code, như package trên pub.dev. Kho chung là [crates.io](https://crates.io), tài liệu ở [docs.rs](https://docs.rs).

```toml
[dependencies]
serde = { version = "1", features = ["derive"] }

[dev-dependencies]        # chỉ dùng khi test
http-body-util = "0.1"
```

- `"1"` nghĩa là `>=1.0.0, <2.0.0`, giống `^1.0.0`. Với `"0.8"` là `>=0.8.0, <0.9.0`.
- **Features:** bật từng phần của thư viện. Gặp lỗi "không tìm thấy hàm" dù tài liệu có, hãy kiểm tra feature.

### Các crate trong `backend/Cargo.toml` của bạn

| Crate | Để làm gì | Giống bên Flutter |
|---|---|---|
| `axum` | Web framework: route, handler | |
| `tokio` | Chạy code async | Event loop có sẵn của Dart |
| `serde`, `serde_json` | JSON | `json_serializable` |
| `sqlx` | Gọi PostgreSQL | `drift` |
| `tower`, `tower-http` | Middleware | Interceptor của `dio` |
| `thiserror` | Định nghĩa lỗi | |
| `async-trait` | `async fn` trong `dyn Trait` | |
| `tracing`, `tracing-subscriber` | Ghi log | `logger` |
| `dotenvy` | Đọc file `.env` | `flutter_dotenv` |
| `uuid`, `chrono` | ID, thời gian | `uuid`, `DateTime` |

## 5. Test

Unit test viết **ngay trong file** chứa code:

```rust
pub fn cong(a: i32, b: i32) -> i32 { a + b }

#[cfg(test)]              // chỉ biên dịch khi chạy cargo test
mod tests {
    use super::*;         // lấy mọi thứ ở module cha, kể cả hàm private

    #[test]
    fn cong_hai_so() {
        assert_eq!(cong(2, 3), 5);
    }
}
```

Integration test nằm trong thư mục `tests/`, chỉ gọi được phần `pub` của thư viện. Các file `bai-tap/tests/bai_XX.rs` là loại này.

| Dart | Rust |
|---|---|
| `expect(a, b)` | `assert_eq!(a, b)` |
| `expect(x, isTrue)` | `assert!(x)` |
| `test('tên', () {})` | `#[test] fn ten() {}` |
| `test('...', () async {})` | `#[tokio::test] async fn ten() {}` |

```powershell
cargo test
```

`cargo test ten_ham` chỉ chạy các test có tên chứa `ten_ham`. `cargo test -- --nocapture` cho hiện `println!`.

## Tự kiểm tra

<details><summary>1. Tạo file <code>src/utils.rs</code> mà gọi không được, vì sao?</summary>
Chưa khai báo <code>mod utils;</code> trong <code>main.rs</code> hoặc <code>lib.rs</code>.
</details>
<details><summary>2. <code>#[cfg(test)]</code> để làm gì?</summary>
Đoạn đó chỉ được biên dịch khi chạy test, không nằm trong bản release.
</details>

➡️ Tiếp theo: [09. Async và Tokio](09-async-tokio.md)
