import 'package:flutter/material.dart';

import '../app.dart';
import '../models/song.dart';
import 'artwork.dart';

class SongTile extends StatelessWidget {
  const SongTile({
    super.key,
    required this.song,
    required this.onTap,
    required this.onLike,
    required this.onMenu,
    this.trailing,
  });

  final Song song;
  final VoidCallback onTap;
  final VoidCallback onLike;
  final VoidCallback onMenu;
  final Widget? trailing;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(14),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 7),
        child: Row(
          children: [
            MawjaArtwork(path: song.coverPath, size: 52, radius: 7),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(song.title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                          fontSize: 14, fontWeight: FontWeight.w700)),
                  const SizedBox(height: 4),
                  Text(song.artist,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: const TextStyle(
                          color: mawjaTextMuted, fontSize: 12)),
                ],
              ),
            ),
            if (trailing != null)
              trailing!
            else ...[
              IconButton(
                visualDensity: VisualDensity.compact,
                onPressed: onLike,
                icon: Icon(
                  song.isLiked
                      ? Icons.favorite_rounded
                      : Icons.favorite_border_rounded,
                  color: song.isLiked ? const Color(0xFFFF6D9D) : mawjaTextMuted,
                  size: 20,
                ),
              ),
              IconButton(
                visualDensity: VisualDensity.compact,
                onPressed: onMenu,
                icon: const Icon(Icons.more_vert_rounded,
                    color: mawjaTextMuted),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
