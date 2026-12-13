import 'package:audio_service/audio_service.dart';
import 'package:flutter/material.dart';

import 'app.dart';
import 'providers/music_provider.dart';
import 'services/mawja_audio_handler.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  final audioHandler = await AudioService.init<MawjaAudioHandler>(
    builder: MawjaAudioHandler.new,
    config: const AudioServiceConfig(
      androidNotificationChannelId: 'com.mawja.player.audio',
      androidNotificationChannelName: 'تشغيل موجة',
      androidNotificationOngoing: true,
      androidStopForegroundOnPause: true,
    ),
  );

  final music = MusicProvider(audioHandler: audioHandler);
  await music.init();

  runApp(MawjaApp(music: music));
}
