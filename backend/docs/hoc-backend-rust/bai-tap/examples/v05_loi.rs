//! cargo run --example v05_loi

#[derive(Debug, thiserror::Error)]
enum LoiTuoi {
    #[error("tuổi không phải là số")]
    KhongPhaiSo(#[from] std::num::ParseIntError),
    #[error("tuổi {0} nằm ngoài khoảng 1-120")]
    NgoaiKhoang(u32),
}

fn doc_tuoi(s: &str) -> Result<u32, LoiTuoi> {
    // `?`: nếu Err thì return ngay, và tự đổi ParseIntError -> LoiTuoi nhờ #[from]
    let tuoi: u32 = s.trim().parse()?;
    if !(1..=120).contains(&tuoi) {
        return Err(LoiTuoi::NgoaiKhoang(tuoi));
    }
    Ok(tuoi)
}

fn tim_email(id: u32) -> Option<&'static str> {
    match id {
        1 => Some("an@example.com"),
        _ => None,
    }
}

fn main() {
    for dau_vao in ["25", "abc", "999"] {
        match doc_tuoi(dau_vao) {
            Ok(t) => println!("{dau_vao:>4} -> hợp lệ: {t}"),
            Err(e) => println!("{dau_vao:>4} -> lỗi: {e}"),
        }
    }

    // Các cách xử lý Option hay gặp
    println!("{}", tim_email(2).unwrap_or("(không có)")); // giống ??
    println!("{:?}", tim_email(1).map(|e| e.len())); // giống ?.length
    println!("{:?}", tim_email(2).ok_or("không tìm thấy")); // Option -> Result
}
