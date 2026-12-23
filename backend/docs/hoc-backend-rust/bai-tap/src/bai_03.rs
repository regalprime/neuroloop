//! Bài 03 - Struct, enum, match (đọc trước: 04-struct-enum-match.md)

#![allow(unused)] // làm xong bài thì xóa dòng này

#[derive(Debug, Clone, PartialEq)]
pub enum TrangThai {
    ChuaLam,
    DangLam { phan_tram: u8 },
    Xong,
}

#[derive(Debug, Clone, PartialEq)]
pub struct CongViec {
    pub ten: String,
    pub trang_thai: TrangThai,
}

impl CongViec {
    /// Việc mới tạo luôn ở trạng thái `ChuaLam`.
    pub fn new(ten: &str) -> Self {
        todo!()
    }

    /// Cập nhật tiến độ: 0 -> ChuaLam, 1..=99 -> DangLam, từ 100 trở lên -> Xong.
    pub fn cap_nhat(&mut self, phan_tram: u8) {
        todo!()
    }

    /// "Chưa làm" / "Đang làm 40%" / "Xong"
    pub fn mo_ta(&self) -> String {
        todo!()
    }
}
