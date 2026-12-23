use axum::{Json, extract::State, http::StatusCode};

use super::dto::{CredentialsRequest, TokenResponse, UserResponse};
use crate::http::{
    AppState,
    error::ApiError,
    extract::{ApiJson, CurrentUser},
};

pub async fn register(
    State(state): State<AppState>,
    ApiJson(body): ApiJson<CredentialsRequest>,
) -> Result<(StatusCode, Json<UserResponse>), ApiError> {
    let user = state.auth.register(&body.email, body.password).await?;
    Ok((StatusCode::CREATED, Json(user.into())))
}

pub async fn login(
    State(state): State<AppState>,
    ApiJson(body): ApiJson<CredentialsRequest>,
) -> Result<Json<TokenResponse>, ApiError> {
    let token = state.auth.login(&body.email, body.password).await?;
    Ok(Json(token.into()))
}

pub async fn me(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
) -> Result<Json<UserResponse>, ApiError> {
    Ok(Json(state.auth.current_user(user_id).await?.into()))
}
