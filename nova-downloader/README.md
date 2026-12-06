# Nova Downloader

A mobile-first Arabic/English media downloader with a local yt-dlp backend.

## Requirements
- Node.js 20+
- yt-dlp installed and available on PATH
- FFmpeg installed and available on PATH (recommended for merging and audio conversion)

## Run
```bash
cd nova-downloader
npm start
```
Open http://localhost:8787 on the same device or local network.

## Features
- Inspect media information and available formats
- Download permitted public videos or audio
- Select a listed format
- Queue jobs, pause/cancel by stopping the process, retry failed jobs
- View files saved in the downloads directory
- Arabic RTL / English LTR, dark interface, installable PWA shell

## Important
This app does not bypass DRM, paywalls, login requirements, or access controls. Only download media you own or are authorized to save, and follow each source's terms.

The backend runs yt-dlp on the machine hosting this app. Keep it private or place it behind authentication before exposing it to the internet. For public deployment, use a hardened host, HTTPS, authentication, rate limits, and strict network egress controls. Do not expose an unauthenticated downloader service.

## Android APK
The current version is a responsive installable web app (PWA). A standalone APK needs an Android packaging step and a reachable, secured backend. It is not an APK yet.
