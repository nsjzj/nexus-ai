import 'package:flutter/material.dart';

import '../app.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key});

  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final _controller = TextEditingController();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final query = _controller.text.trim().toLowerCase();
    final songs = music.songs.where((song) {
      if (query.isEmpty) return false;
      return song.title.toLowerCase().contains(query) ||
          song.artist.toLowerCase().contains(query) ||
          song.album.toLowerCase().contains(query);
    }).toList();
    final playlists = music.playlists
        .where((playlist) =>
            !playlist.isSystemLiked &&
            query.isNotEmpty &&
            playlist.title.toLowerCase().contains(query))
        .toList();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Padding(
          padding: EdgeInsets.fromLTRB(20, 24, 20, 16),
          child: Text('بحث',
              style: TextStyle(fontSize: 28, fontWeight: FontWeight.w900)),
        ),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 18),
          child: TextField(
            controller: _controller,
            onChanged: (_) => setState(() {}),
            autofocus: false,
            textInputAction: TextInputAction.search,
            decoration: InputDecoration(
              hintText: 'ابحث عن أغنية، فنان أو قائمة...',
              prefixIcon: const Icon(Icons.search_rounded),
              suffixIcon: query.isEmpty
                  ? null
                  : IconButton(
                      onPressed: () {
                        _controller.clear();
                        setState(() {});
                      },
                      icon: const Icon(Icons.close_rounded),
                    ),
            ),
          ),
        ),
        const SizedBox(height: 18),
        Expanded(
          child: query.isEmpty
              ? const Center(
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(Icons.search_rounded,
                          size: 48, color: mawjaTextMuted),
                      SizedBox(height: 12),
                      Text('ابحث داخل مكتبتك',
                          style: TextStyle(color: mawjaTextMuted)),
                    ],
                  ),
                )
              : ListView(
                  padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
                  children: [
                    if (playlists.isNotEmpty) ...[
                      const Text('قوائم التشغيل',
                          style: TextStyle(
                              fontSize: 17, fontWeight: FontWeight.w800)),
                      const SizedBox(height: 8),
                      for (final playlist in playlists)
                        ListTile(
                          leading: const Icon(Icons.queue_music_rounded),
                          title: Text(playlist.title),
                          subtitle: Text(
                              '${music.playlistTracks(playlist.id).length} أغنية'),
                          onTap: () {
                            Navigator.of(context).push(MaterialPageRoute(
                              builder: (_) =>
                                  _PlaylistSearchResult(playlist: playlist),
                            ));
                          },
                        ),
                      const SizedBox(height: 14),
                    ],
                    Text('الأغاني (${songs.length})',
                        style: const TextStyle(
                            fontSize: 17, fontWeight: FontWeight.w800)),
                    const SizedBox(height: 8),
                    if (songs.isEmpty)
                      const Padding(
                        padding: EdgeInsets.all(18),
                        child: Text('ما لقينا نتائج مطابقة.',
                            style: TextStyle(color: mawjaTextMuted)),
                      )
                    else
                      for (final song in songs)
                        SongTile(
                          song: song,
                          onTap: () =>
                              music.playSong(song, sourceQueue: songs),
                          onLike: () => music.toggleLiked(song),
                          onMenu: () => SongOptionsSheet.show(
                            context,
                            song: song,
                            provider: music,
                          ),
                        ),
                  ],
                ),
        ),
      ],
    );
  }
}

class _PlaylistSearchResult extends StatelessWidget {
  const _PlaylistSearchResult({required this.playlist});

  final dynamic playlist;

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final tracks = music.playlistTracks(playlist.id);
    return Scaffold(
      backgroundColor: mawjaBlack,
      appBar: AppBar(title: Text(playlist.title)),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          for (final song in tracks)
            SongTile(
              song: song,
              onTap: () => music.playSong(song, sourceQueue: tracks),
              onLike: () => music.toggleLiked(song),
              onMenu: () => SongOptionsSheet.show(
                context,
                song: song,
                provider: music,
              ),
            ),
        ],
      ),
    );
  }
}
