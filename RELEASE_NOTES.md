## What's Changed

### Added
- **New "Material" Now Playing Screen Style** (`MaterialNowPlayingView`): Dynamic warm Material 3 Expressive tonal palette, rounded `28.dp` artwork, animated wavy seekbar with centered audio spec pill, shape-morphing 3-button transport row (**Circle Prev · Morphing Play/Pause · Circle Next**), and 6-button rounded-square Monotone dock with inverted active pills.
- **New "Horizon" Home Screen Style** (`HorizonHomeView`): Ice-blue (`#8ED5F7`) accent on a deep midnight canvas, full-bleed `MY SOUNDTRACK` hero with rounded-square Play button, `All | Mood` pill switch, 4-row `Your orbit` pager, fanned-card **Discover for you**, **Curated playlists**, **Your daily discover**, and numbered `01 / 02 / 03` **Genre hits** gradient cards.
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
- **Empty Release Notes in Beta Tab**: Fixed CI workflow publishing blank release bodies and improved current-version note fallback.
- **Clipped Style Labels in Settings**: Eliminated truncated pills (such as `IMMERS...`) inside **Settings → Screen Styles**.
- **Landscape Canvas Video Menus**: Added **Attach / Replace / Remove Canvas Video** options to the shared landscape menu for `Immersive`, `Ambient`, and `Glass`.
- **Google Fonts CI Flakes**: Added automatic curl retries in GitHub Actions to avoid transient HTTP 503 build failures.

### Removed
- **Experimental "Atlus" Now Playing Style**: Completely removed from the app, enums, and Settings.
- **Hardcoded Legacy Beta Changelog**: Replaced the static `v2.1.0-beta` / Lumiv changelog entries with the live GitHub Releases feed.
