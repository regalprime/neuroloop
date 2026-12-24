-- Quyền và trạng thái xác nhận email.
ALTER TABLE users
    ADD COLUMN role TEXT NOT NULL DEFAULT 'user' CHECK (role IN ('user', 'admin')),
    ADD COLUMN email_verified_at TIMESTAMPTZ;

-- Tài khoản có từ trước khi có tính năng xác nhận thì coi như đã xác nhận, để không bị khóa ngoài.
UPDATE users SET email_verified_at = created_at;

CREATE INDEX users_created_idx ON users (created_at DESC, id DESC);

-- Một phiên là một lần đăng nhập trên một thiết bị. Đăng xuất là xóa dòng này.
CREATE TABLE sessions (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX sessions_user_idx ON sessions (user_id);

-- Chỉ lưu bản băm. Token đã dùng được giữ lại để phát hiện kẻ xấu dùng lại token cũ.
CREATE TABLE refresh_tokens (
    token_hash BYTEA PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ
);
CREATE INDEX refresh_tokens_session_idx ON refresh_tokens (session_id);

-- Mã gửi qua email, dùng một lần. Mỗi người chỉ có một mã còn hiệu lực cho mỗi mục đích.
CREATE TABLE email_tokens (
    token_hash BYTEA PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    purpose    TEXT NOT NULL CHECK (purpose IN ('verify_email', 'reset_password')),
    expires_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, purpose)
);

-- Bộ đếm chống thử mật khẩu và chống gửi thư hàng loạt.
CREATE TABLE rate_limits (
    key       TEXT PRIMARY KEY,
    hits      INTEGER NOT NULL,
    resets_at TIMESTAMPTZ NOT NULL
);

-- Hàng đợi email: API ghi vào, worker gửi đi rồi xóa.
CREATE TABLE email_outbox (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient       TEXT NOT NULL,
    subject         TEXT NOT NULL,
    body            TEXT NOT NULL,
    attempts        INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    failed_at       TIMESTAMPTZ
);
CREATE INDEX email_outbox_due_idx ON email_outbox (next_attempt_at) WHERE failed_at IS NULL;
