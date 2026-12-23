//! Bài 04 - Option, Result và toán tử `?` (đọc trước: 05-option-result-loi.md)

#![allow(unused)] // làm xong bài thì xóa dòng này

#[derive(Debug, PartialEq, thiserror::Error)]
pub enum LoiCauHinh {
    #[error("thiếu biến {0}")]
    Thieu(&'static str),
    #[error("cổng không hợp lệ: {0}")]
    CongSai(String),
}

/// `None` -> Err(Thieu("PORT")). Không phải số u16 -> Err(CongSai(<chuỗi gốc>)).
pub fn doc_cong(gia_tri: Option<&str>) -> Result<u16, LoiCauHinh> {
    todo!()
}

/// Ghép thành "host:port". `host` là None thì dùng "127.0.0.1".
/// Gợi ý: gọi lại `doc_cong` và dùng `?`.
pub fn dia_chi(host: Option<&str>, port: Option<&str>) -> Result<String, LoiCauHinh> {
    todo!()
}
