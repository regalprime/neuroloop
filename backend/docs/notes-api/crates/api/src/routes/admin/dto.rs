use application::{admin::queries::ListUsersInput, common::Page};
use chrono::{DateTime, Utc};
use domain::{ValidationError, user::User};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

use crate::routes::cursor::{decode_cursor, encode_cursor};

#[derive(Deserialize)]
pub struct ListUsersParams {
    cursor: Option<String>,
    limit: Option<u32>,
}

impl TryFrom<ListUsersParams> for ListUsersInput {
    type Error = ValidationError;

    fn try_from(params: ListUsersParams) -> Result<Self, Self::Error> {
        Ok(Self {
            after: decode_cursor(params.cursor.as_deref())?,
            limit: params.limit,
        })
    }
}

#[derive(Deserialize)]
pub struct ChangeRoleRequest {
    pub role: String,
}

#[derive(Serialize)]
pub struct UserResponse {
    id: Uuid,
    email: String,
    role: &'static str,
    email_verified: bool,
    created_at: DateTime<Utc>,
}

impl From<User> for UserResponse {
    fn from(user: User) -> Self {
        Self {
            id: user.id.0,
            email: user.email.as_str().to_owned(),
            role: user.role.as_str(),
            email_verified: user.is_verified(),
            created_at: user.created_at,
        }
    }
}

#[derive(Serialize)]
pub struct UserPageResponse {
    items: Vec<UserResponse>,
    next_cursor: Option<String>,
}

impl From<Page<User>> for UserPageResponse {
    fn from(page: Page<User>) -> Self {
        Self {
            items: page.items.into_iter().map(UserResponse::from).collect(),
            next_cursor: page.next.map(encode_cursor),
        }
    }
}
