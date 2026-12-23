# 07. Trait, generic, lifetime

> **Mục tiêu:** viết code phụ thuộc vào "hợp đồng" thay vì kiểu cụ thể, và không sợ ký hiệu `'a`.
> **Chạy kèm:** `cargo run --example v07_trait` ([xem code](bai-tap/examples/v07_trait.rs))

## 1. Trait: abstract class không có dữ liệu

```rust
trait GuiThongBao {
    fn gui(&self, noi_dung: &str) -> String;
    fn ten(&self) -> String { "không tên".to_string() }  // có thân mặc định
}

struct Email(String);

impl GuiThongBao for Email {
    fn gui(&self, noi_dung: &str) -> String {
        format!("email tới {}: {noi_dung}", self.0)
    }
}
```

```dart
abstract class GuiThongBao { String gui(String noiDung); }
class Email implements GuiThongBao { ... }
```

Khác Dart: `impl` viết **tách khỏi** struct, nên bạn có thể thêm trait của mình cho kiểu có sẵn (kể cả `String`), giống extension nhưng mạnh hơn.

**Orphan rule:** trait hoặc kiểu, ít nhất một trong hai phải là của crate bạn. Không thể `impl IntoResponse for sqlx::Error` vì cả hai đều của người khác. Cách giải quyết: bọc lại trong struct của mình, như `struct ApiError(ServiceError)` ở bài 20.

## 2. Các trait gặp hằng ngày

| Trait | Cho phép | Dart |
|---|---|---|
| `Display` | In bằng `{}` | `toString()` |
| `Debug` | In bằng `{:?}` | |
| `Clone`, `Copy` | Sao chép | |
| `Default` | Giá trị mặc định | |
| `From` / `Into` | Đổi kiểu: `.into()`, và cả `?` | `factory X.from(Y)` |
| `Iterator` | Dùng được trong `for` | `Iterable` |
| `Send`, `Sync` | An toàn khi qua lại giữa các thread | |

Viết `From<A> for B` là **tự có** luôn `a.into()`.

## 3. Generic và trait bound

```rust
fn gui_mot<T: GuiThongBao>(kenh: &T) { ... }     // T phải impl GuiThongBao
fn gui_mot(kenh: &impl GuiThongBao) { ... }      // cách viết gọn, cùng ý nghĩa

fn luu<T>(x: T) where T: Clone + Send { ... }    // nhiều điều kiện
```

## 4. `impl Trait` hay `dyn Trait`?

| | Generic / `impl Trait` | `dyn Trait` |
|---|---|---|
| Chọn hàm lúc | Biên dịch | Chạy |
| Tốc độ | Nhanh nhất | Chậm hơn chút, không đáng kể với web |
| Trộn nhiều kiểu trong một `Vec` | Không | Được |
| Cách viết | `fn f(x: &impl T)` | `Box<dyn T>`, `Arc<dyn T>` |

`dyn` cần con trỏ (`Box`, `Arc`, `&`) vì compiler không biết trước kích thước.

Trong backend, `Arc<dyn NoteRepository>` rất phổ biến: service không quan tâm phía sau là Postgres hay bản giả trong RAM. **Đây chính là dependency injection** bạn vẫn làm với `get_it`.

### `async` trong trait

Trait có `async fn` hiện chưa dùng trực tiếp được với `dyn`. Vì vậy dự án của bạn có crate `async-trait`: gắn `#[async_trait]` lên cả trait lẫn `impl`.

## 5. Lifetime

Lifetime là tên cho "tham chiếu này còn hợp lệ tới khi nào". Đa số trường hợp compiler tự suy ra. Chỉ khi mơ hồ mới phải ghi:

```rust
fn dai_hon<'a>(a: &'a str, b: &'a str) -> &'a str {
    if a.len() >= b.len() { a } else { b }
}
```

Đọc là: "kết quả mượn từ `a` hoặc `b`, nên nó không được sống lâu hơn hai thằng đó". `'a` **không kéo dài** tuổi thọ của gì cả, nó chỉ **mô tả** quan hệ.

- Thiếu nó: `E0106: missing lifetime specifier`.
- `'static`: sống suốt chương trình, ví dụ mọi literal `"abc"`.
- **Mẹo:** struct của bạn nên sở hữu dữ liệu (`String`, không phải `&str`) để gần như không phải viết lifetime.

## Bài tập

[`src/bai_06.rs`](bai-tap/src/bai_06.rs): bạn sẽ viết một repository trong RAM.

```powershell
cargo test --test bai_06
```

## Tự kiểm tra

<details><summary>1. Vì sao service nhận <code>Arc&lt;dyn NoteRepository&gt;</code> thay vì <code>PgNoteRepository</code>?</summary>
Để khi test thay bằng bản giả trong RAM, và để tầng nghiệp vụ không phụ thuộc vào Postgres.
</details>
<details><summary>2. Thêm <code>'a</code> có làm dữ liệu sống lâu hơn không?</summary>
Không. Nó chỉ mô tả quan hệ để compiler kiểm tra.
</details>

➡️ Tiếp theo: [08. Module, crate, test](08-module-crate-test.md)
