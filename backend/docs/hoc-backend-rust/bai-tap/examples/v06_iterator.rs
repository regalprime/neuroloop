//! cargo run --example v06_iterator

use std::collections::{HashMap, HashSet};

fn main() {
    let so = vec![1, 2, 3, 4, 5, 6];

    let binh_phuong_chan: Vec<i32> = so.iter().filter(|n| *n % 2 == 0).map(|n| n * n).collect();
    println!("{binh_phuong_chan:?}");
    println!(
        "tổng = {}, lớn nhất = {:?}",
        so.iter().sum::<i32>(),
        so.iter().max()
    );
    println!("có số > 5? {}", so.iter().any(|n| *n > 5));
    println!("số đầu tiên > 3: {:?}", so.iter().find(|n| **n > 3));

    // HashMap ~ Map của Dart
    let mut tuoi: HashMap<&str, u32> = HashMap::new();
    tuoi.insert("An", 20);
    tuoi.entry("An").and_modify(|t| *t += 1).or_insert(0);
    println!("An: {:?}, Bình: {:?}", tuoi.get("An"), tuoi.get("Bình"));

    let khac_nhau: HashSet<i32> = [1, 1, 2].into_iter().collect();
    println!("số phần tử khác nhau: {}", khac_nhau.len());

    // collect vào Result: gặp lỗi đầu tiên là dừng
    let tot: Result<Vec<i32>, _> = "1,2,3".split(',').map(|s| s.parse::<i32>()).collect();
    let hong: Result<Vec<i32>, _> = "1,x,3".split(',').map(|s| s.parse::<i32>()).collect();
    println!("{tot:?} | {hong:?}");

    // Closure bắt biến bên ngoài
    let he_so = 10;
    let nhan = |n: i32| n * he_so;
    println!("{}", nhan(4));
}
