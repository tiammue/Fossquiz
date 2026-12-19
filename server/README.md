# Fossquiz Self-Hosted Sync Server & PWA

Run Fossquiz anywhere as an installable, offline-first Progressive Web App (PWA) with bidirectional sync to the Fossquiz Android app.

## Features

- **Single container / single SQLite file** (uses Node 24 built-in `node:sqlite`, zero native compilation required)
- **Offline-first PWA**: Full parity with Android (Sets, Flashcards, Learn, Match, Test/Quiz, Multi-Unit Study, Difficult Words, Spanish FSRS SRS with "Studied Up To" unit scope, Basics & Grammar, History & Analytics, Import/Export, AI Assistant)
- **Bidirectional Sync (`POST /api/sync`)**: Syncs Sets, Cards, Card Stats (Difficult Words), Study History, Spanish FSRS progress, Daily Study Scope, and deletions (via tombstones) between Android and any number of browser/PWA devices
- **One-Tap QR Pairing**: Open **Settings** in the PWA and point your Android camera at the QR code (`fossquiz://pair?...`) — Fossquiz opens and syncs automatically!
- **Linked Devices & Full Backups**: Inspect synced devices, view SQLite stats, and export/restore complete server JSON backups from PWA Settings.
- **Security Hardened**: Sliding-window rate limiting on login/setup endpoints, strict security headers, scrypt password hashing, and rotatable Bearer sync tokens.
- **Live Push Updates**: Open PWA tabs refresh automatically via Server-Sent Events (`/api/sync/events`) whenever your Android app syncs; Android also auto-syncs on app resume.

## Quick Start with Docker

```bash
docker compose up -d --build
```

Open `http://<your-server>:3000` in your browser:
1. On first visit, create your server password (or set `FOSSQUIZ_PASSWORD` in `.env` beforehand).
2. Go to **Settings / Sync** in the PWA to view your **Server URL** and **Sync Token**.
3. On your Android phone, open **Fossquiz → Settings → Server & PWA Sync**, enter the Server URL and either sign in with your password or paste the Sync Token, then tap **Connect & Sync**.

> **Tip for PWA installation:** Browsers require HTTPS (or `http://localhost`) to install PWAs and activate the offline Service Worker. Put Fossquiz behind Caddy, Nginx, Traefik, or Tailscale Serve for automatic HTTPS.

## Local Development (Without Docker)

Requires **Node.js 24+**.

```bash
# Terminal 1: Start the sync server (port 3000)
cd server
npm install
npm run dev

# Terminal 2: Start the PWA dev server (port 5173, proxies /api to :3000)
cd web
npm install
npm run dev
```

For production without Docker:

```bash
cd web && npm install && npm run build
cd ../server && npm install && npm run build && npm start
```

The server automatically serves the built PWA from `web/dist` on `http://0.0.0.0:3000`.

## Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `PORT` | `3000` | HTTP port to listen on |
| `HOST` | `0.0.0.0` | Bind address |
| `DATA_DIR` | `./data` | Directory where `fossquiz.db` is stored |
| `FOSSQUIZ_PASSWORD` | *(unset)* | Optional password. If unset, set one via the browser on first visit |
| `FOSSQUIZ_SYNC_TOKEN` | *(auto-generated)* | Optional fixed Bearer token for Android sync |
| `CORS_ORIGIN` | `*` | Allowed CORS origins |

## Running Server Tests

```bash
cd server
npm test
```
