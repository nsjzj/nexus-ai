import 'dart:async';
import 'dart:io';
import 'dart:typed_data';

import 'package:flutter/foundation.dart';
import 'package:just_audio/just_audio.dart';
import 'package:permission_handler/permission_handler.dart';

import '../models/playlist.dart';
import '../models/song.dart';
import '../services/database_service.dart';
import '../services/file_storage_service.dart';
import '../services/mawja_audio_handler.dart';

class MusicProvider extends ChangeNotifier {
  MusicProvider({
    required this.audioHandler,
    DatabaseService? database,
    FileStorageService? storage,
  })  : _database = database ?? DatabaseService.instance,
        _storage = storage ?? FileStorageService();

  final MawjaAudioHandler audioHandler;
  final DatabaseService _database;
  final FileStorageService _storage;

  List<Song> _songs = [];
  List<Song> _historySongs = [];
  List<MawjaPlaylist> _playlists = [];
  final Map<String, List<Song>> _playlistTracks = {};
  List<Song> _queueSongs = [];
  StreamSubscription? _mediaSubscription;
  StreamSubscription? _customEventSubscription;
  bool _isReady = false;
  Song? _currentSong;
  String? _activePlaylistId;

  List<Song> get songs => List.unmodifiable(_songs);
  List<Song> get historySongs => List.unmodifiable(_historySongs);
  List<MawjaPlaylist> get playlists => List.unmodifiable(_playlists);
  Song? get currentSong => _currentSong;
  bool get isReady => _isReady;
  String? get activePlaylistId => _activePlaylistId;
  int get likedCount => _songs.where((song) => song.isLiked).length;

  List<Song> playlistTracks(String playlistId) =>
      List.unmodifiable(_playlistTracks[playlistId] ?? const <Song>[]);

  Future<void> init() async {
    _songs = await _database.getSongs();
    _historySongs = await _database.getPlayHistory();
    _playlists = await _database.getPlaylists();
    for (final playlist in _playlists) {
      _playlistTracks[playlist.id] =
          await _database.getPlaylistSongs(playlist.id);
    }
    _mediaSubscription = audioHandler.mediaItem.listen((item) {
      if (item == null) {
        _currentSong = null;
      } else {
        for (final song in _songs) {
          if (song.id == item.id) {
            final changed = _currentSong?.id != song.id;
            _currentSong = song;
            if (changed) unawaited(_recordPlayHistory(song.id));
            break;
          }
        }
      }
      notifyListeners();
    });

    _customEventSubscription = audioHandler.customEvent.listen((event) {
      if (event is Map && event['type'] == 'toggleLike') {
        final mediaId = event['mediaId'] as String?;
        if (mediaId == null) return;
        final matches = _songs.where((song) => song.id == mediaId);
        if (matches.isNotEmpty) {
          toggleLiked(matches.first);
        }
      }
    });
    _isReady = true;
    notifyListeners();
  }

  Future<void> _recordPlayHistory(String songId) async {
    try {
      await _database.addToPlayHistory(songId);
      _historySongs = await _database.getPlayHistory();
      notifyListeners();
    } catch (_) {
      // Playback should continue even if a history write fails.
    }
  }

  Future<void> clearPlayHistory() async {
    await _database.clearPlayHistory();
    _historySongs = [];
    notifyListeners();
  }

  Future<void> _refresh({String? playlistId}) async {
    _songs = await _database.getSongs();
    _historySongs = await _database.getPlayHistory();
    _playlists = await _database.getPlaylists();
    if (playlistId != null) {
      _playlistTracks[playlistId] =
          await _database.getPlaylistSongs(playlistId);
    } else {
      _playlistTracks.clear();
      for (final playlist in _playlists) {
        _playlistTracks[playlist.id] =
            await _database.getPlaylistSongs(playlist.id);
      }
    }
    if (_currentSong != null) {
      final matches = _songs.where((s) => s.id == _currentSong!.id);
      _currentSong = matches.isEmpty ? null : matches.first;
    }
    notifyListeners();
  }

  Future<void> addSong({
    required String audioPath,
    required Uint8List? audioBytes,
    required String fileName,
    required String coverPath,
    required String title,
    required String artist,
    required String album,
  }) async {
    final id = DateTime.now().microsecondsSinceEpoch.toString();
    final savedAudio = await _storage.saveAudio(
      id: id,
      sourcePath: audioPath,
      bytes: audioBytes,
      originalName: fileName,
    );
    final savedCover = await _storage.saveCover(id: id, sourcePath: coverPath);

    var duration = Duration.zero;
    final probe = AudioPlayer();
    try {
      duration = await probe.setFilePath(savedAudio) ?? Duration.zero;
    } catch (_) {
      duration = Duration.zero;
    } finally {
      await probe.dispose();
    }

    final song = Song(
      id: id,
      title: title.trim(),
      artist: artist.trim().isEmpty ? 'فنان غير معروف' : artist.trim(),
      album: album.trim(),
      filePath: savedAudio,
      coverPath: savedCover,
      durationMs: duration.inMilliseconds,
      createdAt: DateTime.now().millisecondsSinceEpoch,
      isLiked: false,
    );
    try {
      await _database.insertSong(song);
    } catch (_) {
      await _storage.deletePath(savedAudio);
      await _storage.deletePath(savedCover);
      rethrow;
    }
    await _refresh();
  }

  Future<void> toggleLiked(Song song) async {
    await _database.setLiked(song.id, !song.isLiked);
    await _refresh(playlistId: 'liked');
  }

  Future<void> createPlaylist(String title) async {
    final clean = title.trim();
    if (clean.isEmpty) return;
    final id = 'playlist_${DateTime.now().microsecondsSinceEpoch}';
    await _database.createPlaylist(id, clean);
    await _refresh(playlistId: id);
  }

  Future<void> addSongToPlaylist(String playlistId, Song song) async {
    await _database.addSongToPlaylist(playlistId, song.id);
    await _refresh(playlistId: playlistId);
  }

  Future<void> removeSongFromPlaylist(
      String playlistId, Song song) async {
    await _database.removeSongFromPlaylist(playlistId, song.id);
    await _refresh(playlistId: playlistId);
  }

  Future<void> deletePlaylist(MawjaPlaylist playlist) async {
    await _database.deletePlaylist(playlist.id);
    _playlistTracks.remove(playlist.id);
    if (_activePlaylistId == playlist.id) _activePlaylistId = null;
    await _refresh();
  }

  Future<void> deleteSong(Song song) async {
    final wasCurrent = _currentSong?.id == song.id;
    await _database.deleteSong(song.id);
    await _storage.deletePath(song.filePath);
    await _storage.deletePath(song.coverPath);
    _queueSongs.removeWhere((item) => item.id == song.id);
    await _refresh();
    if (wasCurrent) {
      if (_queueSongs.isEmpty) {
        await audioHandler.stop();
        _currentSong = null;
      } else {
        final nextIndex = (audioHandler.player.currentIndex ?? 0)
            .clamp(0, _queueSongs.length - 1);
        await audioHandler.setQueue(_queueSongs,
            initialIndex: nextIndex, autoPlay: true);
      }
    }
    notifyListeners();
  }

  Future<void> updateSongMetadata(
    Song song,
    String title,
    String artist,
    String album,
    String lyrics,
  ) async {
    final updated = song.copyWith(
      title: title.trim(),
      artist: artist.trim().isEmpty ? 'فنان غير معروف' : artist.trim(),
      album: album.trim(),
      lyrics: lyrics,
    );
    await _saveSongUpdate(updated);
  }

  Future<void> updateSongCover(Song song, String sourcePath) async {
    final newCover = await _storage.saveCover(
      id: '${song.id}_${DateTime.now().microsecondsSinceEpoch}',
      sourcePath: sourcePath,
    );
    final updated = song.copyWith(coverPath: newCover);
    try {
      await _saveSongUpdate(updated);
      await _storage.deletePath(song.coverPath);
    } catch (_) {
      await _storage.deletePath(newCover);
      rethrow;
    }
  }

  Future<void> _saveSongUpdate(Song updated) async {
    await _database.updateSong(updated);
    final index = _queueSongs.indexWhere((item) => item.id == updated.id);
    if (index >= 0) _queueSongs[index] = updated;
    await _refresh();
    if (_currentSong?.id == updated.id && index >= 0) {
      final currentIndex = audioHandler.player.currentIndex ?? index;
      final position = audioHandler.player.position;
      final wasPlaying = audioHandler.player.playing;
      await audioHandler.setQueue(
        _queueSongs,
        initialIndex: currentIndex.clamp(0, _queueSongs.length - 1).toInt(),
        initialPosition: position,
        autoPlay: wasPlaying,
      );
    }
  }

  Future<void> renamePlaylist(MawjaPlaylist playlist, String title) async {
    if (playlist.isSystemLiked || title.trim().isEmpty) return;
    await _database.renamePlaylist(playlist.id, title.trim());
    await _refresh(playlistId: playlist.id);
  }

  Future<void> updatePlaylistCover(
      MawjaPlaylist playlist, String sourcePath) async {
    if (playlist.isSystemLiked) return;
    final newCover = await _storage.saveCover(
      id: '${playlist.id}_${DateTime.now().microsecondsSinceEpoch}',
      sourcePath: sourcePath,
    );
    try {
      await _database.updatePlaylistCover(playlist.id, newCover);
      await _refresh(playlistId: playlist.id);
      final oldCover = playlist.coverPath;
      if (oldCover != null && oldCover != newCover) {
        await _storage.deletePath(oldCover);
      }
    } catch (_) {
      await _storage.deletePath(newCover);
      rethrow;
    }
  }

  Future<void> reorderPlaylist(String playlistId, int oldIndex, int newIndex) async {
    final tracks = List<Song>.from(_playlistTracks[playlistId] ?? []);
    if (oldIndex < newIndex) newIndex -= 1;
    final moved = tracks.removeAt(oldIndex);
    tracks.insert(newIndex, moved);
    await _database.reorderPlaylist(
        playlistId, tracks.map((song) => song.id).toList());
    _playlistTracks[playlistId] = tracks;
    notifyListeners();
  }

  Future<void> playPlaylist(String playlistId, {int initialIndex = 0}) async {
    final tracks = List<Song>.from(_playlistTracks[playlistId] ?? []);
    if (tracks.isEmpty) return;
    _activePlaylistId = playlistId;
    await _playQueue(tracks, initialIndex: initialIndex);
  }

  Future<void> _ensureNotificationPermission() async {
    if (!Platform.isAndroid) return;
    final status = await Permission.notification.status;
    if (status.isDenied) {
      await Permission.notification.request();
    }
  }

  Future<void> playSong(Song song, {List<Song>? sourceQueue}) async {
    final list = List<Song>.from(sourceQueue ?? _songs);
    var index = list.indexWhere((item) => item.id == song.id);
    if (index < 0) {
      list.insert(0, song);
      index = 0;
    }
    _activePlaylistId = null;
    await _playQueue(list, initialIndex: index);
  }

  Future<void> _playQueue(List<Song> songs, {int initialIndex = 0}) async {
    await _ensureNotificationPermission();
    _queueSongs = List<Song>.from(songs);
    await audioHandler.setQueue(
      _queueSongs,
      initialIndex: initialIndex,
      autoPlay: true,
    );
    notifyListeners();
  }

  Future<void> addToQueueNext(Song song) async {
    if (_queueSongs.isEmpty || audioHandler.player.currentIndex == null) {
      await playSong(song);
      return;
    }
    final wasPlaying = audioHandler.player.playing;
    final currentIndex = audioHandler.player.currentIndex!;
    final position = audioHandler.player.position;
    _queueSongs.removeWhere((item) => item.id == song.id);
    final insertionIndex = (currentIndex + 1).clamp(0, _queueSongs.length).toInt();
    _queueSongs.insert(insertionIndex, song);
    await audioHandler.setQueue(
      _queueSongs,
      initialIndex: currentIndex.clamp(0, _queueSongs.length - 1).toInt(),
      initialPosition: position,
      autoPlay: wasPlaying,
    );
  }

  Future<void> togglePlayback() async {
    if (audioHandler.player.playing) {
      await audioHandler.pause();
    } else if (audioHandler.player.processingState == ProcessingState.idle) {
      if (_currentSong != null) {
        await playSong(_currentSong!);
      } else if (_songs.isNotEmpty) {
        await playSong(_songs.first);
      }
    } else {
      await audioHandler.play();
    }
  }

  Future<void> playNext() async {
    await audioHandler.skipToNext();
  }

  Future<void> disposeProvider() async {
    await _mediaSubscription?.cancel();
    await _customEventSubscription?.cancel();
    await audioHandler.player.dispose();
  }

  @override
  void dispose() {
    _mediaSubscription?.cancel();
    _customEventSubscription?.cancel();
    super.dispose();
  }
}
