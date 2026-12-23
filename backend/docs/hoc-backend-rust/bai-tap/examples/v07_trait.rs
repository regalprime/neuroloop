//! cargo run --example v07_trait

use std::fmt;

trait GuiThongBao {
    fn gui(&self, noi_dung: &str) -> String;
}

struct Email(String);
struct Push {
    thiet_bi: String,
}

impl GuiThongBao for Email {
    fn gui(&self, noi_dung: &str) -> String {
        format!("email tới {}: {noi_dung}", self.0)
    }
}

impl GuiThongBao for Push {
    fn gui(&self, noi_dung: &str) -> String {
        format!("push tới {}: {noi_dung}", self.thiet_bi)
    }
}

// Generic: compiler sinh một bản riêng cho từng kiểu (static dispatch)
fn gui_mot(kenh: &impl GuiThongBao) {
    println!("{}", kenh.gui("một kênh"));
}

// Trait object: nhiều kiểu khác nhau chung một danh sách (dynamic dispatch)
fn gui_tat_ca(ds: &[Box<dyn GuiThongBao>]) {
    for k in ds {
        println!("{}", k.gui("tất cả kênh"));
    }
}

// Impl trait của thư viện chuẩn cho kiểu của mình ~ override toString()
struct Diem {
    x: i32,
    y: i32,
}

impl fmt::Display for Diem {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "({}, {})", self.x, self.y)
    }
}

// `From` cho phép gọi `.into()`
impl From<(i32, i32)> for Diem {
    fn from((x, y): (i32, i32)) -> Self {
        Diem { x, y }
    }
}

// Lifetime: kết quả mượn từ `a` hoặc `b`, nên không được sống lâu hơn chúng
fn dai_hon<'a>(a: &'a str, b: &'a str) -> &'a str {
    if a.len() >= b.len() { a } else { b }
}

fn main() {
    let email = Email("an@example.com".into());
    gui_mot(&email);
    gui_tat_ca(&[
        Box::new(email),
        Box::new(Push {
            thiet_bi: "Mi Band".into(),
        }),
    ]);

    let d: Diem = (1, 2).into();
    println!("{d}");
    println!("{}", dai_hon("rust", "backend"));
}
