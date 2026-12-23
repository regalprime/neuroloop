use std::sync::Arc;

use axum::Router;
use sqlx::PgPool;

use crate::{
    application::{auth_service::AuthService, note_service::NoteService, ports::BoxError},
    http::{self, AppState},
    infra::{
        postgres::{PgNoteRepository, PgReadiness, PgUserRepository},
        security::{Argon2Hasher, JwtTokenService},
    },
};

const ACCESS_TOKEN_TTL_SECS: u32 = 60 * 60;

/// Lắp các tầng lại với nhau, giống `injection.dart` dùng get_it bên Flutter.
/// Muốn đổi Postgres sang thứ khác thì chỉ sửa ở đây.
pub fn build_app(pool: PgPool, jwt_secret: &str) -> Result<Router, BoxError> {
    let auth = AuthService::new(
        Arc::new(PgUserRepository::new(pool.clone())),
        Arc::new(Argon2Hasher),
        Arc::new(JwtTokenService::new(jwt_secret, ACCESS_TOKEN_TTL_SECS)?),
    );
    let notes = NoteService::new(Arc::new(PgNoteRepository::new(pool.clone())));

    Ok(http::router(AppState {
        auth,
        notes,
        readiness: Arc::new(PgReadiness::new(pool)),
    }))
}
