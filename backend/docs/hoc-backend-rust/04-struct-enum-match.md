# 04. Struct, enum, match

> **Mục tiêu:** mô tả dữ liệu bằng struct và enum, xử lý từng trường hợp bằng `match`.
> **Chạy kèm:** `cargo run --example v04_struct_enum` ([xem code](bai-tap/examples/v04_struct_enum.rs))

## 1. Struct: class chỉ có dữ liệu

```rust
#[derive(Debug, Clone, PartialEq)]
struct GhiChu {
    id: u32,
    tieu_de: String,
    noi_dung: Option<String>,   // String? của Dart
}

let g = GhiChu { id: 1, tieu_de: "Học Rust".to_string(), noi_dung: None };
```

Phải điền **đủ mọi field**. Không có giá trị mặc định ngầm.

Hành vi viết tách riêng trong khối `impl`:

```rust
impl GhiChu {
    fn new(id: u32, tieu_de: &str) -> Self {         // không có self: gọi GhiChu::new(...)
        Self { id, tieu_de: tieu_de.to_string(), noi_dung: None }
    }
    fn tom_tat(&self) -> String {                    // chỉ đọc
        format!("#{} {}", self.id, self.tieu_de)
    }
    fn doi_ten(&mut self, moi: &str) {               // sửa
        self.tieu_de = moi.to_string();
    }
    fn vao_tieu_de(self) -> String { self.tieu_de }  // tiêu thụ luôn object
}
```

| Dart | Rust |
|---|---|
| `GhiChu(...)` constructor | Hàm thường, quy ước tên `new` |
| `this` | `self`, phải ghi rõ trong tham số |
| `GhiChu.tuJson()` | `GhiChu::tu_json()` (dùng `::`) |
| `g.copyWith(id: 2)` | `GhiChu { id: 2, ..g.clone() }` |
| `extends` | **Không có kế thừa.** Dùng trait (bài 07) hoặc lồng struct |
| `_private` | Mặc định đã private, muốn mở thì thêm `pub` |

## 2. `#[derive(...)]`: xin compiler viết hộ

| Derive | Cho bạn | Bên Dart |
|---|---|---|
| `Debug` | In bằng `{:?}` | `toString()` |
| `Clone` | `.clone()` | `copyWith()` |
| `PartialEq`, `Eq` | So sánh `==` | `equatable` |
| `Default` | `T::default()` | |
| `Serialize`, `Deserialize` | Đổi qua lại với JSON | `json_serializable` |

Khác với `build_runner`, derive chạy ngay trong lúc biên dịch, không sinh ra file `.g.dart`.

## 3. Enum: mỗi nhánh mang dữ liệu riêng

Enum của Rust giống **sealed class** của Dart 3 hơn là enum của Dart:

```rust
enum SuKien {
    Tao(GhiChu),                            // kèm một giá trị
    DoiTen { id: u32, ten_moi: String },    // kèm nhiều field có tên
    XoaHet,                                 // không kèm gì
}
```

```dart
sealed class SuKien {}
class Tao extends SuKien { final GhiChu ghiChu; ... }
class DoiTen extends SuKien { final int id; final String tenMoi; ... }
class XoaHet extends SuKien {}
```

Nếu từng viết event hay state cho bloc, bạn đã hiểu enum của Rust.

**Lợi ích lớn:** trạng thái vô lý không thể tồn tại. So sánh:

```rust
// ❌ Có thể vừa đang tải, vừa có dữ liệu, vừa có lỗi
struct State { loading: bool, data: Option<String>, error: Option<String> }

// ✅ Luôn đúng một trong ba
enum State { Loading, Loaded(String), Failed(String) }
```

## 4. Match: phải xử lý hết mọi nhánh

```rust
fn mo_ta(sk: &SuKien) -> String {
    match sk {
        SuKien::Tao(g) => format!("tạo {}", g.tom_tat()),
        SuKien::DoiTen { id, ten_moi } => format!("#{id} thành {ten_moi}"),
        SuKien::XoaHet => "xóa hết".to_string(),
    }
}
```

Thiếu nhánh sẽ báo `E0004: non-exhaustive patterns`. Khi thêm một nhánh mới vào enum, compiler chỉ ra **mọi chỗ** cần cập nhật.

Các mẫu hay dùng:

```rust
match so {
    0 => "không",
    1..=9 => "một chữ số",
    10 | 20 | 30 => "tròn chục",
    n if n < 0 => "âm",       // điều kiện phụ
    _ => "còn lại",           // default
}
```

> Hạn chế dùng `_` với enum của chính bạn: nó làm mất lời nhắc khi thêm nhánh mới.

## 5. `if let` và `let else`

Khi chỉ quan tâm một nhánh:

```rust
if let Some(nd) = &g.noi_dung {
    println!("{nd}");
}

let Some(nd) = g.noi_dung else {
    return;                   // bắt buộc thoát
};
println!("{nd}");             // từ đây nd là String
```

`let else` rất hợp để thoát sớm và tránh lồng `if` nhiều tầng.

## 6. Trong dự án của bạn

`backend/src/domain/error.rs` đang có:

```rust
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum DomainError {
    #[error("{field}: {message}")]
    Validation { field: &'static str, message: String },
}
```

Giờ bạn đọc được rồi: một enum có một nhánh, kèm hai field. `&'static str` là chuỗi viết sẵn trong code, sống suốt chương trình. Phần `thiserror` ở bài sau.

## Bài tập

[`src/bai_03.rs`](bai-tap/src/bai_03.rs)

```powershell
cargo test --test bai_03
```

## Tự kiểm tra

<details><summary>1. <code>&self</code>, <code>&mut self</code>, <code>self</code> khác gì nhau?</summary>
Mượn để đọc, mượn để sửa, lấy luôn object (sau đó không dùng object được nữa).
</details>
<details><summary>2. Vì sao enum tốt hơn ba field loading/data/error?</summary>
Nó chỉ cho phép đúng một trạng thái tại một thời điểm nên không có tổ hợp vô lý.
</details>

➡️ Tiếp theo: [05. Option, Result và xử lý lỗi](05-option-result-loi.md)
