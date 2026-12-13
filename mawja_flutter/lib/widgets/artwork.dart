import 'dart:io';

import 'package:flutter/material.dart';

import '../app.dart';

class MawjaArtwork extends StatelessWidget {
  const MawjaArtwork({
    super.key,
    this.path,
    this.size,
    this.radius = 10,
    this.isLiked = false,
  });

  final String? path;
  final double? size;
  final double radius;
  final bool isLiked;

  @override
  Widget build(BuildContext context) {
    final child = isLiked
        ? Container(
            decoration: const BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [Color(0xFF9A5BFF), Color(0xFF4258C9)],
              ),
            ),
            child: const Center(
              child: Icon(Icons.favorite_rounded,
                  color: Colors.white, size: 34),
            ),
          )
        : _fileArtwork();

    return ClipRRect(
      borderRadius: BorderRadius.circular(radius),
      child: SizedBox(
        width: size,
        height: size,
        child: child,
      ),
    );
  }

  Widget _fileArtwork() {
    final file = path == null ? null : File(path!);
    if (file != null && file.existsSync()) {
      return Image.file(
        file,
        fit: BoxFit.cover,
        errorBuilder: (_, __, ___) => _placeholder(),
      );
    }
    return _placeholder();
  }

  Widget _placeholder() => Container(
        color: mawjaSurface2,
        child: const Center(
          child: Icon(Icons.music_note_rounded,
              color: mawjaTextMuted, size: 30),
        ),
      );
}
