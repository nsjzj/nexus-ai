import 'package:flutter/material.dart';

import '../models/playlist.dart';
import '../providers/music_provider.dart';
import 'artwork.dart';

class PlaylistArtwork extends StatelessWidget {
  const PlaylistArtwork({
    super.key,
    required this.playlist,
    required this.provider,
    this.size,
    this.radius = 10,
  });

  final MawjaPlaylist playlist;
  final MusicProvider provider;
  final double? size;
  final double radius;

  @override
  Widget build(BuildContext context) {
    final tracks = provider.playlistTracks(playlist.id);
    final firstSong = tracks.isEmpty ? null : tracks.first;
    return MawjaArtwork(
      size: size,
      radius: radius,
      isLiked: playlist.isSystemLiked,
      path: playlist.isSystemLiked ? null : (playlist.coverPath ?? firstSong?.coverPath),
    );
  }
}
