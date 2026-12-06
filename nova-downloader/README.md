# Nova Downloader

Android downloader built with Kotlin, Jetpack Compose, Android DownloadManager, and the embedded yt-dlp engine.

## Current MVP
- Arabic-first right-to-left interface with a dark theme
- Direct HTTP/HTTPS file downloads using Android DownloadManager
- Video downloads from supported public URLs through yt-dlp
- Download progress in the app and an in-app download history
- Saves yt-dlp downloads to `Downloads/Nova Downloader` on Android 10+
- GitHub Actions workflow for producing a debug APK

## Download behavior and limitations
- yt-dlp is bundled through `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2` (MIT-licensed library).
- The home screen includes a quality selector (best available, 144p, 240p, 360p, 480p, 720p, 1080p, 1440p, 2160p). It asks yt-dlp for the best single-file format at or below the selected height. Actual availability depends on each video's formats. High resolutions on YouTube are often split into separate video and audio streams; those require a merge engine and may fail until that capability is added. Separate stream merging, audio-only mode, playlist downloads, and subtitle selection are not included yet.
- Some sites may reject the free library's standard network requests or require access that the app does not provide. The app does not bypass DRM, paywalls, login requirements, or other access controls. Download only material you have permission to save.
- The embedded engine currently targets `arm64-v8a` Android devices. Older 32-bit-only devices are not supported.
- The current build is a debug APK, not a signed production release. It has been built by GitHub Actions but has not been tested on a physical phone.

## Install
1. Download the `Nova-Downloader-debug` artifact from a successful run of the [APK workflow](https://github.com/nsjzj/nexus-ai/actions/workflows/nova-downloader-apk.yml).
2. Extract the downloaded ZIP file.
3. Open the APK on your Android phone and approve the one-time Android prompt to allow installation from that file manager/browser.

## Build
Open `nova-downloader` in Android Studio and build the `app` debug variant, or run `.github/workflows/nova-downloader-apk.yml`.

The APK is published as the `Nova-Downloader-debug` artifact on a successful GitHub Actions run.
