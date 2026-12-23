//! Bài 05 - Collection, closure, iterator (đọc trước: 06-collection-iterator.md)

use std::collections::HashMap;

#[derive(Debug, Clone, PartialEq)]
pub struct GhiChu {
    pub tieu_de: String,
    pub so_tu: u32,
    pub da_ghim: bool,
}

/// Tiêu đề của các ghi chú đã ghim, giữ nguyên thứ tự.
pub fn tieu_de_da_ghim(ds: &[GhiChu]) -> Vec<String> {
    ds.iter()
        .filter(|g| g.da_ghim)
        .map(|g| g.tieu_de.clone())
        .collect()
}

/// Tổng số từ của mọi ghi chú.
pub fn tong_so_tu(ds: &[GhiChu]) -> u32 {
    ds.iter().map(|g| g.so_tu).sum()
}

/// Đếm mỗi từ xuất hiện mấy lần, không phân biệt hoa thường.
pub fn dem_tu(van_ban: &str) -> HashMap<String, usize> {
    let mut dem = HashMap::new();
    for tu in van_ban.split_whitespace() {
        *dem.entry(tu.to_lowercase()).or_insert(0) += 1;
    }
    dem
}
