//! Handler chỉ làm ba việc: lấy dữ liệu ra, gọi service, gói kết quả lại.

use axum::{
    Json,
    extract::State,
    http::{HeaderName, StatusCode, header::LOCATION},
};
use uuid::Uuid;

use super::dto::{
    CreateNoteRequest, ListNotesParams, NotePageResponse, NoteResponse, UpdateNoteRequest,
};
use crate::{
    application::{error::AppError, note_service::ListNotes},
    domain::note::NoteId,
    http::{
        AppState,
        error::ApiError,
        extract::{ApiJson, ApiPath, ApiQuery, CurrentUser},
    },
};

pub async fn create(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiJson(body): ApiJson<CreateNoteRequest>,
) -> Result<(StatusCode, [(HeaderName, String); 1], Json<NoteResponse>), ApiError> {
    let note = state.notes.create(user_id, body.into()).await?;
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
    let input = ListNotes::try_from(params).map_err(AppError::from)?;
    Ok(Json(state.notes.list(user_id, input).await?.into()))
}

pub async fn get_one(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
) -> Result<Json<NoteResponse>, ApiError> {
    Ok(Json(state.notes.get(user_id, NoteId(id)).await?.into()))
}

pub async fn update(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
    ApiJson(body): ApiJson<UpdateNoteRequest>,
) -> Result<Json<NoteResponse>, ApiError> {
    let note = state.notes.update(user_id, NoteId(id), body.into()).await?;
    Ok(Json(note.into()))
}

pub async fn delete(
    State(state): State<AppState>,
    CurrentUser(user_id): CurrentUser,
    ApiPath(id): ApiPath<Uuid>,
) -> Result<StatusCode, ApiError> {
    state.notes.delete(user_id, NoteId(id)).await?;
    Ok(StatusCode::NO_CONTENT)
}
