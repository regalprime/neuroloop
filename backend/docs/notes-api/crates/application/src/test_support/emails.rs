use std::sync::Mutex;

use async_trait::async_trait;
use chrono::{DateTime, Utc};
use domain::user::Email;
use uuid::Uuid;

use crate::ports::*;

/// Hàng đợi giả chứa tối đa một email.
pub struct FakeOutbox {
    queued: Mutex<Option<(QueuedEmail, DateTime<Utc>)>>,
    gave_up: Mutex<bool>,
}

impl FakeOutbox {
    pub fn with_one_email() -> Self {
        let queued = QueuedEmail {
            id: Uuid::new_v4(),
            email: OutgoingEmail {
                to: Email::parse("an@example.com").unwrap(),
                subject: "Chào".into(),
                body: "Nội dung".into(),
            },
            attempt: 0,
        };
        let due = DateTime::from_timestamp(1_700_000_000, 0).unwrap();
        Self {
            queued: Mutex::new(Some((queued, due))),
            gave_up: Mutex::new(false),
        }
    }

    pub fn next_due(&self) -> Option<DateTime<Utc>> {
        self.queued.lock().unwrap().as_ref().map(|(_, due)| *due)
    }

    pub fn gave_up(&self) -> bool {
        *self.gave_up.lock().unwrap()
    }
}

#[async_trait]
impl EmailOutbox for FakeOutbox {
    async fn enqueue(&self, _: OutgoingEmail) -> Result<(), RepositoryError> {
        unimplemented!()
    }

    async fn claim(
        &self,
        _: u32,
        now: DateTime<Utc>,
        lease_until: DateTime<Utc>,
    ) -> Result<Vec<QueuedEmail>, RepositoryError> {
        let mut slot = self.queued.lock().unwrap();
        Ok(match slot.as_mut() {
            Some((queued, due)) if *due <= now => {
                *due = lease_until;
                queued.attempt += 1;
                vec![queued.clone()]
            }
            _ => vec![],
        })
    }

    async fn mark_sent(&self, _: Uuid) -> Result<(), RepositoryError> {
        *self.queued.lock().unwrap() = None;
        Ok(())
    }

    async fn retry_at(&self, _: Uuid, at: DateTime<Utc>) -> Result<(), RepositoryError> {
        if let Some((_, due)) = self.queued.lock().unwrap().as_mut() {
            *due = at;
        }
        Ok(())
    }

    async fn give_up(&self, _: Uuid, _: DateTime<Utc>) -> Result<(), RepositoryError> {
        *self.queued.lock().unwrap() = None;
        *self.gave_up.lock().unwrap() = true;
        Ok(())
    }
}

pub struct FlakySender {
    pub works: bool,
}

#[async_trait]
impl EmailSender for FlakySender {
    async fn send(&self, _: &OutgoingEmail) -> Result<(), BoxError> {
        if self.works {
            Ok(())
        } else {
            Err("máy chủ mail không trả lời".into())
        }
    }
}
