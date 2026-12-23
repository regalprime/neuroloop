//! Bài 05 - Collection, closure, iterator (đọc trước: 06-collection-iterator.md)

#![allow(unused)] // làm xong bài thì xóa dòng này

use std::collections::HashMap;

#[derive(Debug, Clone, PartialEq)]
pub struct GhiChu {
    pub tieu_de: String,
    pub so_tu: u32,
    pub da_ghim: bool,
}

/// Tiêu đề của các ghi chú đã ghim, giữ nguyên thứ tự.
pub fn tieu_de_da_ghim(ds: &[GhiChu]) -> Vec<String> {
    todo!()
}

/// Tổng số từ của mọi ghi chú.
pub fn tong_so_tu(ds: &[GhiChu]) -> u32 {
    todo!()
}

/// Đếm mỗi từ xuất hiện mấy lần, không phân biệt hoa thường.
pub fn dem_tu(van_ban: &str) -> HashMap<String, usize> {
    todo!()
}
