import crypto from 'node:crypto';
import type { Request, Response, NextFunction } from 'express';
import type { ServerConfig } from './config.js';
import type { FossquizDb } from './db.js';

const KV_PASSWORD_HASH = 'auth_password_hash';
const KV_SYNC_TOKEN = 'auth_sync_token';
const KV_HMAC_SECRET = 'auth_hmac_secret';

export class AuthService {
  private readonly hmacSecret: string;

  constructor(
    private readonly db: FossquizDb,
    private readonly config: ServerConfig,
  ) {
    this.hmacSecret = this.ensureHmacSecret();
    this.ensureSyncToken();
    if (config.password) {
      // Sync env password into DB if provided via environment variable
      this.setPassword(config.password);
    }
  }

  private ensureHmacSecret(): string {
    const existing = this.db.getKv(KV_HMAC_SECRET);
    if (existing?.value) return existing.value;
    const secret = crypto.randomBytes(32).toString('hex');
    this.db.setKv(KV_HMAC_SECRET, secret, Date.now());
    return secret;
  }

  private ensureSyncToken(): string {
    if (this.config.syncToken) {
      this.db.setKv(KV_SYNC_TOKEN, this.config.syncToken, Date.now());
      return this.config.syncToken;
    }
    const existing = this.db.getKv(KV_SYNC_TOKEN);
    if (existing?.value) return existing.value;
    const token = `fq_${crypto.randomBytes(24).toString('base64url')}`;
    this.db.setKv(KV_SYNC_TOKEN, token, Date.now());
    return token;
  }

  public getSyncToken(): string {
    return this.db.getKv(KV_SYNC_TOKEN)?.value ?? this.ensureSyncToken();
  }

  public rotateSyncToken(): string {
    const token = `fq_${crypto.randomBytes(24).toString('base64url')}`;
    this.db.setKv(KV_SYNC_TOKEN, token, Date.now());
    return token;
  }

  public isPasswordConfigured(): boolean {
    return Boolean(this.db.getKv(KV_PASSWORD_HASH)?.value);
  }

  public setPassword(plainPassword: string): void {
    const salt = crypto.randomBytes(16).toString('hex');
    const derived = crypto.scryptSync(plainPassword, salt, 64).toString('hex');
    this.db.setKv(KV_PASSWORD_HASH, `${salt}:${derived}`, Date.now());
  }

  public verifyPassword(plainPassword: string): boolean {
    const stored = this.db.getKv(KV_PASSWORD_HASH)?.value;
    if (!stored) return false;
    const [salt, expectedHex] = stored.split(':');
    if (!salt || !expectedHex) return false;
    const actual = crypto.scryptSync(plainPassword, salt, 64);
    const expected = Buffer.from(expectedHex, 'hex');
    if (actual.length !== expected.length) return false;
    return crypto.timingSafeEqual(actual, expected);
  }

  public issueSessionToken(): string {
    const exp = Date.now() + this.config.sessionTtlMs;
    const payload = Buffer.from(JSON.stringify({ sub: 'owner', exp })).toString('base64url');
    const sig = crypto
      .createHmac('sha256', this.hmacSecret)
      .update(payload)
      .digest('base64url');
    return `fqs_${payload}.${sig}`;
  }

  public verifySessionToken(token: string): boolean {
    if (!token.startsWith('fqs_')) return false;
    const body = token.slice(4);
    const dot = body.lastIndexOf('.');
    if (dot <= 0) return false;
    const payload = body.slice(0, dot);
    const sig = body.slice(dot + 1);
    const expected = crypto
      .createHmac('sha256', this.hmacSecret)
      .update(payload)
      .digest('base64url');
    const sigBuf = Buffer.from(sig);
    const expBuf = Buffer.from(expected);
    if (sigBuf.length !== expBuf.length || !crypto.timingSafeEqual(sigBuf, expBuf)) {
      return false;
    }
    try {
      const parsed = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8')) as {
        exp?: number;
      };
      return typeof parsed.exp === 'number' && parsed.exp > Date.now();
    } catch {
      return false;
    }
  }

  public verifyToken(rawToken: string | null | undefined): boolean {
    if (!rawToken) return false;
    const token = rawToken.trim();
    if (!token) return false;
    const syncToken = this.getSyncToken();
    const a = Buffer.from(token);
    const b = Buffer.from(syncToken);
    if (a.length === b.length && crypto.timingSafeEqual(a, b)) {
      return true;
    }
    return this.verifySessionToken(token);
  }

  public extractBearer(req: Request): string | null {
    const authHeader = req.headers.authorization;
    if (authHeader && authHeader.toLowerCase().startsWith('bearer ')) {
      return authHeader.slice(7).trim();
    }
    const queryToken = req.query.token;
    if (typeof queryToken === 'string' && queryToken.trim()) {
      return queryToken.trim();
    }
    return null;
  }

  public requireAuth = (req: Request, res: Response, next: NextFunction): void => {
    const token = this.extractBearer(req);
    if (this.verifyToken(token)) {
      next();
      return;
    }
    res.status(401).json({ error: 'Unauthorized. Provide a valid Bearer token or sign in.' });
  };
}
