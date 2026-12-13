import 'dart:io';
import 'dart:typed_data';

import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:image_cropper/image_cropper.dart';
import 'package:image_picker/image_picker.dart';

import '../app.dart';

class AddSongScreen extends StatefulWidget {
  const AddSongScreen({super.key, required this.onSaved});
  final VoidCallback onSaved;

  @override
  State<AddSongScreen> createState() => _AddSongScreenState();
}

class _AddSongScreenState extends State<AddSongScreen> {
  final _artist = TextEditingController();
  final _album = TextEditingController();
  List<PlatformFile> _audioFiles = [];
  String? _coverPath;
  bool _busy = false;

  @override
  void dispose() {
    _artist.dispose();
    _album.dispose();
    super.dispose();
  }

  Future<void> _pickAudio() async {
    final files = await FilePicker.pickFiles(
      type: FileType.audio,
      allowMultiple: true,
      withData: true,
    );
    if (files == null || files.files.isEmpty) return;
    final supported = files.files.where((file) {
      final ext = (file.extension ?? '').toLowerCase();
      return const {
        'mp3', 'm4a', 'aac', 'wav', 'flac', 'ogg', 'opus', 'wma'
      }.contains(ext);
    }).toList();
    if (supported.isEmpty) {
      _message('اختر ملفات صوتية بصيغة MP3 أو M4A أو FLAC أو WAV أو OGG.');
      return;
    }
    final merged = <String, PlatformFile>{};
    for (final file in [..._audioFiles, ...supported]) {
      final key = file.path ?? '${file.name}:${file.size}';
      merged[key] = file;
    }
    setState(() => _audioFiles = merged.values.toList());
    if (supported.length != files.files.length) {
      _message('تم تجاهل الملفات ذات الصيغ غير المدعومة.');
    }
  }

  Future<void> _pickCover() async {
    final image = await ImagePicker().pickImage(
      source: ImageSource.gallery,
      imageQuality: 100,
    );
    if (image == null) return;
    final cropped = await ImageCropper().cropImage(
      sourcePath: image.path,
      aspectRatio: const CropAspectRatio(ratioX: 1, ratioY: 1),
      compressFormat: ImageCompressFormat.jpg,
      compressQuality: 92,
      uiSettings: [
        AndroidUiSettings(
          toolbarTitle: 'قص غلاف الأغاني',
          toolbarColor: const Color(0xFF17171D),
          toolbarWidgetColor: Colors.white,
          lockAspectRatio: true,
          initAspectRatio: CropAspectRatioPreset.square,
        ),
      ],
    );
    if (cropped != null) setState(() => _coverPath = cropped.path);
  }

  Future<void> _save() async {
    if (_audioFiles.isEmpty) {
      _message('اختر أغنية واحدة على الأقل.');
      return;
    }
    if (_coverPath == null) {
      _message('اختر صورة الغلاف أولاً.');
      return;
    }
    setState(() => _busy = true);
    var saved = 0;
    try {
      final music = MusicScope.of(context);
      for (final file in _audioFiles) {
        Uint8List? bytes;
        if (file.path == null) {
          try {
            bytes = await file.readAsBytes();
          } catch (_) {
            continue;
          }
        }
        final title = file.name.replaceFirst(RegExp(r'\.[^.]+$'), '');
        await music.addSong(
          audioPath: file.path ?? '',
          audioBytes: bytes,
          fileName: file.name,
          coverPath: _coverPath!,
          title: title,
          artist: _artist.text,
          album: _album.text,
        );
        saved++;
      }
      if (!mounted) return;
      _message('تمت إضافة $saved أغنية إلى مكتبتك.');
      setState(() {
        _audioFiles = [];
        _coverPath = null;
      });
      _artist.clear();
      _album.clear();
      widget.onSaved();
    } catch (error) {
      _message('تعذرت إضافة بعض الأغاني: $error');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _createPlaylist() async {
    final controller = TextEditingController();
    final created = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: mawjaSurface2,
        title: const Text('قائمة تشغيل جديدة'),
        content: TextField(
          controller: controller,
          autofocus: true,
          maxLength: 40,
          decoration: const InputDecoration(labelText: 'اسم القائمة'),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('إلغاء'),
          ),
          FilledButton(
            onPressed: () =>
                Navigator.pop(context, controller.text.trim().isNotEmpty),
            child: const Text('إنشاء'),
          ),
        ],
      ),
    );
    if (created == true) {
      await MusicScope.of(context).createPlaylist(controller.text);
      _message('تم إنشاء قائمة التشغيل.');
    }
    controller.dispose();
  }

  void _message(String value) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(value)));
  }

  @override
  Widget build(BuildContext context) {
    return SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(22, 22, 22, 36),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text('أضف موسيقاك',
              style: TextStyle(fontSize: 27, fontWeight: FontWeight.w900)),
          const SizedBox(height: 6),
          const Text('ملفاتك تُنسخ إلى مساحة التطبيق وتعمل دون إنترنت.',
              style: TextStyle(color: mawjaTextMuted, fontSize: 13)),
          const SizedBox(height: 18),
          Align(
            alignment: AlignmentDirectional.centerEnd,
            child: OutlinedButton.icon(
              onPressed: _busy ? null : _createPlaylist,
              icon: const Icon(Icons.playlist_add_rounded),
              label: const Text('إنشاء قائمة تشغيل'),
            ),
          ),
          const SizedBox(height: 6),
          Center(
            child: InkWell(
              onTap: _pickCover,
              borderRadius: BorderRadius.circular(14),
              child: Container(
                width: 190,
                height: 190,
                clipBehavior: Clip.antiAlias,
                decoration: BoxDecoration(
                  color: mawjaSurface,
                  borderRadius: BorderRadius.circular(14),
                  border: Border.all(
                    color: _coverPath == null ? Colors.white24 : mawjaAccent,
                  ),
                ),
                child: _coverPath == null
                    ? const Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Icon(Icons.add_photo_alternate_outlined,
                              color: mawjaAccent, size: 42),
                          SizedBox(height: 12),
                          Text('اختر صورة الغلاف',
                              style: TextStyle(fontWeight: FontWeight.w700)),
                          SizedBox(height: 5),
                          Text('اضغط لاختيار صورة من الاستوديو',
                              style: TextStyle(
                                  color: mawjaTextMuted, fontSize: 11)),
                        ],
                      )
                    : Image.file(File(_coverPath!), fit: BoxFit.cover),
              ),
            ),
          ),
          const SizedBox(height: 20),
          InkWell(
            onTap: _busy ? null : _pickAudio,
            borderRadius: BorderRadius.circular(15),
            child: Container(
              width: double.infinity,
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: mawjaSurface,
                borderRadius: BorderRadius.circular(15),
                border: Border.all(color: const Color(0xFF2A2A32)),
              ),
              child: Row(
                children: [
                  const Icon(Icons.audio_file_rounded,
                      color: mawjaAccent, size: 34),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          _audioFiles.isEmpty
                              ? 'اختيار أغنية أو عدة أغاني'
                              : 'تم اختيار ${_audioFiles.length} ملف صوتي',
                          style: const TextStyle(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 4),
                        const Text('MP3 • M4A • AAC • FLAC • WAV • OGG',
                            style: TextStyle(
                                color: mawjaTextMuted, fontSize: 11)),
                      ],
                    ),
                  ),
                  const Icon(Icons.folder_open_rounded,
                      color: mawjaTextMuted),
                ],
              ),
            ),
          ),
          if (_audioFiles.isNotEmpty) ...[
            const SizedBox(height: 10),
            Container(
              constraints: const BoxConstraints(maxHeight: 160),
              decoration: BoxDecoration(
                color: mawjaSurface,
                borderRadius: BorderRadius.circular(12),
              ),
              child: ListView.builder(
                shrinkWrap: true,
                itemCount: _audioFiles.length,
                itemBuilder: (context, index) => ListTile(
                  dense: true,
                  leading: const Icon(Icons.music_note_rounded,
                      color: mawjaAccent),
                  title: Text(_audioFiles[index].name,
                      maxLines: 1, overflow: TextOverflow.ellipsis),
                  trailing: IconButton(
                    onPressed: () =>
                        setState(() => _audioFiles.removeAt(index)),
                    icon: const Icon(Icons.close_rounded, size: 18),
                  ),
                ),
              ),
            ),
          ],
          const SizedBox(height: 20),
          TextField(
            controller: _artist,
            decoration: const InputDecoration(
              labelText: 'اسم الفنان (اختياري)',
              prefixIcon: Icon(Icons.person_outline_rounded),
            ),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _album,
            decoration: const InputDecoration(
              labelText: 'اسم الألبوم (اختياري)',
              prefixIcon: Icon(Icons.album_outlined),
            ),
          ),
          const SizedBox(height: 24),
          SizedBox(
            width: double.infinity,
            height: 54,
            child: FilledButton.icon(
              onPressed: _busy ? null : _save,
              style: FilledButton.styleFrom(
                  backgroundColor: Colors.white, foregroundColor: Colors.black),
              icon: _busy
                  ? const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    )
                  : const Icon(Icons.library_add_rounded),
              label: Text(_busy ? 'جارٍ الحفظ...' : 'حفظ في المكتبة',
                  style: const TextStyle(fontWeight: FontWeight.w800)),
            ),
          ),
        ],
      ),
    );
  }
}
