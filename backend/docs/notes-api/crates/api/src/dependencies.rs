use std::sync::Arc;

use application::{
    admin::{commands::ChangeRoleUseCase, queries::ListUsersUseCase},
    auth::{
        AppLinks,
        commands::{
            LoginUseCase, LogoutUseCase, RefreshSessionUseCase, RegisterUseCase,
            RequestPasswordResetUseCase, ResendVerificationUseCase, ResetPasswordUseCase,
            VerifyEmailUseCase,
        },
        queries::GetCurrentUserUseCase,
    },
    notes::{
        commands::{CreateNoteUseCase, DeleteNoteUseCase, UpdateNoteUseCase},
        queries::{GetNoteUseCase, ListNotesUseCase},
    },
    ports::BoxError,
};
use axum::Router;
use infrastructure::{
    postgres::{
        PgEmailOutbox, PgNoteRepository, PgRateLimiter, PgReadinessCheck, PgSessionRepository,
        PgUserRepository,
    },
    runtime::SystemClock,
    security::{Argon2PasswordHasher, JwtAccessTokens, RandomSecrets},
};
use sqlx::PgPool;

use crate::{
    router,
    state::{AdminUseCases, AppState, AuthUseCases, NoteUseCases},
};

const ACCESS_TOKEN_TTL_SECS: u32 = 15 * 60;

/// Tạo mọi thứ và nối chúng lại, giống file cấu hình `get_it` bên Flutter.
pub fn build_app(pool: PgPool, jwt_secret: &str, app_url: &str) -> Result<Router, BoxError> {
    let users = Arc::new(PgUserRepository::new(pool.clone()));
    let sessions = Arc::new(PgSessionRepository::new(pool.clone()));
    let notes = Arc::new(PgNoteRepository::new(pool.clone()));
    let outbox = Arc::new(PgEmailOutbox::new(pool.clone()));
    let limiter = Arc::new(PgRateLimiter::new(pool.clone()));
    let hasher = Arc::new(Argon2PasswordHasher::default());
    let access_tokens = Arc::new(JwtAccessTokens::new(jwt_secret, ACCESS_TOKEN_TTL_SECS)?);
    let secrets = Arc::new(RandomSecrets);
    let clock = Arc::new(SystemClock);
    let links = AppLinks::new(app_url);

    let auth = AuthUseCases {
        register: RegisterUseCase {
            users: users.clone(),
            outbox,
            hasher: hasher.clone(),
            secrets: secrets.clone(),
            limiter: limiter.clone(),
            clock: clock.clone(),
            links: links.clone(),
        },
        verify_email: VerifyEmailUseCase {
            users: users.clone(),
            secrets: secrets.clone(),
            clock: clock.clone(),
        },
        resend_verification: ResendVerificationUseCase {
            users: users.clone(),
            secrets: secrets.clone(),
            limiter: limiter.clone(),
            clock: clock.clone(),
            links: links.clone(),
        },
        login: LoginUseCase {
            users: users.clone(),
            sessions: sessions.clone(),
            hasher: hasher.clone(),
            access_tokens: access_tokens.clone(),
            secrets: secrets.clone(),
            limiter: limiter.clone(),
            clock: clock.clone(),
        },
        refresh_session: RefreshSessionUseCase {
            sessions: sessions.clone(),
            access_tokens: access_tokens.clone(),
            secrets: secrets.clone(),
            clock: clock.clone(),
        },
        logout: LogoutUseCase {
            sessions,
            secrets: secrets.clone(),
        },
        request_password_reset: RequestPasswordResetUseCase {
            users: users.clone(),
            secrets: secrets.clone(),
            limiter: limiter.clone(),
            clock: clock.clone(),
            links,
        },
        reset_password: ResetPasswordUseCase {
            users: users.clone(),
            hasher,
            secrets,
            limiter,
            clock,
        },
        get_current_user: GetCurrentUserUseCase::new(users.clone()),
    };

    let notes = NoteUseCases {
        create: CreateNoteUseCase::new(notes.clone()),
        list: ListNotesUseCase::new(notes.clone()),
        get: GetNoteUseCase::new(notes.clone()),
        update: UpdateNoteUseCase::new(notes.clone()),
        delete: DeleteNoteUseCase::new(notes),
    };

    let admin = AdminUseCases {
        list_users: ListUsersUseCase::new(users.clone()),
        change_role: ChangeRoleUseCase::new(users),
    };

    Ok(router::build(AppState {
        auth: Arc::new(auth),
        notes: Arc::new(notes),
        admin: Arc::new(admin),
        access_tokens,
        readiness: Arc::new(PgReadinessCheck::new(pool)),
    }))
}
