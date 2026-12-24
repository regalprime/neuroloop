use axum::{Json, extract::State, http::StatusCode};

use super::dto::{
    EmailRequest, EmailTokenRequest, LoginRequest, MeResponse, RefreshTokenRequest,
    RegisterRequest, ResetPasswordRequest, TokenResponse,
};
use crate::{
    error::ApiError,
    extractors::{ApiJson, CurrentUser},
    state::AppState,
};

/// 202: đã nhận yêu cầu, kết quả sẽ tới qua email.
pub async fn register(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<RegisterRequest>,
) -> Result<StatusCode, ApiError> {
    state.auth.register.execute(request.into()).await?;
    Ok(StatusCode::ACCEPTED)
}

pub async fn verify_email(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<EmailTokenRequest>,
) -> Result<StatusCode, ApiError> {
    state.auth.verify_email.execute(&request.token).await?;
    Ok(StatusCode::NO_CONTENT)
}

pub async fn resend_verification(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<EmailRequest>,
) -> Result<StatusCode, ApiError> {
    state
        .auth
        .resend_verification
        .execute(&request.email)
        .await?;
    Ok(StatusCode::ACCEPTED)
}

pub async fn login(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<LoginRequest>,
) -> Result<Json<TokenResponse>, ApiError> {
    let tokens = state.auth.login.execute(request.into()).await?;
    Ok(Json(tokens.into()))
}

pub async fn refresh(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<RefreshTokenRequest>,
) -> Result<Json<TokenResponse>, ApiError> {
    let tokens = state
        .auth
        .refresh_session
        .execute(&request.refresh_token)
        .await?;
    Ok(Json(tokens.into()))
}

pub async fn logout(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<RefreshTokenRequest>,
) -> Result<StatusCode, ApiError> {
    state.auth.logout.execute(&request.refresh_token).await?;
    Ok(StatusCode::NO_CONTENT)
}

pub async fn forgot_password(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<EmailRequest>,
) -> Result<StatusCode, ApiError> {
    state
        .auth
        .request_password_reset
        .execute(&request.email)
        .await?;
    Ok(StatusCode::ACCEPTED)
}

pub async fn reset_password(
    State(state): State<AppState>,
    ApiJson(request): ApiJson<ResetPasswordRequest>,
) -> Result<StatusCode, ApiError> {
    state.auth.reset_password.execute(request.into()).await?;
    Ok(StatusCode::NO_CONTENT)
}

pub async fn me(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
) -> Result<Json<MeResponse>, ApiError> {
    let user = state.auth.get_current_user.execute(user_id).await?;
    Ok(Json(user.into()))
}
