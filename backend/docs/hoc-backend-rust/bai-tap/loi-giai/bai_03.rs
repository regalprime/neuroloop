//! Bài 03 - Struct, enum, match (đọc trước: 04-struct-enum-match.md)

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
        Self {
            ten: ten.to_string(),
            trang_thai: TrangThai::ChuaLam,
        }
    }

    /// Cập nhật tiến độ: 0 -> ChuaLam, 1..=99 -> DangLam, từ 100 trở lên -> Xong.
    pub fn cap_nhat(&mut self, phan_tram: u8) {
        self.trang_thai = match phan_tram {
            0 => TrangThai::ChuaLam,
            1..=99 => TrangThai::DangLam { phan_tram },
            _ => TrangThai::Xong,
        };
    }

    /// "Chưa làm" / "Đang làm 40%" / "Xong"
    pub fn mo_ta(&self) -> String {
        match &self.trang_thai {
            TrangThai::ChuaLam => "Chưa làm".to_string(),
            TrangThai::DangLam { phan_tram } => format!("Đang làm {phan_tram}%"),
            TrangThai::Xong => "Xong".to_string(),
        }
    }
}
