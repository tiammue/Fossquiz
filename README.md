# Fossquiz

[![Download Latest APK](https://img.shields.io/github/v/release/tiammue/Fossquiz?label=Download%20Latest%20APK&style=for-the-badge&logo=android&logoColor=white&color=1F6B4A)](https://github.com/tiammue/Fossquiz/releases/latest)

Offline Android vocabulary trainer with Language A / Language B / Notes cards, JSON import, local web server for computer study/upload, and study modes (flashcards, learn, match, test).

## Self-Hosted Server PWA & Bidirectional Sync

On the `feat/server-pwa-sync` branch, Fossquiz also includes a self-hosted Node/TypeScript + SQLite server (`server/`) and an installable, offline-first Progressive Web App (`web/`) with full feature parity and bidirectional sync to the Android app:

- **Syncs everything**: Study sets, cards, stars, personal best match times, Difficult Words stats, Study History & streaks, Spanish FSRS SRS progress, "Studied Up To" unit scope, and deletions.
- **Offline-first**: Both the Android app (Room) and PWA (IndexedDB + Service Worker) work fully offline and sync automatically when reconnected.
- **One-command Docker deployment**: `docker compose up -d --build` (see [server/README.md](server/README.md) for setup, HTTPS/Tailscale tips, and Android pairing instructions).

## Local Web Server (Study & Upload from Computer)

You can run a local web server directly on your phone:
- Tap **Web Server** on the home screen.
- Start the server on port `8765` (or custom port).
- Connect your computer to the same Wi-Fi network (or phone hotspot) and open `http://<phone-ip>:8765`.
- **Upload stuff**: Drag & drop JSON files or paste vocabulary to import directly into the phone's Room database.
- **Quiz yourself**: Practice with Flashcards (keyboard shortcuts, 3D flips), interactive Quiz / Test (written input & multiple choice with smart grading), Match game, and Learn mastery mode right in your desktop browser.
- **100% offline**: Everything is served from the phone over your local network—no internet or cloud services required.

## Release signing (keep the key)

Release APKs are signed with `keystore/fossquiz-release.jks`. The same key must be used for every release so Android allows in-place updates (no uninstall).

- Local file: `keystore.properties` (gitignored)
- CI secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
- Back up the `.jks` and passwords somewhere safe. Losing them forces a new app identity.

Debug builds use the release key when `keystore.properties` is present, so a local install can update from a GitHub release APK.

## Shipping a new version

1. Commit your changes on `main`.
2. Create and push a tag:
   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```
3. GitHub Actions builds a signed APK and publishes a Release with:
   - `Fossquiz-<version>.apk`
   - `latest.json` (version metadata for the in-app updater)

Tag format must be `vMAJOR.MINOR.PATCH` (example: `v1.2.3`).  
`versionCode` becomes `MAJOR * 10000 + MINOR * 100 + PATCH`.

## In-app updates

Settings → **Check for updates** checks the latest public GitHub Release for `tiammue/Fossquiz` and downloads the signed APK directly without any token.

## Local build

```bash
./gradlew assembleDebug
```

For a signed release build:

```bash
./gradlew assembleRelease
```

Requires JDK 17 (and `keystore.properties` for release signing).

## License

Licensed under the [Apache License 2.0](LICENSE).
