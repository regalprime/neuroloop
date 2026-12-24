use axum::{Json, extract::State};
use domain::user::UserId;
use uuid::Uuid;

use super::dto::{ChangeRoleRequest, ListUsersParams, UserPageResponse, UserResponse};
use crate::{
    error::ApiError,
    extractors::{ApiJson, ApiPath, ApiQuery, CurrentUser},
    state::AppState,
};

pub async fn list_users(
    State(state): State<AppState>,
    CurrentUser(actor): CurrentUser,
    ApiQuery(params): ApiQuery<ListUsersParams>,
) -> Result<Json<UserPageResponse>, ApiError> {
    let page = state
        .admin
        .list_users
        .execute(actor, params.try_into()?)
        .await?;
    Ok(Json(page.into()))
}

pub async fn change_role(
    State(state): State<AppState>,
    CurrentUser(actor): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
    ApiJson(request): ApiJson<ChangeRoleRequest>,
) -> Result<Json<UserResponse>, ApiError> {
    let user = state
        .admin
        .change_role
        .execute(actor, UserId(id), &request.role)
        .await?;
    Ok(Json(user.into()))
}
