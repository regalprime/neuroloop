//! Đồ giả chạy trong RAM: test nghiệp vụ mà không cần Docker, Argon2 hay máy chủ mail.

mod accounts;
mod emails;
mod notes;

pub use accounts::*;
pub use emails::*;
pub use notes::*;
