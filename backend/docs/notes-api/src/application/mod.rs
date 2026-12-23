//! Các bước nghiệp vụ (use case). Chỉ biết `domain` và các trait trong `ports`,
//! không biết HTTP hay Postgres.

pub mod auth_service;
pub mod error;
pub mod note_service;
pub mod ports;
