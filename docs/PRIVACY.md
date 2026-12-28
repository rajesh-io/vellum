# Vellum Privacy Policy

**Last Updated:** December 2026

Vellum is designed from the ground up as a local-first, privacy-first reading application.

- **No Accounts**: Vellum requires no registration, login, email, or cloud profile.
- **No Ads or Trackers**: Zero advertising SDKs, telemetry, analytics, or crash-reporting beacons are bundled.
- **Your Files Stay Yours**: EPUBs imported via Android's Storage Access Framework are copied into app-private storage (`files/books/`) so your original files are never modified or deleted. Removing a book asks explicitly before deleting Vellum's imported copy.
- **Offline by Default**: Importing, reading, typography customization, bookmarks, highlights, notes, vocabulary saving, full-book search, reading statistics, text-to-speech, and local ZIP backups all run 100% offline.
- **Explicit Optional Online Features**: Online dictionary fallback (`api.dictionaryapi.dev`) is OFF by default and only executes if you enable it in Settings. Tapping Wikipedia or Translate opens your external browser/Custom Tab with your selected text.
- **Backup Control**: Android automatic cloud backup is disabled (`allowBackup="false"` and `data_extraction_rules.xml`). You control backups explicitly through portable local ZIP archives.
