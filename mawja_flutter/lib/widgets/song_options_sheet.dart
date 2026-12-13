import 'dart:async';

import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';
import 'package:share_plus/share_plus.dart';

import '../app.dart';
import '../models/playlist.dart';
import '../models/song.dart';
import '../providers/music_provider.dart';
import 'artwork.dart';

class SongOptionsSheet {
  static Timer? _sleepTimer;
  static Future<void> show(
    BuildContext context, {
    required Song song,
    required MusicProvider provider,
    String? playlistId,
  }) {
    return showModalBottomSheet<void>(
      context: context,
      backgroundColor: const Color(0xFF121216),
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (context) => _SongOptionsContent(
        song: song,
        provider: provider,
        playlistId: playlistId,
      ),
    );
  }
}

class _SongOptionsContent extends StatelessWidget {
  const _SongOptionsContent({
    required this.song,
    required this.provider,
    this.playlistId,
  });

  final Song song;
  final MusicProvider provider;
  final String? playlistId;

  @override
  Widget build(BuildContext context) {
    final playlists =
        provider.playlists.where((p) => !p.isSystemLiked).toList();
    return SafeArea(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 14, 20, 20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 38,
              height: 4,
              decoration: BoxDecoration(
                color: Colors.white24,
                borderRadius: BorderRadius.circular(9),
              ),
            ),
            const SizedBox(height: 20),
            Row(
              children: [
                MawjaArtwork(path: song.coverPath, size: 58, radius: 8),
                const SizedBox(width: 13),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(song.title,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                              fontSize: 16, fontWeight: FontWeight.bold)),
                      const SizedBox(height: 4),
                      Text(
                        '${song.artist}  •  ${_duration(song.duration)}',
                        style: const TextStyle(
                            color: mawjaTextMuted, fontSize: 12),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 22),
            Row(
              children: [
                _QuickAction(
                  icon: Icons.playlist_add_rounded,
                  label: 'حفظ بقائمة',
                  onTap: () async => _choosePlaylist(context, playlists),
                ),
                _QuickAction(
                  icon: Icons.queue_music_rounded,
                  label: 'تشغيل تالياً',
                  onTap: () async {
                    Navigator.pop(context);
                    await provider.addToQueueNext(song);
                  },
                ),
                _QuickAction(
                  icon: Icons.edit_rounded,
                  label: 'تعديل البيانات',
                  onTap: () {
                    Navigator.pop(context);
                    _editMetadata(context);
                  },
                ),
              ],
            ),
            const Divider(color: Color(0xFF2A2A30), height: 30),
            _MenuRow(
              icon: Icons.image_outlined,
              title: 'تغيير صورة الغلاف',
              onTap: () async {
                Navigator.pop(context);
                final image = await ImagePicker().pickImage(
                  source: ImageSource.gallery,
                  imageQuality: 95,
                );
                if (image == null) return;
                try {
                  await provider.updateSongCover(song, image.path);
                } catch (error) {
                  if (context.mounted) {
                    ScaffoldMessenger.of(context).showSnackBar(
                      SnackBar(content: Text('تعذر تغيير الغلاف: $error')),
                    );
                  }
                }
              },
            ),
            _MenuRow(
              icon: Icons.drive_file_rename_outline_rounded,
              title: 'إعادة تسمية الأغنية',
              onTap: () {
                Navigator.pop(context);
                _editMetadata(context);
              },
            ),
            _MenuRow(
              icon: Icons.share_rounded,
              title: 'مشاركة الأغنية',
              onTap: () {
                Navigator.pop(context);
                SharePlus.instance.share(
                  ShareParams(
                    title: 'مشاركة أغنية من موجة',
                    text: '${song.title} — ${song.artist}\nمشاركة من تطبيق موجة',
                  ),
                );
              },
            ),
            _MenuRow(
              icon: Icons.speed_rounded,
              title: 'سرعة التشغيل',
              onTap: () => _chooseSpeed(context),
            ),
            _MenuRow(
              icon: Icons.nightlight_round,
              title: 'مؤقت النوم',
              onTap: () => _chooseSleepTimer(context),
            ),
            _MenuRow(
              icon: Icons.delete_outline_rounded,
              title: 'حذف من التطبيق',
              color: const Color(0xFFFF718F),
              onTap: () async {
                Navigator.pop(context);
                final confirm = await showDialog<bool>(
                  context: context,
                  builder: (context) => AlertDialog(
                    backgroundColor: mawjaSurface2,
                    title: const Text('حذف الأغنية؟'),
                    content: const Text(
                        'سيتم حذف الملف وبياناته من مكتبة موجة وكل القوائم.'),
                    actions: [
                      TextButton(
                          onPressed: () => Navigator.pop(context, false),
                          child: const Text('إلغاء')),
                      FilledButton(
                          onPressed: () => Navigator.pop(context, true),
                          child: const Text('حذف')),
                    ],
                  ),
                );
                if (confirm == true) await provider.deleteSong(song);
              },
            ),
            if (playlistId != null && playlistId != 'liked')
              _MenuRow(
                icon: Icons.remove_circle_outline,
                title: 'إزالة من القائمة',
                onTap: () async {
                  Navigator.pop(context);
                  await provider.removeSongFromPlaylist(playlistId!, song);
                },
              ),
          ],
        ),
      ),
    );
  }

  Future<void> _chooseSpeed(BuildContext context) async {
    final speeds = <double>[0.5, 0.75, 1, 1.25, 1.5, 1.75, 2];
    final selected = await showModalBottomSheet<double>(
      context: context,
      backgroundColor: mawjaSurface,
      builder: (sheetContext) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Padding(
              padding: EdgeInsets.all(18),
              child: Text('سرعة التشغيل',
                  style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800)),
            ),
            for (final speed in speeds)
              ListTile(
                title: Text('${speed.toStringAsFixed(speed == 1 ? 0 : 2)}×'),
                trailing: provider.audioHandler.player.speed == speed
                    ? const Icon(Icons.check_rounded, color: mawjaAccent)
                    : null,
                onTap: () => Navigator.pop(sheetContext, speed),
              ),
          ],
        ),
      ),
    );
    if (selected != null) {
      await provider.audioHandler.player.setSpeed(selected);
    }
  }

  Future<void> _chooseSleepTimer(BuildContext context) async {
    final minutes = await showModalBottomSheet<int>(
      context: context,
      backgroundColor: mawjaSurface,
      builder: (sheetContext) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Padding(
              padding: EdgeInsets.all(18),
              child: Text('إيقاف الموسيقى بعد',
                  style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800)),
            ),
            for (final value in [15, 30, 45, 60, 90])
              ListTile(
                title: Text('$value دقيقة'),
                onTap: () => Navigator.pop(sheetContext, value),
              ),
            ListTile(
              leading: const Icon(Icons.close_rounded),
              title: const Text('إلغاء المؤقت'),
              onTap: () => Navigator.pop(sheetContext, 0),
            ),
          ],
        ),
      ),
    );
    if (minutes == null) return;
    SongOptionsSheet._sleepTimer?.cancel();
    if (minutes == 0) return;
    SongOptionsSheet._sleepTimer = Timer(Duration(minutes: minutes), () async {
      await provider.audioHandler.pause();
    });
    if (context.mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('سيتم إيقاف الموسيقى بعد $minutes دقيقة.')),
      );
    }
  }

  Future<void> _choosePlaylist(
      BuildContext context, List<MawjaPlaylist> playlists) async {
    if (playlists.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('أنشئ قائمة تشغيل أولاً من المكتبة.')),
      );
      return;
    }
    await showModalBottomSheet<void>(
      context: context,
      backgroundColor: mawjaSurface,
      builder: (sheetContext) => SafeArea(
        child: ListView(
          shrinkWrap: true,
          children: [
            const Padding(
              padding: EdgeInsets.all(18),
              child: Text('اختر قائمة تشغيل',
                  style: TextStyle(fontWeight: FontWeight.bold, fontSize: 17)),
            ),
            for (final playlist in playlists)
              ListTile(
                leading: const Icon(Icons.queue_music_rounded),
                title: Text(playlist.title),
                onTap: () async {
                  await provider.addSongToPlaylist(playlist.id, song);
                  if (sheetContext.mounted) Navigator.pop(sheetContext);
                },
              ),
          ],
        ),
      ),
    );
  }

  Future<void> _editMetadata(BuildContext context) async {
    final title = TextEditingController(text: song.title);
    final artist = TextEditingController(text: song.artist);
    final album = TextEditingController(text: song.album);
    final lyrics = TextEditingController(text: song.lyrics);
    final result = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: mawjaSurface2,
        title: const Text('تعديل بيانات الأغنية'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: title,
                decoration: const InputDecoration(labelText: 'اسم الأغنية'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: artist,
                decoration: const InputDecoration(labelText: 'الفنان'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: album,
                decoration: const InputDecoration(labelText: 'الألبوم'),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: lyrics,
                minLines: 3,
                maxLines: 7,
                keyboardType: TextInputType.multiline,
                decoration: const InputDecoration(
                  labelText: 'كلمات الأغنية',
                  hintText: 'أضف كلمات الأغنية هنا...',
                  alignLabelWithHint: true,
                ),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('إلغاء'),
          ),
          FilledButton(
            onPressed: () =>
                Navigator.pop(context, title.text.trim().isNotEmpty),
            child: const Text('حفظ'),
          ),
        ],
      ),
    );
    if (result == true) {
      await provider.updateSongMetadata(
        song,
        title.text,
        artist.text,
        album.text,
        lyrics.text,
      );
    }
    title.dispose();
    artist.dispose();
    album.dispose();
    lyrics.dispose();
  }

  String _duration(Duration duration) =>
      '${duration.inMinutes}:${(duration.inSeconds % 60).toString().padLeft(2, '0')}';
}

class _QuickAction extends StatelessWidget {
  const _QuickAction(
      {required this.icon, required this.label, required this.onTap});

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Expanded(
        child: InkWell(
          onTap: onTap,
          child: Column(
            children: [
              Container(
                height: 52,
                width: 52,
                decoration: BoxDecoration(
                  color: mawjaSurface2,
                  borderRadius: BorderRadius.circular(15),
                ),
                child: Icon(icon, color: Colors.white),
              ),
              const SizedBox(height: 7),
              Text(label,
                  textAlign: TextAlign.center,
                  style: const TextStyle(fontSize: 11, color: mawjaTextMuted)),
            ],
          ),
        ),
      );
}

class _MenuRow extends StatelessWidget {
  const _MenuRow(
      {required this.icon,
      required this.title,
      required this.onTap,
      this.color = Colors.white});

  final IconData icon;
  final String title;
  final VoidCallback onTap;
  final Color color;

  @override
  Widget build(BuildContext context) => ListTile(
        contentPadding: EdgeInsets.zero,
        leading: Icon(icon, color: color),
        title: Text(title, style: TextStyle(color: color, fontSize: 14)),
        onTap: onTap,
      );
}
