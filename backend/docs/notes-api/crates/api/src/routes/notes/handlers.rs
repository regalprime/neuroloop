//! Handler chỉ làm ba việc: lấy dữ liệu ra, gọi use case, gói kết quả lại.

use axum::{
    Json,
    extract::State,
    http::{HeaderName, StatusCode, header::LOCATION},
};
use domain::note::NoteId;
use uuid::Uuid;

use super::dto::{
    CreateNoteRequest, ListNotesParams, NotePageResponse, NoteResponse, UpdateNoteRequest,
};
use crate::{
    error::ApiError,
    extractors::{ApiJson, ApiPath, ApiQuery, CurrentUser},
    state::AppState,
};

pub async fn create(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiJson(request): ApiJson<CreateNoteRequest>,
) -> Result<(StatusCode, [(HeaderName, String); 1], Json<NoteResponse>), ApiError> {
    let note = state.notes.create.execute(user_id, request.into()).await?;
    let location = format!("/api/v1/notes/{}", note.id.0);
    Ok((
        StatusCode::CREATED,
        [(LOCATION, location)],
        Json(note.into()),
    ))
}

pub async fn list(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiQuery(params): ApiQuery<ListNotesParams>,
) -> Result<Json<NotePageResponse>, ApiError> {
    let page = state
        .notes
        .list
        .execute(user_id, params.try_into()?)
        .await?;
    Ok(Json(page.into()))
}

pub async fn get_one(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
) -> Result<Json<NoteResponse>, ApiError> {
    let note = state.notes.get.execute(user_id, NoteId(id)).await?;
    Ok(Json(note.into()))
}

pub async fn update(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
    ApiJson(request): ApiJson<UpdateNoteRequest>,
) -> Result<Json<NoteResponse>, ApiError> {
    let note = state
        .notes
        .update
        .execute(user_id, NoteId(id), request.into())
        .await?;
    Ok(Json(note.into()))
}

pub async fn delete(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
) -> Result<StatusCode, ApiError> {
    state.notes.delete.execute(user_id, NoteId(id)).await?;
    Ok(StatusCode::NO_CONTENT)
}
