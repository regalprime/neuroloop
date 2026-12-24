//! Tầng nghiệp vụ: người dùng làm được những việc gì.
//!
//! - `notes`, `auth`, `admin`, `emails`: mỗi nghiệp vụ chia thành `commands` (thay đổi dữ liệu)
//!   và `queries` (chỉ đọc), mỗi việc một file.
//! - `ports`: những gì tầng này cần bên ngoài làm giúp. Crate `infrastructure` hiện thực chúng.

pub mod admin;
pub mod auth;
pub mod common;
pub mod emails;
pub mod notes;
pub mod ports;

#[cfg(test)]
mod test_support;
