import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import cors from 'cors';
import express, { type Express, type Request, type Response } from 'express';
import {
  generateVocabularySetWithAi,
  processVocabularyWithAi,
  testAiConnection,
} from './aiClient.js';
import { AuthService } from './auth.js';
import type { ServerConfig } from './config.js';
import { FossquizDb } from './db.js';
import { createRateLimiter, securityHeaders } from './security.js';
import { defaultSpanishSeedItems } from './spanishSeedData.js';
import { SyncEngine, SyncEventHub } from './sync.js';
import type {
  AiConfigDTO,
  AiVocabAction,
  AiVocabCardInput,
  BackupSnapshotDTO,
  DailyStudyScopeDTO,
  LautschriftTarget,
  SyncRequestPayload,
} from './types.js';
import { exportVocabJson, LLM_PROMPT, parseVocabJson } from './vocabJson.js';

export interface FossquizServerContext {
  app: Express;
  db: FossquizDb;
  auth: AuthService;
  sync: SyncEngine;
  hub: SyncEventHub;
  config: ServerConfig;
}

const KV_AI_CONFIG = 'ai_config';

export function createFossquizServer(config: ServerConfig): FossquizServerContext {
  const db = new FossquizDb(config.dbPath);
  const auth = new AuthService(db, config);
  const hub = new SyncEventHub();
  const sync = new SyncEngine(db, hub);

  const app = express();
  app.use(securityHeaders);
  app.use(
    cors({
      origin: config.corsOrigin === '*' ? true : config.corsOrigin.split(',').map((s) => s.trim()),
      credentials: true,
    }),
  );
  app.use(express.json({ limit: '25mb' }));

  const authRateLimit = createRateLimiter({ windowMs: 5 * 60 * 1000, maxAttempts: 20 });

  // =========================================================================
  // PUBLIC HEALTH & AUTH ENDPOINTS
  // =========================================================================
  app.get('/api/health', (_req: Request, res: Response) => {
    res.json({
      status: 'ok',
      app: 'Fossquiz Server',
      version: '1.0.0',
      serverTime: Date.now(),
      passwordConfigured: auth.isPasswordConfigured(),
    });
  });

  app.get('/api/auth/status', (req: Request, res: Response) => {
    const token = auth.extractBearer(req);
    const authenticated = auth.verifyToken(token);
    res.json({
      authenticated,
      passwordConfigured: auth.isPasswordConfigured(),
      ...(authenticated ? { syncToken: auth.getSyncToken() } : {}),
    });
  });

  /** First-run password setup (only allowed when no password has been set yet) */
  app.post('/api/auth/setup', authRateLimit, (req: Request, res: Response) => {
    if (auth.isPasswordConfigured()) {
      res.status(409).json({ error: 'Password is already configured. Sign in instead.' });
      return;
    }
    const password = String(req.body?.password ?? '').trim();
    if (password.length < 4) {
      res.status(400).json({ error: 'Password must be at least 4 characters.' });
      return;
    }
    auth.setPassword(password);
    const sessionToken = auth.issueSessionToken();
    res.json({
      ok: true,
      token: sessionToken,
      syncToken: auth.getSyncToken(),
    });
  });

  /** Sign in with either password OR sync token */
  app.post('/api/auth/login', authRateLimit, (req: Request, res: Response) => {
    const password = typeof req.body?.password === 'string' ? req.body.password : '';
    const token = typeof req.body?.token === 'string' ? req.body.token.trim() : '';

    if (token && auth.verifyToken(token)) {
      res.json({
        ok: true,
        token: auth.issueSessionToken(),
        syncToken: auth.getSyncToken(),
      });
      return;
    }

    if (password && auth.isPasswordConfigured() && auth.verifyPassword(password)) {
      res.json({
        ok: true,
        token: auth.issueSessionToken(),
        syncToken: auth.getSyncToken(),
      });
      return;
    }

    res.status(401).json({ error: 'Invalid password or sync token.' });
  });

  app.post('/api/auth/change-password', auth.requireAuth, (req: Request, res: Response) => {
    const newPassword = String(req.body?.newPassword ?? '').trim();
    if (newPassword.length < 4) {
      res.status(400).json({ error: 'Password must be at least 4 characters.' });
      return;
    }
    auth.setPassword(newPassword);
    res.json({ ok: true });
  });

  app.post('/api/auth/rotate-token', auth.requireAuth, (_req: Request, res: Response) => {
    const next = auth.rotateSyncToken();
    res.json({ ok: true, syncToken: next });
  });

  // =========================================================================
  // SYNC ENDPOINTS (used by Android App & Offline-First PWA)
  // =========================================================================
  app.post('/api/sync', auth.requireAuth, (req: Request, res: Response) => {
    try {
      const payload = (req.body ?? {}) as SyncRequestPayload;
      const result = sync.processSync({
        clientId: String(payload.clientId ?? 'unknown'),
        deviceName: typeof payload.deviceName === 'string' ? payload.deviceName.slice(0, 80) : undefined,
        lastSyncAt: Number(payload.lastSyncAt ?? 0),
        changes: payload.changes ?? {},
      });
      res.json(result);
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'Sync failed' });
    }
  });

  app.get('/api/sync/events', auth.requireAuth, (req: Request, res: Response) => {
    const clientId = String(req.query.clientId ?? '');
    const connId = crypto.randomUUID();
    hub.subscribe(connId, clientId, res);
  });

  app.get('/api/sync/devices', auth.requireAuth, (_req: Request, res: Response) => {
    res.json({ devices: db.listSyncDevices() });
  });

  app.delete('/api/sync/devices/:clientId', auth.requireAuth, (req: Request, res: Response) => {
    db.removeSyncDevice(String(req.params.clientId));
    res.json({ ok: true });
  });

  app.get('/api/stats', auth.requireAuth, (_req: Request, res: Response) => {
    res.json(db.getServerStats());
  });

  app.get('/api/backup/export', auth.requireAuth, (_req: Request, res: Response) => {
    const backup = db.exportFullBackup();
    const dateStamp = new Date(backup.exportedAt).toISOString().slice(0, 10);
    res.setHeader('Content-Disposition', `attachment; filename="fossquiz-backup-${dateStamp}.json"`);
    res.type('application/json').send(JSON.stringify(backup, null, 2));
  });

  app.post('/api/backup/import', auth.requireAuth, (req: Request, res: Response) => {
    try {
      const body = (req.body ?? {}) as Partial<BackupSnapshotDTO>;
      const changes = body.changes;
      if (!changes || typeof changes !== 'object') {
        res.status(400).json({ error: 'Invalid backup file: missing "changes" object.' });
        return;
      }
      const result = sync.processSync({
        clientId: 'backup-restore',
        deviceName: 'Backup Restore',
        lastSyncAt: 0,
        changes,
      });
      res.json({ ok: true, applied: result.stats.applied, serverTime: result.serverTime });
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'Backup restore failed' });
    }
  });

  // =========================================================================
  // REST CONVENIENCE ENDPOINTS (Compatible with legacy local server + PWA)
  // =========================================================================
  app.get('/api/prompt', auth.requireAuth, (_req: Request, res: Response) => {
    res.json({ prompt: LLM_PROMPT });
  });

  app.get('/api/sets', auth.requireAuth, (_req: Request, res: Response) => {
    res.json(db.getAllSetsWithCards());
  });

  app.get('/api/sets/:id', auth.requireAuth, (req: Request, res: Response) => {
    const id = String(req.params.id);
    const setRow = db.sqlite.prepare('SELECT * FROM study_sets WHERE id = ?').get(id) as
      | Record<string, unknown>
      | undefined;
    if (!setRow) {
      res.status(404).json({ error: 'Set not found' });
      return;
    }
    const cards = (
      db.sqlite.prepare('SELECT * FROM cards WHERE setId = ? ORDER BY position ASC').all(id) as Record<
        string,
        unknown
      >[]
    ).map((r) => db.mapCard(r));
    res.json({ ...db.mapSet(setRow), cards });
  });

  app.get('/api/sets/:id/export', auth.requireAuth, (req: Request, res: Response) => {
    const id = String(req.params.id);
    const setRow = db.sqlite.prepare('SELECT * FROM study_sets WHERE id = ?').get(id) as
      | Record<string, unknown>
      | undefined;
    if (!setRow) {
      res.status(404).json({ error: 'Set not found' });
      return;
    }
    const set = db.mapSet(setRow);
    const cards = (
      db.sqlite.prepare('SELECT * FROM cards WHERE setId = ? ORDER BY position ASC').all(id) as Record<
        string,
        unknown
      >[]
    ).map((r) => db.mapCard(r));
    const exported = exportVocabJson({
      title: set.title,
      description: set.description,
      languageAName: set.languageAName,
      languageBName: set.languageBName,
      cards,
    });
    const safeName = set.title.replace(/[^a-zA-Z0-9.-]/g, '_').slice(0, 50) || 'vocabulary';
    res.setHeader('Content-Disposition', `attachment; filename="${safeName}.json"`);
    res.type('application/json').send(exported);
  });

  app.post('/api/import', auth.requireAuth, (req: Request, res: Response) => {
    try {
      const raw =
        typeof req.body === 'string'
          ? req.body
          : typeof req.body?.raw === 'string'
            ? req.body.raw
            : JSON.stringify(req.body);
      const fallbackTitle = String(req.query.title ?? req.body?.title ?? 'Web import');
      const parsed = parseVocabJson(raw, fallbackTitle);
      const now = Date.now();
      const setIds: string[] = [];
      let totalCards = 0;

      const serverTime = db.transaction(() => {
        const sTime = db.nextServerTime();
        parsed.forEach((imp, idx) => {
          const setId = crypto.randomUUID();
          setIds.push(setId);
          const stamp = now + idx;
          db.sqlite
            .prepare(`
              INSERT INTO study_sets (
                id, title, description, languageAName, languageBName,
                createdAt, updatedAt, bestMatchMillis, serverModifiedAt
              ) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?)
            `)
            .run(
              setId,
              imp.title,
              imp.description,
              imp.languageAName,
              imp.languageBName,
              stamp,
              stamp,
              sTime,
            );
          imp.cards.forEach((c, pos) => {
            totalCards++;
            db.sqlite
              .prepare(`
                INSERT INTO cards (
                  id, setId, languageA, languageB, notes, position, starred, updatedAt, serverModifiedAt
                ) VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?)
              `)
              .run(crypto.randomUUID(), setId, c.languageA, c.languageB, c.notes, pos, stamp, sTime);
          });
        });
        return sTime;
      });

      hub.broadcastSync('rest', serverTime);
      res.json({ success: true, importedCount: parsed.length, cardCount: totalCards, setIds });
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'Import failed' });
    }
  });

  app.delete('/api/sets/:id', auth.requireAuth, (req: Request, res: Response) => {
    const id = String(req.params.id);
    const now = Date.now();
    const serverTime = db.transaction(() => {
      const sTime = db.nextServerTime();
      db.sqlite.prepare('DELETE FROM study_sets WHERE id = ?').run(id);
      db.upsertTombstone('study_set', id, now, sTime);
      return sTime;
    });
    hub.broadcastSync('rest', serverTime);
    res.json({ success: true });
  });

  app.post('/api/spanish-vocab/reset', auth.requireAuth, (_req: Request, res: Response) => {
    const now = Date.now();
    const nowIso = new Date(now).toISOString();
    const fresh = defaultSpanishSeedItems(nowIso);
    const serverTime = db.transaction(() => {
      const sTime = db.nextServerTime();
      const existing = db.sqlite.prepare('SELECT id FROM spanish_vocab').all() as Array<{ id: string }>;
      const freshIds = new Set(fresh.map((f) => f.id));
      for (const row of existing) {
        if (!freshIds.has(row.id)) {
          db.upsertTombstone('spanish_vocab', row.id, now, sTime);
        }
      }
      db.sqlite.prepare('DELETE FROM spanish_vocab').run();
      const stmt = db.sqlite.prepare(`
        INSERT INTO spanish_vocab (
          id, pos, article, lemma, genderRuleHint, germanTranslation, englishTranslation,
          isCognate, frequencyRank, exampleSpanish, exampleClozeTarget, exampleGerman,
          exampleWordGlossesJson, srsAlgorithm, stability, difficulty, dueDate, reps, lapses,
          sourceSetId, sourceSetTitle, contextNotes, updatedAt, serverModifiedAt
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      `);
      for (const s of fresh) {
        stmt.run(
          s.id,
          s.pos,
          s.article,
          s.lemma,
          s.genderRuleHint,
          s.germanTranslation,
          s.englishTranslation,
          s.isCognate ? 1 : 0,
          s.frequencyRank,
          s.exampleSpanish,
          s.exampleClozeTarget,
          s.exampleGerman,
          s.exampleWordGlossesJson,
          s.srsAlgorithm,
          s.stability,
          s.difficulty,
          s.dueDate,
          s.reps,
          s.lapses,
          s.sourceSetId,
          s.sourceSetTitle,
          s.contextNotes,
          now,
          sTime,
        );
      }
      return sTime;
    });
    hub.broadcastSync('rest', serverTime);
    res.json({ ok: true, count: fresh.length });
  });

  app.get('/api/settings/scope', auth.requireAuth, (_req: Request, res: Response) => {
    res.json(
      db.getDailyStudyScope() ?? {
        mode: 'up_to_unit',
        studiedUpToSetId: null,
        selectedSetIds: [],
        includeStarterDeck: true,
        updatedAt: 0,
      },
    );
  });

  app.put('/api/settings/scope', auth.requireAuth, (req: Request, res: Response) => {
    const body = req.body as Partial<DailyStudyScopeDTO>;
    const scope: DailyStudyScopeDTO = {
      mode: body.mode === 'custom_units' ? 'custom_units' : 'up_to_unit',
      studiedUpToSetId: body.studiedUpToSetId ?? null,
      selectedSetIds: Array.isArray(body.selectedSetIds) ? body.selectedSetIds.map(String) : [],
      includeStarterDeck: body.includeStarterDeck ?? true,
      updatedAt: Number(body.updatedAt) || Date.now(),
    };
    const sTime = db.nextServerTime();
    db.setDailyStudyScope(scope, sTime);
    hub.broadcastSync('rest', sTime);
    res.json(scope);
  });

  // =========================================================================
  // SERVER-SIDE AI ASSISTANT PROXY (avoids browser CORS + shares key on server)
  // =========================================================================
  function loadStoredAiConfig(): AiConfigDTO | null {
    const row = db.getKv(KV_AI_CONFIG);
    if (!row) return null;
    try {
      return JSON.parse(row.value) as AiConfigDTO;
    } catch {
      return null;
    }
  }

  app.get('/api/ai/config', auth.requireAuth, (_req: Request, res: Response) => {
    const cfg = loadStoredAiConfig();
    if (!cfg) {
      res.json({
        configured: false,
        providerId: 'openai',
        baseUrl: 'https://api.openai.com/v1',
        model: 'gpt-4o-mini',
        apiFormat: 'openai',
        hasApiKey: false,
      });
      return;
    }
    res.json({
      configured: Boolean(cfg.apiKey && cfg.baseUrl && cfg.model),
      providerId: cfg.providerId,
      baseUrl: cfg.baseUrl,
      model: cfg.model,
      apiFormat: cfg.apiFormat,
      hasApiKey: Boolean(cfg.apiKey),
    });
  });

  app.put('/api/ai/config', auth.requireAuth, (req: Request, res: Response) => {
    const existing = loadStoredAiConfig();
    const body = (req.body ?? {}) as Partial<AiConfigDTO> & { clearApiKey?: boolean };
    const nextKey = body.clearApiKey
      ? ''
      : typeof body.apiKey === 'string' && body.apiKey.trim()
        ? body.apiKey.trim()
        : existing?.apiKey ?? '';

    const next: AiConfigDTO = {
      providerId: String(body.providerId ?? existing?.providerId ?? 'openai'),
      apiKey: nextKey,
      baseUrl: String(body.baseUrl ?? existing?.baseUrl ?? 'https://api.openai.com/v1').trim(),
      model: String(body.model ?? existing?.model ?? 'gpt-4o-mini').trim(),
      apiFormat:
        body.apiFormat === 'anthropic' || body.apiFormat === 'gemini' ? body.apiFormat : 'openai',
    };
    db.setKv(KV_AI_CONFIG, JSON.stringify(next), Date.now());
    res.json({
      configured: Boolean(next.apiKey && next.baseUrl && next.model),
      providerId: next.providerId,
      baseUrl: next.baseUrl,
      model: next.model,
      apiFormat: next.apiFormat,
      hasApiKey: Boolean(next.apiKey),
    });
  });

  app.post('/api/ai/test', auth.requireAuth, async (req: Request, res: Response) => {
    try {
      const stored = loadStoredAiConfig();
      const body = (req.body ?? {}) as Partial<AiConfigDTO>;
      const configToTest: AiConfigDTO = {
        providerId: String(body.providerId ?? stored?.providerId ?? 'openai'),
        apiKey: String(body.apiKey?.trim() || stored?.apiKey || ''),
        baseUrl: String(body.baseUrl?.trim() || stored?.baseUrl || ''),
        model: String(body.model?.trim() || stored?.model || ''),
        apiFormat:
          body.apiFormat === 'anthropic' || body.apiFormat === 'gemini'
            ? body.apiFormat
            : stored?.apiFormat ?? 'openai',
      };
      const reply = await testAiConnection(configToTest);
      res.json({ ok: true, reply });
    } catch (err) {
      res.status(400).json({ ok: false, error: err instanceof Error ? err.message : 'Test failed' });
    }
  });

  app.post('/api/ai/process', auth.requireAuth, async (req: Request, res: Response) => {
    try {
      const stored = loadStoredAiConfig();
      if (!stored || !stored.apiKey) {
        res.status(400).json({ error: 'No AI API key configured on server. Configure it in Settings.' });
        return;
      }
      const action = String(req.body?.action ?? 'FIX_ALL') as AiVocabAction;
      const lautschriftTarget = String(req.body?.lautschriftTarget ?? 'LANGUAGE_A') as LautschriftTarget;
      const title = String(req.body?.title ?? '');
      const languageAName = String(req.body?.languageAName ?? 'Language A');
      const languageBName = String(req.body?.languageBName ?? 'Language B');
      const cards = (Array.isArray(req.body?.cards) ? req.body.cards : []) as AiVocabCardInput[];

      const result = await processVocabularyWithAi({
        config: stored,
        action,
        lautschriftTarget,
        title,
        languageAName,
        languageBName,
        cards,
      });
      res.json(result);
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'AI processing failed' });
    }
  });

  app.post('/api/ai/generate', auth.requireAuth, async (req: Request, res: Response) => {
    try {
      const stored = loadStoredAiConfig();
      if (!stored || !stored.apiKey) {
        res.status(400).json({ error: 'No AI API key configured on server. Configure it in Settings.' });
        return;
      }
      const generated = await generateVocabularySetWithAi({
        config: stored,
        topic: String(req.body?.topic ?? ''),
        languageAName: String(req.body?.languageAName ?? 'German'),
        languageBName: String(req.body?.languageBName ?? 'Spanish'),
        count: Number(req.body?.count ?? 15),
        includeNotes: req.body?.includeNotes !== false,
      });
      res.json(generated);
    } catch (err) {
      res.status(400).json({ error: err instanceof Error ? err.message : 'AI generation failed' });
    }
  });

  // =========================================================================
  // STATIC PWA FRONTEND SERVING (when web/dist exists)
  // =========================================================================
  if (fs.existsSync(config.webDistDir)) {
    app.use(
      express.static(config.webDistDir, {
        index: false,
        setHeaders(res, filePath) {
          const base = path.basename(filePath);
          if (base === 'sw.js' || base === 'index.html' || base === 'manifest.webmanifest') {
            res.setHeader('Cache-Control', 'no-cache');
          } else if (filePath.includes(`${path.sep}assets${path.sep}`)) {
            res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
          }
        },
      }),
    );
    app.get(/^(?!\/api\/).*/, (_req: Request, res: Response) => {
      const indexHtml = path.join(config.webDistDir, 'index.html');
      if (fs.existsSync(indexHtml)) {
        res.setHeader('Cache-Control', 'no-cache');
        res.sendFile(indexHtml);
      } else {
        res.status(404).send('PWA build not found.');
      }
    });
  }

  return { app, db, auth, sync, hub, config };
}
