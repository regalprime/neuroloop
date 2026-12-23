//! API ghi chú, chia tầng theo clean architecture:
//!
//! ```text
//! http ──▶ application ──▶ domain ◀── infra
//! ```
//!
//! `bootstrap` là nơi duy nhất biết tất cả các tầng để lắp chúng lại.

pub mod application;
pub mod bootstrap;
pub mod config;
pub mod domain;
pub mod http;
pub mod infra;
