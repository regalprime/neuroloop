-- Hàng rào cuối cùng ở tầng database: kể cả khi code quên kiểm tra, dữ liệu sai vẫn bị chặn.
ALTER TABLE notes ADD CONSTRAINT notes_title_length CHECK (char_length(title) BETWEEN 1 AND 200);
ALTER TABLE notes ADD CONSTRAINT notes_body_length CHECK (char_length(body) <= 10000);

-- Khớp với ORDER BY của API danh sách (mới nhất trước, id để thứ tự ổn định).
CREATE INDEX notes_created_at_idx ON notes (created_at DESC, id);