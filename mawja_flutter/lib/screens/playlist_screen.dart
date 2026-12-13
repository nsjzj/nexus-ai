import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../app.dart';
import '../models/playlist.dart';
import '../models/song.dart';
import '../providers/music_provider.dart';
import '../widgets/artwork.dart';
import '../widgets/playlist_artwork.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';

class PlaylistScreen extends StatelessWidget {
  const PlaylistScreen({super.key, required this.playlist});

  final MawjaPlaylist playlist;

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final activePlaylist = music.playlists.firstWhere(
      (item) => item.id == activePlaylist.id,
      orElse: () => playlist,
    );
    final tracks = music.playlistTracks(activePlaylist.id);

    return Scaffold(
      backgroundColor: mawjaBlack,
      appBar: AppBar(
        leading: IconButton(
          icon: const Icon(Icons.arrow_back_rounded),
          onPressed: () => Navigator.pop(context),
        ),
        title: Text(activePlaylist.title,
            style: const TextStyle(fontWeight: FontWeight.w800)),
        actions: [
          if (!activePlaylist.isSystemLiked)
            IconButton(
              icon: const Icon(Icons.more_vert_rounded),
              onPressed: () => _playlistMenu(context, music),
            ),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(22, 6, 22, 18),
            child: Row(
              children: [
                PlaylistArtwork(
                    playlist: playlist, provider: music, size: 116, radius: 13),
                const SizedBox(width: 17),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        activePlaylist.isSystemLiked ? 'قائمة تشغيل مثبّتة' : 'قائمة تشغيل',
                        style: const TextStyle(
                            color: mawjaTextMuted, fontSize: 12),
                      ),
                      const SizedBox(height: 7),
                      Text(activePlaylist.title,
                          style: const TextStyle(
                              fontWeight: FontWeight.w900, fontSize: 22)),
                      const SizedBox(height: 5),
                      Text('${tracks.length} أغنية',
                          style: const TextStyle(
                              color: mawjaTextMuted, fontSize: 12)),
                      const SizedBox(height: 13),
                      Row(
                        children: [
                          FilledButton.icon(
                            onPressed: tracks.isEmpty
                                ? null
                                : () => music.playPlaylist(activePlaylist.id),
                            style: FilledButton.styleFrom(
                              backgroundColor: Colors.white,
                              foregroundColor: Colors.black,
                            ),
                            icon: const Icon(Icons.play_arrow_rounded),
                            label: const Text('تشغيل'),
                          ),
                          const SizedBox(width: 8),
                          IconButton.filledTonal(
                            onPressed: tracks.isEmpty
                                ? null
                                : () async {
                                    await music.playPlaylist(activePlaylist.id);
                                    await music.audioHandler.player
                                        .setShuffleModeEnabled(true);
                                  },
                            icon: const Icon(Icons.shuffle_rounded),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
          if (tracks.isNotEmpty)
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 0, 20, 10),
              child: Row(
                children: [
                  const Expanded(
                    child: Text('اسحب لإعادة الترتيب',
                        style: TextStyle(
                            color: mawjaTextMuted, fontSize: 11)),
                  ),
                  if (!activePlaylist.isSystemLiked)
                    TextButton.icon(
                      onPressed: () => _addSongs(context, music, tracks),
                      icon: const Icon(Icons.add_rounded, size: 18),
                      label: const Text('إضافة أغاني'),
                    ),
                ],
              ),
            ),
          Expanded(
            child: tracks.isEmpty
                ? _EmptyPlaylist(
                    liked: activePlaylist.isSystemLiked,
                    onAdd: activePlaylist.isSystemLiked
                        ? null
                        : () => _addSongs(context, music, tracks),
                  )
                : ReorderableListView.builder(
                    padding: const EdgeInsets.fromLTRB(16, 0, 16, 30),
                    itemCount: tracks.length,
                    onReorder: (oldIndex, newIndex) =>
                        music.reorderPlaylist(activePlaylist.id, oldIndex, newIndex),
                    itemBuilder: (context, index) {
                      final song = tracks[index];
                      return Row(
                        key: ValueKey(song.id),
                        children: [
                          Expanded(
                            child: SongTile(
                              song: song,
                              onTap: () => music.playSong(
                                song,
                                sourceQueue: tracks,
                              ),
                              onLike: () => music.toggleLiked(song),
                              onMenu: () => SongOptionsSheet.show(
                                context,
                                song: song,
                                provider: music,
                                playlistId: activePlaylist.id,
                              ),
                            ),
                          ),
                          const Padding(
                            padding: EdgeInsetsDirectional.only(start: 4),
                            child: Icon(Icons.drag_handle_rounded,
                                color: Color(0xFF65656E), size: 21),
                          ),
                        ],
                      );
                    },
                  ),
          ),
        ],
      ),
    );
  }

  Future<void> _playlistMenu(
      BuildContext context, MusicProvider music) async {
    final action = await showModalBottomSheet<String>(
      context: context,
      backgroundColor: mawjaSurface,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const Icon(Icons.drive_file_rename_outline_rounded),
              title: const Text('إعادة تسمية القائمة'),
              onTap: () => Navigator.pop(context, 'rename'),
            ),
            ListTile(
              leading: const Icon(Icons.image_outlined),
              title: const Text('تغيير صورة القائمة'),
              onTap: () => Navigator.pop(context, 'cover'),
            ),
            ListTile(
              leading: const Icon(Icons.delete_outline,
                  color: Color(0xFFFF718F)),
              title: const Text('حذف قائمة التشغيل',
                  style: TextStyle(color: Color(0xFFFF718F))),
              onTap: () => Navigator.pop(context, 'delete'),
            ),
          ],
        ),
      ),
    );
    if (action == 'cover') {
      final image = await ImagePicker().pickImage(
        source: ImageSource.gallery,
        imageQuality: 95,
      );
      if (image != null) {
        try {
          await music.updatePlaylistCover(playlist, image.path);
        } catch (error) {
          if (context.mounted) {
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(content: Text('تعذر تغيير صورة القائمة: $error')),
            );
          }
        }
      }
    } else if (action == 'rename') {
      final controller = TextEditingController(text: playlist.title);
      final saved = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          backgroundColor: mawjaSurface2,
          title: const Text('إعادة تسمية القائمة'),
          content: TextField(
            controller: controller,
            autofocus: true,
            maxLength: 40,
            decoration: const InputDecoration(labelText: 'اسم القائمة'),
          ),
          actions: [
            TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('إلغاء')),
            FilledButton(
                onPressed: () =>
                    Navigator.pop(context, controller.text.trim().isNotEmpty),
                child: const Text('حفظ')),
          ],
        ),
      );
      if (saved == true) {
        await music.renamePlaylist(playlist, controller.text);
        if (context.mounted) Navigator.pop(context);
      }
      controller.dispose();
    } else if (action == 'delete') {
      await music.deletePlaylist(playlist);
      if (context.mounted) Navigator.pop(context);
    }
  }

  Future<void> _addSongs(
      BuildContext context, MusicProvider music, List<Song> current) async {
    final existing = current.map((song) => song.id).toSet();
    final available =
        music.songs.where((song) => !existing.contains(song.id)).toList();
    final selected = <String>{};
    if (available.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('كل الأغاني الموجودة تمت إضافتها.')),
      );
      return;
    }
    final confirmed = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      backgroundColor: mawjaSurface,
      builder: (context) => StatefulBuilder(
        builder: (context, setSheetState) => SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(16, 18, 16, 16),
            child: SizedBox(
              height: MediaQuery.of(context).size.height * .65,
              child: Column(
                children: [
                  const Text('إضافة أغاني للقائمة',
                      style: TextStyle(
                          fontWeight: FontWeight.w800, fontSize: 18)),
                  const SizedBox(height: 12),
                  Expanded(
                    child: ListView.builder(
                      itemCount: available.length,
                      itemBuilder: (context, index) {
                        final song = available[index];
                        return CheckboxListTile(
                          value: selected.contains(song.id),
                          onChanged: (value) => setSheetState(() {
                            if (value == true) {
                              selected.add(song.id);
                            } else {
                              selected.remove(song.id);
                            }
                          }),
                          secondary:
                              MawjaArtwork(path: song.coverPath, size: 44),
                          title: Text(song.title),
                          subtitle: Text(song.artist),
                          activeColor: mawjaAccent,
                        );
                      },
                    ),
                  ),
                  SizedBox(
                    width: double.infinity,
                    child: FilledButton(
                      onPressed: selected.isEmpty
                          ? null
                          : () => Navigator.pop(context, true),
                      child: Text('إضافة (${selected.length})'),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
    if (confirmed == true) {
      for (final song in available.where((s) => selected.contains(s.id))) {
        await music.addSongToPlaylist(playlist.id, song);
      }
    }
  }
}

class _EmptyPlaylist extends StatelessWidget {
  const _EmptyPlaylist({required this.liked, this.onAdd});

  final bool liked;
  final VoidCallback? onAdd;

  @override
  Widget build(BuildContext context) => Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(liked ? Icons.favorite_border_rounded : Icons.queue_music_rounded,
                size: 42, color: mawjaTextMuted),
            const SizedBox(height: 12),
            Text(
              liked ? 'الأغاني التي تعجبك تظهر هنا' : 'القائمة فارغة حالياً',
              style: const TextStyle(color: mawjaTextMuted),
            ),
            if (onAdd != null) ...[
              const SizedBox(height: 12),
              TextButton.icon(
                onPressed: onAdd,
                icon: const Icon(Icons.add_rounded),
                label: const Text('إضافة أغاني'),
              ),
            ],
          ],
        ),
      );
}
