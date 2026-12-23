# 00. Chuẩn bị môi trường

## 1. Cần những gì?

| Công cụ | Vai trò | Tương đương bên Flutter |
|---|---|---|
| `rustup` | Cài và cập nhật Rust | `fvm` / `flutter upgrade` |
| `rustc` | Trình biên dịch | `dart compile` |
| `cargo` | Tạo project, tải thư viện, build, test | `flutter` + `pub` |
| `rust-analyzer` | Gợi ý code trong VS Code | Extension Dart |
| Docker Desktop | Chạy PostgreSQL mà không cần cài thẳng vào máy | |

Kiểm tra:

```powershell
cargo --version
```

```powershell
docker --version
```

Project dùng `edition = "2024"`, cần Rust 1.85 trở lên. Nếu cũ hơn, chạy `rustup update`.

Trong VS Code, cài extension **rust-analyzer**. IntelliJ IDEA cũng có plugin Rust.

## 2. Các lệnh cargo dùng hằng ngày

| Lệnh | Làm gì | Bên Flutter |
|---|---|---|
| `cargo new ten` | Tạo project | `flutter create` |
| `cargo add serde` | Thêm thư viện | `flutter pub add` |
| `cargo check` | Kiểm tra lỗi, **không** tạo file chạy, rất nhanh | `dart analyze` |
| `cargo run` | Build rồi chạy | `flutter run` |
| `cargo test` | Chạy test | `flutter test` |
| `cargo fmt` | Format code | `dart format` |
| `cargo clippy` | Gợi ý viết tốt hơn | `flutter_lints` |
| `cargo build --release` | Build bản tối ưu | `flutter build apk --release` |

> Lúc viết code, dùng `cargo check` liên tục. Chỉ `cargo run` khi cần chạy thật.

**Rust không có hot reload.** Sửa code xong phải dừng server (Ctrl+C) rồi `cargo run` lại.

## 3. File trong một project Rust

| File | Vai trò | Bên Flutter |
|---|---|---|
| `Cargo.toml` | Tên project, danh sách thư viện | `pubspec.yaml` |
| `Cargo.lock` | Phiên bản chính xác đã tải | `pubspec.lock` |
| `src/main.rs` | Điểm bắt đầu | `lib/main.dart` |
| `target/` | Kết quả build, không commit | `build/` |

## 4. Chạy thử thư mục bài tập

Từ thư mục `backend`:

```powershell
cd docs\hoc-backend-rust\bai-tap
```

```powershell
cargo run --example v02_co_ban
```

Lần đầu sẽ lâu vì phải tải và biên dịch thư viện, các lần sau nhanh hơn nhiều.

Chạy thử một bài tập:

```powershell
cargo test --test bai_01
```

Bạn sẽ thấy **FAILED** kèm `not yet implemented`. Đúng như vậy: `todo!()` là chỗ bạn cần điền. Học xong bài 02 rồi quay lại làm cho nó xanh.

## 5. Cách làm bài tập

1. Mở `bai-tap/src/bai_01.rs`, đọc chú thích phía trên mỗi hàm.
2. Thay `todo!()` bằng code của bạn.
3. Chạy `cargo test --test bai_01`.
4. Đọc lỗi, sửa, chạy lại tới khi `test result: ok`.
5. So với `bai-tap/loi-giai/bai_01.rs`. Cách của bạn khác mà test xanh vẫn là đúng.

## 6. Cách đọc lỗi compiler

```text
error[E0382]: borrow of moved value: `a`
 --> src/main.rs:4:15
  |
2 |     let a = String::from("x");
  |         - move occurs because `a` has type `String`, which does not implement the `Copy` trait
3 |     let b = a;
  |             - value moved here
4 |     println!("{a}");
  |               ^ value borrowed here after move
help: consider cloning the value if the performance cost is acceptable
```

Đọc theo thứ tự: **dòng đầu** (lỗi gì) → **mũi tên `^`** (ở đâu) → **`help:`** (sửa thế nào). Muốn giải thích dài hơn:

```powershell
rustc --explain E0382
```

Khi có nhiều lỗi, sửa lỗi **đầu tiên** trước. Các lỗi sau thường chỉ là hệ quả.

➡️ Tiếp theo: [01. Backend là gì?](01-backend-la-gi.md)
