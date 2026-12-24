# 09. Async và Tokio

> **Mục tiêu:** hiểu vì sao server xử lý được nhiều request cùng lúc và chia sẻ dữ liệu an toàn.
> **Chạy kèm:** `cargo run --example v09_async` ([xem code](bai-tap/examples/v09_async.rs))

## 1. Vì sao server cần async?

Phần lớn thời gian xử lý một request là **chờ**: chờ database, chờ mạng. Nếu mỗi request chiếm một thread rồi ngồi chờ, vài nghìn request sẽ cạn tài nguyên. Với async, trong lúc chờ thì thread đi làm việc khác.

Ví dụ: người phục vụ không đứng cạnh bếp chờ món của bàn 1, mà đi nhận order bàn 2.

## 2. So với Dart

| Dart | Rust |
|---|---|
| `Future<int> f() async` | `async fn f() -> i32` |
| `await f()` | `f().await` (viết **phía sau**) |
| `Future.wait([a(), b()])` | `tokio::join!(a(), b())` |
| `f().timeout(...)` | `tokio::time::timeout(..., f())` |
| `Future.delayed(d)` | `tokio::time::sleep(d)` |
| `Isolate.run(f)` | `tokio::task::spawn_blocking(f)` |

Ba khác biệt quan trọng:

1. **Future của Rust lười.** Gọi `f()` mà không `.await` thì **không có gì chạy**. Dart thì chạy ngay.
2. **Rust không có sẵn event loop.** Phải thêm runtime, phổ biến nhất là **Tokio**. `#[tokio::main]` khởi động nó.
3. **Tokio chạy trên nhiều thread.** Isolate của Dart không chung bộ nhớ, còn task của Tokio có thể chung, nên cần khóa.

## 3. Lần lượt hay cùng lúc?

```rust
let a = goi_api("a").await;              // 200ms
let b = goi_api("b").await;              // thêm 200ms -> khoảng 400ms

let (a, b) = tokio::join!(goi_api("a"), goi_api("b"));  // khoảng 200ms
```

`tokio::try_join!` dành cho các hàm trả `Result`: gặp lỗi đầu tiên là dừng.

## 4. Spawn: việc chạy nền

```rust
let task = tokio::spawn(async move { tinh().await });
let kq = task.await.unwrap();   // Err nếu task bị panic
```

Task có thể sống lâu hơn hàm tạo ra nó nên phải sở hữu dữ liệu: vì vậy có `move`.

axum tự làm việc này cho bạn. Mỗi kết nối chạy trong một task riêng.

## 5. Chia sẻ dữ liệu: `Arc` và `Mutex`

Luật "một chủ" ở bài 03 gặp khó khi nhiều task cùng cần một dữ liệu.

**`Arc<T>`**: nhiều chủ cùng sở hữu, có đếm số chủ. `Arc::clone` chỉ tăng bộ đếm, **không** sao chép dữ liệu. Mặc định chỉ đọc.

**`Mutex<T>`**: muốn đọc hay sửa phải lấy khóa, mỗi lúc một người.

```rust
let dem = Arc::new(Mutex::new(0));
let d = Arc::clone(&dem);
tokio::spawn(async move {
    *d.lock().unwrap() += 1;
});   // khóa tự mở khi hết phạm vi
```

| Cần | Dùng |
|---|---|
| Chia sẻ, chỉ đọc (cấu hình) | `Arc<T>` |
| Chia sẻ và sửa | `Arc<Mutex<T>>` |
| Đọc nhiều, sửa ít | `Arc<RwLock<T>>` |
| Pool kết nối database | `PgPool` (bên trong đã có Arc, cứ clone) |

`Rc` giống `Arc` nhưng chỉ dùng trong một thread. Đưa nhầm vào `tokio::spawn` sẽ gặp `future cannot be sent between threads safely`. Đổi thành `Arc` là xong.

### Hai loại Mutex

- `std::sync::Mutex`: dùng khi giữ khóa rất ngắn và **không `.await`** trong lúc giữ.
- `tokio::sync::Mutex`: dùng khi buộc phải giữ khóa qua `.await`. Lấy khóa bằng `.lock().await`.

## 6. Đừng chặn runtime

Trong hàm async, tránh việc chiếm thread lâu mà không có `.await`: `std::thread::sleep`, tính toán nặng, băm mật khẩu. Chúng làm các request khác bị đứng, giống việc tính toán nặng trên UI isolate làm app giật.

```rust
let hash = tokio::task::spawn_blocking(move || hash_password(&pw)).await;
```

Xem thực tế trong [`argon2_password_hasher.rs`](../notes-api/crates/infrastructure/src/security/argon2_password_hasher.rs) của `notes-api`.

## Bài tập

[`src/bai_07.rs`](bai-tap/src/bai_07.rs)

```powershell
cargo test --test bai_07
```

## Tự kiểm tra

<details><summary>1. <code>let f = goi_api("x");</code> rồi không làm gì nữa thì sao?</summary>
Không có gì được gửi đi. Compiler cũng cảnh báo future chưa được dùng.
</details>
<details><summary>2. <code>Arc::clone</code> có sao chép dữ liệu không?</summary>
Không, chỉ tăng bộ đếm số chủ.
</details>
<details><summary>3. Vì sao băm mật khẩu phải để trong <code>spawn_blocking</code>?</summary>
Nó tốn CPU và không có điểm <code>.await</code> nào, nên sẽ chiếm thread của runtime và làm chậm request khác.
</details>

➡️ Tiếp theo: [10. HTTP, REST, JSON](10-http-rest-json.md)
