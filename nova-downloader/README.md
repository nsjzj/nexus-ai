# Nova Downloader

Android downloader built with Kotlin, Jetpack Compose, Android DownloadManager, and the embedded yt-dlp engine.

## Current features
- Arabic-first right-to-left interface with a dark theme
- Receive shared links from Android apps (including the YouTube share menu)
- Analyze supported video URLs and list the available video formats/heights
- Download audio-only or video using yt-dlp
- Merge separate video and audio streams into one MKV file with FFmpeg when needed
- Preserve the source title in downloaded filenames
- Direct HTTP/HTTPS file downloads using Android DownloadManager
- In-app download history with search, media filters, compact/large layouts, sorting, and periodic refresh
- Local music/video library, audio playback, favorites, playlists, and MP3-specific custom cover art
- Saves yt-dlp downloads to `Downloads/Nova Downloader` on Android 10+
- GitHub Actions workflow for producing a debug APK

## Download behavior and limitations
- yt-dlp is bundled through `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2`.
- Available formats depend on the source URL and the formats exposed by that source. The app displays formats returned by yt-dlp; it cannot guarantee that every listed format will remain downloadable.
- When the chosen video format has no audio stream, Nova downloads an audio stream separately and attempts to merge both streams into an MKV container using FFmpeg stream copy. Actual playback compatibility depends on the codecs provided by the source and still needs testing on a physical device.
- Audio-only downloads are saved in the source audio format when available (for example, M4A or Opus); they are not automatically converted to MP3.
- Some sites may reject standard network requests or require access that the app does not provide. The app does not bypass DRM, paywalls, login requirements, or other access controls. Download only material you have permission to save.
- The embedded engine currently targets `arm64-v8a` Android devices. Older 32-bit-only devices are not supported.
- The current build is a debug APK, not a signed production release. GitHub Actions verifies that the project builds, but it does not test downloads or playback on a physical phone.

## Install
1. Open the latest successful [Nova Downloader APK workflow](https://github.com/nsjzj/nexus-ai/actions/workflows/nova-downloader-apk.yml).
2. Open the newest successful run and download the `Nova-Downloader-debug` artifact.
3. Extract the downloaded ZIP file.
4. Open the APK on your Android phone and approve Android's one-time prompt to allow installation from that file manager/browser.

## Build
Open `nova-downloader` in Android Studio and build the `app` debug variant, or run `.github/workflows/nova-downloader-apk.yml`.

The APK is published as the `Nova-Downloader-debug` artifact on a successful run.
