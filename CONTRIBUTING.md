# Contributing to Vellum

Thank you for your interest in contributing to **Vellum**. Whether you are reporting a bug, improving typography, expanding EPUB compatibility, or tightening accessibility, contributions are welcome.

## Development Setup

- **JDK**: 21 (bytecode targets JVM 17)
- **Android SDK**: `compileSdk 36`, `targetSdk 36`, `minSdk 26`, `build-tools 35.0.0`
- **Build tool**: Use the bundled Gradle Wrapper (`./gradlew`, Gradle 8.13)

```bash
git clone https://github.com/rajesh-io/vellum.git
cd vellum
./gradlew testDebugUnitTest assembleDebug
```

No API keys, cloud accounts, or signing keystores are required to build or run tests locally.

## Architecture Guidelines

Vellum uses a 13-module Clean Architecture + MVVM layout (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)):

- Keep domain models pure Kotlin in `:core:model` (zero Android dependencies).
- Read colors and typography from `VellumTheme.colors` and `VellumTheme.typography`—never hardcode colors inside feature composables.
- Keep Readium-specific APIs encapsulated behind `:core:epub` abstractions whenever possible.
- Preserve Vellum's privacy guarantees: **no analytics SDKs, no ad SDKs, no unnecessary permissions, and offline-first behavior by default**.
- Run all archive imports and external URLs through `ZipSafety` in `:core:common`.

## Making Changes

1. Fork the repository and create a branch from `main` (e.g., `fix/toc-nested-scroll` or `feat/opds-catalog`).
2. Keep pull requests focused and concise.
3. Add or update unit, Room DB, Readium compatibility, or Roborazzi screenshot tests for behavior or UI changes.
4. Run verification before opening a PR:

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
# If you changed UI layouts, regenerate & inspect screenshots:
./gradlew recordRoborazziDebug
```

5. Review `docs/screenshots/` visually if you updated UI components—pay close attention to Warm Paper, Dark, AMOLED, and tablet widths, touch target sizes (48dp min), and text truncation.

## Commit & PR Style

- Write clear, imperative commit messages (e.g., `Fix mid-word wrapping on compact book covers`).
- Never commit `local.properties`, keystores (`*.jks`, `*.keystore`), `keystore.properties`, or APK binaries.
- Mention any manual physical-device testing you performed (device model, Android version, EPUB sample type) in your PR description.

## Reporting Bugs & Suggesting Features

Use the GitHub issue templates under `.github/ISSUE_TEMPLATE/` so reports include Android version, device model, and reproduction steps. For security vulnerabilities, please follow [SECURITY.md](SECURITY.md) instead of filing a public issue.

## Code of Conduct

All contributors agree to abide by the [Code of Conduct](CODE_OF_CONDUCT.md).

## License

By contributing, you agree that your contributions will be licensed under the [Apache License 2.0](LICENSE).
