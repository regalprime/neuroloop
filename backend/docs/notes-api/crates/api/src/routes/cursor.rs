//! Đổi con trỏ phân trang thành chữ để gửi cho app, và ngược lại.

use application::common::Cursor;
use chrono::DateTime;
use domain::ValidationError;

/// Ghép thời gian (micro giây, đúng độ chính xác của Postgres) với id.
pub fn encode_cursor(cursor: Cursor) -> String {
    format!("{}_{}", cursor.created_at.timestamp_micros(), cursor.id)
}

pub fn decode_cursor(raw: Option<&str>) -> Result<Option<Cursor>, ValidationError> {
    fn parse(raw: &str) -> Option<Cursor> {
        let (micros, id) = raw.split_once('_')?;
        Some(Cursor {
            created_at: DateTime::from_timestamp_micros(micros.parse().ok()?)?,
            id: id.parse().ok()?,
        })
    }
    raw.map(|raw| parse(raw).ok_or(ValidationError::new("cursor", "cursor không hợp lệ")))
        .transpose()
}

#[cfg(test)]
mod tests {
    use uuid::Uuid;

    use super::*;

    #[test]
    fn cursor_survives_round_trip() {
        let cursor = Cursor {
            created_at: DateTime::from_timestamp_micros(1_700_000_000_123_456).unwrap(),
            id: Uuid::new_v4(),
        };
        assert_eq!(
            decode_cursor(Some(&encode_cursor(cursor))),
            Ok(Some(cursor))
        );
        assert_eq!(decode_cursor(None), Ok(None));
    }

    #[test]
    fn broken_cursor_is_rejected() {
        for raw in ["", "abc", "123", "123_abc", "_"] {
            assert!(decode_cursor(Some(raw)).is_err(), "phải từ chối: {raw:?}");
        }
    }
}
