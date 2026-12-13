import 'package:audio_service/audio_service.dart';
import 'package:just_audio/just_audio.dart';

import '../models/song.dart';

class MawjaAudioHandler extends BaseAudioHandler with QueueHandler, SeekHandler {
  final AudioPlayer player = AudioPlayer();

  MawjaAudioHandler() {
    player.playbackEventStream.listen(_broadcastState);
    player.currentIndexStream.listen((index) {
      final items = queue.value;
      if (index != null && index >= 0 && index < items.length) {
        mediaItem.add(items[index]);
      }
    });
    player.errorStream.listen((error) {
      playbackState.add(playbackState.value.copyWith(
        processingState: AudioProcessingState.error,
      ));
    });
  }

  MediaItem _toMediaItem(Song song) => MediaItem(
        id: song.id,
        title: song.title,
        artist: song.artist,
        album: song.album.isEmpty ? 'موجة' : song.album,
        duration: song.duration,
        artUri: Uri.file(song.coverPath),
      );

  Future<void> setQueue(
    List<Song> songs, {
    int initialIndex = 0,
    Duration initialPosition = Duration.zero,
    bool autoPlay = false,
  }) async {
    if (songs.isEmpty) {
      await stop();
      queue.add(const []);
      mediaItem.add(null);
      return;
    }
    final safeIndex = initialIndex.clamp(0, songs.length - 1).toInt();
    final items = songs.map(_toMediaItem).toList(growable: false);
    queue.add(items);
    await player.setAudioSources(
      [
        for (var i = 0; i < songs.length; i++)
          AudioSource.file(songs[i].filePath, tag: items[i]),
      ],
      initialIndex: safeIndex,
      initialPosition: initialPosition,
    );
    mediaItem.add(items[safeIndex]);
    if (autoPlay) await play();
  }

  void _broadcastState(PlaybackEvent event) {
    final state = player.processingState;
    final processingState = switch (state) {
      ProcessingState.idle => AudioProcessingState.idle,
      ProcessingState.loading => AudioProcessingState.loading,
      ProcessingState.buffering => AudioProcessingState.buffering,
      ProcessingState.ready => AudioProcessingState.ready,
      ProcessingState.completed => AudioProcessingState.completed,
    };
    playbackState.add(PlaybackState(
      controls: [
        MediaControl.custom(
          androidIcon: 'drawable/ic_shuffle',
          label: 'عشوائي',
          name: 'toggleShuffle',
        ),
        MediaControl.skipToPrevious,
        if (player.playing) MediaControl.pause else MediaControl.play,
        MediaControl.skipToNext,
        MediaControl.custom(
          androidIcon: 'drawable/ic_favorite',
          label: 'إعجاب',
          name: 'toggleLike',
        ),
      ],
      systemActions: const {MediaAction.seek},
      androidCompactActionIndices: const [1, 2, 3],
      processingState: processingState,
      playing: player.playing,
      updatePosition: player.position,
      bufferedPosition: event.bufferedPosition,
      speed: player.speed,
      shuffleMode: player.shuffleModeEnabled
          ? AudioServiceShuffleMode.all
          : AudioServiceShuffleMode.none,
      repeatMode: switch (player.loopMode) {
        LoopMode.off => AudioServiceRepeatMode.none,
        LoopMode.one => AudioServiceRepeatMode.one,
        LoopMode.all => AudioServiceRepeatMode.all,
      },
      queueIndex: player.currentIndex,
    ));
  }

  @override
  Future<dynamic> customAction(
      String name, [Map<String, dynamic>? extras]) async {
    switch (name) {
      case 'toggleShuffle':
        final enabled = !player.shuffleModeEnabled;
        await player.setShuffleModeEnabled(enabled);
        if (playbackState.hasValue) {
          playbackState.add(playbackState.value.copyWith(
            shuffleMode: enabled
                ? AudioServiceShuffleMode.all
                : AudioServiceShuffleMode.none,
          ));
        }
        break;
      case 'toggleLike':
        final current = mediaItem.value;
        if (current != null) {
          customEvent.add({
            'type': 'toggleLike',
            'mediaId': current.id,
          });
        }
        break;
    }
  }

  @override
  Future<void> play() => player.play();

  @override
  Future<void> pause() => player.pause();

  @override
  Future<void> seek(Duration position) => player.seek(position);

  @override
  Future<void> skipToNext() async {
    if (player.hasNext) await player.seekToNext();
  }

  @override
  Future<void> skipToPrevious() async {
    if (player.hasPrevious) {
      await player.seekToPrevious();
    } else {
      await player.seek(Duration.zero);
    }
  }

  @override
  Future<void> stop() async {
    await player.stop();
    await super.stop();
  }

  @override
  Future<void> setRepeatMode(AudioServiceRepeatMode repeatMode) async {
    switch (repeatMode) {
      case AudioServiceRepeatMode.none:
        await player.setLoopMode(LoopMode.off);
      case AudioServiceRepeatMode.one:
        await player.setLoopMode(LoopMode.one);
      case AudioServiceRepeatMode.all:
      case AudioServiceRepeatMode.group:
        await player.setLoopMode(LoopMode.all);
    }
  }

  @override
  Future<void> setShuffleMode(AudioServiceShuffleMode shuffleMode) =>
      player.setShuffleModeEnabled(shuffleMode == AudioServiceShuffleMode.all);
}
