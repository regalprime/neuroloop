# 01. Backend là gì?

> **Mục tiêu:** hiểu một request đi qua những đâu, và vì sao app cần backend.

## 1. Bắt đầu từ thứ bạn đã biết

App Flutter của bạn hiện lưu dữ liệu bằng `drift` (SQLite) ngay trên điện thoại. Cách đó có giới hạn:

- Mất máy là mất dữ liệu.
- Điện thoại và máy tính bảng không thấy dữ liệu của nhau.
- Người dùng sửa được app, nên app không thể tự quyết định những việc như "ai được xem gì".

**Backend** là chương trình chạy trên một máy tính khác (server), luôn bật, giữ dữ liệu chung và quyết định ai được làm gì. App Flutter lúc này là **client**.

```text
┌────────────┐  request   ┌──────────────┐   SQL    ┌────────────┐
│ App Flutter│ ─────────▶ │ Server Rust  │ ───────▶ │ PostgreSQL │
│  (client)  │ ◀───────── │   (axum)     │ ◀─────── │ (database) │
└────────────┘  response  └──────────────┘   dòng   └────────────┘
```

Ví dụ nhà hàng: client là khách, API là thực đơn, server là bếp, database là kho.

## 2. Server chỉ là một chương trình biết chờ

App Flutter chờ người dùng chạm màn hình. Server chờ **request** từ mạng. Đây là code thật trong `backend/src/main.rs` của bạn:

```rust
let app = Router::new().route("/", get(hello));          // ai xử lý đường dẫn nào
let listener = TcpListener::bind("127.0.0.1:3000").await.unwrap(); // mở cổng
axum::serve(listener, app).await.unwrap();               // lặp mãi: nhận, xử lý, trả lời
```

- **IP `127.0.0.1` (localhost):** chính máy này. Máy khác không gọi vào được.
- **`0.0.0.0`:** lắng nghe trên mọi card mạng, máy khác trong mạng gọi được.
- **Cổng (port) `3000`:** một máy có nhiều chương trình mạng, cổng cho biết gói tin gửi cho chương trình nào. Postgres thường dùng 5432, web dùng 80 và 443.

## 3. Một request đi qua những đâu?

Khi app gọi `GET https://api.example.com/notes/42`:

1. **DNS** đổi `api.example.com` thành địa chỉ IP.
2. Mở kết nối **TCP** tới IP đó, cổng 443. `https` thì mã hóa thêm bằng **TLS**.
3. Gửi **HTTP request**: phương thức `GET`, đường dẫn `/notes/42`, header.
4. **Router** của server tìm hàm phù hợp với `GET /notes/{id}`.
5. **Middleware** chạy trước: ghi log, giới hạn thời gian...
6. **Handler** kiểm tra dữ liệu, gọi database.
7. Server trả **HTTP response**: mã `200` và body JSON.
8. App parse JSON thành object Dart rồi vẽ UI.

## 4. Backend khác frontend ở điểm nào?

| | App Flutter | Backend |
|---|---|---|
| Số người dùng cùng lúc | 1 | Hàng nghìn |
| Khi crash | Một người bị ảnh hưởng | Mọi người bị ảnh hưởng |
| Dữ liệu vào | Từ form của chính bạn | Từ **bất kỳ ai** trên internet |
| State | Trong bloc, trong RAM | Trong database; RAM coi như có thể mất bất cứ lúc nào |
| Cập nhật | Chờ người dùng update | Deploy là mọi người dùng bản mới ngay |

Hai hệ quả cần nhớ suốt bộ tài liệu này:

1. **Không bao giờ tin dữ liệu từ client.** App đã validate thì server vẫn phải validate lại, vì người ta có thể gọi thẳng API mà không cần app.
2. **Server nên stateless.** Đừng giữ dữ liệu quan trọng trong biến. Khởi động lại là mất, và khi chạy hai server thì chúng không thấy biến của nhau.

## 5. Vì sao dùng Rust?

- **Nhanh và tốn ít RAM**, không có garbage collector.
- **Bắt lỗi lúc biên dịch**: null, quên xử lý lỗi, hai luồng cùng sửa một dữ liệu.
- **Đổi lại:** học khó hơn, biên dịch chậm hơn. Mấy tuần đầu bạn sẽ "cãi nhau" với compiler.

Khái niệm backend trong bộ này (HTTP, SQL, auth, layer) dùng được với mọi ngôn ngữ.

## 6. Thử ngay

Trong thư mục `backend`:

```powershell
cargo run
```

Mở trình duyệt vào <http://127.0.0.1:3000/> và <http://127.0.0.1:3000/goodBye>. Trình duyệt chính là một client. Nhấn F12 → tab Network để xem request và response thật.

## Tự kiểm tra

<details><summary>1. Vì sao server phải validate khi app đã validate rồi?</summary>
Vì ai cũng có thể gửi request thẳng tới API bằng curl hay Postman, bỏ qua app hoàn toàn.
</details>
<details><summary>2. Khác nhau giữa bind 127.0.0.1 và 0.0.0.0?</summary>
127.0.0.1 chỉ nhận kết nối từ chính máy đó. 0.0.0.0 nhận từ mọi card mạng.
</details>
<details><summary>3. Vì sao không lưu danh sách ghi chú trong một biến của server?</summary>
Khởi động lại là mất, và nhiều bản server chạy song song sẽ có dữ liệu khác nhau.
</details>

➡️ Tiếp theo: [02. Rust cơ bản](02-rust-co-ban.md)
