use async_trait::async_trait;
use domain::{
    note::{Note, NoteBody, NoteId, NoteTitle},
    user::UserId,
};

use super::RepositoryError;
use crate::common::PageRequest;

/// Mọi hàm đều bắt buộc có chủ sở hữu, nên không thể vô tình đụng vào ghi chú của người khác.
#[async_trait]
pub trait NoteRepository: Send + Sync {
    async fn create(&self, note: NewNote) -> Result<Note, RepositoryError>;

    /// Mới nhất trước, tối đa `filter.page.fetch_limit()` dòng.
    async fn list(&self, filter: NoteFilter) -> Result<Vec<Note>, RepositoryError>;

    async fn find(&self, owner_id: UserId, id: NoteId) -> Result<Option<Note>, RepositoryError>;

    async fn update(
        &self,
        owner_id: UserId,
        id: NoteId,
        changes: NoteChanges,
    ) -> Result<Option<Note>, RepositoryError>;

    /// `true` nếu đã xóa.
    async fn delete(&self, owner_id: UserId, id: NoteId) -> Result<bool, RepositoryError>;
}

/// Chưa có `id` và thời gian vì database sẽ sinh ra.
#[derive(Debug, Clone)]
pub struct NewNote {
    pub owner_id: UserId,
    pub title: NoteTitle,
    pub body: NoteBody,
}

/// `None` nghĩa là giữ nguyên field đó.
#[derive(Debug, Clone)]
pub struct NoteChanges {
    pub title: Option<NoteTitle>,
    pub body: Option<NoteBody>,
}

impl NoteChanges {
    pub fn is_empty(&self) -> bool {
        self.title.is_none() && self.body.is_none()
    }
}

#[derive(Debug, Clone)]
pub struct NoteFilter {
    pub owner_id: UserId,
    pub search: Option<String>,
    pub page: PageRequest,
}
