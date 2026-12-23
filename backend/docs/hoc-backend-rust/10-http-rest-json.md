# 10. HTTP, REST, JSON

> **Mục tiêu:** đọc hiểu mọi request/response và thiết kế được đường dẫn API hợp lý.

## 1. Hình dạng của một request

```http
POST /notes?draft=true HTTP/1.1
Host: 127.0.0.1:3000
Content-Type: application/json
Authorization: Bearer eyJhbGciOi...

{ "title": "Học HTTP", "body": "bài 10" }
```

| Phần | Ở trên là | Dùng để |
|---|---|---|
| Method | `POST` | Muốn làm gì |
| Path | `/notes` | Với tài nguyên nào |
| Query | `?draft=true` | Lọc, phân trang, tùy chọn |
| Header | `Content-Type`, `Authorization` | Thông tin đi kèm |
| Body | JSON | Dữ liệu chính |

## 2. Hình dạng của một response

```http
HTTP/1.1 201 Created
Content-Type: application/json

{ "id": "c671601e-...", "title": "Học HTTP" }
```

## 3. Method

| Method | Ý nghĩa | An toàn? | Lặp lại được? |
|---|---|---|---|
| `GET` | Đọc | Có | Có |
| `POST` | Tạo mới | Không | **Không** |
| `PUT` | Thay toàn bộ | Không | Có |
| `PATCH` | Sửa một phần | Không | Tùy cách làm |
| `DELETE` | Xóa | Không | Có |

- **An toàn:** không làm thay đổi dữ liệu. Vì vậy đừng bao giờ xóa dữ liệu bằng `GET`.
- **Lặp lại được (idempotent):** gửi 1 lần hay 5 lần thì kết quả trên server như nhau. Quan trọng khi mạng điện thoại chập chờn: app có thể tự gửi lại `PUT`, nhưng gửi lại `POST` có thể tạo hai ghi chú.

## 4. Mã trạng thái

Chỉ cần nhớ nhóm: **2xx** thành công, **4xx** lỗi do client, **5xx** lỗi do server.

| Mã | Tên | Khi nào |
|---|---|---|
| 200 | OK | Đọc, sửa thành công |
| 201 | Created | Vừa tạo mới |
| 204 | No Content | Thành công, không có body (hay dùng khi xóa) |
| 400 | Bad Request | Request sai định dạng |
| 401 | Unauthorized | **Chưa đăng nhập** hoặc token sai |
| 403 | Forbidden | Đã đăng nhập nhưng **không có quyền** |
| 404 | Not Found | Không tồn tại |
| 409 | Conflict | Xung đột, ví dụ email đã đăng ký |
| 413 | Content Too Large | Body quá lớn |
| 415 | Unsupported Media Type | Thiếu `Content-Type: application/json` |
| 422 | Unprocessable Content | Đúng định dạng nhưng dữ liệu không hợp lệ |
| 429 | Too Many Requests | Gọi quá nhiều |
| 500 | Internal Server Error | Server lỗi |

Đừng trả `200` kèm `{ "error": ... }`: client và các công cụ giám sát sẽ tưởng là thành công.

## 5. REST: đặt tên theo tài nguyên

| Muốn | Nên | Không nên |
|---|---|---|
| Danh sách | `GET /notes` | `GET /getAllNotes` |
| Một mục | `GET /notes/42` | `GET /note?id=42` |
| Tạo | `POST /notes` | `POST /createNote` |
| Thay | `PUT /notes/42` | `POST /notes/update/42` |
| Xóa | `DELETE /notes/42` | `GET /deleteNote/42` |
| Thuộc về cái khác | `GET /habits/7/logs` | |

Danh từ số nhiều nằm trong path, động từ là method.

> Route `/goodBye` trong `main.rs` của bạn chạy được, nhưng quy ước URL thường là chữ thường nối bằng gạch ngang: `/good-bye`.

## 6. Phân trang

Đừng trả về toàn bộ bảng. Hai cách phổ biến:

- **Offset:** `GET /notes?limit=20&offset=40`. Dễ làm, nhưng trang càng sâu càng chậm, và có thể lặp hoặc sót khi dữ liệu thay đổi giữa hai lần gọi.
- **Cursor:** `GET /notes?limit=20&after=<mốc cuối trang trước>`. Nhanh và ổn định, hợp với cuộn vô hạn.

Bài 20 dùng offset cho đơn giản.

## 7. JSON và serde

```rust
#[derive(Serialize)]     // Rust -> JSON (trả ra)
#[derive(Deserialize)]   // JSON -> Rust (nhận vào)
```

| Rust | JSON |
|---|---|
| `String`, số, `bool` | tương ứng |
| `Option<T>` là `None` | `null` |
| `Vec<T>` | mảng |
| struct | object |
| `DateTime<Utc>` | `"2026-12-23T11:59:12.379018Z"` |
| `Uuid` | chuỗi |

Tùy chỉnh hay dùng:

```rust
#[derive(Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]   // created_at <-> createdAt
struct NoteDto {
    created_at: DateTime<Utc>,
    #[serde(default)]                // client không gửi thì lấy giá trị mặc định
    body: String,
}
```

**Thời gian:** luôn lưu và gửi UTC. Chỉ đổi sang giờ địa phương ở app, bằng `DateTime.parse(s).toLocal()`.

## 8. Công cụ gọi thử

**PowerShell:**

```powershell
Invoke-RestMethod http://127.0.0.1:3000/notes
```

```powershell
Invoke-RestMethod -Method Post http://127.0.0.1:3000/notes -ContentType 'application/json' -Body '{"title":"hoc http"}'
```

> Windows PowerShell 5.1 có thể gửi sai chữ tiếng Việt trong `-Body`. Khi cần gửi tiếng Việt, dùng file [`goi-thu.http`](bai-tap/goi-thu.http) với extension REST Client của VS Code, hoặc Postman.

## Tự kiểm tra

<details><summary>1. 401 khác 403 thế nào?</summary>
401: server chưa biết bạn là ai. 403: biết rồi nhưng bạn không được phép.
</details>
<details><summary>2. App tự gửi lại request khi mất mạng. Method nào nguy hiểm?</summary>
<code>POST</code>, vì có thể tạo bản ghi trùng.
</details>
<details><summary>3. Thiết kế đường dẫn "đánh dấu thói quen 7 đã làm hôm nay".</summary>
Ví dụ <code>PUT /habits/7/logs/2026-12-23</code>. Dùng PUT nên bấm hai lần vẫn chỉ có một bản ghi.
</details>

➡️ Tiếp theo: [11. Viết API bằng axum](11-axum.md)
