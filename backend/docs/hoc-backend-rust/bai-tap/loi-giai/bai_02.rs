//! Bài 02 - Ownership và borrowing (đọc trước: 03-ownership-borrowing.md)

/// Chỉ ĐỌC chuỗi: đếm số ký tự (không phải số byte!). "Chào" -> 4.
pub fn dem_ky_tu(s: &str) -> usize {
    s.chars().count()
}

/// SỬA chuỗi của người gọi: thêm " (xong)" vào cuối.
pub fn danh_dau_xong(s: &mut String) {
    s.push_str(" (xong)");
}

/// Trả về từ đầu tiên, KHÔNG tạo String mới. "hoc rust" -> "hoc", "" -> "".
pub fn tu_dau_tien(s: &str) -> &str {
    s.split_whitespace().next().unwrap_or("")
}

/// NHẬN quyền sở hữu Vec, thêm `moi` vào cuối rồi trả Vec lại.
pub fn them_tieu_de(mut ds: Vec<String>, moi: &str) -> Vec<String> {
    ds.push(moi.to_string());
    ds
}
