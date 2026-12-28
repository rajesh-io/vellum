<div align="center">

<img src="docs/screenshots/00_app_icon.png" alt="Vellum App Icon" width="420" />

# Vellum

**An offline-first, editorial Android EPUB 2 & EPUB 3 reader.**

Built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Hilt, and **Readium Kotlin Toolkit 3.1.2**.

[![Android CI](https://github.com/rajesh-io/vellum/actions/workflows/ci.yml/badge.svg)](https://github.com/rajesh-io/vellum/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/rajesh-io/vellum?label=Release&color=B8543A)](https://github.com/rajesh-io/vellum/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-354A66.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/Android-8.0%2B%20(API%2026–36)-3A5F4B.svg)](https://developer.android.com)
[![Offline First](https://img.shields.io/badge/Privacy-Offline%20First-231F1A.svg)](docs/PRIVACY.md)

[Download Latest APK](https://github.com/rajesh-io/vellum/releases/latest) · [Screenshots](#screenshots) · [Build & Sign](#build-instructions) · [Architecture](docs/ARCHITECTURE.md) · [Privacy](docs/PRIVACY.md)

</div>

---

## Download APK

- **Latest Release (built automatically by GitHub Actions)**: [GitHub Releases](https://github.com/rajesh-io/vellum/releases/latest) — download `vellum-<tag>.apk` and verify integrity with the attached `SHA256SUMS.txt`.
- **CI Test Builds**: Download the `vellum-debug-apk` artifact from any passing [Android CI](https://github.com/rajesh-io/vellum/actions/workflows/ci.yml) run.
- **Compatibility**: Android 8.0+ (`minSdk 26`, `targetSdk 36`, R8-minified, ~4.7 MB).
- **Current Signing Status**: Early test releases (`v1.0.x`) are signed with a debug keystore so anyone can sideload and evaluate them right away. Production keystore signing is pre-wired via GitHub Secrets (`VELLUM_KEYSTORE_*`) — see [docs/RELEASING.md](docs/RELEASING.md).
- *Legacy note:* `v1.0.0` remains archived at [`releases/vellum-v1.0.0.apk`](releases/vellum-v1.0.0.apk); all `v1.0.1+` binaries live strictly as GitHub Release assets.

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

**Tablet & Large-Screen Adaptive Layout**

<p align="center">
  <img src="docs/screenshots/10_library_tablet.png" alt="Tablet Library Layout" width="680" />
</p>

## Product Identity

Inspired by fine printmaking, clothbound editions, and calm reading spaces:

- **Adaptive App Icon**: Sculpted interlocking ivory & terracotta Ribbon `V` with an illuminated colophon dot on warm obsidian, a high-contrast espresso-ink splash logo (`ic_splash_logo.xml`), and a Material You monochrome layer (`ic_launcher_monochrome.xml`).
- **Bundled Static OFL Typefaces**: Literata (editorial headings & default reading face), Lora, EB Garamond, Atkinson Hyperlegible (low-vision accessible), Inter (UI sans), and Source Sans 3.
- **6 Surface & Reading Themes**: Light, Warm Paper / Warm White, Cream, Sepia, Dark, and AMOLED pure black, plus 5 accent palettes (Terracotta, Forest, Ink Slate, Ochre, Plum) and optional Android 12+ Material You dynamic color.
- **Adaptive Navigation**: Phone bottom bar and tablet/landscape navigation rail with responsive 2–6 column book grids.

## Key Features

- **Library Home**: Continue Reading hero, Recently Added shelf, Comfortable Grid / Compact Grid / List views, sorting (Last read, Date added, Title, Author, Progress, Published), smart shelf filters, instant offline search (title, author, filename, series, publisher, tags), loading skeletons, and tailored empty states.
- **EPUB Import & Safety**: Storage Access Framework single/multi import, Android Share Sheet & Open-With intents, explicitly permissioned folder import, SHA-256 duplicate detection, Readium metadata & cover extraction, live import progress banner, and `ZipSafety` defense against Zip Slip, oversized entries, and zip bombs. Original user files are never modified.
- **Metadata Editing**: Edit title, authors, publisher, description, language, series & index, genre, tags, and custom cover artwork.
- **Immersive Reader (`ReaderActivity` + Readium 3.1.2)**: Reflowable & fixed-layout EPUB 2/3, RTL & CJK support, distraction-free edge-to-edge layout, tap-zone & volume-key page turning, persistent header/footer controls, chapter completion feedback, orientation lock, keep screen awake, window brightness override, and reliable locator restoration across restarts.
- **Live-Preview Reading Settings**: Real-time prose preview card updating instantaneously as you adjust paper theme, custom tint pairs, font family (including custom imported `.ttf`/`.otf` fonts), font size, weight, line height, paragraph spacing, letter/word spacing, first-line indent, alignment, hyphenation, margins, content width, publisher-style override, reading mode (paginated/scroll), and transitions. Global and per-book overrides supported.
- **Annotations**: Bookmarks (create, rename, delete, jump), Highlights (5 warm pastel colors rendered inside Readium pages via `Decoration.Style.Highlight`, recolor, attach notes, delete), standalone & anchored Notes, and Markdown export.
- **Search & Reading Tools**: Offline full-book search via Readium `SearchService` with match count, prev/next stepping, and highlighted snippets; offline built-in literary dictionary with morphological stemming; optional explicit opt-in online dictionary fallback; vocabulary notebook; safe Custom Tabs external links for Wikipedia & Translate.
- **Text-to-Speech (Read Aloud)**: Foreground `VellumTtsService` with Android `TextToSpeech`, `MediaSessionCompat` lock-screen & notification controls, audio focus handling, speed slider, offline voice picker, and mini player bar.
- **Collections & Smart Shelves**: Reading, Want to Read, Finished, Favorites, Recent Adds, Last Opened, plus user-created collections with overlapping cover previews and full CRUD.
- **Statistics & Goals**: Daily goal progress ring, streak & best streak tracking, KPI tiles, Canvas 7-day activity bar chart, 6-month trend line chart, time-by-book distribution, recent sessions, vocabulary notebook, and editable daily/weekly/yearly goals. Clearly distinguishes estimated reading time from fixed page counts.
- **Portable Local Backup & Restore**: Versioned ZIP backup (`manifest.json` + `backup.json`) covering progress, bookmarks, highlights, notes, vocabulary, collections, statistics, and preferences. Restore previews archive contents and lets you choose conflict strategy (*Keep Existing*, *Smart Merge*, *Prefer Backup*).
- **Optional Reading Reminders**: Gentle daily notification scheduled via WorkManager.

## Build Instructions

- **JDK**: 21 (bytecode targets JVM 17)
- **Android SDK**: `compileSdk 36`, `targetSdk 36`, `minSdk 26`, `build-tools 35.0.0`
- **Gradle Wrapper**: 8.13 (AGP 8.10.1, Kotlin 2.1.21, KSP 2.1.21-2.0.2)

```bash
# Run unit tests, Room DB tests, Readium EPUB compatibility tests, and screenshot tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release APK
./gradlew assembleRelease

# Regenerate Roborazzi screenshot QA images
./gradlew recordRoborazziDebug
```

### Automated Releases & Optional Signing

Push a version tag (`git tag v1.0.2 && git push origin v1.0.2`) or trigger **Actions → Release APK → Run workflow**. To sign releases with your own keystore, configure these repository secrets under **Settings → Secrets and variables → Actions**:

`VELLUM_KEYSTORE_BASE64` · `VELLUM_KEYSTORE_PASSWORD` · `VELLUM_KEY_ALIAS` · `VELLUM_KEY_PASSWORD`

Full keystore generation and release steps are in [docs/RELEASING.md](docs/RELEASING.md).

## Permissions Rationale

| Permission | Reason |
|---|---|
| `INTERNET` | Strictly optional — used only when the user explicitly toggles on online dictionary fallback. Core reading, import, search, dictionary, annotations, statistics, and backups work 100% offline. |
| `POST_NOTIFICATIONS` | Optional daily reading reminders and Read Aloud media notification. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Background Text-to-Speech narration with lock-screen controls. |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` | Merged transitively by AndroidX WorkManager to keep optional daily reading reminders reliable across reboots (no background uploads or tracking occur). |

No storage permissions (`READ_EXTERNAL_STORAGE` / `MANAGE_EXTERNAL_STORAGE`) are requested; all file access uses Android's Storage Access Framework.

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Branding & Launcher Icon](docs/BRANDING.md)
- [Releasing & Signing Guide](docs/RELEASING.md)
- [Privacy Policy](docs/PRIVACY.md)
- [EPUB Compatibility & Verification Notes](docs/EPUB_COMPATIBILITY.md)
- [Third-Party Licenses](docs/LICENSES.md)
- [Changelog](CHANGELOG.md)
- [Contributing](CONTRIBUTING.md)
- [Security Policy](SECURITY.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)

## License

Vellum is licensed under the [Apache License 2.0](LICENSE). Third-party libraries and bundled SIL OFL 1.1 fonts are acknowledged in [docs/LICENSES.md](docs/LICENSES.md).
