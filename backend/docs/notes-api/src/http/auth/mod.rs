mod dto;
mod handlers;

use axum::{
    Router,
    routing::{get, post},
};

use super::AppState;

pub fn routes() -> Router<AppState> {
    Router::new()
        .route("/auth/register", post(handlers::register))
        .route("/auth/login", post(handlers::login))
        .route("/me", get(handlers::me))
}
