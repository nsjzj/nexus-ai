import 'dart:io';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:just_audio/just_audio.dart';
import 'package:palette_generator/palette_generator.dart';
import 'package:share_plus/share_plus.dart';

import '../app.dart';
import '../models/song.dart';
import '../providers/music_provider.dart';
import '../widgets/artwork.dart';
import '../widgets/song_options_sheet.dart';

class FullPlayerScreen extends StatefulWidget {
  const FullPlayerScreen({super.key});

  @override
  State<FullPlayerScreen> createState() => _FullPlayerScreenState();
}

class _FullPlayerScreenState extends State<FullPlayerScreen> {
  String? _palettePath;
  Future<Color>? _background;
  LoopMode _loopMode = LoopMode.off;

  Future<Color> _makeBackground(String path) async {
    try {
      final palette = await PaletteGenerator.fromImageProvider(
        FileImage(File(path)),
        size: const Size(120, 120),
        maximumColorCount: 16,
      );
      final source = palette.dominantColor?.color ??
          palette.darkVibrantColor?.color ??
          const Color(0xFF493145);
      return HSLColor.fromColor(source)
          .withLightness(.115)
          .withSaturation(.52)
          .toColor();
    } catch (_) {
      return const Color(0xFF201820);
    }
  }

  @override
  Widget build(BuildContext context) {
    final music = MusicScope.of(context);
    final song = music.currentSong;
    if (song == null) {
      return Scaffold(
        backgroundColor: mawjaBlack,
        appBar: AppBar(leading: IconButton(
          onPressed: () => Navigator.pop(context),
          icon: const Icon(Icons.keyboard_arrow_down_rounded),
        )),
        body: const Center(
          child: Text('لا توجد أغنية قيد التشغيل',
              style: TextStyle(color: mawjaTextMuted)),
        ),
      );
    }

    if (_palettePath != song.coverPath) {
      _palettePath = song.coverPath;
      _background = _makeBackground(song.coverPath);
    }

    return Scaffold(
      backgroundColor: mawjaBlack,
      body: FutureBuilder<Color>(
        future: _background,
        builder: (context, snapshot) {
          final tone = snapshot.data ?? const Color(0xFF211C27);
          final bottomTone = Color.lerp(tone, Colors.black, .48)!;
          return Container(
            decoration: BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topCenter,
                end: Alignment.bottomCenter,
                colors: [tone, bottomTone, Colors.black],
                stops: const [0, .58, 1],
              ),
            ),
            child: SafeArea(
              child: Column(
                children: [
                  _topBar(context, music, song),
                  Expanded(
                    child: Center(
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 24),
                        child: AspectRatio(
                          aspectRatio: 1,
                          child: Container(
                            decoration: BoxDecoration(
                              borderRadius: BorderRadius.circular(12),
                              boxShadow: [
                                BoxShadow(
                                  color: tone.withOpacity(.72),
                                  blurRadius: 48,
                                  spreadRadius: 5,
                                ),
                              ],
                            ),
                            child: ClipRRect(
                              borderRadius: BorderRadius.circular(12),
                              child: Image.file(
                                File(song.coverPath),
                                fit: BoxFit.cover,
                                errorBuilder: (_, __, ___) => const MawjaArtwork(
                                  isLiked: true,
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                  Padding(
                    padding: const EdgeInsets.fromLTRB(24, 8, 24, 0),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        _songInfo(song),
                        const SizedBox(height: 18),
                        _pillActions(context, music, song),
                        const SizedBox(height: 17),
                        _seekControls(music, song),
                        const SizedBox(height: 10),
                        _transportControls(music),
                        const SizedBox(height: 15),
                        Row(
                          mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                          children: [
                            _BottomTab(
                              label: 'التالي',
                              onTap: () => _showQueue(context, music),
                            ),
                            _BottomTab(
                              label: 'كلمات الأغنية',
                              onTap: () => _showLyrics(context, song),
                            ),
                            _BottomTab(
                              label: 'تفاصيل',
                              onTap: () => _showDetails(context, song),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          );
        },
      ),
    );
  }

  Widget _topBar(
      BuildContext context, MusicProvider music, Song song) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 2),
      child: Row(
        children: [
          IconButton(
            tooltip: 'تصغير المشغل',
            onPressed: () => Navigator.pop(context),
            icon: const Icon(Icons.keyboard_arrow_down_rounded, size: 30),
          ),
          const Spacer(),
          _ModePill(label: 'أغنية', selected: true, onTap: () {}),
          const SizedBox(width: 6),
          _ModePill(
            label: 'تعديل',
            selected: false,
            onTap: () => SongOptionsSheet.show(
              context,
              song: song,
              provider: music,
            ),
          ),
          IconButton(
            onPressed: () => SongOptionsSheet.show(
              context,
              song: song,
              provider: music,
            ),
            icon: const Icon(Icons.more_vert_rounded),
          ),
        ],
      ),
    );
  }

  Widget _songInfo(Song song) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          song.title,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: const TextStyle(
            color: Colors.white,
            fontSize: 22,
            fontWeight: FontWeight.bold,
          ),
        ),
        const SizedBox(height: 4),
        Text(
          song.artist,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: const TextStyle(
            color: Colors.white70,
            fontSize: 15,
          ),
        ),
      ],
    );
  }

  Widget _pillActions(
      BuildContext context, MusicProvider music, Song song) {
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: [
        _PillButton(
          icon: Icons.playlist_add_rounded,
          label: 'حفظ في قائمة',
          onTap: () => SongOptionsSheet.show(
            context,
            song: song,
            provider: music,
          ),
        ),
        _PillButton(
          icon: song.isLiked
              ? Icons.favorite_rounded
              : Icons.favorite_border_rounded,
          label: 'إعجاب',
          iconColor: song.isLiked ? const Color(0xFFFF80A7) : Colors.white,
          onTap: () => music.toggleLiked(song),
        ),
        _PillButton(
          icon: Icons.edit_rounded,
          label: 'تعديل الاسم والصورة',
          onTap: () => SongOptionsSheet.show(
            context,
            song: song,
            provider: music,
          ),
        ),
        _PillButton(
          icon: Icons.share_rounded,
          label: 'مشاركة',
          onTap: () => SharePlus.instance.share(
            ShareParams(
              title: 'مشاركة أغنية من موجة',
              text: '${song.title} — ${song.artist}\nمشاركة من تطبيق موجة',
            ),
          ),
        ),
      ],
    );
  }

  Widget _seekControls(MusicProvider music, Song song) {
    final player = music.audioHandler.player;
    return StreamBuilder<Duration?>(
      stream: player.durationStream,
      builder: (context, durationSnapshot) {
        final duration = durationSnapshot.data ?? song.duration;
        final maxValue = math.max(1, duration.inMilliseconds).toDouble();
        return StreamBuilder<Duration>(
          stream: player.positionStream,
          builder: (context, positionSnapshot) {
            final position =
                positionSnapshot.data ?? player.position;
            final value = position.inMilliseconds
                .clamp(0, maxValue.toInt())
                .toDouble();
            return Column(
              children: [
                SliderTheme(
                  data: SliderTheme.of(context).copyWith(
                    trackHeight: 2.5,
                    activeTrackColor: Colors.white,
                    inactiveTrackColor: Colors.white24,
                    thumbColor: Colors.white,
                    thumbShape:
                        const RoundSliderThumbShape(enabledThumbRadius: 5),
                    overlayShape:
                        const RoundSliderOverlayShape(overlayRadius: 10),
                    trackShape: const RoundedRectSliderTrackShape(),
                  ),
                  child: Slider(
                    min: 0,
                    max: maxValue,
                    value: value,
                    onChanged: (next) => player.seek(
                      Duration(milliseconds: next.round()),
                    ),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 2),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text(_format(position),
                          style: const TextStyle(
                              color: Colors.white70, fontSize: 12)),
                      Text(_format(duration),
                          style: const TextStyle(
                              color: Colors.white70, fontSize: 12)),
                    ],
                  ),
                ),
              ],
            );
          },
        );
      },
    );
  }

  Widget _transportControls(MusicProvider music) {
    final player = music.audioHandler.player;
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        StreamBuilder<bool>(
          stream: player.shuffleModeEnabledStream,
          initialData: player.shuffleModeEnabled,
          builder: (context, snapshot) => IconButton(
            onPressed: () =>
                player.setShuffleModeEnabled(!(snapshot.data ?? false)),
            icon: Icon(Icons.shuffle_rounded,
                size: 24,
                color: (snapshot.data ?? false) ? mawjaAccent : Colors.white70),
          ),
        ),
        IconButton(
          onPressed: music.audioHandler.skipToPrevious,
          icon: const Icon(Icons.skip_previous_rounded,
              size: 32, color: Colors.white),
        ),
        StreamBuilder<PlayerState>(
          stream: player.playerStateStream,
          builder: (context, snapshot) {
            final playing = snapshot.data?.playing ?? false;
            return GestureDetector(
              onTap: music.togglePlayback,
              child: Container(
                width: 72,
                height: 72,
                decoration: const BoxDecoration(
                    color: Colors.white, shape: BoxShape.circle),
                child: Icon(
                  playing ? Icons.pause_rounded : Icons.play_arrow_rounded,
                  color: Colors.black,
                  size: 36,
                ),
              ),
            );
          },
        ),
        IconButton(
          onPressed: music.playNext,
          icon: const Icon(Icons.skip_next_rounded,
              size: 32, color: Colors.white),
        ),
        IconButton(
          onPressed: () async {
            setState(() {
              _loopMode = switch (_loopMode) {
                LoopMode.off => LoopMode.all,
                LoopMode.all => LoopMode.one,
                LoopMode.one => LoopMode.off,
              };
            });
            await player.setLoopMode(_loopMode);
          },
          icon: Icon(
            _loopMode == LoopMode.one
                ? Icons.repeat_one_rounded
                : Icons.repeat_rounded,
            size: 24,
            color: _loopMode == LoopMode.off ? Colors.white70 : mawjaAccent,
          ),
        ),
      ],
    );
  }

  Future<void> _showLyrics(BuildContext context, Song song) async {
    final lyrics = song.lyrics.trim();
    await showModalBottomSheet<void>(
      context: context,
      backgroundColor: const Color(0xFF121216),
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
      ),
      builder: (context) => SafeArea(
        child: SizedBox(
          height: MediaQuery.of(context).size.height * .68,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(24, 22, 24, 18),
            child: Column(
              children: [
                const Text(
                  'كلمات الأغنية',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.w800),
                ),
                const SizedBox(height: 14),
                Text(
                  song.title,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: mawjaTextMuted,
                    fontSize: 12,
                  ),
                ),
                const Divider(height: 26, color: Color(0xFF2B2B32)),
                Expanded(
                  child: lyrics.isEmpty
                      ? const Center(
                          child: Column(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(
                                Icons.lyrics_outlined,
                                size: 42,
                                color: mawjaTextMuted,
                              ),
                              SizedBox(height: 14),
                              Text(
                                'لا توجد كلمات محفوظة لهذه الأغنية.',
                                textAlign: TextAlign.center,
                                style: TextStyle(color: mawjaTextMuted),
                              ),
                              SizedBox(height: 8),
                              Text(
                                'أضفها من خيارات الأغنية ثم تعديل البيانات.',
                                textAlign: TextAlign.center,
                                style: TextStyle(
                                  color: mawjaTextMuted,
                                  fontSize: 12,
                                ),
                              ),
                            ],
                          ),
                        )
                      : SingleChildScrollView(
                          child: SelectableText(
                            lyrics,
                            textAlign: TextAlign.center,
                            style: const TextStyle(
                              color: Colors.white,
                              fontSize: 17,
                              height: 2,
                            ),
                          ),
                        ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Future<void> _showDetails(BuildContext context, Song song) async {
    await showModalBottomSheet<void>(
      context: context,
      backgroundColor: const Color(0xFF121216),
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
      ),
      builder: (context) => SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(22),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text('تفاصيل الأغنية',
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.w800)),
              const SizedBox(height: 18),
              _DetailRow(label: 'الأغنية', value: song.title),
              _DetailRow(label: 'الفنان', value: song.artist),
              _DetailRow(
                  label: 'الألبوم',
                  value: song.album.isEmpty ? 'غير محدد' : song.album),
              _DetailRow(label: 'المدة', value: _format(song.duration)),
            ],
          ),
        ),
      ),
    );
  }

  Future<void> _showQueue(BuildContext context, MusicProvider music) async {
    final player = music.audioHandler.player;
    final items = music.audioHandler.queue.value;
    final currentIndex = player.currentIndex ?? -1;
    await showModalBottomSheet<void>(
      context: context,
      backgroundColor: const Color(0xFF121216),
      isScrollControlled: true,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
      ),
      builder: (context) => SafeArea(
        child: SizedBox(
          height: MediaQuery.of(context).size.height * .55,
          child: ListView(
            padding: const EdgeInsets.all(18),
            children: [
              const Text('قائمة التشغيل الحالية',
                  style: TextStyle(fontWeight: FontWeight.w800, fontSize: 17)),
              const SizedBox(height: 12),
              for (var i = currentIndex; i < items.length; i++)
                ListTile(
                  leading: const Icon(Icons.music_note_rounded,
                      color: mawjaTextMuted),
                  title: Text(items[i].title),
                  subtitle: Text(items[i].artist ?? ''),
                  trailing: i == currentIndex
                      ? const Icon(Icons.volume_up_rounded,
                          color: mawjaAccent)
                      : null,
                  onTap: () async {
                    await player.seek(Duration.zero, index: i);
                    await player.play();
                    if (context.mounted) Navigator.pop(context);
                  },
                ),
            ],
          ),
        ),
      ),
    );
  }

  String _format(Duration value) =>
      '${value.inMinutes}:${(value.inSeconds % 60).toString().padLeft(2, '0')}';
}

class _PillButton extends StatelessWidget {
  const _PillButton({
    required this.icon,
    required this.label,
    required this.onTap,
    this.iconColor = Colors.white,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;
  final Color iconColor;

  @override
  Widget build(BuildContext context) => InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(20),
        child: Container(
          height: 36,
          padding: const EdgeInsets.symmetric(horizontal: 14),
          decoration: BoxDecoration(
            color: Colors.white.withOpacity(.10),
            borderRadius: BorderRadius.circular(20),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(icon, size: 17, color: iconColor),
              const SizedBox(width: 6),
              Text(label,
                  style: const TextStyle(
                      fontSize: 11, fontWeight: FontWeight.w600)),
            ],
          ),
        ),
      );
}


class _ModePill extends StatelessWidget {
  const _ModePill({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => TextButton(
        onPressed: onTap,
        style: TextButton.styleFrom(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
          backgroundColor: selected ? Colors.white.withOpacity(.16) : Colors.transparent,
          foregroundColor: Colors.white,
          minimumSize: Size.zero,
          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
        ),
        child: Text(label,
            style: TextStyle(
                fontSize: 12,
                fontWeight: selected ? FontWeight.w800 : FontWeight.w500)),
      );
}

class _BottomTab extends StatelessWidget {
  const _BottomTab({required this.label, required this.onTap});

  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => TextButton(
        onPressed: onTap,
        style: TextButton.styleFrom(
          foregroundColor: Colors.white70,
          padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
          minimumSize: Size.zero,
          tapTargetSize: MaterialTapTargetSize.shrinkWrap,
        ),
        child: Text(label, style: const TextStyle(fontSize: 12)),
      );
}

class _DetailRow extends StatelessWidget {
  const _DetailRow({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 7),
        child: Row(
          children: [
            SizedBox(
              width: 76,
              child: Text(label,
                  style: const TextStyle(color: mawjaTextMuted, fontSize: 13)),
            ),
            Expanded(
              child: Text(value,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontWeight: FontWeight.w600)),
            ),
          ],
        ),
      );
}
