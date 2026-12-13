import 'package:flutter/material.dart';

import '../app.dart';
import '../providers/music_provider.dart';
import '../widgets/song_options_sheet.dart';
import '../widgets/song_tile.dart';

class HistoryScreen extends StatelessWidget {
  const HistoryScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final songs = music.historySongs;

    return Scaffold(
      backgroundColor: mawjaBlack,
      appBar: AppBar(
        title: const Text(
          'سجل الاستماع',
          style: TextStyle(fontWeight: FontWeight.w800),
        ),
        actions: [
          if (songs.isNotEmpty)
            IconButton(
              tooltip: 'مسح السجل',
              icon: const Icon(Icons.delete_sweep_outlined),
              onPressed: () => _confirmClear(context, music),
            ),
        ],
      ),
      body: songs.isEmpty
          ? const Center(
              child: Padding(
                padding: EdgeInsets.all(28),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Icon(
                      Icons.history_rounded,
                      size: 46,
                      color: mawjaTextMuted,
                    ),
                    SizedBox(height: 14),
                    Text(
                      'لا يوجد سجل استماع بعد',
                      style: TextStyle(
                        color: Colors.white,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    SizedBox(height: 6),
                    Text(
                      'الأغاني التي تشغّلها ستظهر هنا تلقائياً.',
                      textAlign: TextAlign.center,
                      style: TextStyle(
                        color: mawjaTextMuted,
                        fontSize: 12,
                      ),
                    ),
                  ],
                ),
              ),
            )
          : ListView.builder(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 28),
              itemCount: songs.length,
              itemBuilder: (context, index) {
                final song = songs[index];
                return SongTile(
                  song: song,
                  onTap: () => music.playSong(
                    song,
                    sourceQueue: songs,
                  ),
                  onLike: () => music.toggleLiked(song),
                  onMenu: () => SongOptionsSheet.show(
                    context,
                    song: song,
                    provider: music,
                  ),
                );
              },
            ),
    );
  }

  Future<void> _confirmClear(
      BuildContext context, MusicProvider music) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: mawjaSurface2,
        title: const Text('مسح سجل الاستماع؟'),
        content: const Text('سيتم حذف سجل التشغيل فقط، ولن تُحذف الأغاني من مكتبتك.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('إلغاء'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('مسح السجل'),
          ),
        ],
      ),
    );
    if (confirmed == true) await music.clearPlayHistory();
  }
}
