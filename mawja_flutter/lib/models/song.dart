class Song {
  const Song({
    required this.id,
    required this.title,
    required this.artist,
    required this.album,
    required this.filePath,
    required this.coverPath,
    required this.durationMs,
    required this.createdAt,
    required this.isLiked,
  });

  final String id;
  final String title;
  final String artist;
  final String album;
  final String filePath;
  final String coverPath;
  final int durationMs;
  final int createdAt;
  final bool isLiked;

  Duration get duration => Duration(milliseconds: durationMs);

  factory Song.fromMap(Map<String, Object?> map) => Song(
        id: map['id'] as String,
        title: map['title'] as String,
        artist: (map['artist'] as String?) ?? 'فنان غير معروف',
        album: (map['album'] as String?) ?? '',
        filePath: map['file_path'] as String,
        coverPath: map['cover_path'] as String,
        durationMs: (map['duration_ms'] as int?) ?? 0,
        createdAt: (map['created_at'] as int?) ?? 0,
        isLiked: ((map['is_liked'] as int?) ?? 0) == 1,
      );

  Map<String, Object?> toMap() => {
        'id': id,
        'title': title,
        'artist': artist,
        'album': album,
        'file_path': filePath,
        'cover_path': coverPath,
        'duration_ms': durationMs,
        'created_at': createdAt,
        'is_liked': isLiked ? 1 : 0,
      };

  Song copyWith({
    String? title,
    String? artist,
    String? album,
    String? coverPath,
    bool? isLiked,
  }) =>
      Song(
        id: id,
        title: title ?? this.title,
        artist: artist ?? this.artist,
        album: album ?? this.album,
        filePath: filePath,
        coverPath: coverPath ?? this.coverPath,
        durationMs: durationMs,
        createdAt: createdAt,
        isLiked: isLiked ?? this.isLiked,
      );
}
