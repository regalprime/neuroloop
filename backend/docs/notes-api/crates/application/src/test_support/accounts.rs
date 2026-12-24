use std::{
    collections::HashMap,
    sync::{
        Mutex,
        atomic::{AtomicUsize, Ordering},
    },
};

use async_trait::async_trait;
use chrono::{DateTime, TimeDelta, Utc};
use domain::user::{Email, Password, PasswordHash, Role, User, UserId};
use uuid::Uuid;

use crate::{common::PageRequest, ports::*};

pub fn new_user() -> UserId {
    UserId(Uuid::new_v4())
}

pub struct FakeClock(Mutex<DateTime<Utc>>);

impl Default for FakeClock {
    fn default() -> Self {
        Self(Mutex::new(
            DateTime::from_timestamp(1_700_000_000, 0).unwrap(),
        ))
    }
}

impl FakeClock {
    pub fn advance(&self, by: TimeDelta) {
        *self.0.lock().unwrap() += by;
    }

    pub fn set(&self, now: DateTime<Utc>) {
        *self.0.lock().unwrap() = now;
    }
}

impl Clock for FakeClock {
    fn now(&self) -> DateTime<Utc> {
        *self.0.lock().unwrap()
    }
}

fn fake_hash(password: &str) -> PasswordHash {
    PasswordHash(format!("hash:{password}"))
}

/// Đếm số lần được gọi, để kiểm tra use case có làm đủ việc không.
#[derive(Default)]
pub struct FakePasswordHasher {
    calls: AtomicUsize,
}

impl FakePasswordHasher {
    pub fn calls(&self) -> usize {
        self.calls.load(Ordering::Relaxed)
    }
}

#[async_trait]
impl PasswordHasher for FakePasswordHasher {
    async fn hash(&self, password: Password) -> Result<PasswordHash, BoxError> {
        self.calls.fetch_add(1, Ordering::Relaxed);
        Ok(fake_hash(password.expose()))
    }

    async fn verify(&self, password: Password, hash: PasswordHash) -> Result<bool, BoxError> {
        self.calls.fetch_add(1, Ordering::Relaxed);
        Ok(fake_hash(password.expose()).0 == hash.0)
    }
}

pub struct FakeAccessTokens;

impl AccessTokenService for FakeAccessTokens {
    fn issue(&self, user_id: UserId) -> Result<AccessToken, BoxError> {
        Ok(AccessToken {
            value: user_id.0.to_string(),
            expires_in_secs: 60,
        })
    }

    fn verify(&self, token: &str) -> Option<UserId> {
        token.parse().ok().map(UserId)
    }
}

pub struct FakeSecrets;

impl SecretService for FakeSecrets {
    fn generate(&self) -> Result<Secret, BoxError> {
        let raw = Uuid::new_v4().to_string();
        let hash = self.hash(&raw);
        Ok(Secret { raw, hash })
    }

    fn hash(&self, raw: &str) -> SecretHash {
        let mut hash = [0; 32];
        for (slot, byte) in hash.iter_mut().zip(raw.bytes()) {
            *slot = byte;
        }
        SecretHash(hash)
    }
}

pub struct FakeSessions;

#[async_trait]
impl SessionRepository for FakeSessions {
    async fn create(&self, _: UserId, _: StoredSecret) -> Result<(), RepositoryError> {
        Ok(())
    }

    // Việc đổi token nằm gần hết trong SQL, nên được test với Postgres thật ở crate `api`.
    async fn rotate(
        &self,
        _: SecretHash,
        _: StoredSecret,
        _: TimeDelta,
        _: DateTime<Utc>,
    ) -> Result<RefreshOutcome, RepositoryError> {
        unimplemented!()
    }

    async fn revoke(&self, _: SecretHash) -> Result<(), RepositoryError> {
        unimplemented!()
    }
}

#[derive(Default)]
pub struct FakeRateLimiter(Mutex<HashMap<String, (u32, DateTime<Utc>)>>);

#[async_trait]
impl RateLimiter for FakeRateLimiter {
    async fn hit(
        &self,
        key: &str,
        limit: RateLimit,
        now: DateTime<Utc>,
    ) -> Result<RateDecision, RepositoryError> {
        let mut counters = self.0.lock().unwrap();
        let (count, until) = counters
            .entry(key.to_owned())
            .or_insert((0, now + limit.window));
        if *until <= now {
            (*count, *until) = (0, now + limit.window);
        }
        *count += 1;
        Ok(if *count > limit.max {
            RateDecision::Blocked { until: *until }
        } else {
            RateDecision::Allowed
        })
    }

    async fn clear(&self, key: &str) -> Result<(), RepositoryError> {
        self.0.lock().unwrap().remove(key);
        Ok(())
    }
}

#[derive(Default)]
pub struct FakeUserRepository {
    users: Mutex<Vec<User>>,
}

impl FakeUserRepository {
    pub fn add(&self, email: &str, password: &str, verified: bool) -> UserId {
        let now = DateTime::from_timestamp(1_700_000_000, 0).unwrap();
        let id = new_user();
        self.users.lock().unwrap().push(User {
            id,
            email: Email::parse(email).unwrap(),
            password_hash: fake_hash(password),
            role: Role::User,
            email_verified_at: verified.then_some(now),
            created_at: now,
        });
        id
    }
}

#[async_trait]
impl UserRepository for FakeUserRepository {
    async fn find_by_id(&self, id: UserId) -> Result<Option<User>, RepositoryError> {
        let users = self.users.lock().unwrap();
        Ok(users.iter().find(|u| u.id == id).cloned())
    }

    async fn find_by_email(&self, email: &Email) -> Result<Option<User>, RepositoryError> {
        let users = self.users.lock().unwrap();
        Ok(users.iter().find(|u| &u.email == email).cloned())
    }

    async fn set_role(&self, id: UserId, role: Role) -> Result<Option<User>, RepositoryError> {
        let mut users = self.users.lock().unwrap();
        Ok(users.iter_mut().find(|u| u.id == id).map(|user| {
            user.role = role;
            user.clone()
        }))
    }

    // Các hàm dưới ghi nhiều bảng trong một transaction: test với Postgres thật ở crate `api`.
    async fn list(&self, _: PageRequest) -> Result<Vec<User>, RepositoryError> {
        unimplemented!()
    }

    async fn register(
        &self,
        _: Email,
        _: PasswordHash,
        _: NewEmailToken,
    ) -> Result<RegisterOutcome, RepositoryError> {
        unimplemented!()
    }

    async fn replace_email_token(
        &self,
        _: UserId,
        _: NewEmailToken,
    ) -> Result<(), RepositoryError> {
        unimplemented!()
    }

    async fn verify_email(&self, _: SecretHash, _: DateTime<Utc>) -> Result<bool, RepositoryError> {
        unimplemented!()
    }

    async fn reset_password(
        &self,
        _: SecretHash,
        _: PasswordHash,
        _: DateTime<Utc>,
    ) -> Result<Option<Email>, RepositoryError> {
        unimplemented!()
    }
}
