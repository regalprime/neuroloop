use std::sync::Arc;

use chrono::TimeDelta;

use crate::{
    common::AppError,
    ports::{BoxError, Clock, EmailOutbox, EmailSender},
};

const BATCH_SIZE: u32 = 10;
const MAX_ATTEMPTS: u32 = 6;
/// Phải dài hơn thời gian gửi hết một lô, nếu không worker khác sẽ gửi trùng.
const LEASE: TimeDelta = TimeDelta::minutes(10);

#[derive(Debug, Default)]
pub struct SendReport {
    pub sent: u32,
    /// Lỗi của từng email hỏng, để worker ghi log.
    pub errors: Vec<BoxError>,
}

#[derive(Clone)]
pub struct SendPendingEmailsUseCase {
    pub outbox: Arc<dyn EmailOutbox>,
    pub sender: Arc<dyn EmailSender>,
    pub clock: Arc<dyn Clock>,
}

impl SendPendingEmailsUseCase {
    /// Gửi một lô email đến hạn. Hỏng thì hẹn lại, mỗi lần chờ lâu gấp đôi: 1, 2, 4, 8, 16 phút.
    ///
    /// Mỗi email được gửi ÍT NHẤT một lần: nếu worker chết ngay sau khi gửi mà chưa kịp
    /// đánh dấu thì email sẽ được gửi lại. Nhận hai thư vẫn tốt hơn không nhận được thư nào.
    pub async fn execute(&self) -> Result<SendReport, AppError> {
        let now = self.clock.now();
        let batch = self.outbox.claim(BATCH_SIZE, now, now + LEASE).await?;

        let mut report = SendReport::default();
        for queued in batch {
            match self.sender.send(&queued.email).await {
                Ok(()) => {
                    self.outbox.mark_sent(queued.id).await?;
                    report.sent += 1;
                }
                Err(error) => {
                    report.errors.push(error);
                    if queued.attempt >= MAX_ATTEMPTS {
                        self.outbox.give_up(queued.id, self.clock.now()).await?;
                    } else {
                        let delay = TimeDelta::minutes(1 << (queued.attempt - 1));
                        self.outbox
                            .retry_at(queued.id, self.clock.now() + delay)
                            .await?;
                    }
                }
            }
        }
        Ok(report)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_support::{FakeClock, FakeOutbox, FlakySender};

    #[tokio::test]
    async fn failed_email_waits_longer_each_time_then_gives_up() {
        let outbox = Arc::new(FakeOutbox::with_one_email());
        let clock = Arc::new(FakeClock::default());
        let send = SendPendingEmailsUseCase {
            outbox: outbox.clone(),
            sender: Arc::new(FlakySender { works: false }),
            clock: clock.clone(),
        };

        let mut waits = Vec::new();
        while let Some(due) = outbox.next_due() {
            clock.set(due);
            assert_eq!(send.execute().await.unwrap().errors.len(), 1);
            if let Some(next) = outbox.next_due() {
                waits.push((next - due).num_minutes());
            }
        }
        assert_eq!(waits, [1, 2, 4, 8, 16]);
        assert!(outbox.gave_up());
    }

    #[tokio::test]
    async fn sent_email_leaves_the_queue() {
        let outbox = Arc::new(FakeOutbox::with_one_email());
        let clock = Arc::new(FakeClock::default());
        clock.set(outbox.next_due().unwrap());
        let send = SendPendingEmailsUseCase {
            outbox: outbox.clone(),
            sender: Arc::new(FlakySender { works: true }),
            clock,
        };
        assert_eq!(send.execute().await.unwrap().sent, 1);
        assert_eq!(send.execute().await.unwrap().sent, 0);
        assert!(!outbox.gave_up());
    }
}
