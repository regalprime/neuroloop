use hoc_rust::bai_04::*;

#[test]
fn doc_cong_hop_le() {
    assert_eq!(doc_cong(Some("3000")), Ok(3000));
}

#[test]
fn doc_cong_loi() {
    assert_eq!(doc_cong(None), Err(LoiCauHinh::Thieu("PORT")));
    assert_eq!(
        doc_cong(Some("abc")),
        Err(LoiCauHinh::CongSai("abc".into()))
    );
    // u16 chỉ tới 65535
    assert_eq!(
        doc_cong(Some("70000")),
        Err(LoiCauHinh::CongSai("70000".into()))
    );
}

#[test]
fn ghep_dia_chi() {
    assert_eq!(dia_chi(None, Some("80")), Ok("127.0.0.1:80".to_string()));
    assert_eq!(
        dia_chi(Some("0.0.0.0"), Some("80")),
        Ok("0.0.0.0:80".to_string())
    );
    assert_eq!(
        dia_chi(Some("0.0.0.0"), None),
        Err(LoiCauHinh::Thieu("PORT"))
    );
}
