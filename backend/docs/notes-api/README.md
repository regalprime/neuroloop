# notes-api

API ghi chú mẫu cho app Flutter, có đủ phần tài khoản: đăng ký, xác nhận email, đăng nhập, làm mới phiên, đăng xuất, quên mật khẩu, quyền admin, chống thử mật khẩu. Viết bằng axum, SQLx và PostgreSQL theo Clean Architecture.

- [Chạy thử](#chạy-thử)
- [Cấu trúc này lấy từ đâu](#cấu-trúc-này-lấy-từ-đâu)
- [Năm crate](#năm-crate)
- [Bên trong từng crate](#bên-trong-từng-crate)
- [Đọc code theo thứ tự này](#đọc-code-theo-thứ-tự-này)
- [Các luồng tài khoản](#các-luồng-tài-khoản)
- [API](#api)
- [Gọi từ Flutter](#gọi-từ-flutter)
- [Thêm một tính năng](#thêm-một-tính-năng)
- [Test](#test)
- [Trước khi chạy thật](#trước-khi-chạy-thật)

## Chạy thử

Cần Rust và Docker Desktop đang bật. Đứng ở thư mục `notes-api`:

```powershell
Copy-Item .env.example .env
```

Bật Postgres và hộp thư giả:

```powershell
docker compose up -d --wait
```

Server gồm **hai** chương trình, mỗi cái một terminal:

```powershell
cargo run --bin api
```

```powershell
cargo run --bin worker
```

`api` trả lời app, `worker` gửi email. Bảng được tạo tự động. Mở terminal thứ ba, vào `flutter_client` rồi chạy thử toàn bộ API:

```powershell
dart pub get
```

```powershell
dart run example/demo.dart
```

Xem các email vừa gửi ở <http://127.0.0.1:8025>. Đây là hộp thư giả, không có thư nào ra ngoài.

Tắt: `docker compose down`. Dữ liệu vẫn còn, thêm `-v` mới xóa hẳn. Muốn chạy tất cả trong Docker: `docker compose --profile full up --build`.

### Tạo admin đầu tiên

Đăng ký một tài khoản như bình thường, rồi nâng quyền thẳng trong database. Từ đó admin này nâng quyền người khác qua API.

```powershell
docker compose exec db psql -U postgres -d notes -c "UPDATE users SET role = 'admin' WHERE email = 'ban@example.com'"
```

## Cấu trúc này lấy từ đâu

| Phần | Theo nguồn nào |
|---|---|
| Lõi không phụ thuộc gì, Infrastructure hiện thực interface do lõi khai báo, chỉ nơi lắp ráp được biết Infrastructure | [Microsoft: Common web application architectures](https://learn.microsoft.com/en-us/dotnet/architecture/modern-web-apps-azure/common-web-application-architectures) |
| Mỗi tầng một project; `application` chia theo nghiệp vụ, rồi `commands` và `queries` | [jasontaylordev/CleanArchitecture](https://github.com/jasontaylordev/CleanArchitecture) |
| Workspace, khai báo phiên bản và lint một chỗ | [Microsoft Rust Guidelines](https://microsoft.github.io/rust-guidelines/guidelines/project/index.html) |
| Các crate nằm phẳng trong `crates/`, tên thư mục trùng tên crate | [matklad: Large Rust Workspaces](https://matklad.github.io/2021/08/22/large-rust-workspaces.html), tác giả rust-analyzer |
| Tách tiến trình `worker` khỏi API | [rust-lang/crates.io](https://github.com/rust-lang/crates.io) |
| Test từ ngoài vào trong `tests/api/`, email đi qua hàng đợi | [Zero To Production In Rust](https://github.com/LukeMathWalker/zero-to-production) |

Hai nguồn đầu viết cho .NET. Cộng đồng Rust **không có** một cấu trúc chính thức duy nhất: crates.io chẳng hạn chia theo controllers và models, không theo Clean Architecture. Bản mẫu này ghép luật tầng của Clean Architecture với cách tổ chức workspace quen thuộc của Rust.

## Năm crate

```text
        api ─────────┐          worker ──────┐
   (HTTP, JSON)      │       (chạy nền)      │
         │           ▼           │           ▼
         │    infrastructure ◀───┼── chỉ để lắp ráp
         │   (Postgres, JWT, SMTP)
         ▼           ▼           ▼
        application (người dùng làm được gì)
                     │
                     ▼
              domain (luật)
```

Mũi tên nghĩa là "phụ thuộc vào". Tất cả chỉ vào trong, `domain` không biết ai.

| Crate | Trả lời câu hỏi | Bên Flutter |
|---|---|---|
| `domain` | Ghi chú, người dùng là gì? Thế nào là hợp lệ? | `domain/entities` |
| `application` | Người dùng làm được việc gì? Cần nhờ bên ngoài những gì? | use case và abstract repository |
| `infrastructure` | Lưu, băm, ký, gửi mail bằng công nghệ nào? | `data/` |
| `api` | JSON trông thế nào, trả mã HTTP nào? | không có |
| `worker` | Việc gì chạy nền? | giống WorkManager |

**Vì sao mỗi tầng là một crate chứ không phải một thư mục?** Vì compiler giữ luật giúp bạn. `domain/Cargo.toml` không khai báo `sqlx`, nên viết `use sqlx` trong đó là không biên dịch được. Với thư mục thì chỉ có thể nhắc nhau.

Có một chỗ compiler không giữ được: `api` buộc phải khai báo `infrastructure` để lắp ráp. Test [`composition_root.rs`](crates/api/tests/composition_root.rs) kiểm tra chỉ `main.rs`, `config.rs` và `dependencies.rs` được dùng nó.

**Dependency inversion** nằm ở `application/ports`: đó là các trait nói *cần gì* (`NoteRepository`, `EmailSender`). `infrastructure` hiện thực *làm thế nào* (`PgNoteRepository`, `SmtpEmailSender`). Giống `HabitRepository` và `HabitRepositoryImpl` trong app của bạn.

## Bên trong từng crate

```text
crates/
├── domain/src/
│   ├── note/                 Note, NoteId, NoteTitle, NoteBody
│   ├── user/                 User, Email, Password, PasswordHash, Role
│   └── validation_error.rs
│
├── application/src/
│   ├── common/               AppError, phân trang
│   ├── ports/                trait mà infrastructure phải hiện thực
│   ├── notes/
│   │   ├── commands/         create_note, update_note, delete_note   (có thay đổi dữ liệu)
│   │   └── queries/          get_note, list_notes                    (chỉ đọc)
│   ├── auth/
│   │   ├── commands/         register, verify_email, login, refresh_session, logout...
│   │   ├── queries/          get_current_user
│   │   ├── emails.rs         nội dung thư
│   │   └── limits.rs         thời hạn token, số lần thử: gom một chỗ
│   ├── admin/                list_users, change_role
│   ├── emails/               send_pending_emails (worker gọi)
│   └── test_support/         bản giả của các port cho unit test
│
├── infrastructure/src/
│   ├── postgres/             mỗi file hiện thực một port, chứa câu SQL
│   ├── security/             Argon2, JWT, sinh mã ngẫu nhiên
│   ├── email/                SMTP
│   └── runtime/              đọc cấu hình, log, tắt êm
│
├── api/
│   ├── src/
│   │   ├── main.rs           khởi động
│   │   ├── dependencies.rs   tạo và nối mọi thứ (như get_it)
│   │   ├── router.rs, middleware.rs, state.rs
│   │   ├── error.rs          AppError thành mã HTTP
│   │   ├── extractors/       CurrentUser, ApiJson, ApiQuery, ApiPath
│   │   └── routes/           notes, auth, admin, health
│   │       └── notes/        mod.rs (đường dẫn), handlers.rs, dto.rs (JSON)
│   └── tests/api/            test từ ngoài vào với Postgres thật
│
└── worker/src/main.rs        vòng lặp gửi email, dọn dữ liệu hết hạn

migrations/                   lịch sử thay đổi bảng, chỉ thêm, không sửa file cũ
flutter_client/               client Dart mẫu
```

### Code này đặt ở đâu?

| Bạn đang viết | Đặt vào |
|---|---|
| Một giá trị có luật riêng (tiêu đề, email) | `domain` |
| Một việc người dùng làm được | `application/<nghiệp vụ>/commands` hoặc `queries` |
| Khai báo cần nhờ bên ngoài gì (lưu, gửi mail, băm) | `application/ports` |
| Câu SQL, struct khớp với cột trong bảng | `infrastructure/postgres` |
| Struct khớp với JSON | `api/routes/<nghiệp vụ>/dto.rs` |
| Lỗi nào thành mã HTTP nào | `api/error.rs` |

## Đọc code theo thứ tự này

Đi từ trong ra ngoài, bắt đầu bằng ghi chú vì đơn giản nhất:

1. [`domain/note/title.rs`](crates/domain/src/note/title.rs): luật của tiêu đề, kèm test.
2. [`application/ports/note_repository.rs`](crates/application/src/ports/note_repository.rs): cần lưu trữ làm được gì.
3. [`application/notes/commands/create_note.rs`](crates/application/src/notes/commands/create_note.rs): use case đơn giản nhất.
4. [`infrastructure/postgres/note_repository.rs`](crates/infrastructure/src/postgres/note_repository.rs): SQL thật.
5. [`api/routes/notes/handlers.rs`](crates/api/src/routes/notes/handlers.rs): cửa HTTP.
6. [`api/dependencies.rs`](crates/api/src/dependencies.rs): tất cả được nối lại.

Hiểu rồi mới sang tài khoản:

7. [`application/auth/commands/login.rs`](crates/application/src/auth/commands/login.rs)
8. [`application/auth/commands/refresh_session.rs`](crates/application/src/auth/commands/refresh_session.rs) và [`session_repository.rs`](crates/infrastructure/src/postgres/session_repository.rs)
9. [`application/emails/commands/send_pending_emails.rs`](crates/application/src/emails/commands/send_pending_emails.rs)

### Một request đi qua những đâu

`PATCH /api/v1/notes/{id}` với `{ "title": "Mới" }`:

1. `api/middleware.rs` gắn `x-request-id`, ghi log, đặt giới hạn 15 giây.
2. `api/extractors/current_user.rs` đổi token thành `UserId`. Không có token thì dừng với 401.
3. `api/routes/notes/handlers.rs` đổi JSON thành `UpdateNoteInput` rồi gọi use case.
4. `application/notes/commands/update_note.rs` kiểm tra tiêu đề. Sai thì dừng với 422, chưa đụng database.
5. `infrastructure/postgres/note_repository.rs` chạy `UPDATE ... WHERE id = ... AND user_id = ...`. Không khớp dòng nào thì trả `None`.
6. Use case đổi `None` thành `AppError::NoteNotFound`, `api/error.rs` đổi tiếp thành 404.

## Các luồng tài khoản

### Đăng ký và xác nhận email

```text
App                     API                    Postgres              Worker
 │ POST /register ─────▶ │ ghi user + email ──▶ │ (cùng transaction)  │
 │ ◀──────────── 202     │                      │ ◀── lấy email chờ ──│
 │                                              │                     │──▶ gửi thư
 │ người dùng bấm liên kết, app mở ra
 │ POST /verify-email ─▶ │ xóa mã, đánh dấu ──▶ │
```

- **Vì sao không gửi thư ngay trong request?** Máy chủ mail chậm hay hỏng sẽ kéo theo việc đăng ký. Ghi thư vào bảng `email_outbox` cùng transaction với user thì không bao giờ có user mà mất thư. Cách này gọi là **transactional outbox**. Gửi hỏng thì worker thử lại, tối đa 6 lần. Đổi lại, hiếm khi một thư có thể tới hai lần.
- **Vì sao luôn trả 202, kể cả khi email đã có người dùng?** Để người lạ không dò được ai có tài khoản. Chủ email sẽ nhận thư "Bạn đã có tài khoản".
- **Vì sao liên kết không tự xác nhận khi mở?** Nhiều hộp thư tự mở mọi liên kết để quét virus và sẽ dùng mất mã. Liên kết chỉ mở app, app mới gửi `POST`.

### Access token và refresh token

| | Access token | Refresh token |
|---|---|---|
| Là gì | JWT | Chuỗi ngẫu nhiên |
| Sống | 15 phút | 30 ngày |
| Gửi khi | Mọi request | Chỉ khi xin cặp mới |
| Server lưu | Không | Bản băm SHA-256 |
| Thu hồi | Không được, chờ hết hạn | Được ngay |

Mỗi refresh token **chỉ dùng một lần**, dùng xong nhận cái mới. Token đã dùng mà xuất hiện lại sau hơn 30 giây nghĩa là có người chép được nó, nên server hủy cả phiên. Khoảng 30 giây dành cho trường hợp mạng rớt lúc nhận response và app gửi lại.

Hệ quả cần biết: sau khi đăng xuất hoặc đổi mật khẩu, access token cũ vẫn dùng được **tối đa 15 phút**.

### Quên mật khẩu

Mã trong thư sống 30 phút, dùng một lần. Đổi xong thì mọi thiết bị bị đăng xuất, vì có thể người dùng đổi do bị lộ mật khẩu.

### Chống thử mật khẩu

Mỗi email được thử 5 lần trong 15 phút, sau đó nhận 429 kèm `Retry-After`, kể cả khi gõ đúng. Bộ đếm nằm trong Postgres nên vẫn đúng khi chạy nhiều bản API. Mỗi email cũng chỉ được yêu cầu 5 thư mỗi giờ.

Cái giá: người xấu có thể cố tình gõ sai để khóa người khác 15 phút. Nạn nhân mở khóa được bằng "Quên mật khẩu".

### Quyền admin

JWT chỉ chứa id. Quyền được đọc từ database ở mỗi request admin, nên gỡ quyền là có hiệu lực ngay. Admin không tự đổi quyền của mình được, để hệ thống không lỡ mất admin cuối cùng.

## API

Mọi đường dẫn bắt đầu bằng `/api/v1`. "Cần đăng nhập" nghĩa là header `Authorization: Bearer <access_token>`.

### Tài khoản

| Method | Đường dẫn | Gửi lên | Trả về |
|---|---|---|---|
| POST | `/auth/register` | `email`, `password` (8 đến 128 ký tự) | 202 |
| POST | `/auth/verify-email` | `token` | 204 |
| POST | `/auth/resend-verification` | `email` | 202 |
| POST | `/auth/login` | `email`, `password` | 200 cặp token |
| POST | `/auth/refresh` | `refresh_token` | 200 cặp token mới |
| POST | `/auth/logout` | `refresh_token` | 204 |
| POST | `/auth/forgot-password` | `email` | 202 |
| POST | `/auth/reset-password` | `token`, `password` | 204 |
| GET | `/me` | cần đăng nhập | 200 `{ id, email, role }` |

Cặp token: `{ access_token, refresh_token, token_type, expires_in }`.

### Ghi chú (cần đăng nhập)

| Method | Đường dẫn | Gửi lên | Trả về |
|---|---|---|---|
| GET | `/notes` | `?limit=&cursor=&q=` | 200 `{ items, next_cursor }` |
| POST | `/notes` | `title`, `body` (không bắt buộc) | 201 ghi chú |
| GET | `/notes/{id}` | | 200 ghi chú |
| PATCH | `/notes/{id}` | `title` và/hoặc `body` | 200 ghi chú sau khi sửa |
| DELETE | `/notes/{id}` | | 204 |

```json
{
  "id": "9709e0dc-0e4e-4074-9a59-9454a3d60046",
  "title": "Học Rust",
  "body": "tuần 1",
  "created_at": "2026-12-23T14:57:12.183483Z",
  "updated_at": "2026-12-23T14:57:12.183483Z"
}
```

`title` dài 1 đến 200 ký tự, `body` tối đa 10000. Danh sách mới nhất trước:

- `limit`: 1 đến 100, mặc định 20.
- `q`: tìm trong tiêu đề và nội dung, không phân biệt hoa thường.
- `cursor`: lấy từ `next_cursor` của trang trước, gửi lại nguyên văn và giữ nguyên `q`. `null` là đã hết. Dùng cursor thay cho số trang để có ghi chú mới giữa hai lần tải thì không bị lặp hay sót.

### Quản trị (cần quyền admin)

| Method | Đường dẫn | Gửi lên | Trả về |
|---|---|---|---|
| GET | `/admin/users` | `?limit=&cursor=` | 200 `{ items, next_cursor }` |
| PATCH | `/admin/users/{id}/role` | `role`: `user` hoặc `admin` | 200 người dùng sau khi sửa |

Ngoài `/api/v1` còn có `/health/live` (server còn chạy) và `/health/ready` (database còn trả lời).

### Lỗi

```json
{ "code": "validation_failed", "message": "tiêu đề phải dài từ 1 đến 200 ký tự", "field": "title" }
```

App nên xử lý theo `code`, vì câu chữ trong `message` có thể đổi. `field` chỉ có ở `validation_failed`.

| HTTP | `code` | App nên làm gì |
|---|---|---|
| 400, 413, 415, 422 | `invalid_request` | Lỗi lập trình ở app: JSON hỏng, thiếu field, body quá lớn |
| 400 | `invalid_email_token` | Mời người dùng xin thư mới |
| 401 | `unauthenticated` | Gọi `/auth/refresh` rồi thử lại |
| 401 | `invalid_refresh_token` | Đưa về màn hình đăng nhập |
| 401 | `invalid_credentials` | Báo sai email hoặc mật khẩu |
| 403 | `email_not_verified` | Mời mở hộp thư, có nút gửi lại |
| 403 | `forbidden` | Không đủ quyền |
| 404 | `note_not_found` | Không có, đã xóa, hoặc của người khác |
| 404 | `user_not_found`, `route_not_found` | |
| 405 | `method_not_allowed` | Lỗi lập trình ở app |
| 422 | `validation_failed` | Báo ở ô `field` |
| 429 | `too_many_requests` | Chờ số giây trong header `Retry-After` |
| 500 | `internal` | Báo lỗi chung. Tìm trong log theo `x-request-id` |
| 503 | `not_ready` | Chỉ ở `/health/ready` |

Ngoại lệ: quá 15 giây thì trả 408 **không có nội dung**.

## Gọi từ Flutter

Chép ba file trong [`flutter_client/lib/`](flutter_client/lib/) vào app và thêm package `http`. Cách dùng đầy đủ ở [`example/demo.dart`](flutter_client/example/demo.dart).

```dart
final api = NotesApiClient(
  baseUrl: 'http://10.0.2.2:3000', // Android Emulator
  tokens: SecureTokenStorage(), // bạn viết, bọc flutter_secure_storage
);

await api.login(email, password);
final page = await api.list(limit: 20);
```

Client tự xin token mới khi access token hết hạn. Mười request cùng gặp 401 cũng chỉ xin một lần. Khi bắt được `ApiException` có `isSignedOut` là `true` thì đưa người dùng về màn hình đăng nhập.

Trong app, tạo `NoteRepositoryImpl` gọi `NotesApiClient`, để bloc chỉ biết `NoteRepository`. Liên kết trong email dạng `<APP_URL>/verify-email?token=...` và `<APP_URL>/reset-password?token=...`: đăng ký app link cho hai đường dẫn này rồi lấy `token`.

Điện thoại thật cắm USB: chạy `adb reverse tcp:3000 tcp:3000` rồi dùng `http://127.0.0.1:3000`. Các thiết bị khác xem [bài 21](../hoc-backend-rust/21-ket-noi-flutter.md).

> Android bản release mặc định chặn `http://`. Khi phát hành, server phải có `https://`.

## Thêm một tính năng

### Thêm field cho ghi chú

Ví dụ `is_pinned` để ghim:

1. `migrations/0004_note_pinned.sql`: `ALTER TABLE notes ADD COLUMN is_pinned BOOLEAN NOT NULL DEFAULT false;`
2. `domain/note/entity.rs`: thêm vào `Note`.
3. `application/ports/note_repository.rs`: thêm vào `NoteChanges`, sửa cả `is_empty`.
4. `application/notes/commands/update_note.rs`: thêm vào `UpdateNoteInput`.
5. `infrastructure/postgres/note_repository.rs`: thêm vào `NoteRow` và các câu SQL.
6. `api/routes/notes/dto.rs`: thêm vào request và response.
7. `api/tests/api/notes.rs`: thêm test.

Từ bước 2, compiler chỉ ra gần hết những chỗ còn thiếu. Riêng cột thiếu trong SQL thì chỉ test mới bắt được.

### Thêm nghiệp vụ mới

Ví dụ `habits`. Không cần tạo crate mới, chỉ thêm một thư mục trong mỗi tầng:

1. `domain/habit/`
2. `application/ports/habit_repository.rs` và `application/habits/{commands,queries}/`
3. `infrastructure/postgres/habit_repository.rs` cùng một migration
4. `api/routes/habits/`, rồi nối trong `state.rs`, `dependencies.rs`, `router.rs`

## Test

Nghiệp vụ, không cần Docker:

```powershell
cargo test -p domain -p application
```

Tất cả, cần database đang bật và có file `.env`:

```powershell
cargo test
```

`#[sqlx::test]` tạo database riêng cho từng test nên không đụng tới dữ liệu của bạn. Trước khi commit:

```powershell
cargo clippy --all-targets -- -D warnings
```

## Khi nào không cần chia như vậy

Cách này nhiều file và một thay đổi nhỏ đi qua nhiều crate. Nó đáng giá khi có nhiều luật nghiệp vụ, nhiều người cùng làm và dự án sống lâu. Với một công cụ nhỏ vài đường dẫn, viết vài file phẳng trong một crate là hợp lý hơn.

## Trước khi chạy thật

Phải làm:

- Đổi `JWT_SECRET` thành chuỗi ngẫu nhiên.
- **HTTPS**: đặt server sau Caddy, Nginx hoặc nền tảng có sẵn HTTPS.
- **SMTP thật** với địa chỉ `smtps://`, và `EMAIL_FROM` thuộc tên miền của bạn.
- **TLS tới database** nếu nhà cung cấp bắt buộc: thêm feature `tls-rustls` vào `sqlx`.

Chưa có trong bản mẫu:

- **Giới hạn theo địa chỉ IP.** Hiện chỉ giới hạn theo email, nên vẫn có thể thử một mật khẩu trên nhiều email. Làm ở reverse proxy.
- **Đổi mật khẩu, đổi email khi đang đăng nhập**, danh sách thiết bị, xóa tài khoản.
- **CORS**, chỉ cần nếu có bản Flutter Web.
- **Tìm kiếm nhanh** khi có rất nhiều ghi chú: thêm index `pg_trgm` khi thấy chậm.
