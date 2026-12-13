class MawjaPlaylist {
  const MawjaPlaylist({
    required this.id,
    required this.title,
    required this.isSystemLiked,
    required this.createdAt,
    this.coverPath,
  });

  final String id;
  final String title;
  final bool isSystemLiked;
  final int createdAt;
  final String? coverPath;

  factory MawjaPlaylist.fromMap(Map<String, Object?> map) => MawjaPlaylist(
        id: map['id'] as String,
        title: map['title'] as String,
        isSystemLiked: ((map['is_system_liked'] as int?) ?? 0) == 1,
        createdAt: (map['created_at'] as int?) ?? 0,
        coverPath: map['cover_path'] as String?,
      );
}
