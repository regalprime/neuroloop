//! Tầng HTTP: đọc request, gọi use case, đổi kết quả thành JSON.
//!
//! `dependencies` là composition root: nơi duy nhất (cùng `main`) được dùng `infrastructure`.

pub mod config;
mod dependencies;
mod error;
mod extractors;
mod middleware;
mod router;
mod routes;
mod state;

pub use dependencies::build_app;
