//! Bài 07 - Async và chia sẻ dữ liệu (đọc trước: 09-async-tokio.md)

use std::{
    sync::{Arc, Mutex},
    time::Duration,
};

/// Giả lập gọi database mất 100ms.
pub async fn tai_ten(id: u32) -> String {
    tokio::time::sleep(Duration::from_millis(100)).await;
    format!("user-{id}")
}

/// Tải hai tên CÙNG LÚC (tổng thời gian khoảng 100ms, không phải 200ms).
pub async fn tai_hai_ten(a: u32, b: u32) -> (String, String) {
    tokio::join!(tai_ten(a), tai_ten(b))
}

/// Tạo `so_task` task bằng tokio::spawn, mỗi task cộng 1 vào cùng một bộ đếm.
/// Đợi tất cả xong rồi trả về giá trị cuối.
pub async fn dem_song_song(so_task: u32) -> u32 {
    let dem = Arc::new(Mutex::new(0));
    let mut tasks = Vec::new();
    for _ in 0..so_task {
        let dem = Arc::clone(&dem);
        tasks.push(tokio::spawn(async move {
            *dem.lock().unwrap() += 1;
        }));
    }
    for t in tasks {
        t.await.unwrap();
    }
    *dem.lock().unwrap()
}
