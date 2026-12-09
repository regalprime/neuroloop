import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:intl/intl.dart' as intl;

import 'app_localizations_en.dart';
import 'app_localizations_vi.dart';

// ignore_for_file: type=lint

/// Callers can lookup localized strings with an instance of AppLocalizations
/// returned by `AppLocalizations.of(context)`.
///
/// Applications need to include `AppLocalizations.delegate()` in their app's
/// `localizationDelegates` list, and the locales they support in the app's
/// `supportedLocales` list. For example:
///
/// ```dart
/// import 'l10n/app_localizations.dart';
///
/// return MaterialApp(
///   localizationsDelegates: AppLocalizations.localizationsDelegates,
///   supportedLocales: AppLocalizations.supportedLocales,
///   home: MyApplicationHome(),
/// );
/// ```
///
/// ## Update pubspec.yaml
///
/// Please make sure to update your pubspec.yaml to include the following
/// packages:
///
/// ```yaml
/// dependencies:
///   # Internationalization support.
///   flutter_localizations:
///     sdk: flutter
///   intl: any # Use the pinned version from flutter_localizations
///
///   # Rest of dependencies
/// ```
///
/// ## iOS Applications
///
/// iOS applications define key application metadata, including supported
/// locales, in an Info.plist file that is built into the application bundle.
/// To configure the locales supported by your app, you’ll need to edit this
/// file.
///
/// First, open your project’s ios/Runner.xcworkspace Xcode workspace file.
/// Then, in the Project Navigator, open the Info.plist file under the Runner
/// project’s Runner folder.
///
/// Next, select the Information Property List item, select Add Item from the
/// Editor menu, then select Localizations from the pop-up menu.
///
/// Select and expand the newly-created Localizations item then, for each
/// locale your application supports, add a new item and select the locale
/// you wish to add from the pop-up menu in the Value field. This list should
/// be consistent with the languages listed in the AppLocalizations.supportedLocales
/// property.
abstract class AppLocalizations {
  AppLocalizations(String locale)
      : localeName = intl.Intl.canonicalizedLocale(locale.toString());

  final String localeName;

  static AppLocalizations? of(BuildContext context) {
    return Localizations.of<AppLocalizations>(context, AppLocalizations);
  }

  static const LocalizationsDelegate<AppLocalizations> delegate =
      _AppLocalizationsDelegate();

  /// A list of this localizations delegate along with the default localizations
  /// delegates.
  ///
  /// Returns a list of localizations delegates containing this delegate along with
  /// GlobalMaterialLocalizations.delegate, GlobalCupertinoLocalizations.delegate,
  /// and GlobalWidgetsLocalizations.delegate.
  ///
  /// Additional delegates can be added by appending to this list in
  /// MaterialApp. This list does not have to be used at all if a custom list
  /// of delegates is preferred or required.
  static const List<LocalizationsDelegate<dynamic>> localizationsDelegates =
      <LocalizationsDelegate<dynamic>>[
    delegate,
    GlobalMaterialLocalizations.delegate,
    GlobalCupertinoLocalizations.delegate,
    GlobalWidgetsLocalizations.delegate,
  ];

  /// A list of this localizations delegate's supported locales.
  static const List<Locale> supportedLocales = <Locale>[
    Locale('en'),
    Locale('vi')
  ];

  /// No description provided for @appName.
  ///
  /// In en, this message translates to:
  /// **'NeuroLoop'**
  String get appName;

  /// No description provided for @startFocus.
  ///
  /// In en, this message translates to:
  /// **'Start Focus'**
  String get startFocus;

  /// No description provided for @stopFocus.
  ///
  /// In en, this message translates to:
  /// **'Stop'**
  String get stopFocus;

  /// No description provided for @dashboard.
  ///
  /// In en, this message translates to:
  /// **'Dashboard'**
  String get dashboard;

  /// No description provided for @todayFocus.
  ///
  /// In en, this message translates to:
  /// **'Today Focus Time'**
  String get todayFocus;

  /// No description provided for @recentSessions.
  ///
  /// In en, this message translates to:
  /// **'Recent Sessions'**
  String get recentSessions;

  /// No description provided for @hello.
  ///
  /// In en, this message translates to:
  /// **'Hello'**
  String get hello;

  /// No description provided for @import.
  ///
  /// In en, this message translates to:
  /// **'Import'**
  String get import;

  /// No description provided for @noBooksAvailable.
  ///
  /// In en, this message translates to:
  /// **'No books available.'**
  String get noBooksAvailable;

  /// No description provided for @selectTime.
  ///
  /// In en, this message translates to:
  /// **'Select time'**
  String get selectTime;

  /// No description provided for @deleteBook.
  ///
  /// In en, this message translates to:
  /// **'Delete book'**
  String get deleteBook;

  /// No description provided for @confirmDeleteBook.
  ///
  /// In en, this message translates to:
  /// **'Are you sure you want to delete this book?'**
  String get confirmDeleteBook;

  /// No description provided for @cancel.
  ///
  /// In en, this message translates to:
  /// **'Cancel'**
  String get cancel;

  /// No description provided for @delete.
  ///
  /// In en, this message translates to:
  /// **'Delete'**
  String get delete;

  /// No description provided for @gotIt.
  ///
  /// In en, this message translates to:
  /// **'Got it'**
  String get gotIt;

  /// No description provided for @more.
  ///
  /// In en, this message translates to:
  /// **'More'**
  String get more;

  /// No description provided for @read.
  ///
  /// In en, this message translates to:
  /// **'Read'**
  String get read;

  /// No description provided for @pushUps10.
  ///
  /// In en, this message translates to:
  /// **'Do 10 push-ups'**
  String get pushUps10;

  /// No description provided for @walk15Min.
  ///
  /// In en, this message translates to:
  /// **'Walk for 15 minutes'**
  String get walk15Min;

  /// No description provided for @boxingPractice.
  ///
  /// In en, this message translates to:
  /// **'Practice boxing'**
  String get boxingPractice;

  /// No description provided for @buyCandy.
  ///
  /// In en, this message translates to:
  /// **'Buy candy'**
  String get buyCandy;

  /// No description provided for @cleanRoomCorner.
  ///
  /// In en, this message translates to:
  /// **'Clean a corner of the room'**
  String get cleanRoomCorner;

  /// No description provided for @cleanLaptop.
  ///
  /// In en, this message translates to:
  /// **'Clean laptop'**
  String get cleanLaptop;

  /// No description provided for @cleanPhone.
  ///
  /// In en, this message translates to:
  /// **'Clean phone'**
  String get cleanPhone;

  /// No description provided for @readBook.
  ///
  /// In en, this message translates to:
  /// **'Read a book'**
  String get readBook;

  /// No description provided for @snack.
  ///
  /// In en, this message translates to:
  /// **'Eat snacks'**
  String get snack;

  /// No description provided for @softDrink.
  ///
  /// In en, this message translates to:
  /// **'Soft drink'**
  String get softDrink;

  /// No description provided for @takeOutTrash.
  ///
  /// In en, this message translates to:
  /// **'Take out the trash'**
  String get takeOutTrash;

  /// No description provided for @sweepFloor.
  ///
  /// In en, this message translates to:
  /// **'Sweep the floor'**
  String get sweepFloor;

  /// No description provided for @cleanKitchen.
  ///
  /// In en, this message translates to:
  /// **'Clean the kitchen'**
  String get cleanKitchen;

  /// No description provided for @sleep.
  ///
  /// In en, this message translates to:
  /// **'Sleep'**
  String get sleep;

  /// No description provided for @plantCare.
  ///
  /// In en, this message translates to:
  /// **'Take care of plants'**
  String get plantCare;

  /// No description provided for @playChess.
  ///
  /// In en, this message translates to:
  /// **'Play chess'**
  String get playChess;

  /// No description provided for @playGuitar.
  ///
  /// In en, this message translates to:
  /// **'Play guitar'**
  String get playGuitar;

  /// No description provided for @draw.
  ///
  /// In en, this message translates to:
  /// **'Draw'**
  String get draw;

  /// No description provided for @makeYoutubeVideo.
  ///
  /// In en, this message translates to:
  /// **'Make a YouTube video'**
  String get makeYoutubeVideo;

  /// No description provided for @editPhotos.
  ///
  /// In en, this message translates to:
  /// **'Make/Edit photos'**
  String get editPhotos;

  /// No description provided for @scrollInstagram5Min.
  ///
  /// In en, this message translates to:
  /// **'Scroll Instagram for 5 mins'**
  String get scrollInstagram5Min;

  /// No description provided for @scrollFacebook5Min.
  ///
  /// In en, this message translates to:
  /// **'Scroll Facebook for 5 mins'**
  String get scrollFacebook5Min;

  /// No description provided for @wheelTitle.
  ///
  /// In en, this message translates to:
  /// **'Wheel of Challenges'**
  String get wheelTitle;

  /// No description provided for @wheelSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Spin the wheel and take on whatever it lands on.'**
  String get wheelSubtitle;

  /// No description provided for @spin.
  ///
  /// In en, this message translates to:
  /// **'SPIN'**
  String get spin;

  /// No description provided for @spinning.
  ///
  /// In en, this message translates to:
  /// **'Spinning...'**
  String get spinning;

  /// No description provided for @wheelYourChallenge.
  ///
  /// In en, this message translates to:
  /// **'Your challenge'**
  String get wheelYourChallenge;

  /// No description provided for @wheelMarkDone.
  ///
  /// In en, this message translates to:
  /// **'Mark as done'**
  String get wheelMarkDone;

  /// No description provided for @wheelDone.
  ///
  /// In en, this message translates to:
  /// **'Done'**
  String get wheelDone;

  /// No description provided for @wheelSpinAgain.
  ///
  /// In en, this message translates to:
  /// **'Spin again'**
  String get wheelSpinAgain;

  /// No description provided for @wheelSpins.
  ///
  /// In en, this message translates to:
  /// **'Spins'**
  String get wheelSpins;

  /// No description provided for @wheelCompleted.
  ///
  /// In en, this message translates to:
  /// **'Completed'**
  String get wheelCompleted;

  /// No description provided for @wheelHistory.
  ///
  /// In en, this message translates to:
  /// **'History'**
  String get wheelHistory;

  /// No description provided for @wheelClearHistory.
  ///
  /// In en, this message translates to:
  /// **'Clear'**
  String get wheelClearHistory;

  /// No description provided for @wheelNoHistory.
  ///
  /// In en, this message translates to:
  /// **'No spins yet. Give the wheel a whirl!'**
  String get wheelNoHistory;

  /// No description provided for @minute.
  ///
  /// In en, this message translates to:
  /// **'minute'**
  String get minute;

  /// No description provided for @wheelPending.
  ///
  /// In en, this message translates to:
  /// **'Pending'**
  String get wheelPending;

  /// No description provided for @wheelFilterAll.
  ///
  /// In en, this message translates to:
  /// **'All'**
  String get wheelFilterAll;

  /// No description provided for @wheelNoMatches.
  ///
  /// In en, this message translates to:
  /// **'Nothing here.'**
  String get wheelNoMatches;

  /// No description provided for @wheelMarkNotDone.
  ///
  /// In en, this message translates to:
  /// **'Mark as not done'**
  String get wheelMarkNotDone;

  /// No description provided for @wheelRemoved.
  ///
  /// In en, this message translates to:
  /// **'Removed from history'**
  String get wheelRemoved;

  /// No description provided for @wheelUndo.
  ///
  /// In en, this message translates to:
  /// **'Undo'**
  String get wheelUndo;

  /// No description provided for @wheelClearCompleted.
  ///
  /// In en, this message translates to:
  /// **'Clear completed'**
  String get wheelClearCompleted;

  /// No description provided for @wheelClearCompletedBody.
  ///
  /// In en, this message translates to:
  /// **'Remove all completed challenges from history?'**
  String get wheelClearCompletedBody;

  /// No description provided for @wheelClearAll.
  ///
  /// In en, this message translates to:
  /// **'Clear all'**
  String get wheelClearAll;

  /// No description provided for @wheelClearAllBody.
  ///
  /// In en, this message translates to:
  /// **'Remove every challenge from history? This cannot be undone.'**
  String get wheelClearAllBody;

  /// No description provided for @save.
  ///
  /// In en, this message translates to:
  /// **'Save'**
  String get save;

  /// No description provided for @habits.
  ///
  /// In en, this message translates to:
  /// **'Habits'**
  String get habits;

  /// No description provided for @habitNew.
  ///
  /// In en, this message translates to:
  /// **'New habit'**
  String get habitNew;

  /// No description provided for @habitEdit.
  ///
  /// In en, this message translates to:
  /// **'Edit habit'**
  String get habitEdit;

  /// No description provided for @habitName.
  ///
  /// In en, this message translates to:
  /// **'Name'**
  String get habitName;

  /// No description provided for @habitNameHint.
  ///
  /// In en, this message translates to:
  /// **'e.g. Drink water'**
  String get habitNameHint;

  /// No description provided for @habitNameRequired.
  ///
  /// In en, this message translates to:
  /// **'Please enter a name'**
  String get habitNameRequired;

  /// No description provided for @habitDescription.
  ///
  /// In en, this message translates to:
  /// **'Description'**
  String get habitDescription;

  /// No description provided for @habitDescriptionHint.
  ///
  /// In en, this message translates to:
  /// **'Optional'**
  String get habitDescriptionHint;

  /// No description provided for @habitColor.
  ///
  /// In en, this message translates to:
  /// **'Color'**
  String get habitColor;

  /// No description provided for @habitIcon.
  ///
  /// In en, this message translates to:
  /// **'Icon'**
  String get habitIcon;

  /// No description provided for @habitEmptyTitle.
  ///
  /// In en, this message translates to:
  /// **'No habits yet'**
  String get habitEmptyTitle;

  /// No description provided for @habitEmptyBody.
  ///
  /// In en, this message translates to:
  /// **'Create your first habit and build a streak, one day at a time.'**
  String get habitEmptyBody;

  /// No description provided for @habitNoArchived.
  ///
  /// In en, this message translates to:
  /// **'No archived habits'**
  String get habitNoArchived;

  /// No description provided for @habitArchived.
  ///
  /// In en, this message translates to:
  /// **'Archived'**
  String get habitArchived;

  /// No description provided for @habitArchive.
  ///
  /// In en, this message translates to:
  /// **'Archive'**
  String get habitArchive;

  /// No description provided for @habitUnarchive.
  ///
  /// In en, this message translates to:
  /// **'Restore'**
  String get habitUnarchive;

  /// No description provided for @habitArchivedNote.
  ///
  /// In en, this message translates to:
  /// **'This habit is archived.'**
  String get habitArchivedNote;

  /// No description provided for @habitTodayProgress.
  ///
  /// In en, this message translates to:
  /// **'{done}/{total} done today'**
  String habitTodayProgress(int done, int total);

  /// No description provided for @habitDays.
  ///
  /// In en, this message translates to:
  /// **'{count, plural, =1{1 day} other{{count} days}}'**
  String habitDays(int count);

  /// No description provided for @habitCurrentStreak.
  ///
  /// In en, this message translates to:
  /// **'Current streak'**
  String get habitCurrentStreak;

  /// No description provided for @habitBestStreak.
  ///
  /// In en, this message translates to:
  /// **'Best streak'**
  String get habitBestStreak;

  /// No description provided for @habitTotal.
  ///
  /// In en, this message translates to:
  /// **'Total check-ins'**
  String get habitTotal;

  /// No description provided for @habitCompletionRate.
  ///
  /// In en, this message translates to:
  /// **'Completion rate'**
  String get habitCompletionRate;

  /// No description provided for @habitHistory.
  ///
  /// In en, this message translates to:
  /// **'History'**
  String get habitHistory;

  /// No description provided for @habitDeleteTitle.
  ///
  /// In en, this message translates to:
  /// **'Delete habit'**
  String get habitDeleteTitle;

  /// No description provided for @habitDeleteBody.
  ///
  /// In en, this message translates to:
  /// **'Delete \"{name}\" and all of its history? This cannot be undone.'**
  String habitDeleteBody(String name);

  /// No description provided for @designSystem.
  ///
  /// In en, this message translates to:
  /// **'Design system'**
  String get designSystem;

  /// No description provided for @designSystemSubtitle.
  ///
  /// In en, this message translates to:
  /// **'Colors, typography and components'**
  String get designSystemSubtitle;

  /// No description provided for @showPassword.
  ///
  /// In en, this message translates to:
  /// **'Show password'**
  String get showPassword;

  /// No description provided for @hidePassword.
  ///
  /// In en, this message translates to:
  /// **'Hide password'**
  String get hidePassword;
}

class _AppLocalizationsDelegate
    extends LocalizationsDelegate<AppLocalizations> {
  const _AppLocalizationsDelegate();

  @override
  Future<AppLocalizations> load(Locale locale) {
    return SynchronousFuture<AppLocalizations>(lookupAppLocalizations(locale));
  }

  @override
  bool isSupported(Locale locale) =>
      <String>['en', 'vi'].contains(locale.languageCode);

  @override
  bool shouldReload(_AppLocalizationsDelegate old) => false;
}

AppLocalizations lookupAppLocalizations(Locale locale) {
  // Lookup logic when only language code is specified.
  switch (locale.languageCode) {
    case 'en':
      return AppLocalizationsEn();
    case 'vi':
      return AppLocalizationsVi();
  }

  throw FlutterError(
      'AppLocalizations.delegate failed to load unsupported locale "$locale". This is likely '
      'an issue with the localizations generation tool. Please file an issue '
      'on GitHub with a reproducible sample app and the gen-l10n configuration '
      'that was used.');
}
