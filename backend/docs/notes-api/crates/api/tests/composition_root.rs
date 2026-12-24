//! Cargo đã chặn `domain` và `application` dùng sqlx hay axum. Còn `api` buộc phải khai báo
//! `infrastructure` để lắp ráp, nên cần test này giữ cho handler không gọi thẳng database.

use std::{fs, path::Path};

const ALLOWED: [&str; 3] = ["main.rs", "config.rs", "dependencies.rs"];

#[test]
fn only_the_composition_root_uses_infrastructure() {
    let mut violations = Vec::new();
    visit(Path::new("src"), &mut violations);
    assert!(violations.is_empty(), "{violations:#?}");
}

fn visit(dir: &Path, violations: &mut Vec<String>) {
    for entry in fs::read_dir(dir).unwrap() {
        let path = entry.unwrap().path();
        if path.is_dir() {
            visit(&path, violations);
            continue;
        }
        let name = path.file_name().unwrap().to_str().unwrap();
        let allowed = dir == Path::new("src") && ALLOWED.contains(&name);
        let source = fs::read_to_string(&path).unwrap();
        let uses_it = source
            .lines()
            .filter(|line| !line.trim_start().starts_with("//"))
            .any(|line| line.contains("infrastructure::") || line.contains("sqlx::"));
        if uses_it && !allowed {
            violations.push(path.display().to_string());
        }
    }
}
