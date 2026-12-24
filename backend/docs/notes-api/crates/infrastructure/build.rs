// Migration được nhúng vào file chạy lúc biên dịch.
// Dòng này bảo cargo biên dịch lại khi thư mục migrations có file mới.
fn main() {
    println!("cargo:rerun-if-changed=../../migrations");
}
