# Changelog

All notable changes to **Vellum** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Public open-source repository documentation: `LICENSE` (Apache-2.0), `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, `CHANGELOG.md`, and `docs/RELEASING.md`.
- GitHub issue forms, pull request template, Dependabot config, and categorized release notes (`.github/release.yml`).
- Tablet adaptive screenshot added to `README.md` and refreshed badges & hero layout.

### Changed
- Prefixed release signing secrets and environment variables with `VELLUM_` (`VELLUM_KEYSTORE_BASE64`, `VELLUM_KEYSTORE_PASSWORD`, `VELLUM_KEY_ALIAS`, `VELLUM_KEY_PASSWORD`, `VELLUM_KEYSTORE_PATH`).
- Upgraded GitHub Actions workflow actions to current major versions (`checkout@v7`, `setup-java@v6`, `upload-artifact@v7`, `setup-gradle@v6`, `action-gh-release@v3`).

## [1.0.1] - 2026-12-28

### Added
- New **Sculpted Ribbon V + Illuminated Dot** adaptive launcher icon (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`).
- High-contrast dark-ink & terracotta splash screen mark (`ic_splash_logo.xml`) for the Warm Paper splash background.
- Automated GitHub Actions CI (`ci.yml`) and Release APK (`release.yml`) workflows publishing `vellum-<tag>.apk` and `SHA256SUMS.txt` directly as GitHub Release assets.
- Optional environment-variable release signing configuration in `app/build.gradle.kts` with automatic debug-test fallback when secrets are unset.

### Fixed
- Splash screen icon contrast on Warm Paper launch background.

## [1.0.0] - 2026-12-28

### Added
- 13-module Clean Architecture Android EPUB 2 & EPUB 3 reader powered by **Readium Kotlin Toolkit 3.1.2**.
- Custom editorial design system with Light, Warm Paper, Cream, Sepia, Dark, and AMOLED themes, 5 accent palettes, optional Material You dynamic color, and 6 bundled static OFL font families (Literata, Lora, EB Garamond, Inter, Source Sans 3, Atkinson Hyperlegible).
- Library Home (Continue Reading, Recently Added, Comfortable/Compact Grid & List views, sorting, smart filters, instant search, metadata editor, custom cover picker).
- SAF single/multi EPUB import, Share Sheet & Open-With intents, folder scan, SHA-256 duplicate detection, and `ZipSafety` archive protection.
- Dedicated `ReaderActivity` with Readium `EpubNavigatorFragment`, tap-zone and volume-key navigation, brightness & orientation lock, live-preview Reading Settings sheet, TOC, offline full-book search, bookmarks, 5-color highlights, notes, Markdown annotation export, offline literary dictionary with opt-in web fallback, and vocabulary notebook.
- Foreground `VellumTtsService` with Android `TextToSpeech`, `MediaSessionCompat` lock-screen controls, audio focus handling, speed/voice controls, and mini player.
- Smart Shelves & user-created Collections, Reading Statistics dashboard with Canvas charts and editable goals, WorkManager optional daily reading reminders, and portable versioned ZIP Backup/Restore with preview and conflict resolution.
- 30 passing automated tests (unit, Room DB, Readium EPUB 2/3/RTL/CJK/fixed-layout/malformed/Zip-Slip compatibility, backup round-trip, and Roborazzi visual QA).

[Unreleased]: https://github.com/rajesh-io/vellum/compare/v1.0.1...HEAD
[1.0.1]: https://github.com/rajesh-io/vellum/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/rajesh-io/vellum/releases/tag/v1.0.0
