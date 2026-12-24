use std::process::ExitCode;

use api::{build_app, config::Config};
use application::ports::BoxError;
use infrastructure::{
    postgres,
    runtime::{EnvReader, init_telemetry, shutdown_signal},
};
use tokio::net::TcpListener;

#[tokio::main]
async fn main() -> ExitCode {
    let env = EnvReader::from_process();
    init_telemetry();

    match run(&env).await {
        Ok(()) => ExitCode::SUCCESS,
        Err(error) => {
            tracing::error!("server dừng vì lỗi: {error}");
            ExitCode::FAILURE
        }
    }
}

async fn run(env: &EnvReader) -> Result<(), BoxError> {
    let config = Config::load(env)?;
    let pool = postgres::connect(&config.database_url, config.database_max_connections).await?;
    postgres::migrate(&pool).await?;

    let app = build_app(pool.clone(), &config.jwt_secret, &config.app_url)?;
    let listener = TcpListener::bind(config.address).await?;
    tracing::info!("đang chạy tại http://{}", listener.local_addr()?);

    // Khi tắt: ngừng nhận request mới, làm nốt request đang dở rồi mới thoát.
    axum::serve(listener, app)
        .with_graceful_shutdown(shutdown_signal())
        .await?;

    pool.close().await;
    tracing::info!("đã tắt");
    Ok(())
}
