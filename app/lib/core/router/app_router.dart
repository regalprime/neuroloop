import 'package:go_router/go_router.dart';
import 'package:neuroloop/core/design_system/gallery/design_system_gallery.dart';
import 'package:neuroloop/features/dashboard/presentation/dashboard_scope.dart';
import 'package:neuroloop/features/dashboard/presentation/dashboard_view.dart';
import 'package:neuroloop/features/habit/presentation/pages/habits_view.dart';
import 'package:neuroloop/features/habit/presentation/providers/habit_scope.dart';
import 'package:neuroloop/features/mini_game/wheel/presentation/wheel_view.dart';
import 'package:neuroloop/features/navigation/presentation/navigation_view.dart';
import 'package:neuroloop/features/reader/presentation/pages/books_view.dart';
import 'package:neuroloop/features/reader/presentation/pages/pdf_reader_view.dart';
import 'package:neuroloop/features/reader/presentation/providers/books_scope.dart';
import 'package:neuroloop/features/reader/presentation/providers/pdf_reader_scope.dart';
import 'package:neuroloop/features/settings/presentation/language_picker_screen.dart';
import 'package:neuroloop/features/settings/presentation/setting_screen.dart';
import 'package:neuroloop/features/settings/presentation/theme_picker_screen.dart';
import 'package:neuroloop/main/app/app_shell.dart';

import 'app_routes.dart';

class AppRouter {
  AppRouter._();

  static final GoRouter config = GoRouter(
    initialLocation: AppRoutes.dashboard,
    routes: [
      StatefulShellRoute.indexedStack(
        builder: (
          context,
          state,
          navigationShell,
        ) {
          return AppShell(
            navigationShell: navigationShell,
          );
        },
        branches: [
          _dashboardBranch(),
          _habitBranch(),
          _wheelBranch(),
          _readerBranch(),
          _navigationBranch(),
          _settingsBranch(),
        ],
      ),
      GoRoute(
        path: AppRoutes.pdfViewer,
        builder: (context, state) {
          final bookId = state.extra as String;

          return PdfReaderScope(
            bookId: bookId,
            child: const PdfReaderView(),
          );
        },
      ),
    ],
  );

  static StatefulShellBranch _dashboardBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.dashboard,
          builder: (context, state) {
            return const DashboardScope(
              child: DashboardView(),
            );
          },
        ),
      ],
    );
  }

  static StatefulShellBranch _habitBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.habits,
          builder: (context, state) {
            return const HabitScope(
              child: HabitsView(),
            );
          },
        ),
      ],
    );
  }

  static StatefulShellBranch _wheelBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.wheel,
          builder: (context, state) {
            return WheelView();
          },
        ),
      ],
    );
  }

  static StatefulShellBranch _readerBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.books,
          builder: (context, state) {
            return const BooksScope(
              child: BooksView(),
            );
          },
        ),
      ],
    );
  }

  static StatefulShellBranch _navigationBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.navigation,
          builder: (context, state) => const NavigationView(),
        ),
      ],
    );
  }

  static StatefulShellBranch _settingsBranch() {
    return StatefulShellBranch(
      routes: [
        GoRoute(
          path: AppRoutes.settings,
          builder: (_, __) => const SettingScreen(),
          routes: [
            GoRoute(
              path: 'theme',
              builder: (_, __) => const ThemePickerScreen(),
            ),
            GoRoute(
              path: 'language',
              builder: (_, __) => const LanguagePickerScreen(),
            ),
            GoRoute(
              path: 'design-system',
              builder: (_, __) => const DesignSystemGallery(),
            ),
          ],
        ),
      ],
    );
  }
}
