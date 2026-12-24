//! Các con số về bảo mật, gom một chỗ để dễ xem và dễ chỉnh.

use chrono::{DateTime, TimeDelta, Utc};
use domain::user::Email;

use crate::{
    common::AppError,
    ports::{RateDecision, RateLimit, RateLimiter},
};

/// Không mở app trong 30 ngày thì phải đăng nhập lại.
pub const REFRESH_TOKEN_TTL: TimeDelta = TimeDelta::days(30);
pub const REFRESH_REUSE_GRACE: TimeDelta = TimeDelta::seconds(30);
pub const VERIFY_EMAIL_TTL: TimeDelta = TimeDelta::hours(24);
pub const RESET_PASSWORD_TTL: TimeDelta = TimeDelta::minutes(30);

const LOGIN: RateLimit = RateLimit {
    max: 5,
    window: TimeDelta::minutes(15),
};
/// Chặn việc dùng API để dội thư vào hộp mail của người khác.
const EMAIL: RateLimit = RateLimit {
    max: 5,
    window: TimeDelta::hours(1),
};

pub fn login_key(email: &Email) -> String {
    format!("login:{}", email.as_str())
}

/// Giới hạn theo email, kể cả email chưa đăng ký, để không lộ email nào có tài khoản.
pub async fn check_login(
    limiter: &dyn RateLimiter,
    email: &Email,
    now: DateTime<Utc>,
) -> Result<(), AppError> {
    check(limiter, &login_key(email), LOGIN, now).await
}

pub async fn check_email(
    limiter: &dyn RateLimiter,
    email: &Email,
    now: DateTime<Utc>,
) -> Result<(), AppError> {
    check(limiter, &format!("email:{}", email.as_str()), EMAIL, now).await
}

async fn check(
    limiter: &dyn RateLimiter,
    key: &str,
    limit: RateLimit,
    now: DateTime<Utc>,
) -> Result<(), AppError> {
    match limiter.hit(key, limit, now).await? {
        RateDecision::Allowed => Ok(()),
        RateDecision::Blocked { until } => Err(AppError::TooManyRequests {
            retry_after: until - now,
        }),
    }
}
