//! Test từ ngoài vào với Postgres thật. `#[sqlx::test]` tạo cho mỗi test một database mới,
//! chạy migration rồi tự dọn, nên không đụng tới dữ liệu của bạn.

mod account;
mod admin;
mod errors;
mod health;
mod helpers;
mod notes;
mod outbox;
