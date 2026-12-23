use std::process::ExitCode;

use notes_api::{application::ports::BoxError, bootstrap, config::Config, infra::postgres};
use tokio::net::TcpListener;
use tracing_subscriber::EnvFilter;

#[tokio::main]
async fn main() -> ExitCode {
    // Chỉ đọc .env ở thư mục đang đứng. `dotenvy::dotenv()` còn tìm lên thư mục cha,
    // dễ nối nhầm vào database của dự án khác.
    dotenvy::from_path(".env").ok();
    tracing_subscriber::fmt()
        .with_env_filter(EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()))
        .init();

    match run().await {
        Ok(()) => ExitCode::SUCCESS,
        Err(error) => {
            tracing::error!("server dừng vì lỗi: {error}");
            ExitCode::FAILURE
        }
    }
}

async fn run() -> Result<(), BoxError> {
    let config = Config::from_env()?;
    let pool = postgres::connect(&config.database_url, config.database_max_connections).await?;
    postgres::migrate(&pool).await?;

    let app = bootstrap::build_app(pool.clone(), &config.jwt_secret)?;
    let listener = TcpListener::bind(config.address).await?;
    tracing::info!("đang chạy tại http://{}", listener.local_addr()?);

    axum::serve(listener, app)
        .with_graceful_shutdown(shutdown_signal())
        .await?;

    pool.close().await;
    tracing::info!("đã tắt");
    Ok(())
}

/// Chờ tín hiệu tắt. Sau đó server ngừng nhận request mới và làm nốt request đang dở.
async fn shutdown_signal() {
    let ctrl_c = async {
        tokio::signal::ctrl_c()
            .await
            .expect("không đăng ký được Ctrl+C");
    };

    // Docker và Kubernetes tắt container bằng SIGTERM. Windows không có tín hiệu này.
    #[cfg(unix)]
    let terminate = async {
        tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
            .expect("không đăng ký được SIGTERM")
            .recv()
            .await;
    };
    #[cfg(not(unix))]
    let terminate = std::future::pending::<()>();

    tokio::select! {
        () = ctrl_c => {}
        () = terminate => {}
    }
    tracing::info!("đang tắt, chờ các request dở dang");
}
