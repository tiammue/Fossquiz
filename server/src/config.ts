import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const serverRoot = path.resolve(__dirname, '..');
const repoRoot = path.resolve(serverRoot, '..');

export interface ServerConfig {
  port: number;
  host: string;
  dataDir: string;
  dbPath: string;
  password: string | null;
  syncToken: string | null;
  corsOrigin: string;
  webDistDir: string;
  sessionTtlMs: number;
}

export function loadConfig(overrides: Partial<ServerConfig> = {}): ServerConfig {
  const port = Number(process.env.PORT ?? 3000);
  const host = process.env.HOST ?? '0.0.0.0';
  const dataDir = path.resolve(process.env.DATA_DIR ?? path.join(serverRoot, 'data'));
  const dbPath = overrides.dbPath ?? path.join(dataDir, 'fossquiz.db');
  const password = process.env.FOSSQUIZ_PASSWORD?.trim() || null;
  const syncToken = process.env.FOSSQUIZ_SYNC_TOKEN?.trim() || null;
  const corsOrigin = process.env.CORS_ORIGIN?.trim() || '*';
  const webDistDir = path.resolve(
    process.env.WEB_DIST_DIR ?? path.join(repoRoot, 'web', 'dist'),
  );
  const sessionTtlMs = Number(process.env.SESSION_TTL_DAYS ?? 90) * 24 * 60 * 60 * 1000;

  return {
    port: Number.isFinite(port) && port > 0 ? port : 3000,
    host,
    dataDir,
    dbPath,
    password,
    syncToken,
    corsOrigin,
    webDistDir,
    sessionTtlMs,
    ...overrides,
  };
}
