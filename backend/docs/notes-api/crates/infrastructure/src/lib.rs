//! Tầng công nghệ: hiện thực các port của crate `application`.
//!
//! Crate này không biết axum. Muốn đổi Postgres hay nhà cung cấp mail thì chỉ sửa ở đây.

pub mod email;
pub mod postgres;
pub mod runtime;
pub mod security;
