use std::time::Duration;

use application::ports::{BoxError, EmailSender, OutgoingEmail};
use async_trait::async_trait;
use lettre::{
    AsyncSmtpTransport, AsyncTransport, Message, Tokio1Executor,
    message::{Mailbox, header::ContentType},
};

/// Gửi qua SMTP. Hầu hết dịch vụ mail (SES, SendGrid, Mailgun...) đều hỗ trợ.
pub struct SmtpEmailSender {
    transport: AsyncSmtpTransport<Tokio1Executor>,
    from: Mailbox,
}

impl SmtpEmailSender {
    /// `url` dạng `smtp://localhost:1025` (dev) hoặc `smtps://user:pass@smtp.example.com:465`.
    pub fn new(url: &str, from: &str) -> Result<Self, BoxError> {
        Ok(Self {
            transport: AsyncSmtpTransport::<Tokio1Executor>::from_url(url)?
                .timeout(Some(Duration::from_secs(20)))
                .build(),
            from: from.parse()?,
        })
    }
}

#[async_trait]
impl EmailSender for SmtpEmailSender {
    async fn send(&self, email: &OutgoingEmail) -> Result<(), BoxError> {
        let message = Message::builder()
            .from(self.from.clone())
            .to(email.to.as_str().parse()?)
            .subject(&email.subject)
            .header(ContentType::TEXT_PLAIN)
            .body(email.body.clone())?;
        self.transport.send(message).await?;
        Ok(())
    }
}
