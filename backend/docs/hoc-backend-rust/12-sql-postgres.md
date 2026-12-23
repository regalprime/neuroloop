# 12. SQL và PostgreSQL

> **Mục tiêu:** hiểu bảng, khóa, ràng buộc, index, transaction, và viết được câu SQL cơ bản.

Bạn từng dùng `drift` (SQLite) nên đã quen khái niệm bảng. PostgreSQL là một database **server**: chạy riêng, nhiều chương trình cùng kết nối, chịu tải tốt hơn.

## 1. Bật PostgreSQL

`docker-compose.yml` trong `backend` đã cấu hình sẵn. Bật Docker Desktop, rồi trong thư mục `backend`:

```powershell
docker compose up -d
```

Mở cửa sổ gõ SQL:

```powershell
docker exec -it notes-db psql -U postgres -d notes
```

(Nếu trong `.env` bạn đặt `POSTGRES_USER`/`POSTGRES_DB` khác thì thay tương ứng.) Lệnh hay dùng trong `psql`: `\dt` xem các bảng, `\d notes` xem cấu trúc bảng, `\q` thoát.

## 2. Đọc migration của chính bạn

```sql
CREATE TABLE notes (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title      TEXT NOT NULL,
    body       TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

| Thành phần | Ý nghĩa |
|---|---|
| `UUID` | ID ngẫu nhiên 128 bit. Khó đoán, khác với `1, 2, 3...` |
| `PRIMARY KEY` | Định danh duy nhất của mỗi dòng |
| `NOT NULL` | Bắt buộc có giá trị |
| `DEFAULT now()` | Không truyền thì database tự điền |
| `TIMESTAMPTZ` | Một thời điểm chính xác, có xử lý múi giờ. Nên dùng thay cho `TIMESTAMP` |

Migration thứ hai:

```sql
ALTER TABLE notes ADD CONSTRAINT notes_title_length CHECK (char_length(title) BETWEEN 1 AND 200);
CREATE INDEX notes_created_at_idx ON notes (created_at DESC, id);
```

`CHECK` là **hàng rào cuối cùng**: code Rust có lỗi thì database vẫn từ chối dữ liệu sai.

## 3. Bốn câu lệnh CRUD

```sql
INSERT INTO notes (title, body) VALUES ('Học SQL', 'bài 12') RETURNING *;

SELECT id, title FROM notes
WHERE title ILIKE '%sql%'          -- không phân biệt hoa thường
ORDER BY created_at DESC, id
LIMIT 20 OFFSET 0;

UPDATE notes SET title = 'Mới', updated_at = now() WHERE id = '...';

DELETE FROM notes WHERE id = '...';
```

> ⚠️ `UPDATE` hoặc `DELETE` mà **quên `WHERE`** sẽ tác động **toàn bộ bảng**. Tập thói quen chạy `SELECT` với cùng `WHERE` trước.

`RETURNING` là tính năng rất tiện của Postgres: ghi xong trả luôn dòng vừa ghi, khỏi phải `SELECT` lại.

## 4. Quan hệ giữa các bảng

Ví dụ với tính năng habit của app:

```sql
CREATE TABLE habits (
    id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL
);

CREATE TABLE habit_logs (
    habit_id UUID NOT NULL REFERENCES habits(id) ON DELETE CASCADE,
    day      DATE NOT NULL,
    PRIMARY KEY (habit_id, day)     -- mỗi thói quen, mỗi ngày tối đa một dòng
);
```

- `REFERENCES` (khóa ngoại): không thể thêm log cho một habit không tồn tại.
- `ON DELETE CASCADE`: xóa habit thì xóa luôn log của nó.
- Khóa chính gồm hai cột ngăn đánh dấu trùng.

Các loại quan hệ:

| Loại | Ví dụ | Cách làm |
|---|---|---|
| 1 - nhiều | user có nhiều note | `notes.user_id` |
| nhiều - nhiều | note có nhiều tag, tag có nhiều note | bảng nối `note_tags(note_id, tag_id)` |

## 5. JOIN và GROUP BY

```sql
SELECT h.name, count(l.day) AS so_ngay
FROM habits h
LEFT JOIN habit_logs l ON l.habit_id = h.id
GROUP BY h.id, h.name;
```

- `JOIN`: chỉ lấy habit **có** log.
- `LEFT JOIN`: lấy mọi habit, chưa có log thì đếm ra 0.

**Lỗi N+1:** lấy 100 habit rồi lặp 100 lần để hỏi log của từng cái thành 101 câu truy vấn. Dùng một câu `JOIN` thay thế.

## 6. Index: mục lục của cuốn sách

Không có index thì Postgres phải đọc cả bảng để tìm. Index giúp nhảy thẳng tới nơi, đổi lại ghi chậm hơn một chút và tốn thêm chỗ.

Nên tạo index cho cột hay xuất hiện trong `WHERE`, `JOIN`, `ORDER BY`. `PRIMARY KEY` và `UNIQUE` tự có index; **khóa ngoại thì không**.

```sql
EXPLAIN ANALYZE SELECT * FROM notes ORDER BY created_at DESC, id LIMIT 20;
```

Kết quả có `Seq Scan` nghĩa là đọc cả bảng, `Index Scan` là dùng index. Bảng vài chục dòng thì Postgres thường vẫn chọn Seq Scan vì nhanh hơn, đó là bình thường.

## 7. Transaction: tất cả hoặc không gì cả

```sql
BEGIN;
UPDATE accounts SET balance = balance - 100 WHERE id = 1;
UPDATE accounts SET balance = balance + 100 WHERE id = 2;
COMMIT;      -- hoặc ROLLBACK để hủy hết
```

Mất điện giữa chừng thì cả hai cùng không xảy ra. Bốn tính chất, gọi tắt **ACID**: trọn vẹn (atomicity), nhất quán (consistency), cô lập với giao dịch khác (isolation), đã commit là không mất (durability).

Dùng khi một thao tác cần **nhiều câu ghi** phải cùng thành công.

## 8. Migration: git cho cấu trúc database

Mỗi thay đổi cấu trúc là một file đánh số trong `migrations/`, chạy lần lượt, mỗi file một lần.

> **Quy tắc vàng:** file migration đã chạy thì **không sửa nữa**. SQLx lưu checksum, sửa xong sẽ báo `migration 1 was previously applied but has been modified`. Muốn đổi thì viết file mới `0003_...sql`.

## Tự kiểm tra

<details><summary>1. Đã validate ở Rust rồi, sao còn cần <code>CHECK</code>?</summary>
Code có thể có lỗi, và dữ liệu còn có thể được ghi từ nơi khác. Database là lớp bảo vệ cuối.
</details>
<details><summary>2. Khi nào cần transaction?</summary>
Khi có từ hai câu ghi trở lên phải cùng thành công hoặc cùng thất bại.
</details>
<details><summary>3. N+1 là gì?</summary>
Một truy vấn lấy danh sách rồi thêm N truy vấn cho từng phần tử. Thay bằng JOIN hoặc truy vấn theo nhóm id.
</details>

➡️ Tiếp theo: [13. SQLx](13-sqlx.md)
