use chrono::{DateTime, Utc};

/// Đồng hồ. Là port để test tua được thời gian mà không phải chờ thật.
pub trait Clock: Send + Sync {
    fn now(&self) -> DateTime<Utc>;
}
