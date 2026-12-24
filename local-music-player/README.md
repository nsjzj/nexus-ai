# صوتي — Local Music Player

An offline-first Android music player. Import audio files, choose cover art, and set the song and artist names.

## Features
- Import audio using Android's system document picker.
- Add custom cover art, title, and artist.
- Keep the library saved locally on the device.
- Background playback and notification / lock-screen controls with Android Media3.
- Search, play, pause, skip, seek, and a now-playing screen.
- No account or network permission is required.

## Build
Open this folder in Android Studio, or run `gradle :app:assembleDebug`.
The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
A GitHub Actions workflow builds and uploads the debug APK after project changes.

This is an original local music player and does not use YouTube Music branding or proprietary assets.
