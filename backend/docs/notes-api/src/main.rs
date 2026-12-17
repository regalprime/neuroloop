use std::{env, sync::Arc};

use notes_api::{AppState, app};
use sqlx::postgres::PgPoolOptions;
use tracing_subscriber::EnvFilter;

#[tokio::main]
async fn main() {
    dotenvy::dotenv().ok(); // đọc file .env nếu có
    tracing_subscriber::fmt()
        .with_env_filter(EnvFilter::try_from_default_env().unwrap_or_else(|_| "info".into()))
        .init();

    let database_url = env::var("DATABASE_URL").expect("DATABASE_URL must be set");
    let jwt_secret = env::var("JWT_SECRET").expect("JWT_SECRET must be set");
    assert!(
        jwt_secret.len() >= 32,
        "JWT_SECRET must be at least 32 chars"
    );
    let port = env::var("PORT").unwrap_or_else(|_| "3000".into());

    let db = PgPoolOptions::new()
        .max_connections(5)
        .connect(&database_url)
        .await
        .expect("cannot connect to database");

    sqlx::migrate!("./migrations")
        .run(&db)
        .await
        .expect("migration failed");

    let state = AppState {
        db,
        jwt_secret: Arc::from(jwt_secret),
    };

    let listener = tokio::net::TcpListener::bind(format!("0.0.0.0:{port}"))
        .await
        .expect("cannot bind port");
    tracing::info!("listening on {}", listener.local_addr().unwrap());
    axum::serve(listener, app(state)).await.unwrap();
}
