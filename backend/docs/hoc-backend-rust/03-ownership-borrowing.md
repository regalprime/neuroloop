# 03. Ownership và borrowing

> **Mục tiêu:** hiểu vì sao compiler báo "value moved" và biết cách sửa.
> **Chạy kèm:** `cargo run --example v03_ownership` ([xem code](bai-tap/examples/v03_ownership.rs))
>
> Đây là khái niệm riêng của Rust và là bài khó nhất. Hãy đọc hai lần.

## 1. Vấn đề Rust muốn giải quyết

Khi một `String` hết dùng, ai trả lại bộ nhớ?

- **Dart:** garbage collector (GC) dọn định kỳ. Tiện, nhưng tốn RAM và thỉnh thoảng khựng.
- **C:** lập trình viên tự dọn. Nhanh, nhưng dễ quên hoặc dọn hai lần.
- **Rust:** compiler tự chèn lệnh dọn vào đúng chỗ, nhờ luôn biết **ai là chủ**.

## 2. Ba luật ownership

1. Mỗi giá trị có đúng **một** chủ (một biến).
2. Khi chủ ra khỏi phạm vi `{ }`, giá trị bị hủy.
3. Gán hoặc truyền vào hàm là **chuyển quyền sở hữu** (move).

```rust
let a = String::from("xin chào");
let b = a;            // chuyển nhà: chủ mới là b
println!("{a}");      // ❌ E0382: borrow of moved value: `a`
```

Trong Dart, `var b = a;` làm cả hai cùng trỏ tới một object. Trong Rust, `a` không dùng được nữa.

Ví dụ đời thường: bạn **đưa** quyển sách cho người khác thì bạn không còn sách để đọc.

### Ngoại lệ: kiểu `Copy`

Các kiểu nhỏ như số, `bool`, `char`, `&T` được sao chép thay vì move:

```rust
let x = 5;
let y = x;
println!("{x} {y}");  // ✅
```

`String`, `Vec`, `HashMap` và phần lớn struct **không** phải `Copy`.

## 3. Borrowing: cho mượn thay vì cho luôn

```rust
fn do_dai(s: &String) -> usize { s.len() }   // & = chỉ mượn

let a = String::from("xin chào");
let n = do_dai(&a);     // cho mượn
println!("{a} {n}");    // ✅ a vẫn là chủ
```

Muốn hàm **sửa** giá trị thì cho mượn kiểu `&mut`:

```rust
fn sua(s: &mut String) { s.push('!'); }

let mut a = String::from("hi");
sua(&mut a);            // ghi rõ mut ở cả ba chỗ: biến, lời gọi, tham số
```

### Luật mượn

Tại một thời điểm, chỉ được **một trong hai**:

- bao nhiêu `&T` (đọc) cũng được, **hoặc**
- đúng **một** `&mut T` (sửa).

Giống một file: nhiều người cùng xem thì được, nhưng khi có người đang sửa thì không ai khác được xem hay sửa.

```rust
let mut d = String::from("hello");
let doc = &d;
d.push('?');          // ❌ E0502: đang có người mượn để đọc
println!("{doc}");
```

Sửa bằng cách dùng xong `doc` rồi mới `push`. Lượt mượn kết thúc ở **lần dùng cuối cùng**, không phải ở cuối khối `{ }`:

```rust
let doc = &d;
println!("{doc}");    // lần dùng cuối của doc
d.push('?');          // ✅
```

Vì sao khắt khe vậy? Trong Dart, vừa duyệt vừa sửa list sẽ ném `ConcurrentModificationError` lúc **chạy**. Rust chặn ngay lúc **biên dịch**. Luật này cũng ngăn hai luồng cùng sửa một dữ liệu, rất đáng giá với server.

## 4. Clone: tạo bản sao thật

```rust
let b = a.clone();    // hai chuỗi độc lập
```

Clone tốn bộ nhớ, nhưng khi mới học **cứ clone khi kẹt**. Một server gọi database mất vài mili giây, sao chép một chuỗi ngắn không đáng kể.

## 5. Không trả về tham chiếu tới thứ sắp bị hủy

```rust
fn tao() -> &'static str {
    let s = String::new();
    &s                 // ❌ E0515: s bị hủy khi hàm kết thúc
}

fn tao() -> String {
    String::new()      // ✅ giao luôn quyền sở hữu
}
```

## 6. Chọn kiểu tham số thế nào?

| Hàm cần | Tham số | Người gọi viết |
|---|---|---|
| Chỉ đọc chuỗi | `&str` | `f(&s)` hoặc `f("abc")` |
| Chỉ đọc danh sách | `&[T]` | `f(&ds)` |
| Chỉ đọc struct | `&Note` | `f(&note)` |
| Sửa tại chỗ | `&mut T` | `f(&mut x)` |
| Giữ lại hoặc gửi đi luôn | `T` | `f(x)` |

`&str` tốt hơn `&String` vì nhận được cả literal lẫn `String` (Rust tự đổi `&String` thành `&str`).

## 7. Duyệt danh sách

```rust
for x in &ds { }       // mượn: ds còn dùng được
for x in &mut ds { }   // mượn để sửa từng phần tử
for x in ds { }        // lấy luôn: sau vòng lặp ds không còn
```

Quên dấu `&` là lỗi rất hay gặp.

## 8. Khi gặp lỗi move, hỏi lần lượt

1. Hàm kia có thật sự cần sở hữu không? Không thì đổi sang `&`.
2. Đổi thứ tự được không? Dùng xong rồi mới move.
3. Cần hai bản thật? `.clone()`.
4. Nhiều nơi cùng giữ lâu dài? `Arc` (bài 09).

## Bài tập

Làm [`src/bai_02.rs`](bai-tap/src/bai_02.rs), rồi mở ví dụ `v03_ownership` và bỏ `//` ở từng dòng "LỖI" để đọc thông báo.

```powershell
cargo test --test bai_02
```

## Tự kiểm tra

<details><summary>1. Vì sao <code>let y = x;</code> với số thì x vẫn dùng được?</summary>
Số là kiểu <code>Copy</code>: gán là sao chép, không chuyển quyền sở hữu.
</details>
<details><summary>2. Có thể có ba <code>&T</code> cùng lúc không? Hai <code>&mut T</code> thì sao?</summary>
Ba <code>&T</code> được. Hai <code>&mut T</code> tới cùng một giá trị thì không.
</details>
<details><summary>3. Hàm chỉ in một chuỗi nên nhận <code>String</code>, <code>&String</code> hay <code>&str</code>?</summary>
<code>&str</code>: không lấy mất chuỗi của người gọi và nhận được cả literal.
</details>

➡️ Tiếp theo: [04. Struct, enum, match](04-struct-enum-match.md)
