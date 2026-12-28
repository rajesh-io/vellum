# Vellum Architecture

Vellum follows **Clean Architecture + MVVM** across 13 modular Gradle subprojects with unidirectional `StateFlow` UI state and strict separation between presentation, domain models, persistence, and the Readium rendering engine.

## Module Graph

```
:app
 ├── :core:model           Pure Kotlin domain models (zero Android dependencies)
 ├── :core:common          Coroutines dispatchers, ZipSafety, HashUtils, FormatUtils
 ├── :core:designsystem    Semantic color palettes, OFL fonts, typography, spacing, reusable editorial components
 ├── :core:ui              Shared book grid/list cards, status badges, Canvas charts
 ├── :core:database        Room v1 database, DAOs, entity mappers, Library/Annotation/Statistics/Font repositories
 ├── :core:datastore       DataStore Preferences (AppSettings, Goals, global & per-book ReaderPreferences)
 ├── :core:epub            EpubReadingEngine interface + Readium 3.1.2 impl, ImportManager, BackupManager, DictionaryService
 ├── :feature:library      Library Home, Continue Reading, Search/Sort/Filter, Import banner, Book Actions & Metadata Editor
 ├── :feature:collections  Smart Shelves & user-created Collections CRUD
 ├── :feature:reader       ReaderActivity (EpubNavigatorFragment host), overlays, live-preview Appearance sheet, TOC/Search/Annotations/Dictionary/TTS sheets
 ├── :feature:statistics   Reading statistics engine, goal ring, charts, history, vocabulary notebook
 ├── :feature:settings     Theme/accent/dynamic color, privacy controls, Backup preview/restore, WorkManager reminder worker
 └── :feature:tts          VellumTtsService (Android TextToSpeech, MediaSessionCompat, AudioFocus)
```

## Reading Engine Decoupling

Application code depends on `EpubReadingEngine`, `PublicationHandle`, and `ReaderStyleMapper` inside `:core:epub`:
- `ReadiumEpubEngine` adapts Readium Kotlin Toolkit 3.1.2 (`AssetRetriever`, `PublicationOpener`, `DefaultPublicationParser`, `SearchService`, `cover()`, `positions()`).
- `ReadiumStyleMapper` converts Vellum's `ReaderPreferences` domain model to Readium's `EpubPreferences`.
- `ReaderActivity` hosts Readium's `EpubNavigatorFragment` in an isolated `AppCompatActivity` with a `SafeFallbackFragmentFactory` installed before `super.onCreate()` to recover gracefully from Android process-death recreation.

## Persistence & Data Safety

- **Room (`vellum_library.db`)**: Foreign-key cascading ensures deleting a book cleanly removes its bookmarks, highlights, notes, sessions, and collection cross-references, while deleting a collection preserves books.
- **Unique `file_hash` Index**: SHA-256 hashing prevents duplicate EPUB imports.
- **DataStore Preferences**: Stores JSON-encoded `AppSettings`, `ReadingGoals`, global `ReaderPreferences`, and per-book overrides keyed by `bookId`.
- **Portable Backup Format**: Versioned ZIP containing `manifest.json` and `backup.json`. Verified by `ZipSafety` before preview or restore.

## Security Boundaries

- Imported EPUBs and backup ZIPs pass through `ZipSafety` (magic bytes, canonical path traversal check, entry count cap, single-entry size cap, compression-ratio zip-bomb guard, total uncompressed size cap).
- External URLs (Wikipedia, Translate, hyperlinks inside books) are validated via `ZipSafety.isSafeExternalUrl` to allow only `http://` and `https://`, opened via Android Custom Tabs.
- `android:allowBackup="false"` and `data_extraction_rules.xml` prevent unintended automatic cloud uploads.
- `android:usesCleartextTraffic="false"` enforces HTTPS for optional user-initiated lookups.
