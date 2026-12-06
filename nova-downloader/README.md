# Nova Downloader

Android-first media downloader project.

## Current MVP
- Arabic-first RTL Compose interface
- URL entry and direct-file downloads through Android DownloadManager
- Download progress/history via Android system notifications and Downloads UI
- GitHub Actions debug APK build

## Important limitation
This initial version downloads direct file URLs only. Website extraction (yt-dlp), playlists, subtitle extraction, and advanced format selection require a compatible Android extraction engine integration. The app does not bypass DRM, authentication, or access controls.

## Build
Open `nova-downloader` in Android Studio and build the `app` debug variant, or use the GitHub Actions workflow in `.github/workflows/android-apk.yml`.
