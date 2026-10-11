# Fossquiz

Offline Android vocabulary trainer with Language A / Language B / Notes cards, JSON import, and study modes (flashcards, learn, match, test).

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

Home screen → **Check for updates** reads the latest GitHub Release.

Because this repo is private, the app needs a GitHub token with **Contents: Read** on `tiammue/Fossquiz`:

1. Create a fine-grained PAT for this repo only.
2. Add it in the app under **GitHub token for private updates**, or set repository secret `UPDATE_GITHUB_TOKEN` so release builds bake it in.

## Local build

```bash
./gradlew assembleRelease
```

Requires JDK 17 and `keystore.properties`.
