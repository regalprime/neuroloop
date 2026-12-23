//! cargo run --example v03_ownership
//! Hãy thử bỏ `//` ở các dòng đánh dấu LỖI để tự đọc thông báo của compiler.

fn nhan_luon(s: String) {
    println!("đã nhận: {s}");
} // `s` bị hủy ở đây

fn chi_doc(s: &str) -> usize {
    s.len()
}

fn sua(s: &mut String) {
    s.push('!');
}

fn main() {
    // 1. Move
    let a = String::from("xin chào");
    let b = a;
    // println!("{a}"); // LỖI E0382: a đã chuyển cho b
    println!("b = {b}");

    // 2. Clone: tạo bản sao thật
    let c = b.clone();
    println!("b = {b}, c = {c}");

    // 3. Kiểu Copy (số, bool, char): gán là sao chép, không move
    let x = 5;
    let y = x;
    println!("x = {x}, y = {y}");

    // 4. Mượn để đọc
    println!("độ dài tính bằng byte = {}", chi_doc(&b));

    // 5. Mượn để sửa
    let mut d = String::from("hello");
    sua(&mut d);
    println!("d = {d}");

    // 6. Không vừa mượn đọc vừa mượn sửa
    let doc = &d;
    // d.push('?'); // LỖI E0502: `doc` vẫn còn được dùng ở dòng dưới
    println!("doc = {doc}");
    d.push('?'); // OK: `doc` không còn được dùng nữa
    println!("d = {d}");

    // 7. Đưa vào hàm nhận String là mất luôn
    nhan_luon(c);
    // println!("{c}"); // LỖI E0382
}
