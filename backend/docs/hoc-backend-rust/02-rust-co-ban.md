# 02. Rust cơ bản

> **Mục tiêu:** đọc hiểu và viết được biến, hàm, điều kiện, vòng lặp.
> **Chạy kèm:** `cargo run --example v02_co_ban` ([xem code](bai-tap/examples/v02_co_ban.rs))

## 1. Biến: mặc định không đổi được

```rust
let ten = "NeuroLoop";   // giống final
let mut dem = 0;         // muốn sửa phải ghi mut
dem += 1;
const TOI_DA: u32 = 100; // hằng số, bắt buộc ghi kiểu
```

| Dart | Rust |
|---|---|
| `final x = 5;` | `let x = 5;` |
| `var x = 5;` | `let mut x = 5;` |
| `const x = 5;` | `const X: i32 = 5;` |

Quên `mut` sẽ gặp `E0384: cannot assign twice to immutable variable`. Compiler nhắc luôn chỗ cần thêm.

**Shadowing:** khai báo lại cùng tên là hợp lệ, kể cả khi đổi kiểu.

```rust
let cong = "3000";
let cong: u16 = cong.parse().unwrap(); // từ đây `cong` là số
```

## 2. Kiểu dữ liệu

| Rust | Ý nghĩa | Dart |
|---|---|---|
| `i32`, `i64` | Số nguyên có dấu | `int` |
| `u8`, `u16`, `u32`, `u64` | Số nguyên **không âm** | `int` |
| `usize` | Kích thước, chỉ số mảng | `int` |
| `f64` | Số thực | `double` |
| `bool`, `char` | Đúng/sai, một ký tự Unicode | `bool`, không có |
| `String` | Chuỗi mình **sở hữu**, sửa được | `String` |
| `&str` | Chuỗi **đi mượn**, chỉ đọc | `String` |
| `()` | Không có gì ("unit") | `void` |

- Số nguyên không khai kiểu thì mặc định là `i32`.
- Rust **không tự đổi kiểu số**. `i32 + i64` là lỗi; phải viết `a as i64 + b` hoặc `i64::from(a) + b`.
- `7 / 2` bằng `3` (chia nguyên, giống `~/` của Dart). Muốn 3.5 thì viết `7.0 / 2.0`.
- Số không dấu mà trừ xuống dưới 0 sẽ panic ở bản debug. Dùng `a.saturating_sub(b)` để dừng ở 0.

### `String` và `&str`

Đây là thứ làm người mới rối nhất ở tuần đầu:

```rust
let a: &str = "chữ viết sẵn trong code"; // literal luôn là &str
let b: String = a.to_string();           // tạo bản sở hữu
let c: &str = &b;                        // mượn lại dưới dạng &str
let d = format!("{a} và {b}");           // ghép chuỗi, ra String
```

Quy tắc dùng tạm: **tham số hàm nhận `&str`, field của struct dùng `String`**. Lý do nằm ở bài 03.

## 3. In ra màn hình

```rust
println!("{ten} có {} mục", 3);  // {} cho người đọc
println!("{:?}", vec![1, 2]);    // {:?} cho lập trình viên (debug)
println!("{:#?}", du_lieu);      // debug, xuống dòng đẹp
dbg!(dem);                       // in kèm tên file và số dòng
```

Dấu `!` cho biết đây là **macro** (code sinh ra code lúc biên dịch), không phải hàm thường.

## 4. Hàm

```rust
fn cong(a: i32, b: i32) -> i32 {
    a + b      // KHÔNG có dấu ; -> đây là giá trị trả về
}
```

- Kiểu của tham số và kết quả là bắt buộc.
- Dòng cuối **không có `;`** là giá trị trả về. Thêm `;` vào thì hàm trả `()` và báo lỗi `mismatched types`.
- `return x;` vẫn dùng được, thường để thoát sớm.
- Rust không có tham số đặt tên hay tham số mặc định. Cần nhiều tùy chọn thì truyền vào một struct.
- Quy ước tên: `snake_case` cho hàm và biến, `PascalCase` cho kiểu, `UPPER_CASE` cho hằng.

## 5. Điều kiện là biểu thức

```rust
let nhan = if dem > 0 { "có" } else { "không" };  // thay cho a ? b : c
```

Điều kiện phải đúng kiểu `bool` và không cần ngoặc tròn.

## 6. Vòng lặp

```rust
for i in 0..3 { }        // 0, 1, 2
for i in 0..=3 { }       // 0, 1, 2, 3
for x in &danh_sach { }  // duyệt mà vẫn giữ danh sách (xem bài 03)
while n < 10 { n += 1; }
let kq = loop {          // lặp vô hạn, break kèm giá trị
    n += 1;
    if n > 100 { break n; }
};
```

## 7. Tuple và mảng

```rust
let phan_hoi = (404, "Not Found");
let (ma, chu) = phan_hoi;      // tách ra, giống record của Dart 3
let diem = [7, 8, 9];          // mảng, độ dài cố định
let ds = vec![7, 8, 9];        // Vec, co giãn được, giống List
```

## Bài tập

Làm [`src/bai_01.rs`](bai-tap/src/bai_01.rs), rồi chạy:

```powershell
cargo test --test bai_01
```

## Tự kiểm tra

<details><summary>1. <code>fn f() -> i32 { 5; }</code> sai ở đâu?</summary>
Dấu <code>;</code> biến <code>5</code> thành câu lệnh, hàm trả về <code>()</code> thay vì <code>i32</code>. Bỏ dấu <code>;</code>.
</details>
<details><summary>2. <code>0..3</code> và <code>0..=3</code> khác gì nhau?</summary>
<code>0..3</code> không gồm số 3, <code>0..=3</code> có gồm.
</details>
<details><summary>3. Literal <code>"abc"</code> có kiểu gì?</summary>
<code>&str</code>. Muốn <code>String</code> thì gọi <code>.to_string()</code>.
</details>

➡️ Tiếp theo: [03. Ownership và borrowing](03-ownership-borrowing.md)
