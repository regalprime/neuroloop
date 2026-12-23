-- Không sửa 0001: migration đã chạy ở đâu đó thì chỉ được thêm file mới.

-- Hàng rào cuối cùng ở database, khớp với giới hạn trong src/domain/note.rs.
ALTER TABLE notes ADD CONSTRAINT notes_title_length CHECK (char_length(title) BETWEEN 1 AND 200);
ALTER TABLE notes ADD CONSTRAINT notes_body_length CHECK (char_length(body) <= 10000);

-- Khớp đúng với WHERE user_id = .. ORDER BY created_at DESC, id DESC của API danh sách.
CREATE INDEX notes_user_created_idx ON notes (user_id, created_at DESC, id DESC);

-- Index mới bắt đầu bằng user_id nên thay thế được index cũ.
DROP INDEX notes_user_id_idx;
