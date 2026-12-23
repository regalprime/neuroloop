//! Bài 01 - Biến, hàm, điều kiện, vòng lặp (đọc trước: 02-rust-co-ban.md)

/// Đổi số phút thành chuỗi "XhYp". Ví dụ: 135 -> "2h15p", 45 -> "0h45p".
pub fn doi_phut(tong_phut: u32) -> String {
    let gio = tong_phut / 60;
    let phut = tong_phut % 60;
    format!("{gio}h{phut}p")
}

/// Tổng các số chẵn từ 1 đến `n` (tính cả `n`).
pub fn tong_so_chan(n: u32) -> u32 {
    let mut tong = 0;
    for i in 1..=n {
        if i % 2 == 0 {
            tong += i;
        }
    }
    tong
}

/// Chia hết cho cả 3 và 5 -> "FizzBuzz", cho 3 -> "Fizz", cho 5 -> "Buzz", còn lại -> chính số đó.
pub fn fizzbuzz(n: u32) -> String {
    if n % 15 == 0 {
        "FizzBuzz".to_string()
    } else if n % 3 == 0 {
        "Fizz".to_string()
    } else if n % 5 == 0 {
        "Buzz".to_string()
    } else {
        n.to_string()
    }
}
