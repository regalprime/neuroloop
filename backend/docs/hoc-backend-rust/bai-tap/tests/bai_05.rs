use hoc_rust::bai_05::*;

fn mau() -> Vec<GhiChu> {
    vec![
        GhiChu {
            tieu_de: "A".into(),
            so_tu: 10,
            da_ghim: true,
        },
        GhiChu {
            tieu_de: "B".into(),
            so_tu: 5,
            da_ghim: false,
        },
        GhiChu {
            tieu_de: "C".into(),
            so_tu: 7,
            da_ghim: true,
        },
    ]
}

#[test]
fn loc_da_ghim() {
    assert_eq!(tieu_de_da_ghim(&mau()), vec!["A", "C"]);
}

#[test]
fn tinh_tong() {
    assert_eq!(tong_so_tu(&mau()), 22);
    assert_eq!(tong_so_tu(&[]), 0);
}

#[test]
fn dem_tu_khong_phan_biet_hoa_thuong() {
    let dem = dem_tu("Rust rust nhanh");
    assert_eq!(dem.get("rust"), Some(&2));
    assert_eq!(dem.get("nhanh"), Some(&1));
    assert_eq!(dem.len(), 2);
}
