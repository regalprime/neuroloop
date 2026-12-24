use application::ports::EmailOutbox;
use chrono::{TimeDelta, Utc};
use infrastructure::postgres::PgEmailOutbox;
use sqlx::PgPool;

use crate::helpers::{PASSWORD, TestApp};

/// Nhiều worker chạy cùng lúc không được nhận trùng email.
#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn workers_never_claim_the_same_email(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    for i in 0..6 {
        app.register(&format!("u{i}@example.com"), PASSWORD).await;
    }
    let outbox = PgEmailOutbox::new(pool);
    let now = Utc::now() + TimeDelta::seconds(1);
    let lease = now + TimeDelta::minutes(10);

    let (a, b) = tokio::join!(outbox.claim(4, now, lease), outbox.claim(4, now, lease));
    let mut ids: Vec<_> = a.unwrap().into_iter().chain(b.unwrap()).collect();
    ids.extend(outbox.claim(4, now, lease).await.unwrap());
    let mut ids: Vec<_> = ids.into_iter().map(|email| email.id).collect();
    ids.sort();
    ids.dedup();
    assert_eq!(ids.len(), 6);
    assert!(outbox.claim(10, now, lease).await.unwrap().is_empty());

    // Worker chết giữa chừng: hết hạn giữ thì email được nhận lại.
    let retried = outbox
        .claim(10, lease, lease + TimeDelta::minutes(10))
        .await
        .unwrap();
    assert_eq!(retried.len(), 6);
    assert!(retried.iter().all(|email| email.attempt == 2));

    outbox.mark_sent(retried[0].id).await.unwrap();
    outbox.give_up(retried[1].id, now).await.unwrap();
    let much_later = lease + TimeDelta::days(1);
    let rest = outbox.claim(10, much_later, much_later).await.unwrap();
    assert_eq!(rest.len(), 4);
}
