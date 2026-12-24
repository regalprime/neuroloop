use std::sync::Arc;

use application::{
    admin::{commands::ChangeRoleUseCase, queries::ListUsersUseCase},
    auth::{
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
    ports::{AccessTokenService, ReadinessCheck},
};

/// Những thứ handler được dùng. Bên trong là `Arc` nên clone cho mỗi request rất rẻ.
#[derive(Clone)]
pub struct AppState {
    pub auth: Arc<AuthUseCases>,
    pub notes: Arc<NoteUseCases>,
    pub admin: Arc<AdminUseCases>,
    pub access_tokens: Arc<dyn AccessTokenService>,
    pub readiness: Arc<dyn ReadinessCheck>,
}

pub struct AuthUseCases {
    pub register: RegisterUseCase,
    pub verify_email: VerifyEmailUseCase,
    pub resend_verification: ResendVerificationUseCase,
    pub login: LoginUseCase,
    pub refresh_session: RefreshSessionUseCase,
    pub logout: LogoutUseCase,
    pub request_password_reset: RequestPasswordResetUseCase,
    pub reset_password: ResetPasswordUseCase,
    pub get_current_user: GetCurrentUserUseCase,
}

pub struct NoteUseCases {
    pub create: CreateNoteUseCase,
    pub list: ListNotesUseCase,
    pub get: GetNoteUseCase,
    pub update: UpdateNoteUseCase,
    pub delete: DeleteNoteUseCase,
}

pub struct AdminUseCases {
    pub list_users: ListUsersUseCase,
    pub change_role: ChangeRoleUseCase,
}
