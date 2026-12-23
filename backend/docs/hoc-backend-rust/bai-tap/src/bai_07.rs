//! Bài 07 - Async và chia sẻ dữ liệu (đọc trước: 09-async-tokio.md)

#![allow(unused)] // làm xong bài thì xóa dòng này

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
    todo!()
}

/// Tạo `so_task` task bằng tokio::spawn, mỗi task cộng 1 vào cùng một bộ đếm.
/// Đợi tất cả xong rồi trả về giá trị cuối.
pub async fn dem_song_song(so_task: u32) -> u32 {
    todo!()
}
