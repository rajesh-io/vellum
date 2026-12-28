# Releasing Vellum

Releases are built, tested, and published automatically by [`.github/workflows/release.yml`](../.github/workflows/release.yml).

## 1. One-Time Signing Setup (Optional — When Ready for Production)

Until signing secrets are added, the release workflow falls back to the debug keystore so test APKs stay installable. When you are ready to sign releases with your own key:

### Generate a release keystore (run locally, never commit the `.jks` file)

```bash
keytool -genkeypair -v \
  -keystore vellum-release.jks \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -alias vellum
```

### Encode the keystore as Base64

```bash
# Linux / macOS
base64 -w 0 vellum-release.jks   # (macOS: base64 -i vellum-release.jks | tr -d '\n')
```

### Add GitHub Repository Secrets

Go to **Settings → Secrets and variables → Actions → New repository secret** and add all four:

| Secret Name | Value |
|---|---|
| `VELLUM_KEYSTORE_BASE64` | Base64 string of `vellum-release.jks` |
| `VELLUM_KEYSTORE_PASSWORD` | Keystore password |
| `VELLUM_KEY_ALIAS` | Key alias (e.g. `vellum`) |
| `VELLUM_KEY_PASSWORD` | Key password |

Store an offline backup of `vellum-release.jks` and its passwords securely—losing the keystore prevents issuing in-place upgrades to existing installs.

## 2. Cutting a New Release

1. Update `versionCode` (increment by 1) and `versionName` in [`app/build.gradle.kts`](../app/build.gradle.kts).
2. Update [`CHANGELOG.md`](../CHANGELOG.md) with the new version section and release date.
3. Commit and push to `main`:
   ```bash
   git add app/build.gradle.kts CHANGELOG.md
   git commit -m "Release v1.0.2"
   git push origin main
   ```
4. Create and push the version tag (this triggers `.github/workflows/release.yml`):
   ```bash
   git tag v1.0.2
   git push origin v1.0.2
   ```
   *(Alternatively, trigger **Actions → Release APK → Run workflow** manually with the target tag.)*
5. Wait for the workflow to finish. It runs `testDebugUnitTest`, builds the R8-minified APK, computes `SHA256SUMS.txt`, and publishes both directly to the GitHub Release page.

## 3. Verifying a Downloaded APK

```bash
sha256sum -c SHA256SUMS.txt
```

Note: Switching from a debug-signed test APK to a production-signed APK changes the signing certificate, so testers will need to uninstall the debug-signed copy once before installing the first production-signed release (export a local backup ZIP from **Settings → Export Local Backup** first to keep progress and annotations).
