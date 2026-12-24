use uuid::Uuid;

/// Bọc `Uuid` trong kiểu riêng để compiler chặn việc truyền nhầm `UserId` vào chỗ cần `NoteId`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub struct NoteId(pub Uuid);
