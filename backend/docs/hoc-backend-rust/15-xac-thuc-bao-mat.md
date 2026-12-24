# 15. Xác thực và bảo mật

> **Mục tiêu:** hiểu đăng nhập hoạt động thế nào và tránh các lỗi bảo mật phổ biến.
> **Đọc kèm:** [`login.rs`](../notes-api/crates/application/src/auth/commands/login.rs) (các bước đăng nhập) và [`security/`](../notes-api/crates/infrastructure/src/security/) (Argon2, JWT) trong `notes-api`.

## 1. Hai khái niệm khác nhau

- **Authentication (xác thực):** bạn là ai? Sai thì `401`.
- **Authorization (phân quyền):** bạn được làm gì? Sai thì `403`, hoặc `404` để không tiết lộ là có tồn tại.

## 2. Lưu mật khẩu

**Không bao giờ** lưu mật khẩu gốc. Lưu kết quả **băm** (hash): đi một chiều, không giải ngược được.

```rust
Argon2::default().hash_password(password.as_bytes())   // lúc đăng ký
Argon2::default().verify_password(...)                 // lúc đăng nhập
```

- Dùng thuật toán **cố tình chậm** như Argon2. SHA-256 quá nhanh, kẻ tấn công thử được hàng tỉ lần mỗi giây.
- **Salt** là chuỗi ngẫu nhiên trộn vào mỗi mật khẩu, nên hai người cùng mật khẩu vẫn có hash khác nhau. Thư viện tự lo.
- Băm tốn CPU nên chạy trong `spawn_blocking` (bài 09).

## 3. JWT: thẻ ra vào

HTTP không nhớ gì giữa hai request. Sau khi đăng nhập, server phát một **token**, app gửi kèm trong mọi request:

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOi4uLn0.chu_ky
```

JWT có ba phần: `header.payload.chữ_ký`.

```json
{ "sub": "id-cua-user", "exp": 1790000000 }
```

- Payload chỉ được mã hóa base64, **ai cũng đọc được**. Đừng để bí mật trong đó.
- Chữ ký tạo từ `JWT_SECRET` của server. Sửa payload thì chữ ký không khớp, server từ chối.
- `exp` là thời điểm hết hạn.

```text
App                         Server
 │ POST /auth/login ───────▶ │ kiểm tra mật khẩu
 │ ◀──── { access_token }    │ ký JWT
 │ GET /notes + Bearer ────▶ │ kiểm tra chữ ký, exp -> biết user_id
 │ ◀─────────── [ ... ]      │ SELECT ... WHERE user_id = $1
```

| | JWT | Session |
|---|---|---|
| Server lưu gì | Không cần | Một dòng cho mỗi phiên |
| Thu hồi ngay | Khó | Dễ, xóa dòng đó |
| Cách bù | Token ngắn hạn + refresh token | |

`notes-api` kết hợp cả hai: access token là JWT sống 15 phút, refresh token là chuỗi ngẫu nhiên lưu trong database nên thu hồi được. Đọc phần [Các luồng tài khoản](../notes-api/README.md#các-luồng-tài-khoản) để xem cả xác nhận email, quên mật khẩu và chống thử mật khẩu.

Phía app: lưu token bằng `flutter_secure_storage`, không dùng `shared_preferences`.

## 4. Extractor bắt buộc đăng nhập

`notes-api` tự viết extractor `CurrentUser` trong [`current_user.rs`](../notes-api/crates/api/src/extractors/current_user.rs):

```rust
async fn list(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,     // có dòng này là bắt buộc đăng nhập
) -> ...
```

Quên thêm thì bạn không có `user_id` để dùng, nên khó quên.

## 5. IDOR: lỗi phổ biến nhất ở API

```sql
SELECT * FROM notes WHERE id = $1                      -- ❌ ai có id đều đọc được
SELECT * FROM notes WHERE id = $1 AND user_id = $2     -- ✅
```

Đăng nhập rồi **chưa đủ**. Mọi truy vấn phải kiểm tra dữ liệu có thuộc về người đó. Lấy `user_id` từ token, **không** lấy từ body hay URL. Test `users_cannot_touch_each_others_notes` trong [`tests/api/notes.rs`](../notes-api/crates/api/tests/api/notes.rs) kiểm tra đúng việc này.

## 6. CORS

Trình duyệt chặn trang web `a.com` đọc response từ `b.com` nếu `b.com` không cho phép. Header CORS là lời cho phép đó.

- App **mobile không bị ảnh hưởng**; Flutter **Web** thì có.
- CORS bảo vệ người dùng trình duyệt, **không** bảo vệ API. Curl bỏ qua nó hoàn toàn.

## 7. Danh sách kiểm tra bảo mật

- [ ] Mọi SQL dùng `.bind()`
- [ ] Mật khẩu băm bằng Argon2
- [ ] Mọi truy vấn lọc theo `user_id`
- [ ] Validate mọi dữ liệu vào, giới hạn kích thước body
- [ ] Secret nằm trong biến môi trường, `.env` có trong `.gitignore`
- [ ] Không log mật khẩu, token
- [ ] Lỗi 500 không lộ chi tiết
- [ ] Sai email và sai mật khẩu trả **cùng** một thông báo
- [ ] Giới hạn số lần đăng nhập sai
- [ ] Dùng HTTPS khi chạy thật

> Secret đã lỡ commit thì coi như đã lộ: **đổi secret mới**. Xóa file ở commit sau không giúp gì vì lịch sử git vẫn còn.

## Tự kiểm tra

<details><summary>1. Người dùng sửa <code>sub</code> trong JWT thành id người khác thì sao?</summary>
Chữ ký không còn khớp, server trả 401.
</details>
<details><summary>2. Vì sao dùng Argon2 mà không dùng SHA-256?</summary>
Argon2 chậm và tốn RAM có chủ ý, làm việc thử hàng loạt mật khẩu trở nên rất đắt.
</details>
<details><summary>3. Đăng nhập đúng rồi, còn cần kiểm tra gì khi đọc <code>/notes/{id}</code>?</summary>
Ghi chú đó có thuộc về người dùng này không.
</details>

➡️ Tiếp theo: [16. Cấu hình, log, middleware](16-cau-hinh-log-middleware.md)
