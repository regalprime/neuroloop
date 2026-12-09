// ignore: unused_import
import 'package:intl/intl.dart' as intl;
import 'app_localizations.dart';

// ignore_for_file: type=lint

/// The translations for English (`en`).
class AppLocalizationsEn extends AppLocalizations {
  AppLocalizationsEn([String locale = 'en']) : super(locale);

  @override
  String get appName => 'NeuroLoop';

  @override
  String get startFocus => 'Start Focus';

  @override
  String get stopFocus => 'Stop';

  @override
  String get dashboard => 'Dashboard';

  @override
  String get todayFocus => 'Today Focus Time';

  @override
  String get recentSessions => 'Recent Sessions';

  @override
  String get hello => 'Hello';

  @override
  String get import => 'Import';

  @override
  String get noBooksAvailable => 'No books available.';

  @override
  String get selectTime => 'Select time';

  @override
  String get deleteBook => 'Delete book';

  @override
  String get confirmDeleteBook => 'Are you sure you want to delete this book?';

  @override
  String get cancel => 'Cancel';

  @override
  String get delete => 'Delete';

  @override
  String get gotIt => 'Got it';

  @override
  String get more => 'More';

  @override
  String get read => 'Read';

  @override
  String get pushUps10 => 'Do 10 push-ups';

  @override
  String get walk15Min => 'Walk for 15 minutes';

  @override
  String get boxingPractice => 'Practice boxing';

  @override
  String get buyCandy => 'Buy candy';

  @override
  String get cleanRoomCorner => 'Clean a corner of the room';

  @override
  String get cleanLaptop => 'Clean laptop';

  @override
  String get cleanPhone => 'Clean phone';

  @override
  String get readBook => 'Read a book';

  @override
  String get snack => 'Eat snacks';

  @override
  String get softDrink => 'Soft drink';

  @override
  String get takeOutTrash => 'Take out the trash';

  @override
  String get sweepFloor => 'Sweep the floor';

  @override
  String get cleanKitchen => 'Clean the kitchen';

  @override
  String get sleep => 'Sleep';

  @override
  String get plantCare => 'Take care of plants';

  @override
  String get playChess => 'Play chess';

  @override
  String get playGuitar => 'Play guitar';

  @override
  String get draw => 'Draw';

  @override
  String get makeYoutubeVideo => 'Make a YouTube video';

  @override
  String get editPhotos => 'Make/Edit photos';

  @override
  String get scrollInstagram5Min => 'Scroll Instagram for 5 mins';

  @override
  String get scrollFacebook5Min => 'Scroll Facebook for 5 mins';

  @override
  String get wheelTitle => 'Wheel of Challenges';

  @override
  String get wheelSubtitle =>
      'Spin the wheel and take on whatever it lands on.';

  @override
  String get spin => 'SPIN';

  @override
  String get spinning => 'Spinning...';

  @override
  String get wheelYourChallenge => 'Your challenge';

  @override
  String get wheelMarkDone => 'Mark as done';

  @override
  String get wheelDone => 'Done';

  @override
  String get wheelSpinAgain => 'Spin again';

  @override
  String get wheelSpins => 'Spins';

  @override
  String get wheelCompleted => 'Completed';

  @override
  String get wheelHistory => 'History';

  @override
  String get wheelClearHistory => 'Clear';

  @override
  String get wheelNoHistory => 'No spins yet. Give the wheel a whirl!';

  @override
  String get minute => 'minute';

  @override
  String get wheelPending => 'Pending';

  @override
  String get wheelFilterAll => 'All';

  @override
  String get wheelNoMatches => 'Nothing here.';

  @override
  String get wheelMarkNotDone => 'Mark as not done';

  @override
  String get wheelRemoved => 'Removed from history';

  @override
  String get wheelUndo => 'Undo';

  @override
  String get wheelClearCompleted => 'Clear completed';

  @override
  String get wheelClearCompletedBody =>
      'Remove all completed challenges from history?';

  @override
  String get wheelClearAll => 'Clear all';

  @override
  String get wheelClearAllBody =>
      'Remove every challenge from history? This cannot be undone.';

  @override
  String get save => 'Save';

  @override
  String get habits => 'Habits';

  @override
  String get habitNew => 'New habit';

  @override
  String get habitEdit => 'Edit habit';

  @override
  String get habitName => 'Name';

  @override
  String get habitNameHint => 'e.g. Drink water';

  @override
  String get habitNameRequired => 'Please enter a name';

  @override
  String get habitDescription => 'Description';

  @override
  String get habitDescriptionHint => 'Optional';

  @override
  String get habitColor => 'Color';

  @override
  String get habitIcon => 'Icon';

  @override
  String get habitEmptyTitle => 'No habits yet';

  @override
  String get habitEmptyBody =>
      'Create your first habit and build a streak, one day at a time.';

  @override
  String get habitNoArchived => 'No archived habits';

  @override
  String get habitArchived => 'Archived';

  @override
  String get habitArchive => 'Archive';

  @override
  String get habitUnarchive => 'Restore';

  @override
  String get habitArchivedNote => 'This habit is archived.';

  @override
  String habitTodayProgress(int done, int total) {
    return '$done/$total done today';
  }

  @override
  String habitDays(int count) {
    String _temp0 = intl.Intl.pluralLogic(
      count,
      locale: localeName,
      other: '$count days',
      one: '1 day',
    );
    return '$_temp0';
  }

  @override
  String get habitCurrentStreak => 'Current streak';

  @override
  String get habitBestStreak => 'Best streak';

  @override
  String get habitTotal => 'Total check-ins';

  @override
  String get habitCompletionRate => 'Completion rate';

  @override
  String get habitHistory => 'History';

  @override
  String get habitDeleteTitle => 'Delete habit';

  @override
  String habitDeleteBody(String name) {
    return 'Delete \"$name\" and all of its history? This cannot be undone.';
  }

  @override
  String get designSystem => 'Design system';

  @override
  String get designSystemSubtitle => 'Colors, typography and components';

  @override
  String get showPassword => 'Show password';

  @override
  String get hidePassword => 'Hide password';
}
