# 🎧 MONOTONE — Offline Nothing-Inspired Music Player (`v2.0.0-beta`)

> **Pure monochrome. Zero clutter. 100% offline-first.**  
> Built with **Kotlin + Jetpack Compose + Media3 (ExoPlayer + FFmpeg)**, inspired by Nothing OS dot-matrix hardware aesthetics and physics-based motion.

---

## ✨ Features & Settings Overview

### 🖤 Monochrome Design, Themes & Gestures
- 🎨 **Themes:** Switch between **System**, **Dark**, **Light**, and **Pure AMOLED (`#000000`)**, plus an optional **Material You Dynamic Color** toggle.
- 🖼️ **Artwork Toggle:** Classic grayscale monochrome by default, or flip on **Color Artwork (Original)** in Settings anytime.
- 🔘 **Nothing OS Visual Language:** `DotGothic16` dot-matrix headings, `Space Mono` body typography, cached dot-grid backgrounds, `1dp` hairline dividers, and a **dotted wave seekbar**.
- 👆 **Fluid Swipe & Spring Controls:** Tactile spring-bounce buttons, shared-element zoom from Mini Player to Now Playing, **swipe right/left** on the Mini Player or Now Playing title to skip/go back, and **swipe up/down** to expand/minimize.
- 🧪 **Built-in BETA Changelog:** Tap the **BETA** button on Home or Settings to see what's new in your installed build.

### 🔊 Audiophile Playback, Dual-Deck AutoMix DJ & Music Haptics
- 🎼 **Plays Every Local Format:** MP3, FLAC, ALAC, WAV, APE, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, AC3, and DTS via **Media3 ExoPlayer + MIDI + Jellyfin FFmpeg**.
- 🌌 **Spatial Audio & Lossless:** `LOSSLESS` & `SPATIAL // ATMOS` badges on Now Playing with Android `Spatializer` (for compatible headphones/receivers) and `Virtualizer` fallback.
- 🎛️ **Adaptive Dual-Deck AutoMix DJ:** Analyzes each track's **BPM, energy, rhythm steadiness, and trailing silence** on-device, then uses a secondary deck to **beat-match tempo**, apply reverb filter-fades, trim dead air, or back off on sudden endings (auto-off during sequential album playback).
- 🎚️ **Toggleable Transitions:** Choose **Standard**, **Crossfade** (`1s–12s`), or **AutoMix** (+ **AutoMix DJ Effects** toggle) in Settings.
- 📳 **Customizable Music Haptics:** Syncs your phone's vibration engine with the track's rhythm—choose **Full Mix** or **Vocals Only**, and set intensity to **Light**, **Medium**, or **Strong**.
- 📻 **AutoPlay & Stations:** Automatically queues similar local tracks when a playlist ends with Repeat Off, or launch an instant **Station** from any song or artist.
- 🎚️ **EQ, Speed & A-B Loop:** Built-in 5-band Equalizer (+ System EQ shortcut), `0.5x–2.0x` playback speed, A-B loop, gapless playback, and sleep timer.

### 🎤 Real-Time Synced Lyrics, Pronunciation & Lyrics Studio
- 📜 **Offline-First Priority:** Embedded tags → local `.lrc` file → Room cache → optional **LRCLIB** lookup (`/api/get` & `/api/search` preferring synced LRC).
- 🗣️ **Real-Time Pronunciation:** On-device offline romanization for non-Latin scripts (Japanese, Korean, Cyrillic, etc.) via ICU `Transliterator`.
- 🎞️ **Canvas Looping Visuals:** Subtle animated dot-matrix orbital visuals behind Now Playing and Lyrics (toggleable in Settings).
- 🛠️ **Lyrics Studio:** Add, edit, reorder lines, and tap **Stamp Time** while listening to build synced `.lrc` files right on your phone.

### 📊 MONOTONE // ECHO (Recap, Weekly Top-100 & All-Time)
- ⏱️ **True Wall-Clock Tracking:** Measures actual audible seconds using `SystemClock.elapsedRealtime()` (excludes pauses, buffering, seeks, and focus loss; counts every loop with no cap).
- 📅 **Monthly, ECHO 2026 & ECHO All-Time:** Explore **Top 5 Songs, Artists, Albums, Genres**, **Discovery / Loyalty / Comebacks** angles, listening milestones, and a playable **Weekly Top-100** list right from **Home**.
- 📸 **Shareable Highlight Card:** Export and share a Nothing-style monochrome ECHO summary PNG straight from the app.

### 🗂️ Card-Driven Search, Pins, Artist Pages & Smart Library
- 🔍 **Apple-Style Card Search:** Landing screen with **Recent Searches** chips and a 2-column **Genres & Moods** cover-art grid, plus live search across **Songs, Artists, Albums, Playlists, and Cached Lyrics**.
- 📌 **Pin Favorites (Up to 6):** Pin songs, albums, or artists to the top of Library and set their default tap action (**Play**, **Shuffle**, or **Open**).
- 🧑‍🎤 **Reimagined Artist Pages:** Custom dot-matrix monogram logos, curated featured track card, albums row, pin toggle, and one-tap **Start Station**.
- 🔤 **Buttery-Smooth A–Z Scroller & Sorting:** High-contrast A–Z sidebar pill with a floating dot-matrix letter bubble across **Songs, Albums, and Artists**, plus sorting by **Title, Artist, Year Released, Date Added, Duration, or Play Count**, customizable **Library Tab Order**, and **Multi-Artist Parsing** (`; / , feat.`).
- 🏷️ **In-Place Tag Editor & Playlists:** Single/batch metadata editing via JAudioTagger + `MediaStore.createWriteRequest`, drag-to-reorder playlists & queues, swipe-to-remove, and a bottom-right **`+ Create`** FAB.

### 🧩 Home Screen Widget, Casting & Persistent Updates
- 📱 **Home Screen Widget & Cast:** Monochrome playback widget (`Play/Pause`, `Next`, `Prev`) + quick Cast / Wireless Audio output shortcut.
- 💾 **Direct In-Place Updates & Auto-Backup:** Signed with a consistent keystore for seamless APK updates without uninstalling, plus automatic JSON backups in `Documents/Monotone/monotone_auto_backup.json` so your ECHO stats, playlists, and settings survive uninstalls.

---

## 🚀 How to Build & Install the APK (No Coding Needed!)

1. **Upload or Fork** all files in this archive to your GitHub repository root.
2. Open the **Actions** tab on GitHub.
3. Click **Build Debug APK** → **Run workflow** (it also runs automatically on every push).
4. Wait ~3–4 minutes for the green ✅ checkmark.
5. Scroll down to **Artifacts**, download **`MusicPlayer-debug-apk`**, unzip it, and install **`app-debug.apk`** on your Android phone!

> **Note:** GitHub Actions automatically downloads the bundled Google Fonts (`DotGothic16` & `Space Mono`) during the build, so no manual setup is required.
