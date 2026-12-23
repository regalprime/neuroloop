# notes-api

API ghi chú mẫu cho app Flutter: đăng ký, đăng nhập, tạo, xem danh sách, tìm kiếm, sửa, xóa. Viết bằng axum, SQLx và PostgreSQL, chia tầng theo clean architecture.

- [Chạy thử](#chạy-thử)
- [Cấu trúc thư mục](#cấu-trúc-thư-mục)
- [Một request đi qua những đâu](#một-request-đi-qua-những-đâu)
- [API](#api)
- [Gọi từ Flutter](#gọi-từ-flutter)
- [Thêm một tính năng](#thêm-một-tính-năng)
- [Vì sao làm như vậy](#vì-sao-làm-như-vậy)
- [Test](#test)
- [Trước khi chạy thật](#trước-khi-chạy-thật)

## Chạy thử

Cần Rust và Docker Desktop đang bật. Đứng ở thư mục `notes-api`:

```powershell
Copy-Item .env.example .env
```

```powershell
docker compose up -d --wait
```

```powershell
cargo run
```

Thấy dòng `đang chạy tại http://127.0.0.1:3000` là xong. Bảng được tạo tự động. Mở terminal khác, vào `flutter_client` rồi chạy thử toàn bộ API:

```powershell
dart pub get
```

```powershell
dart run example/demo.dart
```

Tắt database: `docker compose down`. Dữ liệu vẫn còn, thêm `-v` mới xóa hẳn.

Muốn chạy cả server trong Docker, không cần `cargo run`: `docker compose --profile full up --build`.

## Cấu trúc thư mục

```text
src/
├── main.rs                    khởi động: config, database, server, tắt êm
├── bootstrap.rs               lắp các tầng lại với nhau (như get_it)
├── config.rs                  đọc và kiểm tra biến môi trường
│
├── domain/                    LUẬT CỦA BÀI TOÁN, không biết HTTP hay SQL
│   ├── note.rs                Note, NoteTitle, NoteBody, NoteCursor
│   ├── user.rs                User, Email, Password
│   ├── repository.rs          trait NoteRepository, UserRepository
│   └── error.rs               ValidationError
│
├── application/               CÁC BƯỚC NGHIỆP VỤ (use case)
│   ├── note_service.rs
│   ├── auth_service.rs
│   ├── ports.rs               trait PasswordHasher, TokenService...
│   └── error.rs               AppError
│
├── infra/                     CHI TIẾT KỸ THUẬT
│   ├── postgres/              hiện thực repository bằng SQLx
│   └── security/              Argon2, JWT
│
└── http/                      CỬA VÀO
    ├── mod.rs                 router và middleware
    ├── error.rs               đổi lỗi thành mã HTTP và JSON
    ├── extract.rs             CurrentUser, ApiJson, ApiQuery, ApiPath
    ├── health.rs
    ├── auth/                  dto.rs, handlers.rs
    └── notes/                 dto.rs, handlers.rs
migrations/                    lịch sử thay đổi bảng, chỉ thêm, không sửa file cũ
tests/api.rs                   test từ ngoài vào với Postgres thật
flutter_client/                client Dart mẫu
```

So với app Flutter:

| Ở đây | Bên Flutter |
|---|---|
| `domain/note.rs` | `domain/entities/` |
| `domain/repository.rs` | `domain/repositories/` (abstract class) |
| `application/note_service.rs` | use case |
| `infra/postgres/` | `data/repositories/`, `data/datasources/` |
| `http/notes/dto.rs` | `data/models/` có `fromJson`, `toJson` |
| `http/notes/handlers.rs` | bloc: nhận sự kiện, gọi use case, trả trạng thái |
| `bootstrap.rs` | file cấu hình get_it |

**Luật phụ thuộc:** `http → application → domain ← infra`. Trong `domain/` và `application/` không được có `use axum` hay `use sqlx`. Kiểm tra nhanh, không in ra gì là đúng:

```powershell
Select-String -Path src\domain\*.rs, src\application\*.rs -Pattern '^\s*use (axum|sqlx)|crate::(infra|http)'
```

## Một request đi qua những đâu

`PATCH /api/v1/notes/{id}` với `{ "title": "Mới" }`:

1. `http/mod.rs`: middleware gắn `x-request-id`, ghi log, đặt giới hạn 15 giây.
2. `http/extract.rs`: `CurrentUser` đọc token ra `UserId`. Không có token thì dừng ở đây với 401.
3. `http/notes/handlers.rs`: hàm `update` đổi JSON thành `UpdateNote` rồi gọi service.
4. `application/note_service.rs`: `NoteTitle::parse` kiểm tra tiêu đề. Sai thì dừng với 422, chưa đụng tới database.
5. `infra/postgres/note_repository.rs`: `UPDATE ... WHERE id = $3 AND user_id = $4`. Không có dòng nào khớp thì trả `None`.
6. Service đổi `None` thành `AppError::NoteNotFound`.
7. `http/error.rs` đổi thành 404. Nếu thành công, `dto.rs` đổi `Note` thành JSON.

## API

Mọi đường dẫn bắt đầu bằng `/api/v1`. Trừ đăng ký và đăng nhập, tất cả cần header `Authorization: Bearer <access_token>`.

| Method | Đường dẫn | Gửi lên | Trả về |
|---|---|---|---|
| POST | `/auth/register` | `email`, `password` (8 đến 128 ký tự) | 201 `{ id, email }` |
| POST | `/auth/login` | `email`, `password` | 200 `{ access_token, token_type, expires_in }` |
| GET | `/me` | | 200 `{ id, email }` |
| GET | `/notes` | `?limit=&cursor=&q=` | 200 `{ items, next_cursor }` |
| POST | `/notes` | `title`, `body` (không bắt buộc) | 201 ghi chú |
| GET | `/notes/{id}` | | 200 ghi chú |
| PATCH | `/notes/{id}` | `title` và/hoặc `body` | 200 ghi chú sau khi sửa |
| DELETE | `/notes/{id}` | | 204 |

Ngoài `/api/v1` còn có `/health/live` (server còn chạy) và `/health/ready` (database còn trả lời).

Một ghi chú:

```json
{
  "id": "9709e0dc-0e4e-4074-9a59-9454a3d60046",
  "title": "Học Rust",
  "body": "tuần 1",
  "created_at": "2026-12-23T14:57:12.183483Z",
  "updated_at": "2026-12-23T14:57:12.183483Z"
}
```

`title` dài 1 đến 200 ký tự, `body` tối đa 10000.

### Danh sách

Mới nhất trước.

- `limit`: 1 đến 100, mặc định 20.
- `q`: tìm trong tiêu đề và nội dung, không phân biệt hoa thường.
- `cursor`: lấy từ `next_cursor` của trang trước, gửi lại nguyên văn. `next_cursor` là `null` thì đã hết. Khi tải trang sau, giữ nguyên `q`.

### Lỗi

```json
{ "code": "validation_failed", "message": "tiêu đề phải dài từ 1 đến 200 ký tự", "field": "title" }
```

App nên xử lý theo `code`, vì câu chữ trong `message` có thể đổi. `field` chỉ có ở `validation_failed`.

| HTTP | `code` | Khi nào |
|---|---|---|
| 400, 413, 415, 422 | `invalid_request` | JSON hỏng, thiếu field, body quá lớn: lỗi lập trình ở app |
| 401 | `unauthorized` | Thiếu token, token sai hoặc hết hạn: đưa về màn hình đăng nhập |
| 401 | `invalid_credentials` | Sai email hoặc mật khẩu |
| 404 | `note_not_found` | Không có, đã xóa, hoặc của người khác |
| 404 | `route_not_found` | Sai đường dẫn |
| 405 | `method_not_allowed` | Sai method |
| 409 | `email_taken` | Email đã đăng ký |
| 422 | `validation_failed` | Người dùng nhập sai: báo ở ô `field` |
| 500 | `internal` | Lỗi server: tìm trong log theo `x-request-id` |
| 503 | `not_ready` | Database không trả lời, chỉ ở `/health/ready` |

Ngoại lệ: quá 15 giây thì trả 408 **không có nội dung**.

## Gọi từ Flutter

Chép hai file trong [`flutter_client/lib/`](flutter_client/lib/) vào app và thêm package `http`. Cách dùng đầy đủ ở [`example/demo.dart`](flutter_client/example/demo.dart).

```dart
final api = NotesApiClient(
  baseUrl: 'http://10.0.2.2:3000', // Android Emulator
  readToken: () => storage.read(key: 'access_token'),
);

final page = await api.list(limit: 20);
if (page.hasMore) {
  final next = await api.list(cursor: page.nextCursor);
}
```

Trong app, tạo `NoteRepositoryImpl` gọi `NotesApiClient`, để bloc chỉ biết `NoteRepository`.

Điện thoại thật cắm USB: chạy `adb reverse tcp:3000 tcp:3000` rồi dùng `http://127.0.0.1:3000`. Địa chỉ cho từng loại thiết bị nằm ở [bài 21](../hoc-backend-rust/21-ket-noi-flutter.md).

> Android bản release mặc định chặn `http://`. Khi phát hành, server phải có `https://`.

## Thêm một tính năng

Ví dụ thêm `is_pinned` để ghim ghi chú. Đi từ trong ra ngoài:

1. `migrations/0003_note_pinned.sql`: `ALTER TABLE notes ADD COLUMN is_pinned BOOLEAN NOT NULL DEFAULT false;`
2. `domain/note.rs`: thêm vào `Note` và `NoteChanges`. Sửa `is_empty` theo.
3. `infra/postgres/note_repository.rs`: thêm vào `NoteRow` và các câu SQL.
4. `application/note_service.rs`: thêm vào `UpdateNote`.
5. `http/notes/dto.rs`: thêm vào request và response.
6. `tests/api.rs`: thêm test.

Từ bước 2, compiler sẽ chỉ ra gần hết những chỗ còn thiếu. Riêng cột thiếu trong SQL thì chỉ test mới bắt được.

## Vì sao làm như vậy

| Cách làm | Lý do |
|---|---|
| Phân trang bằng cursor, không dùng offset | Có ghi chú mới giữa hai lần tải thì không bị lặp hay sót. Trang sâu vẫn nhanh nhờ index |
| `NoteTitle`, `Email` thay cho `String` | Đã có giá trị thì chắc chắn hợp lệ, không cần nhớ kiểm tra lại |
| Repository luôn đòi `owner_id` | Không thể vô tình đọc ghi chú của người khác |
| Ghi chú của người khác trả 404, không phải 403 | Không để lộ là nó tồn tại |
| PATCH bằng một câu `UPDATE` có `COALESCE` | Hai máy sửa hai field khác nhau cùng lúc không ghi đè nhau |
| Bắt email trùng bằng `UNIQUE` | Kiểm tra trước rồi mới ghi vẫn lọt khi hai request tới cùng lúc |
| Email lạ vẫn băm mật khẩu một lần | Không đo thời gian để dò được email nào đã đăng ký |
| Lỗi 500 chỉ báo chung, chi tiết vào log | Lỗi SQL có thể tiết lộ cấu trúc bảng |
| Log không ghi phần `?q=` | Từ khóa tìm kiếm là nội dung riêng tư |
| `/api/v1` | Đổi định dạng thì mở `/v2`, app bản cũ vẫn chạy |

## Test

Nghiệp vụ, không cần Docker:

```powershell
cargo test --lib
```

Tất cả, cần database đang bật (đọc `DATABASE_URL` trong `.env`):

```powershell
cargo test
```

`#[sqlx::test]` tạo database riêng cho từng test nên không đụng tới dữ liệu của bạn.

Trước khi commit:

```powershell
cargo clippy --all-targets -- -D warnings
```

## Trước khi chạy thật

Bản mẫu này **chưa có** những phần sau:

- **Refresh token.** Token hết hạn sau 1 giờ và người dùng phải đăng nhập lại.
- **Giới hạn số lần đăng nhập sai.** Đặt ở reverse proxy hoặc thêm middleware.
- **HTTPS.** Đặt server sau Caddy, Nginx hoặc nền tảng có sẵn HTTPS.
- **TLS tới database.** Nhiều dịch vụ Postgres bắt buộc: thêm feature `tls-rustls` vào `sqlx`.
- **CORS.** Chỉ cần nếu có bản Flutter Web.
- **Xác nhận email, quên mật khẩu.**
- **Tìm kiếm nhanh khi có rất nhiều ghi chú.** Hiện mỗi lần tìm phải đọc hết ghi chú của người đó. Khi thấy chậm thì thêm index `pg_trgm`.

Và nhớ đổi `JWT_SECRET` thành chuỗi ngẫu nhiên.
