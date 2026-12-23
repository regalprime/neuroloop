//! cargo run --example v09_async

use std::{
    sync::Arc,
    time::{Duration, Instant},
};

use tokio::{sync::Mutex, time::sleep};

async fn goi_api(ten: &str, ms: u64) -> String {
    sleep(Duration::from_millis(ms)).await;
    format!("{ten} xong")
}

#[tokio::main]
async fn main() {
    // Lần lượt: 200 + 200 ms
    let t = Instant::now();
    goi_api("a", 200).await;
    goi_api("b", 200).await;
    println!("lần lượt:  ~{}ms", t.elapsed().as_millis());

    // Cùng lúc ~ Future.wait
    let t = Instant::now();
    let (a, b) = tokio::join!(goi_api("a", 200), goi_api("b", 200));
    println!("cùng lúc:  ~{}ms ({a}, {b})", t.elapsed().as_millis());

    // Future của Rust "lười": không await thì không chạy
    let luoi = goi_api("lười", 0);
    println!("chưa có gì xảy ra...");
    println!("{}", luoi.await);

    // Chia sẻ dữ liệu giữa nhiều task
    let ds = Arc::new(Mutex::new(Vec::new()));
    let mut tasks = Vec::new();
    for i in 0..3 {
        let ds = Arc::clone(&ds);
        tasks.push(tokio::spawn(async move {
            ds.lock().await.push(i);
        }));
    }
    for t in tasks {
        t.await.unwrap();
    }
    println!("số phần tử: {}", ds.lock().await.len());

    // Giới hạn thời gian chờ
    match tokio::time::timeout(Duration::from_millis(50), goi_api("chậm", 500)).await {
        Ok(kq) => println!("{kq}"),
        Err(_) => println!("quá 50ms, bỏ cuộc"),
    }
}
