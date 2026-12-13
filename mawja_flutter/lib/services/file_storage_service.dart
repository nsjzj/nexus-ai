import 'dart:io';
import 'dart:typed_data';

import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';

class FileStorageService {
  Future<Directory> _folder(String name) async {
    final root = await getApplicationDocumentsDirectory();
    final folder = Directory(p.join(root.path, name));
    if (!await folder.exists()) await folder.create(recursive: true);
    return folder;
  }

  Future<String> saveAudio({
    required String id,
    String? sourcePath,
    Uint8List? bytes,
    String? originalName,
  }) async {
    final folder = await _folder('audio');
    final ext = (p.extension(originalName ?? sourcePath ?? '.mp3').isEmpty)
        ? '.mp3'
        : p.extension(originalName ?? sourcePath ?? '.mp3');
    final destination = File(p.join(folder.path, '$id$ext'));
    if (bytes != null && bytes.isNotEmpty) {
      await destination.writeAsBytes(bytes, flush: true);
    } else if (sourcePath != null) {
      await File(sourcePath).copy(destination.path);
    } else {
      throw StateError('تعذر الوصول إلى ملف الصوت المحدد.');
    }
    return destination.path;
  }

  Future<String> saveCover({
    required String id,
    required String sourcePath,
  }) async {
    final folder = await _folder('covers');
    final destination = File(p.join(folder.path, '$id.jpg'));
    await File(sourcePath).copy(destination.path);
    return destination.path;
  }

  Future<void> deletePath(String path) async {
    final file = File(path);
    if (await file.exists()) await file.delete();
  }
}
