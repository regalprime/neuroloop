//! Bài 06 - Trait và generic (đọc trước: 07-trait-generic-lifetime.md)

use std::collections::HashMap;

/// "Hợp đồng" của một kho lưu trữ, giống `abstract class NoteRepository` bên Dart.
pub trait Kho {
    fn luu(&mut self, id: u32, tieu_de: String);
    fn tim(&self, id: u32) -> Option<String>;
    fn dem(&self) -> usize;

    /// Hàm có sẵn thân: ai impl trait cũng được dùng miễn phí.
    fn rong(&self) -> bool {
        self.dem() == 0
    }
}

#[derive(Default)]
pub struct KhoBoNho {
    du_lieu: HashMap<u32, String>,
}

impl Kho for KhoBoNho {
    fn luu(&mut self, id: u32, tieu_de: String) {
        self.du_lieu.insert(id, tieu_de);
    }

    fn tim(&self, id: u32) -> Option<String> {
        self.du_lieu.get(&id).cloned()
    }

    fn dem(&self) -> usize {
        self.du_lieu.len()
    }
}

/// Lưu cả danh sách, id bắt đầu từ 1. Chạy được với BẤT KỲ kho nào.
pub fn nap_du_lieu<K: Kho>(kho: &mut K, ds: &[&str]) {
    for (i, tieu_de) in ds.iter().enumerate() {
        kho.luu(i as u32 + 1, tieu_de.to_string());
    }
}
