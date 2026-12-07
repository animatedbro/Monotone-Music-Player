# MONOTONE — Offline Nothing-Style Music Player

A complete, offline-only Android music player built with Kotlin, Jetpack Compose, Media3 (ExoPlayer + FFmpeg decoder), Room, and a strict monochrome Nothing OS-inspired design.

## Features
- **Strict Monochrome Nothing Design**: True black (`#000000`) dark mode + crisp light mode, dot-matrix (`DotGothic16`) + `Space Mono` typography, dot-grid backgrounds, 1dp hairline borders, dotted seekbar with wave animation, dot-matrix visualizer, and grayscale artwork (with an optional color toggle).
- **All Local Audio Formats**: MediaStore + Storage Access Framework (SAF) folder scanning, folder exclusions, gapless playback, crossfade, playback speed, sleep timer, resume on restart, and FFmpeg software decoding (`org.jellyfin.media3:media3-ffmpeg-decoder`) for WMA, APE, ALAC, AC3, DTS, plus MIDI, MP3, FLAC, WAV, AAC, M4A, OGG, OPUS, MKA, AMR.
- **Now Playing & Queue**: Shared-element mini player to full Now Playing transition, swipe gestures, drag-to-reorder queue, swipe-to-remove, Play Next, and Add to Queue.
- **Normal Shuffle, Smart Shuffle & Loop**: Weighted Smart Shuffle (play count, skip rate, recency, favorites, artist/genre similarity, no back-to-back same artist) with an in-app explanation sheet, plus Off / Loop All / Loop One / A-B Loop.
- **Playlists**: Create, rename, delete, custom gallery or dot-matrix pattern covers, drag-to-reorder, swipe-to-remove, multi-select, searchable song picker, plus built-in Favorites and Recently Played.
- **Fast Fuzzy Search**: Accent-insensitive, typo-tolerant live search across Songs, Albums, Artists, and Genres with search history.
- **Tag Editor**: Single and batch metadata editing (title, artist, album artist, album, genre, year, track, cover art, embedded lyrics) using JAudioTagger with Android 11+ `MediaStore.createWriteRequest` support.
- **Lyrics & Immersive View**: Embedded tags → local `.lrc` → Room cache → optional LRCLIB (`/api/get` & `/api/search`) with bulk library fetch, manual edit, and pure-black full-screen synced lyrics view.
- **Daily Mixes**: 3–5 on-device Daily Mixes refreshed at midnight via WorkManager.
- **Settings**: Theme override, scan/exclude folders, crossfade, gapless, speed, grayscale toggle, haptics & mechanical click sound, 5-band Equalizer + system EQ, JSON Backup & Restore.

---

## How to Get Your APK (No Coding Required)

1. **Unzip this file** on your computer. Inside, you will see `app/`, `gradle/`, `.github/`, `build.gradle.kts`, `settings.gradle.kts`, `README.md`, etc.
2. **Create a new repository on GitHub**:
   - Go to [github.com/new](https://github.com/new), name it (e.g. `monotone`), and click **Create repository**.
3. **Upload the files to your GitHub repo**:
   - **Easiest way (no Git commands needed)**: On your new GitHub repo page, click **uploading an existing file**, drag and drop ALL the unzipped files and folders (`app`, `gradle`, `.github`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `.gitignore`, `README.md`) into the upload box, and click **Commit changes**.
   - *(Or with Git)*: Copy the unzipped files into your cloned repo folder, then run:
     ```bash
     git add .
     git commit -m "Initial commit"
     git push
     ```
4. **Open the Actions tab**:
   - On your GitHub repository page, click the **Actions** tab at the top.
   - You will see **Build Debug APK** running automatically (or click **Run workflow** to trigger it manually).
   - Wait ~3–5 minutes for the green checkmark.
5. **Download the APK**:
   - Click the completed workflow run, scroll down to **Artifacts**, and click **MusicPlayer-debug-apk** to download a zip containing `app-debug.apk`.
6. **Install on your Android phone**:
   - Unzip `MusicPlayer-debug-apk.zip`, transfer `app-debug.apk` to your phone (or download it directly on your phone), tap it, and allow **Install from unknown sources** when prompted.

> **Note on Bundled Fonts**: The GitHub Actions workflow automatically downloads the open-source Google Fonts (`DotGothic16` and `Space Mono`) into `app/src/main/res/font/` right before compiling the APK, so no manual font setup is needed.
