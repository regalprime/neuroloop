use hoc_rust::bai_02::*;

#[test]
fn dem_ky_tu_khong_phai_byte() {
    assert_eq!(dem_ky_tu("Chào"), 4);
    assert_eq!(dem_ky_tu(""), 0);
}

#[test]
fn sua_chuoi_cua_nguoi_goi() {
    let mut s = String::from("Học Rust");
    danh_dau_xong(&mut s);
    assert_eq!(s, "Học Rust (xong)");
}

#[test]
fn lay_tu_dau_tien() {
    assert_eq!(tu_dau_tien("hoc rust moi ngay"), "hoc");
    assert_eq!(tu_dau_tien("   hoc"), "hoc");
    assert_eq!(tu_dau_tien(""), "");
}

#[test]
fn nhan_va_tra_quyen_so_huu() {
    let ds = them_tieu_de(vec!["a".to_string()], "b");
    assert_eq!(ds, vec!["a", "b"]);
}
