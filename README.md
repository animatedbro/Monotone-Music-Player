# 🎧 MONOTONE — Offline Nothing-Inspired Music Player (Auto-Versioned Beta)

> **Pure minimalism. 120 FPS fluidity. 100% offline-first.**
>
> Built with **Kotlin + Jetpack Compose + Media3 (ExoPlayer + FFmpeg)**, inspired by Nothing OS dot-matrix hardware aesthetics, adaptive album-toned surfaces, and physics-based motion.

## ✨ Features & Settings Overview

### 🎨 Screen Styles, Themes & 120 FPS Motion

* **Customizable Screen Styles (`Settings → Screen Styles`):**
  Tap any style category card (**Home Screen Style**, **Now Playing Style**, **Album Screen Style**, or **Lyrics Screen Style**) to choose from a clean rounded bottom-sheet picker with full descriptions and active checkmarks:

  * **Home Screen:** Choose **DEFAULT** or **IMMERSIVE** (full-bleed blurred hero backdrop, adaptive pastel accent, overlapping circular mini-artworks, scalloped 10-lobe Starburst Play/Pause button, collapsing top bar, **Your orbit** 3×3 pager, **Discover for you**, **Curated mixes**, **Your daily discover**, **Quick picks**, and **Recently added**).

  * **Now Playing (8 Styles):** Choose **DEFAULT**, **IMMERSIVE**, **VINYL**, **PIXEL** (warm adaptive pastel palette, breathing artwork, `SQ` lossless badge, expressive wavy seekbar, and 5-action segmented pill dock with **Loop / Repeat**), or **GLASS** (Liquid Glass-inspired blurred backdrop, spring-breathing floating artwork, frosted glass Favorite & More pills, expanding glass seekbar, live hardware-synced media volume slider, and minimal bottom dock).

  * **Album Screen:** Choose **DEFAULT**, **IMMERSIVE**, or **AMBIENT** (full-bleed parallax cover, HSV-balanced velvety album-toned backdrop, crisp dark-scrim back button, morphing scroll header with mini cover pill, album summary blurb, rounded-square **Favorite / Play-Pause / Shuffle** cluster, and capsule highlight with equalizer icon on the active track).

  * **Lyrics Screen:** Choose **DEFAULT** or **AMBIENT** (left-aligned synced lyrics on an album-colored gradient, wavy **`DottedSeekBar`**, pronunciation toggle, and floating transport icons).

* **Dedicated Landscape 2-Column Mode:** Rotating to horizontal mode on **Pixel**, **Immersive**, **Vinyl**, **Glass**, **Moody**, **Material**, or **Spatial** switches to an unclipped 2-column layout with wavy seekbar, `SQ` badge, optional Canvas video loop (disabled for Vinyl), and inline auto-scrolling synced lyrics crossfade.

* **Grouped Settings Hub:** Live `Search settings` pill bar, rounded grouped cards (**Look and feel**, **Listening**, **Library and content**, **System**) with tinted icons, smooth slide + fade section transitions, predictive back navigation, and a 2-column **Studios** launcher (**Widget Studio** & **Canvas Loops**).

* **Themes & Artwork:** Switch between **System**, **Dark**, **Light**, and **Pure AMOLED (`#000000`)**, optional **Material You Dynamic Color**, and classic **Grayscale** vs. **Original Color Artwork**.

* **Nothing OS Visual Language:** `Doto` / `DotGothic16` dot-matrix headings, `Space Mono` body typography, cached dot-grid backgrounds, `1dp` hairline dividers, and a **dotted wavy seekbar**.

* **Zero-Lag Optimization:** Custom Coil `ImageLoaderFactory` (30% RAM cache, 128 MB disk cache, `RGB_565`, hardware bitmaps), `SaveableStateHolder` tabs that preserve scroll position with smooth slide/fade transitions, isolated playback state flows to prevent root recompositions, `contentType` + single-pass `O(N)` A–Z jump table, and R8-minified, resource-shrunk release builds.

* **Gestures:** Tactile spring-bounce buttons, **swipe right/left** on the Mini Player or Now Playing title to skip/go back, and **swipe up/down** to expand/minimize.

### 🎬 Local Canvas Video Loops

* **Per-Track Looping Video Backgrounds:** Attach, replace, or remove local `.mp4` / `.webm` Canvas video loops right from the overflow menu in **Immersive**, **Glass**, **Moody**, and **Spatial** Now Playing styles (both portrait and landscape).
* **Tuned Readability:** Canvas loops play full-bleed behind the controls with adaptive vertical gradient scrims; in **Glass** mode, the square floating artwork hides automatically while a video loop is active.
* **Canvas Loops Studio:** Manage attached track loops centrally from **Settings → Studios → Canvas Loops**.

### 👤 Reworked Artist Page & Full-Screen Album Navigation

* **Parallax Hero & Sticky Header:** Full-bleed artist artwork gently parallaxes upward and fades smoothly into a solid sticky `← Artist Name ⋯` top bar on scroll.
* **Centered Identity & Controls:** Artist title, real offline library stats (`plays`, `tracks`, `releases`, total duration), and a 3-button action row (**Shuffle**, prominent white **PLAY** pill, and **Pin / Follow**).
* **Latest Release Hero Card:** Rounded dark-slate accent-tinted card showcasing the artist's newest release with badge, artwork, title, and `Album / EP / Single · Year` metadata.
* **Popular Tracks Pager:** 4-row `HorizontalPager` with right-edge peek, mini circular Play button, rounded pill highlight with an animated 3-bar equalizer on the active track, and per-track overflow action sheet.
* **Albums & Singles Carousels:** Discography splits cleanly into **Albums** and **Singles and EPs**; tapping **Latest release**, any album, or any single/EP opens the exact full-screen **Album page** (`GroupSongsDetailView`, respecting your chosen Album Screen Style) across **Library**, **Search**, and **Now Playing**, with Back returning cleanly to the Artist page.

### 🔊 Audiophile Playback, Dual-Deck AutoMix DJ & Music Haptics

* **Plays Every Local Format:** MP3, FLAC, ALAC, WAV, APE, AAC, M4A, OGG, OPUS, MKA, AMR, MIDI, WMA, AC3, and DTS via **Media3 ExoPlayer + MIDI + Jellyfin FFmpeg**.

* **Spatial Audio & Lossless:** `LOSSLESS` / `SQ` & `SPATIAL // ATMOS` badges with Android `Spatializer` (compatible headphones/receivers) and `Virtualizer` fallback.

* **Adaptive Dual-Deck AutoMix DJ:** Analyzes each track's **BPM, energy, rhythm steadiness, and trailing silence** on-device, then uses a secondary deck to beat-match tempo, apply reverb filter-fades, and trim dead air (auto-off during sequential album playback).

* **Toggleable Transitions:** Choose **Standard**, **Crossfade** (`1s–12s`), or **AutoMix** (+ **AutoMix DJ Effects** toggle) in Settings.

* **Customizable Music Haptics:** Syncs vibration with the track's rhythm—choose **Full Mix** or **Vocals Only**, with **Light**, **Medium**, or **Strong** intensity.

* **AutoPlay, Stations & Tools:** Instant **Station** from any song/artist, **AutoPlay** queue continuation, built-in 5-band Equalizer (+ System EQ shortcut), `0.5x–2.0x` playback speed, A-B loop, gapless playback, and sleep timer.

### 🎤 Real-Time Synced Lyrics, Editor & Pronunciation

* **Offline-First Priority:** User overrides → embedded tags → local `.lrc` file → Room cache → optional **LRCLIB** lookup (`/api/get` & `/api/search`).

* **Persistent Lyrics Editing:** Edit any track's lyrics to **Remove Current Lyrics** (saved with a persistent tombstone), **Replace with Custom LRC** (including quick **Paste LRC**), or **Search LRCLIB** directly—changes persist across play/pause, seeks, and restarts.

* **Real-Time Pronunciation:** On-device offline romanization for non-Latin scripts (Japanese, Korean, Cyrillic, etc.) via ICU `Transliterator`.

* **Lyrics Studio:** Add, edit, reorder lines, and tap **Stamp Time** while listening to build synced `.lrc` files right on your phone.

### 📊 MONOTONE // ECHO & Animated Monotone Recap

* **Animated 10-Slide Monotone Recap:** Launch **Your Recap** from **ECHO** stats for an interactive year-in-music story featuring frame-synced progress bars, smooth background color morphs, swipe left/right, tap navigation, and press-and-hold to pause:

  * Rotating `2026` starburst intro, counting-up minutes & listening streak, wave-animated 12-month bar chart, radial 24-hour listening clock + listener archetype, staggered top genres/albums/artists/songs cards, spinning vinyl disc on your #1 track, shareable summary card, and one-tap **Play top songs**.

* **True Wall-Clock Tracking:** Measures actual audible seconds using `SystemClock.elapsedRealtime()` (excludes pauses, buffering, seeks, and focus loss).

* **Monthly, Yearly & All-Time Insights:** Explore Top 5 Songs, Artists, Albums, and Genres, Discovery/Loyalty/Comebacks, milestones, and a playable **Weekly Top-100** list right from **Home**.

### 🎵 Redesigned Playlists & Full-Screen Editor

* **Full-Screen `PlaylistEditorScreen`:** Live square cover preview with 6 styles (**Automatic** 2×2 mosaic, **Mosaic**, **Spotlight**, **Signal**, **Artwork** thumbnail picker, and **Photo** gallery picker), live `tracks · min · artists` counter with unsaved-changes dot, drag-to-reorder track list, and a full-screen searchable **Add songs** picker with animated `+`/check toggles.

* **Full-Bleed Playlist View:** Edge-to-edge cover art with parallax scroll, morphing top bar with mini cover pill on scroll, white **`PLAY`** pill + circular **Shuffle** button, **`Custom order` / `Title A–Z` / `Artist`** sorting, inline playlist search, equalizer overlay on the active track, and clean per-track `⋮` menus.

* **Reliable Persistence:** Uses Room `@Upsert` to prevent `ON DELETE CASCADE` from clearing saved playlists when the library rescans or the app reopens.

### 🖼️ HD Artwork, Search, Pins & Smart Library

* **1000×1000 XL Deezer Artwork:** Prioritizes `picture_xl` / `cover_xl` over `big`/`medium` for artists, albums, and songs, and automatically upgrades previously cached `250×250` / `500×500` covers to `1000×1000`.

* **Unified Card Search & Custom Genre Covers:** Recent search chips, 2-column Genres & Moods grid with custom cover picking, live search across songs/artists/albums/playlists/lyrics, and up to 6 pinned favorites.

* **Fast A–Z Scroller & Tag Editor:** Smooth alphabet sidebar with floating dot-matrix bubble, multi-artist parsing (`; / , feat.`), customizable tab order, and in-place JAudioTagger metadata editing.

### 🔄 Widget Studio, Auto-Backup, Versioning & In-App Updates

* **Home Screen Widgets & Widget Studio:** Glance playback widgets including the **Monotone Vinyl Widget**, customizable inside **Settings → Studios → Widget Studio**, plus wireless audio/Cast shortcut.

* **Working In-App Updates:** Queries all GitHub Releases (including beta pre-releases) with `Cache-Control: no-cache`, picks the highest semantic version with an `.apk` asset, and prompts `canRequestPackageInstalls()` for seamless in-place updates.

* **Dynamic Beta Versioning & Changelog:** Auto-increments beta tags with rollover after minor `.5`, reflected live in the **BETA** changelog sheet.

* **Persistent Signing & Auto-Backup:** Signed consistently with `app/debug.keystore` so updates install cleanly over existing builds, plus automatic JSON backups in `Documents/Monotone/monotone_auto_backup.json`.

* **Streamlined Identity:** Uses the single clean default Monotone app icon.

## 🚀 How to Build & Install the APK

1. **Upload or Fork** all files in this archive to your GitHub repository root.

2. Open the **Actions** tab on GitHub.

3. Click **Build Release APK** → **Run workflow** (also runs automatically on every push).

4. Once the run finishes with a green ✅ checkmark, download **`Monotone-release-apk`** from **Artifacts** (or grab the latest pre-release APK directly from **Releases** / inside the app via **Check for updates**).

5. Unzip if downloaded as an artifact and install **`app-release.apk`** on your Android phone.

> **Note:** GitHub Actions automatically downloads the bundled Google Fonts (`Doto`, `DotGothic16`, & `Space Mono`), computes the next beta version from GitHub Releases, and publishes an R8-optimized signed release APK.