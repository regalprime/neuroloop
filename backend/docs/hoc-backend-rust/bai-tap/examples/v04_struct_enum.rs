//! cargo run --example v04_struct_enum

#[derive(Debug, Clone, PartialEq)]
struct GhiChu {
    id: u32,
    tieu_de: String,
    noi_dung: Option<String>,
}

impl GhiChu {
    // Hàm gắn với kiểu (không có self) ~ constructor / static method
    fn new(id: u32, tieu_de: impl Into<String>) -> Self {
        Self {
            id,
            tieu_de: tieu_de.into(),
            noi_dung: None,
        }
    }

    fn tom_tat(&self) -> String {
        format!("#{} {}", self.id, self.tieu_de)
    }

    fn doi_ten(&mut self, moi: &str) {
        self.tieu_de = moi.to_string();
    }
}

// Mỗi nhánh có thể mang dữ liệu riêng ~ sealed class của Dart 3
#[derive(Debug)]
enum SuKien {
    Tao(GhiChu),
    DoiTen { id: u32, ten_moi: String },
    Xoa(u32),
}

fn mo_ta(sk: &SuKien) -> String {
    match sk {
        SuKien::Tao(g) => format!("tạo {}", g.tom_tat()),
        SuKien::DoiTen { id, ten_moi } => format!("đổi tên #{id} thành {ten_moi}"),
        SuKien::Xoa(id) if *id == 0 => "xóa tất cả".to_string(),
        SuKien::Xoa(id) => format!("xóa #{id}"),
    }
}

fn main() {
    let mut g = GhiChu::new(1, "Học Rust");
    g.doi_ten("Học Rust mỗi ngày");
    println!("{g:?}");

    // Giống copyWith của Dart
    let g2 = GhiChu { id: 2, ..g.clone() };
    println!("{} | bằng nhau? {}", g2.tom_tat(), g == g2);

    for sk in [
        SuKien::Tao(g),
        SuKien::DoiTen {
            id: 2,
            ten_moi: "Mới".into(),
        },
        SuKien::Xoa(2),
        SuKien::Xoa(0),
    ] {
        println!("{}", mo_ta(&sk));
    }

    // Chỉ quan tâm một nhánh: `if let` và `let ... else`
    if let Some(nd) = &g2.noi_dung {
        println!("nội dung: {nd}");
    }
    let Some(nd) = g2.noi_dung else {
        println!("không có nội dung, dừng sớm");
        return;
    };
    println!("{nd}");
}
