import 'package:flutter_test/flutter_test.dart';
import 'package:mawja/models/song.dart';

void main() {
  test('Song serializes to and from SQLite map', () {
    const song = Song(
      id: 'song-1',
      title: 'اختبار',
      artist: 'فنان',
      album: 'ألبوم',
      filePath: '/app/audio/song.mp3',
      coverPath: '/app/covers/song.jpg',
      durationMs: 123000,
      createdAt: 42,
      isLiked: true,
    );

    final restored = Song.fromMap(song.toMap());

    expect(restored.id, song.id);
    expect(restored.title, song.title);
    expect(restored.artist, song.artist);
    expect(restored.album, song.album);
    expect(restored.durationMs, song.durationMs);
    expect(restored.isLiked, isTrue);
  });
}
