import 'package:get_it/get_it.dart';
import 'package:neuroloop/core/localization/bloc/language_bloc.dart';
import 'package:neuroloop/core/localization/language_repository.dart';
import 'package:neuroloop/core/platform/alarm_platform_service.dart';
import 'package:neuroloop/core/storage/app_storage.dart';
import 'package:neuroloop/core/theme/bloc/theme_bloc.dart';
import 'package:neuroloop/core/theme/theme_repository.dart';
import 'package:neuroloop/core/utils/id_generator.dart';
import 'package:neuroloop/core/utils/uuid_generator.dart';
import 'package:neuroloop/features/dashboard/data/repositories_impl/alarm_repository_impl.dart';
import 'package:neuroloop/features/dashboard/domain/repositories/alarm_repository.dart';
import 'package:neuroloop/features/dashboard/domain/usecases/cancel_alarm.dart';
import 'package:neuroloop/features/dashboard/domain/usecases/open_exact_alarm_settings.dart';
import 'package:neuroloop/features/dashboard/domain/usecases/request_notification_permission.dart';
import 'package:neuroloop/features/dashboard/domain/usecases/schedule_alarm.dart';
import 'package:neuroloop/features/dashboard/presentation/bloc/alarm_bloc.dart';
import 'package:neuroloop/features/reader/data/database/app_database.dart';
import 'package:neuroloop/features/reader/data/database/daos/books_dao.dart';
import 'package:neuroloop/features/reader/data/datasources/book_thumbnail_data_source.dart';
import 'package:neuroloop/features/reader/data/datasources/book_thumbnail_data_source_impl.dart';
import 'package:neuroloop/features/reader/data/datasources/books_local_data_source.dart';
import 'package:neuroloop/features/reader/data/datasources/books_local_data_source_impl.dart';
import 'package:neuroloop/features/reader/data/datasources/pdf_native_data_source.dart';
import 'package:neuroloop/features/reader/data/repositories/books_repository_impl.dart';
import 'package:neuroloop/features/reader/data/repositories/pdf_repository_impl.dart';
import 'package:neuroloop/features/reader/data/utils/document_type_resolver.dart';
import 'package:neuroloop/features/reader/domain/repository/books_repository.dart';
import 'package:neuroloop/features/reader/domain/repository/pdf_repository.dart';
import 'package:neuroloop/features/reader/domain/usecases/delete_book_usecase.dart';
import 'package:neuroloop/features/reader/domain/usecases/extract_text_usecase.dart';
import 'package:neuroloop/features/reader/domain/usecases/get_book_list_usecase.dart';
import 'package:neuroloop/features/reader/domain/usecases/get_book_thumbnail_use_case.dart';
import 'package:neuroloop/features/reader/domain/usecases/import_book_usecase.dart';
import 'package:neuroloop/features/reader/presentation/bloc/books_bloc/books_bloc.dart';
import 'package:neuroloop/features/reader/presentation/bloc/pdf_reader_bloc/pdf_bloc.dart';
import 'package:neuroloop/features/habit/data/datasources/habit_local_data_source.dart';
import 'package:neuroloop/features/habit/data/repositories/habit_repository_impl.dart';
import 'package:neuroloop/features/habit/domain/repositories/habit_repository.dart';
import 'package:neuroloop/features/habit/presentation/bloc/habit_bloc.dart';
import 'package:shared_preferences/shared_preferences.dart';

final getIt = GetIt.instance;

void configureHabitModule() {
  getIt.registerLazySingleton<HabitLocalDataSource>(
    () => HabitLocalDataSource(preferences: getIt<SharedPreferences>()),
  );

  getIt.registerLazySingleton<HabitRepository>(
    () => HabitRepositoryImpl(dataSource: getIt<HabitLocalDataSource>()),
  );

  getIt.registerFactory<HabitBloc>(
    () => HabitBloc(
      repository: getIt<HabitRepository>(),
      idGenerator: getIt<IdGenerator>(),
    ),
  );
}

Future<void> configureDependencies() async {
  await configureCoreModule();

  configureThemeModule();
  configureLanguageModule();
  configureAlarmModule();
  configureReaderModule();
  configureHabitModule();

  assert(getIt.isRegistered<ThemeBloc>());
  assert(getIt.isRegistered<BooksRepository>());
}

Future<void> configureCoreModule() async {
  final preferences = await SharedPreferences.getInstance();

  getIt.registerSingleton<SharedPreferences>(
    preferences,
  );

  getIt.registerLazySingleton<AppStorage>(
    () => const AppStorage(),
  );

  getIt.registerLazySingleton<IdGenerator>(
    () => const UuidGenerator(),
  );

  getIt.registerLazySingleton<AppDatabase>(
    AppDatabase.new,
  );
}

void configureAlarmModule() {
  getIt.registerLazySingleton<AlarmPlatformService>(
    () => AlarmPlatformService(),
  );

  getIt.registerLazySingleton<AlarmRepository>(
    () => AlarmRepositoryImpl(alarmPlatformService: getIt<AlarmPlatformService>()),
  );

  getIt.registerFactory<ScheduleAlarmUseCase>(() => ScheduleAlarmUseCase(repository: getIt<AlarmRepository>()));

  getIt.registerFactory<CancelAlarmUseCase>(() => CancelAlarmUseCase(repository: getIt<AlarmRepository>()));

  getIt.registerFactory<OpenExactAlarmSettingsUseCase>(
      () => OpenExactAlarmSettingsUseCase(repository: getIt<AlarmRepository>()));

  getIt.registerFactory<RequestNotificationPermissionUseCase>(
      () => RequestNotificationPermissionUseCase(repository: getIt<AlarmRepository>()));

  getIt.registerFactory<AlarmBloc>(
    () => AlarmBloc(
        scheduleAlarmUseCase: getIt<ScheduleAlarmUseCase>(),
        cancelAlarmUseCase: getIt<CancelAlarmUseCase>(),
        openExactAlarmSettingsUseCase: getIt<OpenExactAlarmSettingsUseCase>(),
        requestNotificationPermissionUseCase: getIt<RequestNotificationPermissionUseCase>()),
  );
}

void configureLanguageModule() {
  getIt.registerLazySingleton<LanguageRepository>(
    () => SharedPreferencesLanguageRepository(
      getIt<SharedPreferences>(),
    ),
  );

  getIt.registerFactory<LanguageBloc>(
    () => LanguageBloc(
      repository: getIt<LanguageRepository>(),
    ),
  );
}

void configureThemeModule() {
  getIt.registerLazySingleton<ThemeRepository>(
    () => SharedPreferencesThemeRepository(
      getIt<SharedPreferences>(),
    ),
  );

  getIt.registerFactory<ThemeBloc>(
    () => ThemeBloc(
      repository: getIt<ThemeRepository>(),
    ),
  );
}

void configureReaderModule() {
  getIt.registerLazySingleton<DocumentTypeResolver>(
    () => const DocumentTypeResolver(),
  );

  getIt.registerLazySingleton<BookThumbnailDataSource>(
    () => BookThumbnailDataSourceImpl(),
  );

  getIt.registerFactory<GetBookThumbnailUseCase>(
    () => GetBookThumbnailUseCase(
      repository: getIt<BooksRepository>(),
      bookThumbnailDataSource: getIt<BookThumbnailDataSource>(),
    ),
  );

  getIt.registerLazySingleton<BooksDao>(
    () => BooksDao(getIt<AppDatabase>()),
  );

  getIt.registerLazySingleton<BooksLocalDataSource>(
    () => BooksLocalDataSourceImpl(booksDao: getIt<BooksDao>()),
  );

  getIt.registerLazySingleton<BooksRepository>(
    () => BooksRepositoryImpl(
      storage: getIt<AppStorage>(),
      booksLocalDataSource: getIt<BooksLocalDataSource>(),
      idGenerator: getIt<IdGenerator>(),
    ),
  );

  getIt.registerFactory<ImportBookUseCase>(
    () => ImportBookUseCase(
      readerRepository: getIt<BooksRepository>(),
    ),
  );

  getIt.registerFactory<GetBookListUseCase>(
    () => GetBookListUseCase(
      readerRepository: getIt<BooksRepository>(),
    ),
  );

  getIt.registerFactory<DeleteBookUsecase>(
    () => DeleteBookUsecase(repository: getIt<BooksRepository>()),
  );

  getIt.registerLazySingleton<PdfNativeDataSource>(
    () => PdfNativeDataSource(),
  );

  getIt.registerLazySingleton<PdfRepository>(
    () => PdfRepositoryImpl(
      dataSource: getIt<PdfNativeDataSource>(),
      booksRepository: getIt<BooksRepository>(),
    ),
  );

  getIt.registerFactory<ExtractTextUseCase>(
    () => ExtractTextUseCase(repository: getIt<PdfRepository>()),
  );

  getIt.registerFactory<PdfReaderBloc>(
    () => PdfReaderBloc(extractTextUseCase: getIt<ExtractTextUseCase>()),
  );

  getIt.registerFactory<BooksBloc>(
    () => BooksBloc(
      importBookUseCase: getIt<ImportBookUseCase>(),
      getBookListUseCase: getIt<GetBookListUseCase>(),
      deleteBookUseCase: getIt<DeleteBookUsecase>(),
      getBookThumbnailUseCase: getIt<GetBookThumbnailUseCase>(),
    ),
  );
}
