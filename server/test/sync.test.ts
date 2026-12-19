import assert from 'node:assert/strict';
import { after, before, describe, it } from 'node:test';
import type { AddressInfo } from 'node:net';
import type http from 'node:http';
import { createFossquizServer, type FossquizServerContext } from '../src/app.js';
import { loadConfig } from '../src/config.js';
import type { SyncResponsePayload } from '../src/types.js';

describe('Fossquiz Sync Server', () => {
  let ctx: FossquizServerContext;
  let server: http.Server;
  let baseUrl: string;
  let syncToken: string;

  before(async () => {
    ctx = createFossquizServer(
      loadConfig({
        port: 0,
        dbPath: ':memory:',
        password: 'test-password-123',
        syncToken: 'fq_test_sync_token',
      }),
    );
    syncToken = ctx.auth.getSyncToken();
    await new Promise<void>((resolve) => {
      server = ctx.app.listen(0, '127.0.0.1', () => resolve());
    });
    const addr = server.address() as AddressInfo;
    baseUrl = `http://127.0.0.1:${addr.port}`;
  });

  after(async () => {
    await new Promise<void>((resolve) => server.close(() => resolve()));
    ctx.db.close();
  });

  async function api(path: string, init: RequestInit = {}, token: string | null = syncToken) {
    const headers = new Headers(init.headers);
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
    const res = await fetch(`${baseUrl}${path}`, { ...init, headers });
    const data = await res.json();
    return { status: res.status, data };
  }

  it('exposes public health and enforces auth on /api/sync', async () => {
    const health = await api('/api/health', {}, null);
    assert.equal(health.status, 200);
    assert.equal(health.data.status, 'ok');

    const unauth = await api('/api/sync', { method: 'POST', body: '{}' }, null);
    assert.equal(unauth.status, 401);
  });

  it('authenticates via password login and returns session + syncToken', async () => {
    const bad = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ password: 'wrong' }) }, null);
    assert.equal(bad.status, 401);

    const ok = await api(
      '/api/auth/login',
      { method: 'POST', body: JSON.stringify({ password: 'test-password-123' }) },
      null,
    );
    assert.equal(ok.status, 200);
    assert.equal(ok.data.syncToken, 'fq_test_sync_token');
    assert.ok(String(ok.data.token).startsWith('fqs_'));

    const status = await api('/api/auth/status', {}, ok.data.token);
    assert.equal(status.status, 200);
    assert.equal(status.data.authenticated, true);
  });

  it('performs bidirectional sync between Android and PWA with LWW, bestMatch merge, cardStats merge, and tombstones', async () => {
    const t1 = 1_700_000_000_000;
    // 1. Android pushes a new set + 2 cards + 1 cardStat + 1 session + scope
    const push1 = await api('/api/sync', {
      method: 'POST',
      body: JSON.stringify({
        clientId: 'android-1',
        lastSyncAt: 0,
        changes: {
          sets: [
            {
              id: 'set-1',
              title: 'Unit 1 Basics',
              description: 'First unit',
              languageAName: 'German',
              languageBName: 'Spanish',
              createdAt: t1,
              updatedAt: t1,
              bestMatchMillis: 15000,
            },
          ],
          cards: [
            {
              id: 'card-1',
              setId: 'set-1',
              languageA: 'das Haus',
              languageB: 'la casa',
              notes: '',
              position: 0,
              starred: false,
              updatedAt: t1,
            },
            {
              id: 'card-2',
              setId: 'set-1',
              languageA: 'der Hund',
              languageB: 'el perro',
              notes: '',
              position: 1,
              starred: true,
              updatedAt: t1,
            },
          ],
          cardStats: [
            {
              cardId: 'card-1',
              setId: 'set-1',
              failCount: 2,
              successCount: 1,
              consecutiveCorrect: 0,
              isDifficult: true,
              lastFailedAt: t1,
              lastStudiedAt: t1,
              updatedAt: t1,
            },
          ],
          sessions: [
            {
              id: 'sess-1',
              setId: 'set-1',
              setTitle: 'Unit 1 Basics',
              mode: 'test',
              correctCount: 8,
              totalCount: 10,
              scorePercent: 80,
              timestamp: t1,
              durationSeconds: 45,
              updatedAt: t1,
            },
          ],
          dailyStudyScope: {
            mode: 'up_to_unit',
            studiedUpToSetId: 'set-1',
            selectedSetIds: [],
            includeStarterDeck: true,
            updatedAt: t1,
          },
        },
      }),
    });

    assert.equal(push1.status, 200);
    const r1 = push1.data as SyncResponsePayload;
    assert.equal(r1.stats.applied.sets, 1);
    assert.equal(r1.stats.applied.cards, 2);
    assert.equal(r1.stats.applied.cardStats, 1);
    assert.equal(r1.stats.applied.sessions, 1);
    assert.equal(r1.stats.applied.dailyStudyScope, 1);
    // Initial pull also returns the 20 seeded Spanish starter items
    assert.equal(r1.changes.spanishVocab.length, 20);

    // 2. PWA pulls initial snapshot
    const pwaPull = await api('/api/sync', {
      method: 'POST',
      body: JSON.stringify({ clientId: 'pwa-1', lastSyncAt: 0, changes: {} }),
    });
    const r2 = pwaPull.data as SyncResponsePayload;
    assert.equal(r2.changes.sets.length, 1);
    assert.equal(r2.changes.cards.length, 2);
    assert.equal(r2.changes.dailyStudyScope?.studiedUpToSetId, 'set-1');

    // 3. PWA beats the match record, graduates card-1, studies a Spanish starter item, and deletes card-2
    const t2 = t1 + 10_000;
    const starterItem = r2.changes.spanishVocab[0];
    const pwaPush = await api('/api/sync', {
      method: 'POST',
      body: JSON.stringify({
        clientId: 'pwa-1',
        lastSyncAt: r2.serverTime,
        changes: {
          sets: [
            {
              ...r2.changes.sets[0],
              title: 'Unit 1 Basics (Edited on PWA)',
              bestMatchMillis: 11200,
              updatedAt: t2,
            },
          ],
          cardStats: [
            {
              cardId: 'card-1',
              setId: 'set-1',
              failCount: 2,
              successCount: 3,
              consecutiveCorrect: 2,
              isDifficult: false,
              lastFailedAt: t1,
              lastStudiedAt: t2,
              updatedAt: t2,
            },
          ],
          spanishVocab: [
            {
              ...starterItem,
              stability: 3.17,
              difficulty: 5.1,
              reps: 1,
              lapses: 0,
              dueDate: '2026-12-23T12:00:00.000Z',
              updatedAt: t2,
            },
          ],
          tombstones: [{ entityType: 'card', entityId: 'card-2', deletedAt: t2 }],
        },
      }),
    });
    assert.equal(pwaPush.status, 200);

    // 4. Android does an incremental sync (sending stale unstudied starter item should NOT wipe PWA progress)
    const androidDelta = await api('/api/sync', {
      method: 'POST',
      body: JSON.stringify({
        clientId: 'android-1',
        lastSyncAt: r1.serverTime,
        changes: {
          spanishVocab: [
            {
              ...starterItem,
              stability: 0,
              reps: 0,
              lapses: 0,
              updatedAt: 0,
            },
          ],
        },
      }),
    });
    const r4 = androidDelta.data as SyncResponsePayload;
    assert.equal(r4.changes.sets.length, 1);
    assert.equal(r4.changes.sets[0].title, 'Unit 1 Basics (Edited on PWA)');
    assert.equal(r4.changes.sets[0].bestMatchMillis, 11200);
    assert.equal(r4.changes.cardStats[0].isDifficult, false);
    assert.equal(r4.changes.cardStats[0].successCount, 3);
    assert.equal(r4.changes.tombstones.length, 1);
    assert.equal(r4.changes.tombstones[0].entityId, 'card-2');
    const updatedStarter = r4.changes.spanishVocab.find((v) => v.id === starterItem.id);
    assert.equal(updatedStarter?.reps, 1);
    assert.equal(updatedStarter?.stability, 3.17);
  });

  it('tracks synced devices, exposes server stats, and supports full backup export & restore', async () => {
    const devSync = await api('/api/sync', {
      method: 'POST',
      body: JSON.stringify({
        clientId: 'android-pixel8',
        deviceName: 'Google Pixel 8',
        lastSyncAt: 0,
        changes: {},
      }),
    });
    assert.equal(devSync.status, 200);

    const devicesRes = await api('/api/sync/devices');
    assert.equal(devicesRes.status, 200);
    const pixel = devicesRes.data.devices.find((d: { clientId: string }) => d.clientId === 'android-pixel8');
    assert.ok(pixel);
    assert.equal(pixel.deviceName, 'Google Pixel 8');
    assert.equal(pixel.platform, 'android');

    const statsRes = await api('/api/stats');
    assert.equal(statsRes.status, 200);
    assert.ok(statsRes.data.setsCount >= 1);
    assert.ok(statsRes.data.spanishVocabCount >= 20);

    const backupRes = await api('/api/backup/export');
    assert.equal(backupRes.status, 200);
    assert.equal(backupRes.data.format, 'fossquiz-backup-v1');
    assert.ok(Array.isArray(backupRes.data.changes.sets));

    // Restore into a fresh in-memory server instance
    const freshCtx = createFossquizServer(
      loadConfig({ port: 0, dbPath: ':memory:', password: 'p2', syncToken: 'fq_restore_tok' }),
    );
    const freshSrv = await new Promise<http.Server>((resolve) => {
      const s = freshCtx.app.listen(0, '127.0.0.1', () => resolve(s));
    });
    try {
      const port = (freshSrv.address() as AddressInfo).port;
      const restoreRes = await fetch(`http://127.0.0.1:${port}/api/backup/import`, {
        method: 'POST',
        headers: {
          Authorization: 'Bearer fq_restore_tok',
          'Content-Type': 'application/json',
        },
        body: JSON.stringify(backupRes.data),
      });
      assert.equal(restoreRes.status, 200);
      const restoreJson = (await restoreRes.json()) as { ok: boolean; applied: { sets: number } };
      assert.equal(restoreJson.ok, true);
      assert.equal(restoreJson.applied.sets, 1);
    } finally {
      await new Promise<void>((resolve) => freshSrv.close(() => resolve()));
      freshCtx.db.close();
    }
  });
});
