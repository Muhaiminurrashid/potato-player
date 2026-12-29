# AGENTS.md

Guidance for AI coding agents working in this repository.

# INSTRUCTIONS

- Don't asuume anything,
- use skills from SKILLS.md everytime
- always do what user asks for.
- always update the AGENTS.md
- Avoid doing same mistakes
- note down what you did wrong, so we can avoid them in the future. and How to we fixed it in AGENTS.md
- Always look for dead code, dead functions, dead imports, dead features and remove them.
- Don't git add,commit without asking the user. If he approves then Do it.
- Always create a separate branch before editing the code.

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
  - Hosts 4-tab bottom navigation (**Songs**, **Albums**, **Playlists**, **Wrapped**), persistent `MiniPlayer`, and slide-up `NowPlayingSheet`.
- **State Management**: `app/src/main/java/com/personal/musicplayer/ui/MusicViewModel.kt`
  - Exposes `StateFlow`s for scanned songs, search-filtered songs, albums, playlists, favorites, playback state, `analyticsSummary`, and Palette-extracted `dominantColor`.
- **Data Layer**:
  - `app/src/main/java/com/personal/musicplayer/data/model/Song.kt` — `Song`, `Album`, and `Playlist` data classes.
  - `app/src/main/java/com/personal/musicplayer/data/repository/MusicRepository.kt` — Queries `MediaStore.Audio.Media` (`IS_MUSIC != 0`, all local audio formats) and bridges Room playlist/favorite operations.
  - `app/src/main/java/com/personal/musicplayer/data/local/` — `Entities.kt`, `PlaylistDao.kt`, `AnalyticsDao.kt`, `MusicDatabase.kt` (`offline_music_player.db`, v3).
  - `app/src/main/java/com/personal/musicplayer/data/analytics/` — `AnalyticsCalculator.kt` (pure aggregation for All Time / 30 Days / 7 Days Wrapped summaries) and `PlaybackAnalyticsTracker.kt` (tracks active play time and play counts).
- **Playback Layer**:
  - `app/src/main/java/com/personal/musicplayer/playback/PlaybackService.kt` — `MediaSessionService` hosting `ExoPlayer` with `AudioAttributes` (`USAGE_MEDIA`, `CONTENT_TYPE_MUSIC`) and `setHandleAudioBecomingNoisy(true)`.
  - `app/src/main/java/com/personal/musicplayer/playback/PlayerConnection.kt` — `MediaController` wrapper exposing `PlaybackState` and polling playback position.
- **UI & Utilities**:
  - `app/src/main/java/com/personal/musicplayer/ui/theme/Theme.kt` — Dark-first Material 3 color palette.
  - `app/src/main/java/com/personal/musicplayer/ui/util/AlbumArtFetcher.kt` — Custom Coil `AudioArtworkFetcher` (`loadThumbnail` + `MediaMetadataRetriever` + album art URI fallback) and `MusicUtils` (`formatDuration`, `matchesQuery`, `filterSongs`).
  - `app/src/main/java/com/personal/musicplayer/ui/components/` — `AlbumArtwork.kt` (`AlbumArtwork`, `SongRow`, `AddToPlaylistDialog`), `MiniPlayer.kt`.
  - `app/src/main/java/com/personal/musicplayer/ui/screens/` — `SongsScreen.kt`, `AlbumsScreen.kt`, `PlaylistsScreen.kt`, `AnalyticsScreen.kt`, `NowPlayingSheet.kt`.

## Conventions & Gotchas
- **Unit Testing**: `app/build.gradle.kts` enables `testOptions.unitTests.isReturnDefaultValues = true`. Android framework stubs like `android.net.Uri.EMPTY` return `null` in plain JVM tests, so keep pure logic testable without constructing `Uri` (as done in `MusicUtils.matchesQuery` and `app/src/test/java/com/personal/musicplayer/MusicUtilsTest.kt`).
- **UI Consistency**: Reuse `SongRow` and `AlbumArtwork` from `AlbumArtwork.kt` rather than duplicating list-row or artwork-loading logic across screens.
- **Deprecation-Free Icons**: Prefer `Icons.AutoMirrored.Filled.*` (e.g., `PlaylistAdd`, `QueueMusic`, `ArrowBack`) to keep Kotlin compilation warning-free.
- **Verification**: Always run `testDebugUnitTest assembleDebug` after code changes and confirm zero errors.

## Lessons Learned
- **Always branch before editing**: Edited directly on `main` during the analytics feature implementation instead of branching first. Fixed by running `git checkout -b feat/analytics-wrapped` to move uncommitted work onto a dedicated feature branch before committing. Always create the feature branch *before* making any file edits.
