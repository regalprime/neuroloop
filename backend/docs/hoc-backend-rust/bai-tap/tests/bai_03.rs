use hoc_rust::bai_03::*;

#[test]
fn viec_moi_chua_lam() {
    let v = CongViec::new("Học enum");
    assert_eq!(v.ten, "Học enum");
    assert_eq!(v.trang_thai, TrangThai::ChuaLam);
    assert_eq!(v.mo_ta(), "Chưa làm");
}

#[test]
fn cap_nhat_tien_do() {
    let mut v = CongViec::new("x");
    v.cap_nhat(40);
    assert_eq!(v.trang_thai, TrangThai::DangLam { phan_tram: 40 });
    assert_eq!(v.mo_ta(), "Đang làm 40%");
    v.cap_nhat(100);
    assert_eq!(v.mo_ta(), "Xong");
    v.cap_nhat(0);
    assert_eq!(v.trang_thai, TrangThai::ChuaLam);
}
