use chrono::{DateTime, Utc};
use domain::ValidationError;
use uuid::Uuid;

/// Vị trí của phần tử cuối trang trước. Trang sau bắt đầu ngay sau vị trí này.
///
/// Có thêm `id` để thứ tự vẫn rõ ràng khi hai dòng được tạo cùng một thời điểm.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub struct Cursor {
    pub created_at: DateTime<Utc>,
    pub id: Uuid,
}

/// Yêu cầu một trang, đã kiểm tra `limit`.
#[derive(Debug, Clone, Copy)]
pub struct PageRequest {
    after: Option<Cursor>,
    limit: u32,
}

impl PageRequest {
    const DEFAULT_LIMIT: u32 = 20;
    const MAX_LIMIT: u32 = 100;

    pub fn new(after: Option<Cursor>, limit: Option<u32>) -> Result<Self, ValidationError> {
        let limit = limit.unwrap_or(Self::DEFAULT_LIMIT);
        if !(1..=Self::MAX_LIMIT).contains(&limit) {
            return Err(ValidationError::new("limit", "limit phải từ 1 đến 100"));
        }
        Ok(Self { after, limit })
    }

    pub fn after(&self) -> Option<Cursor> {
        self.after
    }

    /// Số dòng repository phải lấy: dư 1 để biết còn trang sau hay không,
    /// khỏi phải chạy thêm COUNT(*).
    pub fn fetch_limit(&self) -> u32 {
        self.limit + 1
    }
}

#[derive(Debug)]
pub struct Page<T> {
    pub items: Vec<T>,
    /// `None` nghĩa là đã tới trang cuối.
    pub next: Option<Cursor>,
}

impl<T> Page<T> {
    /// Nhận kết quả đã lấy theo `fetch_limit`, bỏ dòng dư và tính con trỏ trang sau.
    pub fn from_rows(
        mut rows: Vec<T>,
        request: &PageRequest,
        cursor_of: impl Fn(&T) -> Cursor,
    ) -> Self {
        let limit = request.limit as usize;
        let has_more = rows.len() > limit;
        rows.truncate(limit);
        let next = if has_more {
            rows.last().map(cursor_of)
        } else {
            None
        };
        Self { items: rows, next }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn cursor(n: &i64) -> Cursor {
        Cursor {
            created_at: DateTime::from_timestamp(*n, 0).unwrap(),
            id: Uuid::nil(),
        }
    }

    #[test]
    fn extra_row_means_there_is_a_next_page() {
        let request = PageRequest::new(None, Some(2)).unwrap();
        let page = Page::from_rows(vec![3, 2, 1], &request, cursor);
        assert_eq!(page.items, [3, 2]);
        assert_eq!(page.next, Some(cursor(&2)));
    }

    #[test]
    fn exactly_full_page_has_no_next() {
        let request = PageRequest::new(None, Some(2)).unwrap();
        let page = Page::from_rows(vec![2, 1], &request, cursor);
        assert_eq!(page.items, [2, 1]);
        assert_eq!(page.next, None);
    }

    #[test]
    fn limit_out_of_range_is_rejected() {
        assert!(PageRequest::new(None, Some(0)).is_err());
        assert!(PageRequest::new(None, Some(100)).is_ok());
        assert!(PageRequest::new(None, Some(101)).is_err());
    }
}
