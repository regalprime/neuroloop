//! cargo run --example v02_co_ban

const SO_PHUT_MOI_GIO: u32 = 60;

fn cong(a: i32, b: i32) -> i32 {
    a + b // không có dấu `;` -> đây là giá trị trả về
}

fn main() {
    let ten = "NeuroLoop"; // mặc định bất biến, giống `final`
    let mut dem = 0; // muốn sửa phải ghi `mut`
    dem += 1;
    println!("{ten}: dem = {dem}, 2 + 3 = {}", cong(2, 3));

    // Shadowing: khai báo lại cùng tên, có thể đổi cả kiểu
    let cong_so = "3000";
    let cong_so: u16 = cong_so.parse().unwrap();
    println!("cổng = {cong_so}");

    // `if` là biểu thức, dùng thay toán tử ?: của Dart
    let nhan = if dem > 0 { "có" } else { "không" };
    println!("nhãn = {nhan}, 90 phút = {} giờ", 90 / SO_PHUT_MOI_GIO);

    for i in 0..3 {
        print!("{i} "); // 0 1 2
    }
    for i in 0..=3 {
        print!("{i} "); // 0 1 2 3
    }
    println!();

    // `loop` trả được giá trị qua `break`
    let mut n = 1;
    let luy_thua = loop {
        n *= 2;
        if n > 100 {
            break n;
        }
    };
    println!("lũy thừa của 2 đầu tiên lớn hơn 100: {luy_thua}");

    // Tuple và mảng
    let (ma, thong_diep) = (404, "Not Found");
    let diem = [7, 8, 9];
    println!(
        "{ma} {thong_diep}, điểm đầu = {}, số điểm = {}",
        diem[0],
        diem.len()
    );
}
