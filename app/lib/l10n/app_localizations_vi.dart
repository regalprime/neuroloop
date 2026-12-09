// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for Vietnamese (`vi`).
class AppLocalizationsVi extends AppLocalizations {
  AppLocalizationsVi([String locale = 'vi']) : super(locale);

  @override
  String get appName => 'NeuroLoop';

  @override
  String get startFocus => 'Bắt đầu tập trung';

  @override
  String get stopFocus => 'Dừng';

  @override
  String get dashboard => 'Bảng điều khiển';

  @override
  String get todayFocus => 'Thời gian tập trung hôm nay';

  @override
  String get recentSessions => 'Phiên gần đây';

  @override
  String get hello => 'Xin chào';

  @override
  String get import => 'Nhập';

  @override
  String get noBooksAvailable => 'Không có sách nào.';

  @override
  String get selectTime => 'Chọn giờ';

  @override
  String get deleteBook => 'Xóa sách';

  @override
  String get confirmDeleteBook => 'Bạn có chắc chắn muốn xóa sách này không?';

  @override
  String get cancel => 'Hủy';

  @override
  String get delete => 'Xóa';

  @override
  String get gotIt => 'Đã hiểu';

  @override
  String get more => 'Xem thêm';

  @override
  String get read => 'Đọc';

  @override
  String get pushUps10 => 'Chống đẩy 10 cái';

  @override
  String get walk15Min => 'Đi bộ 15p';

  @override
  String get boxingPractice => 'Tập boxing';

  @override
  String get buyCandy => 'Mua kẹo';

  @override
  String get cleanRoomCorner => 'Dọn 1 góc phòng';

  @override
  String get cleanLaptop => 'Vệ sinh laptop';

  @override
  String get cleanPhone => 'Vệ sinh điện thoại';

  @override
  String get readBook => 'Đọc sách';

  @override
  String get snack => 'Ăn vặt';

  @override
  String get softDrink => 'Nước ngọt';

  @override
  String get takeOutTrash => 'Đi đổ rác';

  @override
  String get sweepFloor => 'Quét nhà';

  @override
  String get cleanKitchen => 'Vệ sinh nhà bếp';

  @override
  String get sleep => 'Ngủ';

  @override
  String get plantCare => 'Chăm cây';

  @override
  String get playChess => 'Chơi cờ';

  @override
  String get playGuitar => 'Chơi guitar';

  @override
  String get draw => 'Vẽ';

  @override
  String get makeYoutubeVideo => 'Làm video YouTube';

  @override
  String get editPhotos => 'Làm ảnh';

  @override
  String get scrollInstagram5Min => 'Lướt 5p Instagram';

  @override
  String get scrollFacebook5Min => 'Lướt 5p Facebook';

  @override
  String get wheelTitle => 'Vòng quay thử thách';

  @override
  String get wheelSubtitle =>
      'Quay vòng quay và thực hiện thử thách nhận được.';

  @override
  String get spin => 'QUAY';

  @override
  String get spinning => 'Đang quay...';

  @override
  String get wheelYourChallenge => 'Thử thách của bạn';

  @override
  String get wheelMarkDone => 'Đánh dấu hoàn thành';

  @override
  String get wheelDone => 'Đã xong';

  @override
  String get wheelSpinAgain => 'Quay lại';

  @override
  String get wheelSpins => 'Lượt quay';

  @override
  String get wheelCompleted => 'Hoàn thành';

  @override
  String get wheelHistory => 'Lịch sử';

  @override
  String get wheelClearHistory => 'Xóa';

  @override
  String get wheelNoHistory => 'Chưa có lượt quay nào. Thử quay ngay nào!';

  @override
  String get minute => 'phút';

  @override
  String get wheelPending => 'Chưa xong';

  @override
  String get wheelFilterAll => 'Tất cả';

  @override
  String get wheelNoMatches => 'Không có mục nào.';

  @override
  String get wheelMarkNotDone => 'Bỏ đánh dấu hoàn thành';

  @override
  String get wheelRemoved => 'Đã xóa khỏi lịch sử';

  @override
  String get wheelUndo => 'Hoàn tác';

  @override
  String get wheelClearCompleted => 'Xóa mục đã xong';

  @override
  String get wheelClearCompletedBody =>
      'Xóa tất cả thử thách đã hoàn thành khỏi lịch sử?';

  @override
  String get wheelClearAll => 'Xóa tất cả';

  @override
  String get wheelClearAllBody =>
      'Xóa toàn bộ thử thách khỏi lịch sử? Không thể hoàn tác.';

  @override
  String get save => 'Lưu';

  @override
  String get habits => 'Thói quen';

  @override
  String get habitNew => 'Thói quen mới';

  @override
  String get habitEdit => 'Sửa thói quen';

  @override
  String get habitName => 'Tên';

  @override
  String get habitNameHint => 'VD: Uống nước';

  @override
  String get habitNameRequired => 'Vui lòng nhập tên';

  @override
  String get habitDescription => 'Mô tả';

  @override
  String get habitDescriptionHint => 'Không bắt buộc';

  @override
  String get habitColor => 'Màu';

  @override
  String get habitIcon => 'Biểu tượng';

  @override
  String get habitEmptyTitle => 'Chưa có thói quen nào';

  @override
  String get habitEmptyBody =>
      'Tạo thói quen đầu tiên và duy trì chuỗi ngày, từng ngày một.';

  @override
  String get habitNoArchived => 'Không có thói quen đã lưu trữ';

  @override
  String get habitArchived => 'Đã lưu trữ';

  @override
  String get habitArchive => 'Lưu trữ';

  @override
  String get habitUnarchive => 'Khôi phục';

  @override
  String get habitArchivedNote => 'Thói quen này đang được lưu trữ.';

  @override
  String habitTodayProgress(int done, int total) {
    return 'Hôm nay xong $done/$total';
  }

  @override
  String habitDays(int count) {
    return '$count ngày';
  }

  @override
  String get habitCurrentStreak => 'Chuỗi hiện tại';

  @override
  String get habitBestStreak => 'Chuỗi dài nhất';

  @override
  String get habitTotal => 'Tổng số lần';

  @override
  String get habitCompletionRate => 'Tỉ lệ hoàn thành';

  @override
  String get habitHistory => 'Lịch sử';

  @override
  String get habitDeleteTitle => 'Xóa thói quen';

  @override
  String habitDeleteBody(String name) {
    return 'Xóa \"$name\" và toàn bộ lịch sử? Không thể hoàn tác.';
  }

  @override
  String get designSystem => 'Design system';

  @override
  String get designSystemSubtitle => 'Màu sắc, kiểu chữ và component';

  @override
  String get showPassword => 'Hiện mật khẩu';

  @override
  String get hidePassword => 'Ẩn mật khẩu';
}
