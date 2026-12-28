# EPUB Compatibility & Known Limitations

## Automated Verification Scope

Vellum parses EPUB 2 and EPUB 3 archives using **Readium Kotlin Toolkit 3.1.2**. In this build environment (Linux x86_64 without `/dev/kvm`), automated verification covers:

1. **Readium Engine Compatibility Tests** (`:core:epub`): Synthetic EPUB 2.0 (NCX), EPUB 3.0 (nav.xhtml + cover PNG + footnotes), RTL Arabic (`dir="rtl"`, `page-progression-direction="rtl"`), CJK & multilingual UTF-8, Fixed-layout (`pre-paginated`), large 30-chapter EPUB, malformed non-ZIP file, and Zip Slip traversal archive.
2. **Database & Backup Integration Tests** (`:core:database`, `:core:epub`): Room persistence, search across metadata fields, automatic status progression, cascading deletes, ZIP backup export/preview/restore conflict strategies, Markdown annotation export.
3. **Visual Screenshot QA** (`:app`): Real JVM-rendered Jetpack Compose screenshots via Robolectric Native Graphics + Roborazzi across Warm Paper, Dark, AMOLED, Sepia, Empty, Collections, Statistics, Settings, Reader Appearance sheet, Reader overlays, and Tablet layout.

## Honest Limitations & Notes

- **Android WebView Rendering on Hardware/Emulator**: Because `/dev/kvm` and Android emulators are unavailable in this headless container, live Chromium WebView pagination, page-turn animations, touch gestures, hardware TTS audio output, and TalkBack focus traversal inside Readium's `EpubNavigatorFragment` have **not** been interactively run on a physical device or emulator in this environment. These should be smoke-tested on a physical Android 8.0–16 device after installing the built APK.
- **Page Turn Transitions**: Readium's `EpubNavigatorFragment` uses native WebView/ViewPager horizontal pagination (`SLIDE`) and scroll mode. Custom shader/curl page-turn animations are stored in user preferences and mapped to the closest native navigator animation behavior until custom WebView transition shaders are added.
- **Custom Imported Font CSS Injection**: Imported `.ttf`/`.otf` fonts are safely copied and registered in Room (`custom_fonts`) and surfaced in Typography settings; full `@font-face` CSS injection into Readium's local HTTP server (`servedAssets`) is noted for device-level verification.
- **DRM-Protected EPUBs**: Adobe ADEPT and Kindle DRM files are unsupported; Readium reports these gracefully without crashing. (Readium LCP is intentionally omitted to avoid proprietary native library dependencies.)
- **Offline Dictionary Size**: The bundled offline dictionary provides an immediate curated literary/academic English lexicon with morphological stemming; large multi-language offline StarDict/Wiktionary packs can be imported later without requiring internet access.
- **Page Counts**: Following Readium's specification, Vellum uses stable **Positions** (`locations.position / totalPositions`) and percentage progression rather than fabricating inaccurate page numbers for reflowable EPUBs.
