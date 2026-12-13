import 'dart:io';

import 'package:flutter/material.dart';
import 'package:just_audio/just_audio.dart';
import 'package:palette_generator/palette_generator.dart';

import '../app.dart';
import '../screens/full_player_screen.dart';
import 'artwork.dart';

final Map<String, Future<Color>> _toneCache = {};

Future<Color> _coverTone(String path) {
  return _toneCache.putIfAbsent(path, () async {
    try {
      final palette = await PaletteGenerator.fromImageProvider(
        FileImage(File(path)),
        size: const Size(90, 90),
        maximumColorCount: 12,
      );
      final source = palette.dominantColor?.color ??
          palette.vibrantColor?.color ??
          const Color(0xFF42364F);
      return HSLColor.fromColor(source)
          .withLightness(.115)
          .withSaturation(.48)
          .toColor();
    } catch (_) {
      return const Color(0xFF24212C);
    }
  });
}

class MiniPlayer extends StatelessWidget {
  const MiniPlayer({super.key});

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final song = music.currentSong;
    if (song == null) return const SizedBox.shrink();

    final player = music.audioHandler.player;
    return FutureBuilder<Color>(
      future: _coverTone(song.coverPath),
      builder: (context, toneSnapshot) {
        final tone = toneSnapshot.data ?? const Color(0xFF22212A);
        return Container(
          margin: const EdgeInsets.fromLTRB(8, 0, 8, 7),
          decoration: BoxDecoration(
            color: tone,
            borderRadius: BorderRadius.circular(13),
            border: Border.all(color: Colors.white.withOpacity(.06)),
          ),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              SizedBox(
                height: 58,
                child: Row(
                  children: [
                    Expanded(
                      child: InkWell(
                        borderRadius: BorderRadius.circular(13),
                        onTap: () => Navigator.of(context).push(
                          MaterialPageRoute(
                              builder: (_) => const FullPlayerScreen()),
                        ),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 8),
                          child: Row(
                            children: [
                              MawjaArtwork(
                                  path: song.coverPath, size: 42, radius: 6),
                              const SizedBox(width: 10),
                              Expanded(
                                child: Column(
                                  mainAxisAlignment: MainAxisAlignment.center,
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(song.title,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                            fontWeight: FontWeight.w800,
                                            fontSize: 12)),
                                    const SizedBox(height: 3),
                                    Text(song.artist,
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: const TextStyle(
                                            color: Colors.white70,
                                            fontSize: 10)),
                                  ],
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                    IconButton(
                      visualDensity: VisualDensity.compact,
                      tooltip: 'السابق',
                      onPressed: music.audioHandler.skipToPrevious,
                      icon: const Icon(Icons.skip_previous_rounded,
                          color: Colors.white, size: 24),
                    ),
                    StreamBuilder<PlayerState>(
                      stream: player.playerStateStream,
                      builder: (context, snapshot) {
                        final playing = snapshot.data?.playing ?? false;
                        return IconButton(
                          onPressed: music.togglePlayback,
                          icon: Icon(
                            playing
                                ? Icons.pause_rounded
                                : Icons.play_arrow_rounded,
                            color: Colors.white,
                            size: 26,
                          ),
                        );
                      },
                    ),
                    IconButton(
                      onPressed: music.playNext,
                      icon: const Icon(Icons.skip_next_rounded,
                          color: Colors.white, size: 25),
                    ),
                  ],
                ),
              ),
              StreamBuilder<Duration>(
                stream: player.positionStream,
                builder: (context, positionSnapshot) {
                  return StreamBuilder<Duration?>(
                    stream: player.durationStream,
                    builder: (context, durationSnapshot) {
                      final duration = durationSnapshot.data ?? song.duration;
                      final position = positionSnapshot.data ?? Duration.zero;
                      final value = duration.inMilliseconds <= 0
                          ? 0.0
                          : (position.inMilliseconds / duration.inMilliseconds)
                              .clamp(0.0, 1.0);
                      return ClipRRect(
                        borderRadius: const BorderRadius.vertical(
                            bottom: Radius.circular(13)),
                        child: LinearProgressIndicator(
                          value: value,
                          minHeight: 2,
                          backgroundColor: Colors.white.withOpacity(.12),
                          valueColor: const AlwaysStoppedAnimation<Color>(
                              Colors.white),
                        ),
                      );
                    },
                  );
                },
              ),
            ],
          ),
        );
      },
    );
  }
}
