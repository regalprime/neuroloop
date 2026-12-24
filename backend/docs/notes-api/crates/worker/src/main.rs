//! Tiến trình chạy nền: gửi email trong hàng đợi và dọn dữ liệu hết hạn.
//!
//! Tách khỏi `api` để máy chủ mail chậm không ảnh hưởng tới người dùng.
//! Chạy nhiều worker cùng lúc vẫn an toàn.

mod config;

use std::{process::ExitCode, sync::Arc, time::Duration};

use application::{
    emails::commands::SendPendingEmailsUseCase,
    ports::{BoxError, Clock, Housekeeping},
};
use config::Config;
use infrastructure::{
    email::SmtpEmailSender,
    postgres::{self, PgEmailOutbox, PgHousekeeping},
    runtime::{EnvReader, SystemClock, init_telemetry, shutdown_signal},
};
use tokio::time::{Instant, sleep};

const POLL_INTERVAL: Duration = Duration::from_secs(2);
const CLEANUP_INTERVAL: Duration = Duration::from_secs(60 * 60);

#[tokio::main]
async fn main() -> ExitCode {
    let env = EnvReader::from_process();
    init_telemetry();

    match run(&env).await {
        Ok(()) => ExitCode::SUCCESS,
        Err(error) => {
            tracing::error!("worker dừng vì lỗi: {error}");
            ExitCode::FAILURE
        }
    }
}

async fn run(env: &EnvReader) -> Result<(), BoxError> {
    let config = Config::load(env)?;
    let pool = postgres::connect(&config.database_url, 2).await?;
    postgres::migrate(&pool).await?;

    let send_emails = SendPendingEmailsUseCase {
        outbox: Arc::new(PgEmailOutbox::new(pool.clone())),
        sender: Arc::new(SmtpEmailSender::new(&config.smtp_url, &config.email_from)?),
        clock: Arc::new(SystemClock),
    };
    let housekeeping = PgHousekeeping::new(pool.clone());

    tracing::info!("worker đang chạy");
    let shutdown = shutdown_signal();
    tokio::pin!(shutdown);
    let mut next_cleanup = Instant::now();

    loop {
        if Instant::now() >= next_cleanup {
            clean_up(&housekeeping).await;
            next_cleanup = Instant::now() + CLEANUP_INTERVAL;
        }
        send_batch(&send_emails).await;

        // Chỉ dừng ở đây, giữa hai lô, nên không bao giờ bỏ dở một email.
        tokio::select! {
            () = &mut shutdown => break,
            () = sleep(POLL_INTERVAL) => {}
        }
    }
    pool.close().await;
    Ok(())
}

// Lỗi tạm thời (mất kết nối database...) chỉ ghi log rồi thử lại ở vòng sau, không làm chết worker.

async fn send_batch(send_emails: &SendPendingEmailsUseCase) {
    match send_emails.execute().await {
        Ok(report) => {
            if report.sent > 0 {
                tracing::info!(count = report.sent, "đã gửi email");
            }
            for error in report.errors {
                tracing::warn!(?error, "gửi email thất bại");
            }
        }
        Err(error) => tracing::error!(?error, "không đọc được hàng đợi email"),
    }
}

async fn clean_up(housekeeping: &PgHousekeeping) {
    match housekeeping.delete_expired(SystemClock.now()).await {
        Ok(count) => tracing::info!(count, "đã dọn dữ liệu hết hạn"),
        Err(error) => tracing::error!(?error, "dọn dữ liệu thất bại"),
    }
}
