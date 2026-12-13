import 'package:flutter/material.dart';

import '../app.dart';
import '../models/playlist.dart';
import '../models/song.dart';
import '../widgets/artwork.dart';
import '../widgets/playlist_artwork.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';
import 'playlist_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  String _filter = 'الكل';

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final songs = music.songs;
    final custom = music.playlists.where((p) => !p.isSystemLiked).toList();
    final recent = songs.take(10).toList();

    return CustomScrollView(
      slivers: [
        SliverPadding(
          padding: const EdgeInsets.fromLTRB(20, 18, 20, 10),
          sliver: SliverToBoxAdapter(
            child: Row(
              children: [
                const Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('موجة', style: TextStyle(
                          fontSize: 29, fontWeight: FontWeight.w900)),
                      SizedBox(height: 4),
                      Text('موسيقاك، على مزاجك',
                          style: TextStyle(color: mawjaTextMuted, fontSize: 13)),
                    ],
                  ),
                ),
                Container(
                  width: 42,
                  height: 42,
                  decoration: BoxDecoration(
                    color: mawjaSurface,
                    borderRadius: BorderRadius.circular(15),
                  ),
                  child: const Icon(Icons.graphic_eq_rounded, color: mawjaAccent),
                ),
              ],
            ),
          ),
        ),
        SliverPadding(
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
          sliver: SliverToBoxAdapter(
            child: Row(
              children: ['الكل', 'الأغاني', 'القوائم'].map((item) {
                final selected = _filter == item;
                return Padding(
                  padding: const EdgeInsetsDirectional.only(end: 8),
                  child: ChoiceChip(
                    label: Text(item),
                    selected: selected,
                    onSelected: (_) => setState(() => _filter = item),
                    backgroundColor: mawjaSurface,
                    selectedColor: Colors.white,
                    labelStyle: TextStyle(
                      color: selected ? Colors.black : Colors.white,
                      fontWeight: FontWeight.w600,
                    ),
                    side: BorderSide.none,
                    showCheckmark: false,
                    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
                  ),
                );
              }).toList(),
            ),
          ),
        ),
        if (_filter != 'الأغاني')
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(20, 10, 20, 14),
            sliver: SliverToBoxAdapter(
              child: GridView.builder(
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                itemCount: 1 + custom.take(5).length,
                gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 2,
                  mainAxisExtent: 58,
                  crossAxisSpacing: 9,
                  mainAxisSpacing: 9,
                ),
                itemBuilder: (context, index) {
                  if (index == 0) {
                    final liked = music.playlists.firstWhere(
                      (p) => p.isSystemLiked,
                      orElse: () => const MawjaPlaylist(
                        id: 'liked',
                        title: 'أعجبتني',
                        isSystemLiked: true,
                        createdAt: 0,
                      ),
                    );
                    return _QuickPlaylistCard(
                      title: 'أعجبتني',
                      count: '${music.likedCount} أغنية',
                      art: const MawjaArtwork(isLiked: true, radius: 7),
                      onTap: () => _openPlaylist(context, liked),
                    );
                  }
                  final playlist = custom[index - 1];
                  return _QuickPlaylistCard(
                    title: playlist.title,
                    count: '${music.playlistTracks(playlist.id).length} أغنية',
                    art: PlaylistArtwork(
                      playlist: playlist,
                      provider: music,
                      size: 44,
                      radius: 7,
                    ),
                    onTap: () => _openPlaylist(context, playlist),
                  );
                },
              ),
            ),
          ),
        if (_filter != 'القوائم') ...[
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(20, 9, 20, 12),
            sliver: SliverToBoxAdapter(
              child: _SectionHeader(
                title: 'أضيف مؤخراً',
                subtitle: 'آخر ما أضفته إلى مكتبتك',
              ),
            ),
          ),
          if (recent.isEmpty)
            const SliverToBoxAdapter(child: SizedBox(height: 10))
          else
            SliverToBoxAdapter(
              child: SizedBox(
                height: 178,
                child: ListView.separated(
                  padding: const EdgeInsets.symmetric(horizontal: 20),
                  scrollDirection: Axis.horizontal,
                  itemCount: recent.length,
                  separatorBuilder: (_, __) => const SizedBox(width: 12),
                  itemBuilder: (context, index) {
                    final song = recent[index];
                    return _RecentSongCard(
                      song: song,
                      onTap: () => music.playSong(song, sourceQueue: recent),
                    );
                  },
                ),
              ),
            ),
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(20, 22, 20, 8),
            sliver: SliverToBoxAdapter(
              child: _SectionHeader(
                title: 'كل الأغاني',
                subtitle: '${songs.length} أغنية في مكتبتك',
              ),
            ),
          ),
          if (songs.isEmpty)
            const SliverToBoxAdapter(
              child: Padding(
                padding: EdgeInsets.fromLTRB(20, 28, 20, 80),
                child: Text(
                  'مكتبتك هادئة حالياً.\nأضف أول أغنية وابدأ رحلتك مع موجة.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: mawjaTextMuted, height: 1.8),
                ),
              ),
            )
          else
            SliverPadding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 100),
              sliver: SliverList.builder(
                itemCount: songs.take(8).length,
                itemBuilder: (context, index) {
                  final song = songs[index];
                  return SongTile(
                    song: song,
                    onTap: () => music.playSong(song, sourceQueue: songs),
                    onLike: () => music.toggleLiked(song),
                    onMenu: () => SongOptionsSheet.show(
                      context,
                      song: song,
                      provider: music,
                    ),
                  );
                },
              ),
            ),
        ],
        if (_filter == 'القوائم') ...[
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(20, 20, 20, 8),
            sliver: SliverToBoxAdapter(
              child: _SectionHeader(
                  title: 'قوائم التشغيل', subtitle: '${custom.length} قائمة'),
            ),
          ),
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 100),
            sliver: SliverList.builder(
              itemCount: custom.length,
              itemBuilder: (context, index) {
                final playlist = custom[index];
                return ListTile(
                  onTap: () => _openPlaylist(context, playlist),
                  leading: PlaylistArtwork(
                    playlist: playlist,
                    provider: music,
                    size: 54,
                  ),
                  title: Text(playlist.title),
                  subtitle: Text(
                    '${music.playlistTracks(playlist.id).length} أغنية',
                    style: const TextStyle(color: mawjaTextMuted),
                  ),
                  trailing: const Icon(Icons.chevron_left_rounded,
                      color: mawjaTextMuted),
                );
              },
            ),
          ),
        ],
      ],
    );
  }

  void _openPlaylist(BuildContext context, MawjaPlaylist playlist) {
    Navigator.of(context).push(MaterialPageRoute(
      builder: (_) => PlaylistScreen(playlist: playlist),
    ));
  }
}

class _QuickPlaylistCard extends StatelessWidget {
  const _QuickPlaylistCard({
    required this.title,
    required this.count,
    required this.art,
    required this.onTap,
  });

  final String title;
  final String count;
  final Widget art;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(9),
        child: Container(
          decoration: BoxDecoration(
            color: mawjaSurface2,
            borderRadius: BorderRadius.circular(9),
          ),
          padding: const EdgeInsets.all(6),
          child: Row(
            children: [
              SizedBox(width: 44, height: 44, child: art),
              const SizedBox(width: 9),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    Text(title,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                            fontSize: 12, fontWeight: FontWeight.w700)),
                    const SizedBox(height: 3),
                    Text(count,
                        style: const TextStyle(
                            color: mawjaTextMuted, fontSize: 10)),
                  ],
                ),
              ),
            ],
          ),
        ),
      );
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.title, required this.subtitle});

  final String title;
  final String subtitle;

  @override
  Widget build(BuildContext context) => Row(
        crossAxisAlignment: CrossAxisAlignment.end,
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title,
                    style: const TextStyle(
                        fontSize: 19, fontWeight: FontWeight.w800)),
                const SizedBox(height: 3),
                Text(subtitle,
                    style: const TextStyle(
                        fontSize: 11, color: mawjaTextMuted)),
              ],
            ),
          ),
          const Icon(Icons.chevron_left_rounded, color: mawjaTextMuted),
        ],
      );
}

class _RecentSongCard extends StatelessWidget {
  const _RecentSongCard({required this.song, required this.onTap});

  final Song song;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => SizedBox(
        width: 132,
        child: InkWell(
          onTap: onTap,
          borderRadius: BorderRadius.circular(12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              MawjaArtwork(path: song.coverPath, size: 132, radius: 10),
              const SizedBox(height: 8),
              Text(song.title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                      fontSize: 12, fontWeight: FontWeight.w700)),
              const SizedBox(height: 3),
              Text(song.artist,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                      color: mawjaTextMuted, fontSize: 11)),
            ],
          ),
        ),
      );
}
