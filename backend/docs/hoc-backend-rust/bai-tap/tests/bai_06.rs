use hoc_rust::bai_06::*;

#[test]
fn luu_va_tim() {
    let mut kho = KhoBoNho::default();
    assert!(kho.rong());
    kho.luu(1, "Học trait".to_string());
    assert_eq!(kho.tim(1), Some("Học trait".to_string()));
    assert_eq!(kho.tim(99), None);
    assert_eq!(kho.dem(), 1);
}

#[test]
fn nap_nhieu_ghi_chu() {
    let mut kho = KhoBoNho::default();
    nap_du_lieu(&mut kho, &["a", "b"]);
    assert_eq!(kho.dem(), 2);
    assert_eq!(kho.tim(2), Some("b".to_string()));
}
