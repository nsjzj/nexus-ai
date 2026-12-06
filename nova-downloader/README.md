# Nova Downloader

Android-first downloader built with Kotlin and Jetpack Compose.

## Current MVP
- Arabic-first right-to-left interface with a dark theme
- Direct HTTP/HTTPS file downloads using Android DownloadManager
- Android system notifications for download progress and completion
- In-app download list showing DownloadManager status and byte progress
- GitHub Actions workflow for producing a debug APK

## Current limitations
- Website video extraction (including yt-dlp), playlists, subtitle selection, and advanced format selection are not integrated yet.
- The current build is a debug APK, not a signed production release.
- The app does not bypass DRM, login requirements, paywalls, or other access controls. Only download content you are authorized to save.

## Build
Open `nova-downloader` in Android Studio and build the `app` debug variant, or run the workflow at `.github/workflows/nova-downloader-apk.yml`.

The APK is published as the `Nova-Downloader-debug` artifact on a successful GitHub Actions run.
