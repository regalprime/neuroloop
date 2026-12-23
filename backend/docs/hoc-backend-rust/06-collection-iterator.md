# 06. Collection, closure, iterator

> **Mục tiêu:** xử lý danh sách gọn như `where().map().toList()`.
> **Chạy kèm:** `cargo run --example v06_iterator` ([xem code](bai-tap/examples/v06_iterator.rs))

## 1. Ba collection chính

| Dart | Rust | Tạo |
|---|---|---|
| `List<T>` | `Vec<T>` | `vec![1, 2]`, `Vec::new()` |
| `Map<K, V>` | `HashMap<K, V>` | `HashMap::new()` |
| `Set<T>` | `HashSet<T>` | `HashSet::new()` |

```rust
let mut v = vec![1, 2, 3];
v.push(4);
v[0];           // panic nếu ngoài phạm vi
v.get(99);      // None: an toàn hơn
v.len();
v.contains(&2);
```

`HashMap` **không giữ thứ tự** thêm vào (Map của Dart thì có). Cần sắp theo khóa thì dùng `BTreeMap`.

### Mẫu đếm bằng `entry`

```rust
*dem.entry(tu).or_insert(0) += 1;
```

Nghĩa là: tìm khóa `tu`, chưa có thì đặt 0, trả về `&mut` tới giá trị; dấu `*` đi tới chính giá trị đó để cộng 1.

## 2. Closure

```rust
let he_so = 10;
let nhan = |n: i32| n * he_so;       // (n) => n * heSo
let phuc_tap = |n| { let m = n + 1; m * 2 };
```

Closure **mượn** biến bên ngoài. Khi closure sống lâu hơn hàm hiện tại (đưa cho thread hoặc task), thêm `move` để nó giữ luôn biến:

```rust
tokio::spawn(async move { println!("{ten}"); });
```

Thiếu `move` sẽ gặp `E0373: closure may outlive the current function`.

## 3. Iterator

```rust
let kq: Vec<i32> = so.iter()
    .filter(|n| *n % 2 == 0)
    .map(|n| n * n)
    .collect();
```

| Dart | Rust |
|---|---|
| `.where(f)` | `.filter(f)` |
| `.map(f)` | `.map(f)` |
| `.toList()` | `.collect::<Vec<_>>()` |
| `.any(f)` / `.every(f)` | `.any(f)` / `.all(f)` |
| `.firstWhere(f)` | `.find(f)`, trả `Option` |
| `.fold(0, f)` | `.fold(0, f)`, `.sum()` |
| `.take(n)` / `.skip(n)` | giống hệt |
| `.expand(f)` | `.flat_map(f)` |
| `asMap().entries` | `.enumerate()` |

Hai điều cần nhớ:

- Iterator **lười**: không có `collect`, `sum`, `for`... thì không có gì chạy.
- `collect()` ra được nhiều kiểu nên **phải ghi kiểu đích**.

### Ba cách bắt đầu

| Gọi | Phần tử nhận được | Danh sách gốc |
|---|---|---|
| `.iter()` | `&T` | còn |
| `.iter_mut()` | `&mut T` | còn, đã bị sửa |
| `.into_iter()` | `T` | mất |

Vì `.iter()` cho `&T` nên trong `filter` bạn nhận `&&T`. Đó là lý do có dấu `*` trong `*n % 2`. Khi cần lấy hẳn giá trị: `.cloned()`.

### Collect vào Result

```rust
let ds: Result<Vec<i32>, _> = "1,x,3".split(',').map(|s| s.parse::<i32>()).collect();
// Err: dừng ở lỗi đầu tiên
```

## 4. Bạn sẽ gặp trong backend

```rust
// Đổi các dòng database thành DTO trả cho client
let dto: Vec<NoteResponse> = notes.into_iter().map(NoteResponse::from).collect();
```

> Lọc và sắp xếp dữ liệu lớn thì nên để **database** làm bằng `WHERE`, `ORDER BY`. Đừng tải hết về rồi mới filter trong Rust.

## Bài tập

[`src/bai_05.rs`](bai-tap/src/bai_05.rs)

```powershell
cargo test --test bai_05
```

## Tự kiểm tra

<details><summary>1. <code>ds.iter().map(|x| println!("{x}"));</code> in ra gì?</summary>
Không in gì vì iterator lười. Dùng <code>for</code> hoặc <code>.for_each()</code>.
</details>
<details><summary>2. Khi nào dùng <code>into_iter()</code>?</summary>
Khi không cần danh sách gốc nữa và muốn lấy hẳn phần tử, tránh phải clone.
</details>

➡️ Tiếp theo: [07. Trait, generic, lifetime](07-trait-generic-lifetime.md)
