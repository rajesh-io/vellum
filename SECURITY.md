# Security Policy

## Supported Versions

| Version | Supported |
|---|---|
| `1.0.x` (latest release) | Yes |
| Older tags | No |

## Reporting a Vulnerability

If you discover a security vulnerability in **Vellum** (for example, an archive traversal issue, zip-bomb bypass, WebView/URL injection, or unsafe file handling), **please do not open a public GitHub issue**.

Instead:
1. Open a private advisory via **GitHub → Security → Advisories → Report a vulnerability** on this repository (`rajesh-io/vellum`).
2. Include the affected version, steps to reproduce, and (if safe to share) a minimal synthetic proof-of-concept EPUB or backup archive.

We aim to acknowledge reports promptly, validate the issue, and publish a patched release along with credit to the reporter (unless anonymity is requested).

## Security Design Overview

- **Archive safety (`ZipSafety`)**: Imported EPUBs and backup ZIPs are checked for ZIP magic bytes, canonical path traversal (Zip Slip), null bytes, entry count caps, per-entry uncompressed size caps, total expanded size limits, and compression-ratio thresholds.
- **Original file protection**: User EPUB files are copied into app-private storage; original files are never modified or silently deleted.
- **External links**: Hyperlinks, Wikipedia, and Translate actions are allowlisted to `http://` and `https://` only and opened via Android Custom Tabs.
- **Network & storage posture**: `android:usesCleartextTraffic="false"`, `android:allowBackup="false"`, no storage permissions (SAF only), and no ads, telemetry, or analytics SDKs. Online dictionary fallback is opt-in and disabled by default.
