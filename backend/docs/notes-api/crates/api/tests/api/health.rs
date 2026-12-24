use axum::http::StatusCode;
use sqlx::PgPool;

use crate::helpers::TestApp;

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn health_reports_database_state(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let ready = app.send("GET", "/health/ready", None, None).await;
    assert_eq!(ready.status, StatusCode::OK);
    assert!(ready.headers.contains_key("x-request-id"));

    pool.close().await;
    let ready = app.send("GET", "/health/ready", None, None).await;
    assert_eq!(ready.status, StatusCode::SERVICE_UNAVAILABLE);
    let live = app.send("GET", "/health/live", None, None).await;
    assert_eq!(live.status, StatusCode::OK);
}
