import 'package:flutter/material.dart';

import '../app.dart';
import '../models/playlist.dart';
import '../models/song.dart';
import '../providers/music_provider.dart';
import '../widgets/artwork.dart';
import '../widgets/playlist_artwork.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';
import 'add_song_screen.dart';
import 'history_screen.dart';
import 'library_collection_screen.dart';
import 'playlist_screen.dart';

class LibraryScreen extends StatefulWidget {
  const LibraryScreen({super.key});

  @override
  State<LibraryScreen> createState() => _LibraryScreenState();
}

class _LibraryScreenState extends State<LibraryScreen> {
  String _filter = 'قوائم التشغيل';
  bool _searching = false;
  final _search = TextEditingController();

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final query = _search.text.trim().toLowerCase();
    final playlists = music.playlists
        .where((p) =>
            p.isSystemLiked || p.title.toLowerCase().contains(query))
        .toList();
    final songs = music.songs
        .where((s) =>
            s.title.toLowerCase().contains(query) ||
            s.artist.toLowerCase().contains(query) ||
            s.album.toLowerCase().contains(query))
        .toList();

    return Stack(
      children: [
        Column(
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 18, 14, 14),
              child: Row(
                children: [
                  const Expanded(
                    child: Text('المكتبة',
                        style: TextStyle(
                            fontSize: 28, fontWeight: FontWeight.w900)),
                  ),
                  IconButton(
                    tooltip: 'سجل الاستماع',
                    onPressed: () => Navigator.of(context).push(
                      MaterialPageRoute(
                        builder: (_) => const HistoryScreen(),
                      ),
                    ),
                    icon: const Icon(Icons.history_rounded),
                  ),
                  IconButton(
                    tooltip: 'بحث في المكتبة',
                    onPressed: () => setState(() {
                      _searching = !_searching;
                      _search.clear();
                    }),
                    icon: Icon(_searching
                        ? Icons.close_rounded
                        : Icons.search_rounded),
                  ),
                ],
              ),
            ),
            if (_searching)
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
                child: TextField(
                  controller: _search,
                  onChanged: (_) => setState(() {}),
                  autofocus: true,
                  decoration: const InputDecoration(
                    hintText: 'ابحث عن أغنية أو قائمة...',
                    prefixIcon: Icon(Icons.search_rounded),
                  ),
                ),
              ),
            SizedBox(
              height: 48,
              child: ListView(
                padding: const EdgeInsets.symmetric(horizontal: 18),
                scrollDirection: Axis.horizontal,
                children: [
                  for (final item in [
                    'قوائم التشغيل',
                    'الأغاني',
                    'الألبومات',
                    'الفنانون',
                  ])
                    Padding(
                      padding: const EdgeInsetsDirectional.only(end: 8),
                      child: _FilterPill(
                        text: item,
                        selected: _filter == item,
                        onTap: () => setState(() => _filter = item),
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(height: 6),
            Expanded(
              child: switch (_filter) {
                'قوائم التشغيل' => _PlaylistList(
                    playlists: playlists,
                    provider: music,
                    onTap: (playlist) => _openPlaylist(context, playlist),
                  ),
                'الأغاني' => _SongsList(songs: songs, provider: music),
                'الألبومات' => _GroupedList(
                    groups: _group(songs, (song) =>
                        song.album.trim().isEmpty ? 'بدون ألبوم' : song.album),
                    provider: music,
                    circular: false,
                  ),
                _ => _GroupedList(
                    groups: _group(songs, (song) => song.artist),
                    provider: music,
                    circular: true,
                  ),
              },
            ),
          ],
        ),
        Positioned(
          bottom: 16,
          left: 18,
          child: FilledButton.icon(
            onPressed: () => _showAddOptions(context, music),
            style: FilledButton.styleFrom(
              backgroundColor: Colors.white,
              foregroundColor: Colors.black,
              padding: const EdgeInsets.symmetric(
                  horizontal: 18, vertical: 13),
            ),
            icon: const Icon(Icons.add_rounded),
            label: const Text('جديدة / رفع',
                style: TextStyle(fontWeight: FontWeight.w800)),
          ),
        ),
      ],
    );
  }

  Map<String, List<Song>> _group(
      List<Song> songs, String Function(Song) keyOf) {
    final result = <String, List<Song>>{};
    for (final song in songs) {
      final key = keyOf(song).trim();
      result.putIfAbsent(key.isEmpty ? 'غير معروف' : key, () => []).add(song);
    }
    return result;
  }

  Future<void> _showAddOptions(
      BuildContext context, MusicProvider music) async {
    final action = await showModalBottomSheet<String>(
      context: context,
      backgroundColor: mawjaSurface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
      ),
      builder: (sheetContext) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Padding(
              padding: EdgeInsets.fromLTRB(20, 18, 20, 8),
              child: Text(
                'إضافة إلى مكتبتك',
                style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800),
              ),
            ),
            ListTile(
              leading: const Icon(Icons.audio_file_rounded),
              title: const Text('رفع أغاني من الهاتف'),
              subtitle: const Text('اختر أغنية واحدة أو عدة ملفات'),
              onTap: () => Navigator.pop(sheetContext, 'upload'),
            ),
            ListTile(
              leading: const Icon(Icons.playlist_add_rounded),
              title: const Text('إنشاء قائمة تشغيل'),
              onTap: () => Navigator.pop(sheetContext, 'playlist'),
            ),
            const SizedBox(height: 8),
          ],
        ),
      ),
    );
    if (!context.mounted) return;
    if (action == 'playlist') {
      await _createPlaylist(context, music);
    } else if (action == 'upload') {
      await Navigator.of(context).push(
        MaterialPageRoute(
          builder: (pageContext) => AddSongScreen(
            onSaved: () {
              if (pageContext.mounted) {
                Navigator.of(pageContext).pop();
              }
            },
          ),
        ),
      );
    }
  }

  Future<void> _createPlaylist(
      BuildContext context, MusicProvider music) async {
    final controller = TextEditingController();
    final result = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: mawjaSurface2,
        title: const Text('قائمة تشغيل جديدة'),
        content: TextField(
          controller: controller,
          autofocus: true,
          maxLength: 40,
          decoration: const InputDecoration(hintText: 'اسم القائمة'),
        ),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('إلغاء')),
          FilledButton(
              onPressed: () =>
                  Navigator.pop(context, controller.text.trim().isNotEmpty),
              child: const Text('إنشاء')),
        ],
      ),
    );
    if (result == true) await music.createPlaylist(controller.text);
    controller.dispose();
  }

  void _openPlaylist(BuildContext context, MawjaPlaylist playlist) {
    Navigator.of(context).push(MaterialPageRoute(
      builder: (_) => PlaylistScreen(playlist: playlist),
    ));
  }
}

class _FilterPill extends StatelessWidget {
  const _FilterPill({
    required this.text,
    required this.selected,
    required this.onTap,
  });

  final String text;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => ChoiceChip(
        label: Text(text),
        selected: selected,
        onSelected: (_) => onTap(),
        backgroundColor: mawjaSurface,
        selectedColor: Colors.white,
        labelStyle: TextStyle(
          color: selected ? Colors.black : Colors.white,
          fontWeight: FontWeight.w700,
        ),
        showCheckmark: false,
        side: BorderSide.none,
      );
}

class _PlaylistList extends StatelessWidget {
  const _PlaylistList({
    required this.playlists,
    required this.provider,
    required this.onTap,
  });

  final List<MawjaPlaylist> playlists;
  final MusicProvider provider;
  final ValueChanged<MawjaPlaylist> onTap;

  @override
  Widget build(BuildContext context) {
    if (playlists.isEmpty) {
      return const Center(
        child: Text('ما عندك قوائم بعد.',
            style: TextStyle(color: mawjaTextMuted)),
      );
    }
    final liked = playlists.where((p) => p.isSystemLiked).toList();
    final custom = playlists.where((p) => !p.isSystemLiked).toList();

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 90),
      children: [
        for (final playlist in liked)
          _PlaylistRow(
            playlist: playlist,
            provider: provider,
            pinned: true,
            onTap: () => onTap(playlist),
          ),
        if (custom.isNotEmpty)
          const Padding(
            padding: EdgeInsets.fromLTRB(5, 22, 5, 8),
            child: Text('قوائمك',
                style: TextStyle(
                    color: mawjaTextMuted,
                    fontWeight: FontWeight.w700,
                    fontSize: 12)),
          ),
        for (final playlist in custom)
          _PlaylistRow(
            playlist: playlist,
            provider: provider,
            onTap: () => onTap(playlist),
          ),
      ],
    );
  }
}

class _PlaylistRow extends StatelessWidget {
  const _PlaylistRow({
    required this.playlist,
    required this.provider,
    required this.onTap,
    this.pinned = false,
  });

  final MawjaPlaylist playlist;
  final MusicProvider provider;
  final VoidCallback onTap;
  final bool pinned;

  @override
  Widget build(BuildContext context) => ListTile(
        contentPadding: const EdgeInsets.symmetric(horizontal: 3, vertical: 2),
        onTap: onTap,
        leading: PlaylistArtwork(
          playlist: playlist,
          provider: provider,
          size: 56,
          radius: 7,
        ),
        title: Row(
          children: [
            Flexible(
              child: Text(playlist.title,
                  maxLines: 1, overflow: TextOverflow.ellipsis),
            ),
            if (pinned) ...[
              const SizedBox(width: 7),
              const Icon(Icons.push_pin_rounded,
                  size: 14, color: mawjaTextMuted),
            ],
          ],
        ),
        subtitle: Text(
          playlist.isSystemLiked
              ? 'قائمة مثبّتة • ${provider.likedCount} أغنية'
              : '${provider.playlistTracks(playlist.id).length} أغنية',
          style: const TextStyle(color: mawjaTextMuted, fontSize: 12),
        ),
        trailing: const Icon(Icons.more_vert_rounded, color: mawjaTextMuted),
      );
}

class _SongsList extends StatelessWidget {
  const _SongsList({required this.songs, required this.provider});

  final List<Song> songs;
  final MusicProvider provider;

  @override
  Widget build(BuildContext context) {
    if (songs.isEmpty) {
      return const Center(
        child: Text('ما فيه أغاني مطابقة.',
            style: TextStyle(color: mawjaTextMuted)),
      );
    }
    return ListView.builder(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 90),
      itemCount: songs.length,
      itemBuilder: (context, index) {
        final song = songs[index];
        return SongTile(
          song: song,
          onTap: () => provider.playSong(song, sourceQueue: songs),
          onLike: () => provider.toggleLiked(song),
          onMenu: () => SongOptionsSheet.show(
            context,
            song: song,
            provider: provider,
          ),
        );
      },
    );
  }
}

class _GroupedList extends StatelessWidget {
  const _GroupedList({
    required this.groups,
    required this.provider,
    required this.circular,
  });

  final Map<String, List<Song>> groups;
  final MusicProvider provider;
  final bool circular;

  @override
  Widget build(BuildContext context) {
    if (groups.isEmpty) {
      return const Center(
        child: Text('ما فيه عناصر لعرضها بعد.',
            style: TextStyle(color: mawjaTextMuted)),
      );
    }
    final keys = groups.keys.toList();
    return ListView.builder(
      padding: const EdgeInsets.fromLTRB(16, 0, 16, 90),
      itemCount: keys.length,
      itemBuilder: (context, index) {
        final name = keys[index];
        final tracks = groups[name]!;
        final first = tracks.first;
        return ListTile(
          contentPadding:
              const EdgeInsets.symmetric(horizontal: 4, vertical: 3),
          leading: ClipRRect(
            borderRadius:
                BorderRadius.circular(circular ? 32 : 8),
            child: MawjaArtwork(
              path: first.coverPath,
              size: 54,
              radius: circular ? 28 : 8,
            ),
          ),
          title: Text(name,
              maxLines: 1, overflow: TextOverflow.ellipsis),
          subtitle: Text(
            circular
                ? '${tracks.length} أغنية • فنان'
                : '${tracks.length} أغنية • ألبوم',
            style: const TextStyle(color: mawjaTextMuted, fontSize: 12),
          ),
          onTap: () => Navigator.of(context).push(MaterialPageRoute(
            builder: (_) => LibraryCollectionScreen(
              title: name,
              songs: tracks,
              circularArtwork: circular,
            ),
          )),
        );
      },
    );
  }
}
