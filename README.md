# Potato Music Player

A lightweight, 100% offline Android music player built with **Kotlin**, **Jetpack Compose (Material 3)**, **AndroidX Media3 (ExoPlayer)**, and **Room**.

## Features

- **100% Offline & Private**: Zero `INTERNET` permissions, zero analytics, zero ads.
- **Manual Scan + Room Cache**: Scans all local audio formats (`mp3`, `m4a`, `flac`, `wav`, `ogg`, etc.) via `MediaStore` and caches your library locally in Room for instant app startup. Tap the **Scan** button whenever you add new music.
- **3-Tab Library**:
  - **Songs**: Instant search (title, artist, album), sort options (`Title A–Z`, `Recently Added`, `Artist`, `Duration`), Shuffle, Play All, Favorites, and `⋮` queue/playlist actions.
  - **Albums**: 2-column album art grid with search, sorting, and an Album Detail view.
  - **Playlists**: Built-in **Favorites** smart playlist plus custom Room-persisted playlists with 2×2 album art collages.
- **Spotify / YouTube Music Inspired Player**:
  - **Persistent Mini-Player**: Thin progress bar, marquee track title, Play/Pause, Next, horizontal swipe to skip, vertical swipe down to dismiss, and tap to expand.
  - **Full-Screen Now Playing**: Opaque `#121212` Spotify-style layout with dynamic Palette-extracted gradient, centered artwork with swipe-to-skip, thin `3dp` seekbar, Shuffle, Repeat (`Off` / `All` / `One`), **Sleep Timer** (`15m`, `30m`, `45m`, `60m`, `End of track`), **Up Next** queue sheet, and swipe-down to collapse.
- **Background Playback & Continuity**: Hosted in a Media3 `MediaSessionService` for lock-screen/notification controls, headphone disconnect handling, and automatic restoration of your last played track and position.

## Tech Stack

- **Language**: Kotlin `2.0.21`
- **UI**: Jetpack Compose (BOM `2024.12.01`), Material 3, Material Icons Extended
- **Playback**: AndroidX Media3 `1.5.1` (`ExoPlayer` + `MediaSessionService`)
- **Database**: Room `2.6.1` (KSP)
- **Images & Colors**: Coil `2.7.0` (custom `AudioArtworkFetcher` with album-keyed disk cache) + AndroidX Palette `1.0.0`
- **SDK**: `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`

## Installation

Download the latest `app-release.apk` from the [GitHub Releases](https://github.com/Muhaiminurrashid/potato-player/releases) page and install it on your Android device (Android 8.0+), or install via `adb`:

```bash
adb install -r app-release.apk
```

## Building from Source

```bash
# Run unit tests and build the R8-optimized release APK
./gradlew testDebugUnitTest assembleRelease
```

## License

Licensed under the [MIT License](LICENSE).
