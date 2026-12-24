use tracing_subscriber::EnvFilter;

/// Bật log. Mức log chỉnh bằng biến `RUST_LOG`, mặc định `info`.
pub fn init_telemetry() {
    tracing_subscriber::fmt()
        .with_env_filter(EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()))
        .init();
}
