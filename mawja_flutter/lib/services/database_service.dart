import 'package:path/path.dart' as p;
import 'package:sqflite/sqflite.dart';

import '../models/playlist.dart';
import '../models/song.dart';

class DatabaseService {
  DatabaseService._();
  static final DatabaseService instance = DatabaseService._();

  Database? _database;

  Future<Database> get database async {
    if (_database != null) return _database!;
    final root = await getDatabasesPath();
    _database = await openDatabase(
      p.join(root, 'mawja_library.db'),
      version: 5,
      onCreate: (db, version) async {
        await db.execute('''
          CREATE TABLE songs (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            artist TEXT NOT NULL,
            album TEXT NOT NULL DEFAULT '',
            lyrics TEXT NOT NULL DEFAULT '',
            file_path TEXT NOT NULL,
            cover_path TEXT NOT NULL,
            duration_ms INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            is_liked INTEGER NOT NULL DEFAULT 0
          )
        ''');
        await db.execute('''
          CREATE TABLE playlists (
            id TEXT PRIMARY KEY,
            title TEXT NOT NULL,
            cover_path TEXT,
            is_system_liked INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL
          )
        ''');
        await db.execute('''
          CREATE TABLE playlist_songs (
            playlist_id TEXT NOT NULL,
            song_id TEXT NOT NULL,
            position INTEGER NOT NULL,
            PRIMARY KEY (playlist_id, song_id),
            FOREIGN KEY (playlist_id) REFERENCES playlists(id) ON DELETE CASCADE,
            FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE
          )
        ''');
        await db.execute('''
          CREATE TABLE play_history (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            song_id TEXT NOT NULL,
            played_at INTEGER NOT NULL,
            FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE
          )
        ''');
        await db.execute(
            'CREATE INDEX idx_play_history_played_at ON play_history(played_at DESC)');
        await db.insert('playlists', {
          'id': 'liked',
          'title': 'أغاني عجبتني',
          'is_system_liked': 1,
          'created_at': DateTime.now().millisecondsSinceEpoch,
        });
      },
      onUpgrade: (db, oldVersion, newVersion) async {
        if (oldVersion < 2) {
          await db.update('playlists', {'title': 'أغاني عجبتني'},
              where: 'id = ?', whereArgs: ['liked']);
        }
        if (oldVersion < 3) {
          await db.execute('ALTER TABLE playlists ADD COLUMN cover_path TEXT');
        }
        if (oldVersion < 4) {
          await db.execute("ALTER TABLE songs ADD COLUMN lyrics TEXT NOT NULL DEFAULT ''");
        }
        if (oldVersion < 5) {
          await db.execute('''
            CREATE TABLE play_history (
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              song_id TEXT NOT NULL,
              played_at INTEGER NOT NULL,
              FOREIGN KEY (song_id) REFERENCES songs(id) ON DELETE CASCADE
            )
          ''');
          await db.execute(
              'CREATE INDEX idx_play_history_played_at ON play_history(played_at DESC)');
        }
      },
    );
    await _database!.execute('PRAGMA foreign_keys = ON');
    return _database!;
  }

  Future<List<Song>> getSongs() async {
    final db = await database;
    final rows = await db.query('songs', orderBy: 'created_at DESC');
    return rows.map(Song.fromMap).toList();
  }

  Future<List<MawjaPlaylist>> getPlaylists() async {
    final db = await database;
    final rows = await db.query('playlists',
        orderBy: 'is_system_liked DESC, created_at DESC');
    return rows.map(MawjaPlaylist.fromMap).toList();
  }

  Future<List<Song>> getPlaylistSongs(String playlistId) async {
    final db = await database;
    final rows = await db.rawQuery('''
      SELECT songs.* FROM songs
      INNER JOIN playlist_songs ON songs.id = playlist_songs.song_id
      WHERE playlist_songs.playlist_id = ?
      ORDER BY playlist_songs.position ASC
    ''', [playlistId]);
    return rows.map(Song.fromMap).toList();
  }

  Future<void> addToPlayHistory(String songId) async {
    final db = await database;
    await db.insert('play_history', {
      'song_id': songId,
      'played_at': DateTime.now().millisecondsSinceEpoch,
    });
  }

  Future<List<Song>> getPlayHistory({int limit = 100}) async {
    final db = await database;
    final rows = await db.rawQuery('''
      SELECT songs.* FROM play_history
      INNER JOIN songs ON songs.id = play_history.song_id
      ORDER BY play_history.played_at DESC, play_history.id DESC
      LIMIT ?
    ''', [limit]);
    return rows.map(Song.fromMap).toList();
  }

  Future<void> clearPlayHistory() async {
    final db = await database;
    await db.delete('play_history');
  }

  Future<void> insertSong(Song song) async {
    final db = await database;
    await db.insert('songs', song.toMap(),
        conflictAlgorithm: ConflictAlgorithm.abort);
  }

  Future<void> setLiked(String songId, bool liked) async {
    final db = await database;
    await db.transaction((txn) async {
      await txn.update('songs', {'is_liked': liked ? 1 : 0},
          where: 'id = ?', whereArgs: [songId]);
      if (liked) {
        final current = await txn.rawQuery(
          'SELECT COALESCE(MAX(position), -1) + 1 AS next FROM playlist_songs WHERE playlist_id = ?',
          ['liked'],
        );
        await txn.insert('playlist_songs', {
          'playlist_id': 'liked',
          'song_id': songId,
          'position': Sqflite.firstIntValue(current) ?? 0,
        }, conflictAlgorithm: ConflictAlgorithm.ignore);
      } else {
        await txn.delete('playlist_songs',
            where: 'playlist_id = ? AND song_id = ?',
            whereArgs: ['liked', songId]);
      }
    });
  }

  Future<void> createPlaylist(String id, String title) async {
    final db = await database;
    await db.insert('playlists', {
      'id': id,
      'title': title,
      'is_system_liked': 0,
      'created_at': DateTime.now().millisecondsSinceEpoch,
    });
  }

  Future<void> renamePlaylist(String id, String title) async {
    if (id == 'liked') return;
    final db = await database;
    await db.update('playlists', {'title': title},
        where: 'id = ?', whereArgs: [id]);
  }

  Future<void> updatePlaylistCover(String id, String coverPath) async {
    if (id == 'liked') return;
    final db = await database;
    await db.update('playlists', {'cover_path': coverPath},
        where: 'id = ?', whereArgs: [id]);
  }

  Future<void> addSongToPlaylist(String playlistId, String songId) async {
    final db = await database;
    final current = await db.rawQuery(
      'SELECT COALESCE(MAX(position), -1) + 1 AS next FROM playlist_songs WHERE playlist_id = ?',
      [playlistId],
    );
    await db.insert('playlist_songs', {
      'playlist_id': playlistId,
      'song_id': songId,
      'position': Sqflite.firstIntValue(current) ?? 0,
    }, conflictAlgorithm: ConflictAlgorithm.ignore);
  }

  Future<void> removeSongFromPlaylist(String playlistId, String songId) async {
    final db = await database;
    await db.delete('playlist_songs',
        where: 'playlist_id = ? AND song_id = ?',
        whereArgs: [playlistId, songId]);
    if (playlistId == 'liked') {
      await db.update('songs', {'is_liked': 0},
          where: 'id = ?', whereArgs: [songId]);
    }
  }

  Future<void> reorderPlaylist(String playlistId, List<String> songIds) async {
    final db = await database;
    await db.transaction((txn) async {
      final batch = txn.batch();
      for (var i = 0; i < songIds.length; i++) {
        batch.update('playlist_songs', {'position': i},
            where: 'playlist_id = ? AND song_id = ?',
            whereArgs: [playlistId, songIds[i]]);
      }
      await batch.commit(noResult: true);
    });
  }

  Future<void> updateSong(Song song) async {
    final db = await database;
    await db.update('songs', {
      'title': song.title,
      'artist': song.artist,
      'album': song.album,
      'lyrics': song.lyrics,
      'cover_path': song.coverPath,
    }, where: 'id = ?', whereArgs: [song.id]);
  }

  Future<void> deleteSong(String id) async {
    final db = await database;
    await db.transaction((txn) async {
      await txn.delete('playlist_songs', where: 'song_id = ?', whereArgs: [id]);
      await txn.delete('songs', where: 'id = ?', whereArgs: [id]);
    });
  }

  Future<void> deletePlaylist(String id) async {
    if (id == 'liked') return;
    final db = await database;
    await db.transaction((txn) async {
      await txn.delete('playlist_songs',
          where: 'playlist_id = ?', whereArgs: [id]);
      await txn.delete('playlists', where: 'id = ?', whereArgs: [id]);
    });
  }
}
