use std::time::{Duration, Instant};

use hoc_rust::bai_07::*;

#[tokio::test]
async fn tai_cung_luc() {
    let bat_dau = Instant::now();
    let (a, b) = tai_hai_ten(1, 2).await;
    assert_eq!((a.as_str(), b.as_str()), ("user-1", "user-2"));
    assert!(
        bat_dau.elapsed() < Duration::from_millis(180),
        "mất hơn 180ms: có vẻ bạn đang await lần lượt"
    );
}

#[tokio::test]
async fn dem_du() {
    assert_eq!(dem_song_song(50).await, 50);
}
