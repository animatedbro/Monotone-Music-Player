## What's Changed

### Added
- **Playful Home Screen Style**: Added the `Playful` Home Screen Style featuring an adaptive full-bleed hero pager (Discover, On repeat, Artist spotlight, and Pick a track / Roll), time-based greeting header, mood filter chips, dismissible Recap card, **Keep listening** mixed square/circle carousel, **Similar to <Artist>** rows, and **Song mixes**.
- **TagLib Metadata Editor & Redesigned Edit Song Screen**: Rebuilt `TagEditor` on native **TagLib** (`io.github.kyant0:taglib:1.0.6`) with permanent file writes via Android Scoped Storage (`MediaStore.createWriteRequest`), MediaStore rescanning so edits appear across all apps, and a redesigned **Edit song** UI featuring cover art Change/Export/Delete/Reset, interactive pinch-to-zoom & drag cover art cropper, **Optional metadata** card (0–5 rating pills + dynamic custom fields), Composer, Disc number, ReplayGain track/album fields, Lyrics search, file info modal, floating Cancel/Save pill, and confirmation toast.
- **Spatial Now Playing Style**: Full-bleed edge-to-edge artwork/Canvas video fading into an adaptive tonal gradient, single-line synced lyric preview above a marquee title, shimmering sparkle seekbar, centered translucent pill transport with adaptive pastel Play/Pause & loading ring, **Cover / Video** toggle pill, and an expandable inline queue drawer.
- **New "Material" Now Playing Screen Style** (`MaterialNowPlayingView`): Dynamic warm Material 3 Expressive tonal palette, rounded `28.dp` artwork, animated wavy seekbar with centered audio spec pill, shape-morphing 3-button transport row (**Circle Prev · Morphing Play/Pause · Circle Next**), and 6-button rounded-square Monotone dock with inverted active pills.
- **New "Moody" Home Screen Style** (`MoodyHomeView`): Pure black canvas with emerald filter pills, crisp white **My soundtrack** card, **Discover for you** card, **Your orbit** carousel with green playing equalizer badge, pastel **Curated playlists** cards, 4-row **Quick picks** pager, and **New albums & singles** carousel.
- **New "Moody" Now Playing Screen Style** (`MoodyNowPlayingView`): Adaptive deep plum/midnight gradient, centered **Music | Lyrics** toggle pill with inline synced lyrics, crisp square artwork with optional Canvas video loops, signature emerald-green (`#1ED760`) active scrubbing & Shuffle/Repeat dots, white circular Play/Pause button, clean 4-icon utility dock, and landscape 2-column support.
- **Live Beta Changelog Viewer**: The **BETA** tab now pulls real per-version release notes directly from GitHub Releases with expandable cards, an `INSTALLED` badge on your active build, a refresh button, and an offline fallback.
- **Automated Release Notes Publishing**: Every CI release build now automatically publishes rich release notes from `RELEASE_NOTES.md` or recent commit history so releases never appear blank.
- **Glass Now Playing Screen Style**: Apple Music Liquid Glass-inspired player with blurred full-bleed backdrop, spring-breathing floating artwork, frosted Favorite & More pills, expanding glass seekbar, live hardware-synced volume slider, and minimal bottom dock.
- **Canvas Video Support in Glass Mode**: Full-bleed looping local Canvas video playback behind the controls in both portrait and landscape with tuned readability gradients and **Attach / Replace / Remove Canvas Video** menu options.
- **Singles and EPs + Equalizer Indicator**: Artist page splits discography into **Albums** and **Singles and EPs**, highlighting the active playing track with a rounded pill and animated 3-bar equalizer.

### Reworked
- **Artist Page**: Parallax hero artwork fading into a sticky collapsing `← Artist Name ⋯` header, centered `PLAY` pill flanked by Shuffle & Pin/Follow, tinted **Latest release** card, and a 4-row **Popular tracks** horizontal pager with right-edge peek.
- **Full-Screen Album Navigation from Artist Page**: Tapping **Latest release**, any album, or any single/EP on the Artist page now opens the full-screen **Album page** (`GroupSongsDetailView`, respecting your selected Album Screen Style) across Library, Search, and Now Playing.
- **Screen Styles Settings**: Replaced cramped horizontal segmented pill bars with clean category cards opening rounded bottom-sheet option pickers with descriptions and checkmarks.
- **Pixel Now Playing Control Dock**: Replaced the thumbs-up button with the **Loop / Repeat** toggle.
- **GitHub README**: Refreshed `README.md` to document all current styles, studios, and features.

### Fixed
- **Edge-to-Edge Artist & Album Pages from Home**: Removed extra top/bottom system bar padding on `MainDestination.Artist` in `MainScreen.kt` so Artist and Album pages opened from Home or Now Playing fill the entire screen edge-to-edge (matching Library).
- **Playful Home Screen Polish & Artist Navigation**: Replaced the harsh hero cutoff with a seamless `BlendMode.DstIn` vertical alpha fade melting into a continuous adaptive tonal background, switched typography from monospace to crisp `SansSerif`, added subtle parallax/zoom swipe transitions on the hero pager, and wired all artist cards, `View >` hero slides, and `Similar to` headers to open the full-screen **Artist** page instead of playing a random song.
- **Cover Art Cropper & Pan/Zoom Fix**: Rebuilt `CoverArtCropDialog` with aspect-aware `Canvas` rendering so landscape and portrait photos pan freely without clipping or snapping, added centroid-anchored pinch-to-zoom, double-tap zoom reset, a fade-in 3×3 rule-of-thirds grid overlay while dragging/pinching, safe 2048px decode downsampling, exact 1:1 crop math matching the preview, and fixed the **Apply cover art** button wrapping onto two lines.
- **Playful Home Screen Refinements**: Pinned the greeting header at the top so `♪ Monotone` crossfades into the time-based greeting with a translucent backdrop on scroll, deduplicated artists and songs across **Keep listening** and consecutive **Similar to** rows, added a full-thumbnail dark scrim behind the dancing equalizer on active track cards, redesigned the **Pick a track / Gacha** hero slide with a tilted artwork tile and artwork-tinted hero CTA pills (`Play`/`Pause`, `View >`, `Roll`), and added a smooth scale + fade transition when opening **Artist** pages.
- **Lyrics English Translation**: Fixed the Translate (`文A`) button in Lyrics to actually translate non-English lyrics into English directly beneath each line (for both synced and plain lyrics across Ambient and Default styles) using a cached batched translator, instead of showing mixed romanization/pinyin.
- **Empty Release Notes in Beta Tab**: Fixed CI workflow publishing blank release bodies and improved current-version note fallback.
- **Clipped Style Labels in Settings**: Eliminated truncated pills (such as `IMMERS...`) inside **Settings → Screen Styles**.
- **Landscape Canvas Video Menus**: Added **Attach / Replace / Remove Canvas Video** options to the shared landscape menu for `Immersive`, `Glass`, `Moody`, and `Spatial`.
- **Google Fonts CI Flakes**: Added automatic curl retries in GitHub Actions to avoid transient HTTP 503 build failures.

### Removed
- **Gacha / Pick a track Slide (Playful Home)**: Removed the **Gacha / Pick a track (Roll)** slide from the top hero carousel in the **Playful** home screen style.
- **Ambient Now Playing Style**: Removed the `Ambient` option from Now Playing Styles (Album and Lyrics Ambient styles remain unchanged).
- **"Horizon" Home Screen Style**: Removed from the app, preferences, and Settings (`HomeScreenStyle` now contains `DEFAULT`, `IMMERSIVE`, and `MOODY`).
- **Experimental "Atlus" Now Playing Style**: Completely removed from the app, enums, and Settings.
- **Hardcoded Legacy Beta Changelog**: Replaced the static `v2.1.0-beta` / Lumiv changelog entries with the live GitHub Releases feed.

### Changed
- **Library Albums & Artists Grid View**: Replaced the flat list views on the **ALBUMS** and **ARTISTS** tabs with a 2-column rounded card grid matching **GENRES** (square cover art, subtle bottom scrim, top-right track count badge, bold title, and muted subtitle).
- **Material Now Playing Style**: Disabled Canvas video playback and removed Canvas video menu options (matching **Pixel** and **Vinyl** styles).
