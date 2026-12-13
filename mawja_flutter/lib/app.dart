import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'providers/music_provider.dart';
import 'screens/add_song_screen.dart';
import 'screens/home_screen.dart';
import 'screens/library_screen.dart';
import 'screens/search_screen.dart';
import 'widgets/mini_player.dart';

const mawjaBlack = Color(0xFF050507);
const mawjaSurface = Color(0xFF17171D);
const mawjaSurface2 = Color(0xFF24242B);
const mawjaTextMuted = Color(0xFFA1A1AA);
const mawjaAccent = Color(0xFFC9B2FF);

class MusicScope extends InheritedNotifier<MusicProvider> {
  const MusicScope({
    super.key,
    required MusicProvider notifier,
    required Widget child,
  }) : super(notifier: notifier, child: child);

  static MusicProvider of(BuildContext context) {
    final scope = context.dependOnInheritedWidgetOfExactType<MusicScope>();
    assert(scope != null, 'MusicScope is missing above this context.');
    return scope!.notifier!;
  }
}

class MawjaApp extends StatelessWidget {
  const MawjaApp({super.key, required this.music});

  final MusicProvider music;

  @override
  Widget build(BuildContext context) {
    final theme = ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      scaffoldBackgroundColor: mawjaBlack,
      colorScheme: const ColorScheme.dark(
        primary: mawjaAccent,
        secondary: Color(0xFF9C84F5),
        surface: mawjaSurface,
        onSurface: Colors.white,
      ),
      textTheme: const TextTheme(
        headlineMedium: TextStyle(
            color: Colors.white, fontWeight: FontWeight.w800, fontSize: 28),
        titleLarge: TextStyle(
            color: Colors.white, fontWeight: FontWeight.w700, fontSize: 21),
        titleMedium: TextStyle(
            color: Colors.white, fontWeight: FontWeight.w600, fontSize: 16),
        bodyMedium: TextStyle(color: Colors.white, fontSize: 14),
        bodySmall: TextStyle(color: mawjaTextMuted, fontSize: 12),
      ),
      appBarTheme: const AppBarTheme(
        backgroundColor: mawjaBlack,
        foregroundColor: Colors.white,
        centerTitle: false,
        elevation: 0,
      ),
      snackBarTheme: SnackBarThemeData(
        backgroundColor: mawjaSurface2,
        behavior: SnackBarBehavior.floating,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: mawjaSurface,
        hintStyle: const TextStyle(color: mawjaTextMuted),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(15),
          borderSide: BorderSide.none,
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(15),
          borderSide: BorderSide.none,
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(15),
          borderSide: const BorderSide(color: mawjaAccent, width: 1),
        ),
      ),
    );

    return MusicScope(
      notifier: music,
      child: MaterialApp(
        title: 'موجة',
        debugShowCheckedModeBanner: false,
        theme: theme,
        locale: const Locale('ar'),
        supportedLocales: const [Locale('ar'), Locale('en')],
        localizationsDelegates: const [
          GlobalMaterialLocalizations.delegate,
          GlobalWidgetsLocalizations.delegate,
          GlobalCupertinoLocalizations.delegate,
        ],
        builder: (context, child) => Directionality(
          textDirection: TextDirection.rtl,
          child: child ?? const SizedBox.shrink(),
        ),
        home: const MawjaShell(),
      ),
    );
  }
}

class MawjaShell extends StatefulWidget {
  const MawjaShell({super.key});

  @override
  State<MawjaShell> createState() => _MawjaShellState();
}

class _MawjaShellState extends State<MawjaShell> {
  int _tab = 0;

  @override
  Widget build(BuildContext context) {
    final pages = [
      const HomeScreen(),
      const SearchScreen(),
      const LibraryScreen(),
      AddSongScreen(onSaved: () => setState(() => _tab = 0)),
    ];

    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: IndexedStack(index: _tab, children: pages),
      ),
      bottomNavigationBar: SafeArea(
        top: false,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const MiniPlayer(),
            Container(
              height: 72,
              decoration: const BoxDecoration(
                color: Color(0xFF09090C),
                border: Border(top: BorderSide(color: Color(0xFF1F1F25))),
              ),
              child: Row(
                children: [
                  _NavigationItem(
                    label: 'الرئيسية',
                    icon: Icons.home_rounded,
                    selected: _tab == 0,
                    onTap: () => setState(() => _tab = 0),
                  ),
                  _NavigationItem(
                    label: 'بحث',
                    icon: Icons.search_rounded,
                    selected: _tab == 1,
                    onTap: () => setState(() => _tab = 1),
                  ),
                  _NavigationItem(
                    label: 'المكتبة',
                    icon: Icons.library_music_rounded,
                    selected: _tab == 2,
                    onTap: () => setState(() => _tab = 2),
                  ),
                  Expanded(
                    child: InkWell(
                      onTap: () => setState(() => _tab = 3),
                      child: Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Container(
                            width: 42,
                            height: 42,
                            decoration: BoxDecoration(
                              color: _tab == 3 ? mawjaAccent : Colors.white,
                              shape: BoxShape.circle,
                            ),
                            child: const Icon(Icons.add_rounded,
                                size: 29, color: Colors.black),
                          ),
                          const SizedBox(height: 2),
                          const Text('إضافة',
                              style: TextStyle(
                                  color: mawjaTextMuted, fontSize: 10)),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _NavigationItem extends StatelessWidget {
  const _NavigationItem({
    required this.label,
    required this.icon,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final IconData icon;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Expanded(
        child: InkWell(
          onTap: onTap,
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(icon,
                  size: 23,
                  color: selected ? Colors.white : mawjaTextMuted),
              const SizedBox(height: 5),
              Text(label,
                  style: TextStyle(
                    fontSize: 11,
                    fontWeight:
                        selected ? FontWeight.w700 : FontWeight.normal,
                    color: selected ? Colors.white : mawjaTextMuted,
                  )),
            ],
          ),
        ),
      );
}
