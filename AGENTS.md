# AGENTS.md

Guidance for AI coding agents working in this repository.

## Project Overview
**Pulse Offline** (`com.personal.musicplayer`) is a 100% offline, personal-use Android music player written in **Kotlin** with **Jetpack Compose (Material 3)**.
- **No network / no Play Store**: Do **not** add `INTERNET` permissions, analytics, or online streaming dependencies.
- **SDK & Tooling**: `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, Java 17, Kotlin `2.0.21`, AGP `8.7.3`, KSP `2.0.21-1.0.28`.
- **Core Stack**: Jetpack Compose BOM `2024.12.01`, AndroidX Media3 `1.5.1` (`ExoPlayer` + `MediaSessionService`), Room `2.6.1`, Coil `2.7.0`, Palette `1.0.0`.

## Build & Test Commands
This repository uses the local Gradle `8.11.1` binary (no `gradlew` script is checked in):

```bash
# Run unit tests and build debug APK
/home/wise/.gradle/wrapper/dists/gradle-8.11.1-bin/bpt9gzteqjrbo1mjrsomdt32c/gradle-8.11.1/bin/gradle --no-daemon testDebugUnitTest assembleDebug
```

- **Debug APK output**: `app/build/outputs/apk/debug/app-debug.apk`
- **Local SDK config**: `local.properties` (`sdk.dir=/home/wise/Android/Sdk`)
- **Version catalog**: `gradle/libs.versions.toml`

## Architecture & Key Files
- **Entry & Navigation**: `app/src/main/java/com/personal/musicplayer/MainActivity.kt`
  - Handles runtime permissions (`READ_MEDIA_AUDIO` on Android 13+, `READ_EXTERNAL_STORAGE` on Android 12 and below, `POST_NOTIFICATIONS` on Android 13+).
  - Hosts 3-tab bottom navigation (**Songs**, **Albums**, **Playlists**), persistent `MiniPlayer`, and slide-up `NowPlayingSheet`.
- **State Management**: `app/src/main/java/com/personal/musicplayer/ui/MusicViewModel.kt`
  - Exposes `StateFlow`s for scanned songs, search-filtered songs, albums, playlists, favorites, playback state, and Palette-extracted `dominantColor`.
- **Data Layer**:
  - `app/src/main/java/com/personal/musicplayer/data/model/Song.kt` — `Song`, `Album`, and `Playlist` data classes.
  - `app/src/main/java/com/personal/musicplayer/data/repository/MusicRepository.kt` — Queries `MediaStore.Audio.Media` (`IS_MUSIC != 0`, all local audio formats) and bridges Room playlist/favorite operations.
  - `app/src/main/java/com/personal/musicplayer/data/local/` — `Entities.kt`, `PlaylistDao.kt`, `MusicDatabase.kt` (`offline_music_player.db`).
- **Playback Layer**:
  - `app/src/main/java/com/personal/musicplayer/playback/PlaybackService.kt` — `MediaSessionService` hosting `ExoPlayer` with `AudioAttributes` (`USAGE_MEDIA`, `CONTENT_TYPE_MUSIC`) and `setHandleAudioBecomingNoisy(true)`.
  - `app/src/main/java/com/personal/musicplayer/playback/PlayerConnection.kt` — `MediaController` wrapper exposing `PlaybackState` and polling playback position.
- **UI & Utilities**:
  - `app/src/main/java/com/personal/musicplayer/ui/theme/Theme.kt` — Dark-first Material 3 color palette.
  - `app/src/main/java/com/personal/musicplayer/ui/util/AlbumArtFetcher.kt` — Custom Coil `AudioArtworkFetcher` (`loadThumbnail` + `MediaMetadataRetriever` + album art URI fallback) and `MusicUtils` (`formatDuration`, `matchesQuery`, `filterSongs`).
  - `app/src/main/java/com/personal/musicplayer/ui/components/` — `AlbumArtwork.kt` (`AlbumArtwork`, `SongRow`, `AddToPlaylistDialog`), `MiniPlayer.kt`.
  - `app/src/main/java/com/personal/musicplayer/ui/screens/` — `SongsScreen.kt`, `AlbumsScreen.kt`, `PlaylistsScreen.kt`, `NowPlayingSheet.kt`.

## Conventions & Gotchas
- **Unit Testing**: `app/build.gradle.kts` enables `testOptions.unitTests.isReturnDefaultValues = true`. Android framework stubs like `android.net.Uri.EMPTY` return `null` in plain JVM tests, so keep pure logic testable without constructing `Uri` (as done in `MusicUtils.matchesQuery` and `app/src/test/java/com/personal/musicplayer/MusicUtilsTest.kt`).
- **UI Consistency**: Reuse `SongRow` and `AlbumArtwork` from `AlbumArtwork.kt` rather than duplicating list-row or artwork-loading logic across screens.
- **Deprecation-Free Icons**: Prefer `Icons.AutoMirrored.Filled.*` (e.g., `PlaylistAdd`, `QueueMusic`, `ArrowBack`) to keep Kotlin compilation warning-free.
- **Verification**: Always run `testDebugUnitTest assembleDebug` after code changes and confirm zero errors.
