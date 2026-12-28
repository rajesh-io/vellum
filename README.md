# Vellum

**Vellum** is a premium, offline-first, privacy-respecting Android EPUB 2 & EPUB 3 reader built with Kotlin, Jetpack Compose, Material 3 (with a custom editorial design system), Clean Architecture, Room, DataStore, Hilt, and **Readium Kotlin Toolkit 3.1.2**.

## Download APK

- **Latest Releases (built automatically by GitHub Actions)**: [GitHub Releases](https://github.com/rajesh-io/vellum/releases) — download `vellum-<tag>.apk` and `SHA256SUMS.txt` directly from any release (`v1.0.1+`).
- **Debug test builds**: Download the `vellum-debug-apk` artifact from any [Android CI](https://github.com/rajesh-io/vellum/actions/workflows/ci.yml) run.
- **Legacy v1.0.0 direct file**: [`releases/vellum-v1.0.0.apk`](releases/vellum-v1.0.0.apk) (4.7 MB · SHA-256 `12e46122168bf78e3d314c0ec8c00dcd042cb82d6d02ca45e4bfb58e6b1bd785`).

### Automated Releases & Optional Signing

Push a version tag (`git tag v1.0.2 && git push origin v1.0.2`) or run **Release APK** manually via *Actions → Run workflow*. To sign with your own production keystore instead of the test debug key, add these repository secrets under *Settings → Secrets and variables → Actions*:

`VELLUM_KEYSTORE_BASE64` · `VELLUM_KEYSTORE_PASSWORD` · `VELLUM_KEY_ALIAS` · `VELLUM_KEY_PASSWORD`

## Product Identity

Inspired by fine printmaking, clothbound editions, and calm reading spaces:
- **App Icon**: Sculpted interlocking ivory & terracotta Ribbon `V` with an illuminated colophon dot on warm obsidian (`ic_launcher_foreground.xml`), plus a dedicated dark-ink splash mark (`ic_splash_logo.xml`) and Material You monochrome layer (`ic_launcher_monochrome.xml`).
  ![Vellum Icon Preview](docs/screenshots/00_app_icon.png)
- **Bundled OFL Typography**: Literata (editorial headings & default reading face), Lora, EB Garamond, Atkinson Hyperlegible (low-vision accessible), Inter (crisp UI sans), and Source Sans 3.
- **6 Surface & Reading Themes**: Light, Warm Paper / Warm White, Cream, Sepia, Dark, AMOLED pure black, plus 5 harmonious accent palettes (Terracotta, Forest, Ink Slate, Ochre, Plum) and optional Android 12+ Material You dynamic color.
- **Adaptive Layouts**: Phone bottom navigation and tablet/landscape navigation rail with responsive 2–6 column book grids.

## Key Features

- **Library Home**: Continue Reading hero, Recently Added horizontal shelf, Comfortable Grid / Compact Grid / List views, sorting (Last read, Date added, Title, Author, Progress, Published), smart shelf filters, instant offline search (title, author, filename, series, publisher, tags), loading skeletons, and tailored empty states.
- **EPUB Import & Safety**: Storage Access Framework single/multi import, Android Share Sheet & Open-With intent filters, explicitly permissioned folder import, SHA-256 duplicate detection, Readium metadata & cover extraction, live import progress banner, and `ZipSafety` protection against Zip Slip, oversized entries, and zip bombs. Original user files are never modified.
- **Metadata Editing**: Edit title, authors, publisher, description, language, series & index, genre, tags, and pick custom cover artwork.
- **Immersive Reader (`ReaderActivity` + Readium 3.1.2)**: Reflowable & fixed-layout EPUB 2/3, RTL & CJK support, distraction-free edge-to-edge layout, tap-zone and volume-key page turning, persistent header/footer controls, chapter completion feedback, orientation lock, keep screen awake, window brightness override, and reliable locator restoration across restarts.
- **Live-Preview Reading Settings**: Real-time prose preview card updating live as you tweak paper theme, custom tint pairs, font family (including custom imported `.ttf`/`.otf` fonts), font size, weight, line height, paragraph spacing, letter/word spacing, first-line indent, text alignment, hyphenation, margins, content width, publisher-style override, reading mode (paginated/scroll), and page transitions. Global and per-book overrides supported.
- **Annotations**: Bookmarks (create, rename, delete, jump), Highlights (5 warm pastel colors rendered directly inside Readium pages via `Decoration.Style.Highlight`, recolor, attach notes, delete), standalone & anchored Notes, and Markdown export.
- **Search & Reading Tools**: Offline full-book search via Readium `SearchService` with match count, prev/next stepping, and highlighted snippets; offline built-in literary dictionary with morphological stemming; optional explicit opt-in online dictionary fallback; vocabulary notebook; safe external Custom Tabs links for Wikipedia & Translate.
- **Text-to-Speech (Read Aloud)**: Foreground `VellumTtsService` with Android `TextToSpeech`, `MediaSessionCompat` lock-screen/notification controls, audio focus handling, paragraph navigation, speed slider, offline voice picker, and mini player bar.
- **Collections & Smart Shelves**: Currently Reading, Want to Read, Finished, Favorites, Recently Added, Recently Opened, plus user-created collections with overlapping cover previews and full CRUD.
- **Statistics & Goals**: Daily goal progress ring, streak & best streak tracking, KPI tiles, Canvas 7-day activity bar chart, 6-month trend line chart, time-by-book distribution, recent reading history, vocabulary notebook, and editable daily/weekly/yearly goals. Clearly distinguishes estimated reading time from fixed page counts.
- **Portable Local Backup & Restore**: Versioned ZIP backup (`manifest.json` + `backup.json`) covering progress, bookmarks, highlights, notes, vocabulary, collections, statistics, and preferences. Restore previews archive contents and lets you choose conflict strategy (*Keep Existing*, *Smart Merge*, *Prefer Backup*).
- **Optional Reading Reminders**: Gentle daily notification scheduled via WorkManager.

## Requirements & Build Instructions

- **JDK**: 17+ (built and verified with OpenJDK 21 targeting JVM 17)
- **Android SDK**: `compileSdk 36`, `targetSdk 36`, `minSdk 26` (Android 8.0+)
- **Gradle Wrapper**: 8.13 (AGP 8.10.1, Kotlin 2.1.21, KSP 2.1.21-2.0.2)

```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK (R8 minified & resource-shrunk)
./gradlew assembleRelease

# Run unit tests, Room DB tests, Readium EPUB compatibility tests, and Roborazzi visual QA
./gradlew testDebugUnitTest

# Capture/verify screenshot QA images
./gradlew recordRoborazziDebug
```

## Permissions Rationale

| Permission | Reason |
|---|---|
| `INTERNET` | Strictly optional — used only when the user explicitly toggles on online dictionary fallback. Core reading, import, search, dictionary, annotations, statistics, and backups work 100% offline. |
| `POST_NOTIFICATIONS` | Optional daily reading reminders and Read Aloud media notification. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Background Text-to-Speech narration with lock-screen controls. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` | Merged transitively by AndroidX WorkManager to keep optional daily reading reminders reliable across reboots (no background uploads or tracking occur). |

No storage permissions (`READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`) are requested; all file access uses Android's Storage Access Framework.

## Screenshots

Rendered via Robolectric Native Graphics + Roborazzi (`:app:recordRoborazziDebug`).

| Library (Warm Paper) | Library (Dark) | Library (AMOLED List) |
|---|---|---|
| ![Library Warm Paper](docs/screenshots/01_library_warm_paper.png) | ![Library Dark](docs/screenshots/02_library_dark.png) | ![Library AMOLED List](docs/screenshots/03_library_amoled_list.png) |

| Collections | Statistics | Reader Appearance (Sepia) |
|---|---|---|
| ![Collections](docs/screenshots/05_collections_warm_paper.png) | ![Statistics](docs/screenshots/06_statistics_warm_paper.png) | ![Reader Appearance](docs/screenshots/08_reader_appearance_sepia.png) |

| Reader Overlays | Settings (Dark) | Empty Library |
|---|---|---|
| ![Reader Overlays](docs/screenshots/09_reader_immersive_overlays.png) | ![Settings Dark](docs/screenshots/07_settings_dark.png) | ![Empty Library](docs/screenshots/04_library_empty.png) |

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Branding & Icon Concepts](docs/BRANDING.md)
- [Privacy Policy](docs/PRIVACY.md)
- [EPUB Compatibility & Verification Notes](docs/EPUB_COMPATIBILITY.md)
- [Third-Party Licenses](docs/LICENSES.md)
