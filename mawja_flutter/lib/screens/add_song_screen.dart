import 'dart:io';
import 'dart:typed_data';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:image_cropper/image_cropper.dart';
import 'package:image_picker/image_picker.dart';
import 'package:just_audio/just_audio.dart';

import '../app.dart';

class AddSongScreen extends StatefulWidget {
  const AddSongScreen({super.key, required this.onSaved});
  final VoidCallback onSaved;

  @override
  State<AddSongScreen> createState() => _AddSongScreenState();
}

class _AddSongScreenState extends State<AddSongScreen> {
  final _formKey = GlobalKey<FormState>();
  final _title = TextEditingController();
  final _artist = TextEditingController();
  final _album = TextEditingController();
  PlatformFile? _audio;
  Uint8List? _audioBytes;
  String? _coverPath;
  Duration? _duration;
  bool _busy = false;

  @override
  void dispose() {
    _title.dispose();
    _artist.dispose();
    _album.dispose();
    super.dispose();
  }

  Future<void> _pickAudio() async {
    final file = await FilePicker.pickFile(
      type: FileType.custom,
      allowedExtensions: const ['mp3'],
    );
    if (file == null) return;
    Uint8List? fileBytes;
    if (file.path == null) {
      try {
        fileBytes = await file.readAsBytes();
      } catch (error) {
        _message('تعذر قراءة الملف المحدد: $error');
        return;
      }
    }
    Duration? duration;
    if (file.path != null) {
      final probe = AudioPlayer();
      try {
        duration = await probe.setFilePath(file.path!);
      } catch (_) {
        duration = null;
      } finally {
        await probe.dispose();
      }
    }
    setState(() {
      _audio = file;
      _audioBytes = fileBytes;
      _duration = duration;
      if (_title.text.trim().isEmpty) {
        _title.text = file.name.replaceFirst(RegExp(r'\.mp3$', caseSensitive: false), '');
      }
    });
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
          toolbarTitle: 'قص غلاف الأغنية',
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
    if (!_formKey.currentState!.validate()) return;
    if (_audio == null) {
      _message('اختر ملف MP3 أولاً.');
      return;
    }
    if (_coverPath == null) {
      _message('صورة الغلاف إلزامية. اختر صورة مربعة.');
      return;
    }
    setState(() => _busy = true);
    try {
      await MusicScope.of(context).addSong(
        audioPath: _audio!.path ?? '',
        audioBytes: _audioBytes,
        fileName: _audio!.name,
        coverPath: _coverPath!,
        title: _title.text,
        artist: _artist.text,
        album: _album.text,
      );
      if (!mounted) return;
      _message('تمت إضافة الأغنية إلى مكتبتك.');
      _title.clear();
      _artist.clear();
      _album.clear();
      setState(() {
        _audio = null;
        _audioBytes = null;
        _coverPath = null;
        _duration = null;
      });
      widget.onSaved();
    } catch (error) {
      _message('تعذرت إضافة الأغنية: $error');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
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
      child: Form(
        key: _formKey,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text('أضف موسيقاك',
                style: TextStyle(fontSize: 27, fontWeight: FontWeight.w900)),
            const SizedBox(height: 6),
            const Text('ملفاتك تبقى محفوظة داخل جهازك.',
                style: TextStyle(color: mawjaTextMuted, fontSize: 13)),
            const SizedBox(height: 24),
            Center(
              child: InkWell(
                onTap: _pickCover,
                borderRadius: BorderRadius.circular(14),
                child: Container(
                  width: 218,
                  height: 218,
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
                            Text('مطلوب • قص مربع 1:1',
                                style: TextStyle(
                                    color: mawjaTextMuted, fontSize: 11)),
                          ],
                        )
                      : Image.file(File(_coverPath!), fit: BoxFit.cover),
                ),
              ),
            ),
            const SizedBox(height: 9),
            const Center(
              child: Text('الغلاف إلزامي وبنسبة 1:1',
                  style: TextStyle(color: mawjaTextMuted, fontSize: 11)),
            ),
            const SizedBox(height: 24),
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
                          Text(_audio?.name ?? 'اختيار ملف MP3',
                              maxLines: 1, overflow: TextOverflow.ellipsis),
                          const SizedBox(height: 4),
                          Text(
                            _audio == null
                                ? 'اضغط لفتح ملفات الهاتف'
                                : _duration == null
                                    ? 'تم اختيار الملف'
                                    : 'المدة: ${_formatDuration(_duration!)}',
                            style: const TextStyle(
                                color: mawjaTextMuted, fontSize: 11),
                          ),
                        ],
                      ),
                    ),
                    const Icon(Icons.folder_open_rounded,
                        color: mawjaTextMuted),
                  ],
                ),
              ),
            ),
            const SizedBox(height: 20),
            TextFormField(
              controller: _title,
              decoration: const InputDecoration(
                labelText: 'اسم الأغنية *',
                prefixIcon: Icon(Icons.music_note_rounded),
              ),
              validator: (value) => value == null || value.trim().isEmpty
                  ? 'اكتب اسم الأغنية'
                  : null,
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _artist,
              decoration: const InputDecoration(
                labelText: 'اسم الفنان',
                prefixIcon: Icon(Icons.person_outline_rounded),
              ),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _album,
              decoration: const InputDecoration(
                labelText: 'الألبوم (اختياري)',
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
      ),
    );
  }

  String _formatDuration(Duration value) =>
      '${value.inMinutes}:${(value.inSeconds % 60).toString().padLeft(2, '0')}';
}
