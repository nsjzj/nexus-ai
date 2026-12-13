import 'package:flutter/material.dart';

import '../app.dart';
import '../models/song.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';

class LibraryCollectionScreen extends StatelessWidget {
  const LibraryCollectionScreen({
    super.key,
    required this.title,
    required this.songs,
    this.circularArtwork = false,
  });

  final String title;
  final List<Song> songs;
  final bool circularArtwork;

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    return Scaffold(
      backgroundColor: mawjaBlack,
      appBar: AppBar(title: Text(title)),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(4, 12, 4, 16),
            child: Text(
              '${songs.length} أغنية',
              style: const TextStyle(color: mawjaTextMuted, fontSize: 12),
            ),
          ),
          for (final song in songs)
            SongTile(
              song: song,
              onTap: () => music.playSong(song, sourceQueue: songs),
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
