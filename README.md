# 🎧 MONOTONE — Offline Nothing-Inspired Music Player

> **Pure monochrome. Zero clutter. 100% offline-first.**  
> Built with **Kotlin + Jetpack Compose + Media3 (ExoPlayer + FFmpeg)**, inspired by Nothing OS dot-matrix hardware aesthetics and fluid physics-based motion.

---

## ✨ What Makes Monotone Special

### 🖤 Strict Monochrome & Fluid Motion
- 🎨 **Themes:** System, Dark, Light, **Pure AMOLED Night (`#000000`)**, plus an optional **Material You Dynamic Color** toggle.
- 🖼️ **Artwork Control:** Classic grayscale monochrome by default, or flip on **Color Artwork (Original)** in Settings anytime.
- 🔘 **Nothing OS Visual Language:** `DotGothic16` dot-matrix display headings, `Space Mono` body typography, subtle cached dot-grid backgrounds, `1dp` hairline dividers, and a **dotted wave seekbar**.
- 🌀 **Physics-Based Micro-Interactions:** Tactile spring-bounce buttons, smooth shared-element zoom from Mini Player to Now Playing, and animated dot-matrix visualizers.

### 🔊 Audiophile Playback & DJ Transitions
- 🎼 **Plays Everything Locally:** MP3, FLAC, ALAC, WAV, APE, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, AC3, and DTS via **Media3 ExoPlayer + MIDI + Jellyfin FFmpeg**.
- 🌌 **Spatial Audio & Lossless:** `LOSSLESS` & `SPATIAL // ATMOS` badges with Android `Spatializer` support (on compatible headphones/hardware) and `Virtualizer` fallback.
- 🎚️ **Toggleable Song Transitions:** Switch between **Standard**, **Crossfade** (1s–12s), and **AutoMix** (DJ-style tempo time-stretching + reverb transitions, automatically off during sequential album playback).
- 📻 **AutoPlay & Stations:** Automatically queues similar local tracks when a playlist ends, or launch an instant **Station** from any song or artist.
- 🎛️ **5-Band Equalizer & Speed:** Built-in 5-band EQ with presets, system EQ shortcut, `0.5x–2.0x` playback speed, A-B loop, gapless playback, and sleep timer.

### 🎤 Real-Time Lyrics, Pronunciation & Lyrics Studio
- 📜 **Offline-First Priority:** Embedded tags → local `.lrc` file → Room cache → optional **LRCLIB** lookup (`/api/get` & `/api/search` preferring synced LRC).
- 🗣️ **Real-Time Pronunciation:** On-device offline transliteration/romanization for non-Latin lyrics (Japanese, Korean, Cyrillic, etc.).
- 🎞️ **Canvas Looping Visuals:** Ambient dot-matrix orbital visuals behind Now Playing and Lyrics.
- 🛠️ **Built-in Lyrics Studio:** Add, edit, reorder lines, and tap **Stamp Time** while listening to create synced `.lrc` lyrics right on your phone.

### 📊 Monotone Insights (Replay & Accurate Time Tracking)
- ⏱️ **True Wall-Clock Tracking:** Measures actual audible seconds using `SystemClock.elapsedRealtime()` (ignores pauses, buffering, seeks, and audio focus loss; counts every loop with no duration cap).
- 📅 **Monthly, Yearly Replay & All-Time:** Track **Top 5 Songs, Artists, Albums, Genres**, total hours/minutes, unique tracks, peak day, and listening milestones.
- 📸 **Shareable Highlight Card:** Export and share a Nothing-style monochrome Insights PNG card straight from the app.

### 📌 Pins, Reimagined Artist Pages & Smart Library
- 📌 **Pin Up to 6 Favorites:** Pin songs, albums, or artists to the top of your Library with a custom default action (**Play**, **Shuffle**, or **Open**).
- 🧑‍🎤 **Reimagined Artist Pages:** Custom dot-matrix monogram logo, curated featured release, albums row, and one-tap **Start Station**.
- ⚡ **Fast Fuzzy Search & Smart Shuffle:** Accent-insensitive, typo-tolerant search across songs, albums, artists, and genres; **Smart Shuffle** weights favorites, real listening time, and 10s skip history.
- 🏷️ **In-Place Tag Editor:** Edit single or batch metadata (title, artist, album, genre, year, track, cover art, embedded lyrics) with Android 11+ `MediaStore.createWriteRequest` support.

### 🧩 Gestures, Widgets, Casting & Persistent Backups
- 👆 **Swipe Gestures:** Swipe **right/left** on the Mini Player or Now Playing title to skip/go back; swipe **up/down** to expand/minimize; drag to reorder queues and playlists.
- 📱 **Home Screen Widget & Casting:** Monochrome playback widget for your home screen + quick Cast / Wireless Audio output settings.
- 💾 **Seamless Updates & Persistent Backups:** Signed with a consistent debug keystore for direct in-place APK updates, plus automatic local snapshots in `Documents/Monotone/monotone_auto_backup.json` so your Insights, playlists, and settings survive uninstalls.

---

## 🚀 How to Build & Install the APK (No Coding Needed!)

1. **Fork or Upload** all files in this repository to your own GitHub repo.
2. Open the **Actions** tab at the top of your GitHub repository.
3. Click **Build Debug APK** → **Run workflow** (it also runs automatically on every push).
4. Wait ~3–4 minutes for the green ✅ checkmark.
5. Scroll down to **Artifacts** and download **`MusicPlayer-debug-apk`**.
6. Unzip it, open **`app-debug.apk`** on your Android phone, and tap **Install**!

> **Note:** GitHub Actions automatically downloads the bundled Google Fonts (`DotGothic16` & `Space Mono`) during the build, so no manual setup is required.
