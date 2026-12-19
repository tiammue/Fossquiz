import type { Response } from 'express';
import type { FossquizDb } from './db.js';
import type {
  CardDTO,
  CardStatDTO,
  DailyStudyScopeDTO,
  SpanishVocabDTO,
  StudySessionDTO,
  StudySetDTO,
  SyncCountBreakdown,
  SyncRequestPayload,
  SyncResponsePayload,
  TombstoneDTO,
  TombstoneEntityType,
} from './types.js';

export class SyncEventHub {
  private clients = new Map<string, { res: Response; clientId: string }>();

  public subscribe(connectionId: string, clientId: string, res: Response): void {
    res.setHeader('Content-Type', 'text/event-stream');
    res.setHeader('Cache-Control', 'no-cache');
    res.setHeader('Connection', 'keep-alive');
    res.flushHeaders?.();
    res.write(`event: connected\ndata: ${JSON.stringify({ ok: true, serverTime: Date.now() })}\n\n`);
    this.clients.set(connectionId, { res, clientId });
    res.on('close', () => {
      this.clients.delete(connectionId);
    });
  }

  public broadcastSync(sourceClientId: string, serverTime: number): void {
    const payload = `event: sync\ndata: ${JSON.stringify({ sourceClientId, serverTime })}\n\n`;
    for (const [id, client] of this.clients.entries()) {
      if (client.clientId && client.clientId === sourceClientId) continue;
      try {
        client.res.write(payload);
      } catch {
        this.clients.delete(id);
      }
    }
  }
}

export class SyncEngine {
  constructor(
    private readonly db: FossquizDb,
    private readonly hub: SyncEventHub,
  ) {}

  public processSync(req: SyncRequestPayload): SyncResponsePayload {
    const lastSyncAt = Number.isFinite(req.lastSyncAt) && req.lastSyncAt > 0 ? req.lastSyncAt : 0;
    const changes = req.changes ?? {};
    const applied: SyncCountBreakdown = {
      sets: 0,
      cards: 0,
      cardStats: 0,
      sessions: 0,
      spanishVocab: 0,
      dailyStudyScope: 0,
      tombstones: 0,
    };

    const serverTime = this.db.transaction(() => {
      const nowServer = this.db.nextServerTime();

      // 1. Apply tombstones first so deletions take effect cleanly
      for (const t of changes.tombstones ?? []) {
        if (this.applyTombstone(t, nowServer)) {
          applied.tombstones++;
        }
      }

      // 2. Study sets
      for (const s of changes.sets ?? []) {
        if (this.applySet(s, nowServer)) {
          applied.sets++;
        }
      }

      // 3. Cards (only if parent set exists and not tombstoned)
      for (const c of changes.cards ?? []) {
        if (this.applyCard(c, nowServer)) {
          applied.cards++;
        }
      }

      // 4. Card stats (smart merge preserving fail/success counts & latest difficult state)
      for (const st of changes.cardStats ?? []) {
        if (this.applyCardStat(st, nowServer)) {
          applied.cardStats++;
        }
      }

      // 5. Study history sessions
      for (const sess of changes.sessions ?? []) {
        if (this.applySession(sess, nowServer)) {
          applied.sessions++;
        }
      }

      // 6. Spanish FSRS vocab items
      for (const vocab of changes.spanishVocab ?? []) {
        if (this.applySpanishVocab(vocab, nowServer)) {
          applied.spanishVocab++;
        }
      }

      // 7. Daily study scope
      if (changes.dailyStudyScope) {
        if (this.applyDailyStudyScope(changes.dailyStudyScope, nowServer)) {
          applied.dailyStudyScope++;
        }
      }

      // Track device activity and prune ancient tombstones (> 180 days)
      this.db.recordDeviceSync(req.clientId, req.deviceName, nowServer);
      this.db.pruneOldTombstones(nowServer - 180 * 24 * 60 * 60 * 1000);

      return nowServer;
    });

    // Pull outgoing changes modified on server after client's lastSyncAt
    // Note: on initial sync (lastSyncAt === 0), return the full snapshot
    const outSets = (
      this.db.sqlite
        .prepare('SELECT * FROM study_sets WHERE serverModifiedAt > ? ORDER BY updatedAt DESC')
        .all(lastSyncAt) as Record<string, unknown>[]
    ).map((r) => this.db.mapSet(r));

    const outCards = (
      this.db.sqlite
        .prepare('SELECT * FROM cards WHERE serverModifiedAt > ? ORDER BY setId, position ASC')
        .all(lastSyncAt) as Record<string, unknown>[]
    ).map((r) => this.db.mapCard(r));

    const outCardStats = (
      this.db.sqlite
        .prepare('SELECT * FROM card_stats WHERE serverModifiedAt > ?')
        .all(lastSyncAt) as Record<string, unknown>[]
    ).map((r) => this.db.mapCardStat(r));

    const outSessions = (
      this.db.sqlite
        .prepare('SELECT * FROM study_history WHERE serverModifiedAt > ? ORDER BY timestamp DESC')
        .all(lastSyncAt) as Record<string, unknown>[]
    ).map((r) => this.db.mapSession(r));

    const outSpanishVocab = (
      this.db.sqlite
        .prepare('SELECT * FROM spanish_vocab WHERE serverModifiedAt > ? ORDER BY frequencyRank ASC')
        .all(lastSyncAt) as Record<string, unknown>[]
    ).map((r) => this.db.mapSpanishVocab(r));

    const outTombstones: TombstoneDTO[] =
      lastSyncAt > 0
        ? (
            this.db.sqlite
              .prepare(
                'SELECT entityType, entityId, deletedAt FROM sync_tombstones WHERE serverModifiedAt > ?',
              )
              .all(lastSyncAt) as Record<string, unknown>[]
          ).map((r) => ({
            entityType: String(r.entityType) as TombstoneEntityType,
            entityId: String(r.entityId),
            deletedAt: Number(r.deletedAt),
          }))
        : [];

    const scopeRow = this.db.getKv('daily_study_scope');
    const outScope =
      scopeRow && scopeRow.serverModifiedAt > lastSyncAt ? this.db.getDailyStudyScope() : null;

    const totalApplied =
      applied.sets +
      applied.cards +
      applied.cardStats +
      applied.sessions +
      applied.spanishVocab +
      applied.dailyStudyScope +
      applied.tombstones;

    if (totalApplied > 0) {
      this.hub.broadcastSync(req.clientId || '', serverTime);
    }

    return {
      serverTime,
      changes: {
        sets: outSets,
        cards: outCards,
        cardStats: outCardStats,
        sessions: outSessions,
        spanishVocab: outSpanishVocab,
        dailyStudyScope: outScope,
        tombstones: outTombstones,
      },
      stats: {
        applied,
        returned: {
          sets: outSets.length,
          cards: outCards.length,
          cardStats: outCardStats.length,
          sessions: outSessions.length,
          spanishVocab: outSpanishVocab.length,
          dailyStudyScope: outScope ? 1 : 0,
          tombstones: outTombstones.length,
        },
      },
    };
  }

  private applyTombstone(t: TombstoneDTO, serverTime: number): boolean {
    if (!t.entityId || !t.entityType) return false;
    const validTypes: TombstoneEntityType[] = [
      'study_set',
      'card',
      'study_session',
      'spanish_vocab',
    ];
    if (!validTypes.includes(t.entityType)) return false;

    const deletedAt = Number(t.deletedAt) || Date.now();
    const existingTomb = this.db.getTombstone(t.entityType, t.entityId);
    if (existingTomb && existingTomb.deletedAt >= deletedAt) {
      return false;
    }

    let changed = false;
    switch (t.entityType) {
      case 'study_set': {
        const row = this.db.sqlite
          .prepare('SELECT updatedAt FROM study_sets WHERE id = ?')
          .get(t.entityId) as { updatedAt: number } | undefined;
        if (!row || deletedAt >= row.updatedAt) {
          this.db.sqlite.prepare('DELETE FROM study_sets WHERE id = ?').run(t.entityId);
          this.db.upsertTombstone('study_set', t.entityId, deletedAt, serverTime);
          changed = true;
        }
        break;
      }
      case 'card': {
        const row = this.db.sqlite
          .prepare('SELECT updatedAt FROM cards WHERE id = ?')
          .get(t.entityId) as { updatedAt: number } | undefined;
        if (!row || deletedAt >= row.updatedAt) {
          this.db.sqlite.prepare('DELETE FROM cards WHERE id = ?').run(t.entityId);
          this.db.upsertTombstone('card', t.entityId, deletedAt, serverTime);
          changed = true;
        }
        break;
      }
      case 'study_session': {
        const row = this.db.sqlite
          .prepare('SELECT updatedAt FROM study_history WHERE id = ?')
          .get(t.entityId) as { updatedAt: number } | undefined;
        if (!row || deletedAt >= row.updatedAt) {
          this.db.sqlite.prepare('DELETE FROM study_history WHERE id = ?').run(t.entityId);
          this.db.upsertTombstone('study_session', t.entityId, deletedAt, serverTime);
          changed = true;
        }
        break;
      }
      case 'spanish_vocab': {
        const row = this.db.sqlite
          .prepare('SELECT updatedAt FROM spanish_vocab WHERE id = ?')
          .get(t.entityId) as { updatedAt: number } | undefined;
        if (!row || deletedAt >= row.updatedAt) {
          this.db.sqlite.prepare('DELETE FROM spanish_vocab WHERE id = ?').run(t.entityId);
          this.db.upsertTombstone('spanish_vocab', t.entityId, deletedAt, serverTime);
          changed = true;
        }
        break;
      }
    }
    return changed;
  }

  private applySet(s: StudySetDTO, serverTime: number): boolean {
    if (!s.id) return false;
    const tomb = this.db.getTombstone('study_set', s.id);
    if (tomb && tomb.deletedAt >= s.updatedAt) return false;

    const existing = this.db.sqlite
      .prepare('SELECT * FROM study_sets WHERE id = ?')
      .get(s.id) as Record<string, unknown> | undefined;

    if (!existing) {
      if (tomb) this.db.clearTombstone('study_set', s.id);
      this.db.sqlite
        .prepare(`
          INSERT INTO study_sets (
            id, title, description, languageAName, languageBName,
            createdAt, updatedAt, bestMatchMillis, serverModifiedAt
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        `)
        .run(
          s.id,
          s.title,
          s.description ?? '',
          s.languageAName || 'Language A',
          s.languageBName || 'Language B',
          s.createdAt || s.updatedAt || Date.now(),
          s.updatedAt || Date.now(),
          s.bestMatchMillis ?? 0,
          serverTime,
        );
      return true;
    }

    const cur = this.db.mapSet(existing);
    const mergedBest = mergeBestMatch(cur.bestMatchMillis, s.bestMatchMillis ?? 0);
    if (s.updatedAt > cur.updatedAt) {
      this.db.sqlite
        .prepare(`
          UPDATE study_sets
          SET title = ?, description = ?, languageAName = ?, languageBName = ?,
              updatedAt = ?, bestMatchMillis = ?, serverModifiedAt = ?
          WHERE id = ?
        `)
        .run(
          s.title,
          s.description ?? '',
          s.languageAName || 'Language A',
          s.languageBName || 'Language B',
          s.updatedAt,
          mergedBest,
          serverTime,
          s.id,
        );
      return true;
    }

    if (mergedBest !== cur.bestMatchMillis) {
      this.db.sqlite
        .prepare('UPDATE study_sets SET bestMatchMillis = ?, serverModifiedAt = ? WHERE id = ?')
        .run(mergedBest, serverTime, s.id);
      return true;
    }
    return false;
  }

  private applyCard(c: CardDTO, serverTime: number): boolean {
    if (!c.id || !c.setId) return false;
    const setTomb = this.db.getTombstone('study_set', c.setId);
    if (setTomb && setTomb.deletedAt >= c.updatedAt) return false;
    const cardTomb = this.db.getTombstone('card', c.id);
    if (cardTomb && cardTomb.deletedAt >= c.updatedAt) return false;

    const parentExists = this.db.sqlite
      .prepare('SELECT 1 FROM study_sets WHERE id = ?')
      .get(c.setId);
    if (!parentExists) return false;

    const existing = this.db.sqlite
      .prepare('SELECT * FROM cards WHERE id = ?')
      .get(c.id) as Record<string, unknown> | undefined;

    if (!existing) {
      if (cardTomb) this.db.clearTombstone('card', c.id);
      this.db.sqlite
        .prepare(`
          INSERT INTO cards (
            id, setId, languageA, languageB, notes, position, starred, updatedAt, serverModifiedAt
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        `)
        .run(
          c.id,
          c.setId,
          c.languageA,
          c.languageB,
          c.notes ?? '',
          c.position ?? 0,
          c.starred ? 1 : 0,
          c.updatedAt || Date.now(),
          serverTime,
        );
      return true;
    }

    const cur = this.db.mapCard(existing);
    if (c.updatedAt > cur.updatedAt) {
      this.db.sqlite
        .prepare(`
          UPDATE cards
          SET setId = ?, languageA = ?, languageB = ?, notes = ?,
              position = ?, starred = ?, updatedAt = ?, serverModifiedAt = ?
          WHERE id = ?
        `)
        .run(
          c.setId,
          c.languageA,
          c.languageB,
          c.notes ?? '',
          c.position ?? 0,
          c.starred ? 1 : 0,
          c.updatedAt,
          serverTime,
          c.id,
        );
      return true;
    }
    return false;
  }

  private applyCardStat(st: CardStatDTO, serverTime: number): boolean {
    if (!st.cardId || !st.setId) return false;
    const cardExists = this.db.sqlite
      .prepare('SELECT 1 FROM cards WHERE id = ?')
      .get(st.cardId);
    if (!cardExists) return false;

    const existing = this.db.sqlite
      .prepare('SELECT * FROM card_stats WHERE cardId = ?')
      .get(st.cardId) as Record<string, unknown> | undefined;

    if (!existing) {
      this.db.sqlite
        .prepare(`
          INSERT INTO card_stats (
            cardId, setId, failCount, successCount, consecutiveCorrect,
            isDifficult, lastFailedAt, lastStudiedAt, updatedAt, serverModifiedAt
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        `)
        .run(
          st.cardId,
          st.setId,
          st.failCount ?? 0,
          st.successCount ?? 0,
          st.consecutiveCorrect ?? 0,
          st.isDifficult ? 1 : 0,
          st.lastFailedAt ?? 0,
          st.lastStudiedAt ?? 0,
          st.updatedAt || st.lastStudiedAt || Date.now(),
          serverTime,
        );
      return true;
    }

    const cur = this.db.mapCardStat(existing);
    const incomingTime = Math.max(st.updatedAt ?? 0, st.lastStudiedAt ?? 0);
    const curTime = Math.max(cur.updatedAt, cur.lastStudiedAt);
    const failCount = Math.max(cur.failCount, st.failCount ?? 0);
    const successCount = Math.max(cur.successCount, st.successCount ?? 0);
    const lastFailedAt = Math.max(cur.lastFailedAt, st.lastFailedAt ?? 0);
    const lastStudiedAt = Math.max(cur.lastStudiedAt, st.lastStudiedAt ?? 0);

    const incomingNewer = incomingTime > curTime;
    const isDifficult = incomingNewer ? Boolean(st.isDifficult) : cur.isDifficult;
    const consecutiveCorrect = incomingNewer ? st.consecutiveCorrect : cur.consecutiveCorrect;
    const nextUpdatedAt = Math.max(cur.updatedAt, st.updatedAt ?? lastStudiedAt);

    const changed =
      failCount !== cur.failCount ||
      successCount !== cur.successCount ||
      lastFailedAt !== cur.lastFailedAt ||
      lastStudiedAt !== cur.lastStudiedAt ||
      isDifficult !== cur.isDifficult ||
      consecutiveCorrect !== cur.consecutiveCorrect ||
      nextUpdatedAt !== cur.updatedAt;

    if (!changed) return false;

    this.db.sqlite
      .prepare(`
        UPDATE card_stats
        SET setId = ?, failCount = ?, successCount = ?, consecutiveCorrect = ?,
            isDifficult = ?, lastFailedAt = ?, lastStudiedAt = ?, updatedAt = ?, serverModifiedAt = ?
        WHERE cardId = ?
      `)
      .run(
        st.setId,
        failCount,
        successCount,
        consecutiveCorrect,
        isDifficult ? 1 : 0,
        lastFailedAt,
        lastStudiedAt,
        nextUpdatedAt,
        serverTime,
        st.cardId,
      );
    return true;
  }

  private applySession(sess: StudySessionDTO, serverTime: number): boolean {
    if (!sess.id) return false;
    const tomb = this.db.getTombstone('study_session', sess.id);
    if (tomb && tomb.deletedAt >= (sess.updatedAt || sess.timestamp)) return false;

    const existing = this.db.sqlite
      .prepare('SELECT * FROM study_history WHERE id = ?')
      .get(sess.id) as Record<string, unknown> | undefined;

    const updatedAt = sess.updatedAt || sess.timestamp || Date.now();
    if (!existing) {
      if (tomb) this.db.clearTombstone('study_session', sess.id);
      this.db.sqlite
        .prepare(`
          INSERT INTO study_history (
            id, setId, setTitle, mode, correctCount, totalCount, scorePercent,
            timestamp, durationSeconds, updatedAt, serverModifiedAt
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        `)
        .run(
          sess.id,
          sess.setId,
          sess.setTitle,
          sess.mode,
          sess.correctCount,
          sess.totalCount,
          sess.scorePercent,
          sess.timestamp,
          sess.durationSeconds ?? 0,
          updatedAt,
          serverTime,
        );
      return true;
    }

    const cur = this.db.mapSession(existing);
    if (updatedAt > cur.updatedAt) {
      this.db.sqlite
        .prepare(`
          UPDATE study_history
          SET setTitle = ?, correctCount = ?, totalCount = ?, scorePercent = ?,
              durationSeconds = ?, updatedAt = ?, serverModifiedAt = ?
          WHERE id = ?
        `)
        .run(
          sess.setTitle,
          sess.correctCount,
          sess.totalCount,
          sess.scorePercent,
          sess.durationSeconds ?? 0,
          updatedAt,
          serverTime,
          sess.id,
        );
      return true;
    }
    return false;
  }

  private applySpanishVocab(v: SpanishVocabDTO, serverTime: number): boolean {
    if (!v.id) return false;
    const tomb = this.db.getTombstone('spanish_vocab', v.id);
    if (tomb && tomb.deletedAt >= (v.updatedAt ?? 0)) return false;

    const existing = this.db.sqlite
      .prepare('SELECT * FROM spanish_vocab WHERE id = ?')
      .get(v.id) as Record<string, unknown> | undefined;

    if (!existing) {
      if (tomb) this.db.clearTombstone('spanish_vocab', v.id);
      this.db.sqlite
        .prepare(`
          INSERT INTO spanish_vocab (
            id, pos, article, lemma, genderRuleHint, germanTranslation, englishTranslation,
            isCognate, frequencyRank, exampleSpanish, exampleClozeTarget, exampleGerman,
            exampleWordGlossesJson, srsAlgorithm, stability, difficulty, dueDate, reps, lapses,
            sourceSetId, sourceSetTitle, contextNotes, updatedAt, serverModifiedAt
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        `)
        .run(
          v.id,
          v.pos,
          v.article,
          v.lemma,
          v.genderRuleHint,
          v.germanTranslation,
          v.englishTranslation,
          v.isCognate ? 1 : 0,
          v.frequencyRank,
          v.exampleSpanish,
          v.exampleClozeTarget,
          v.exampleGerman,
          v.exampleWordGlossesJson || '[]',
          v.srsAlgorithm || 'fsrs',
          v.stability ?? 0,
          v.difficulty ?? 5,
          v.dueDate,
          v.reps ?? 0,
          v.lapses ?? 0,
          v.sourceSetId,
          v.sourceSetTitle,
          v.contextNotes,
          v.updatedAt ?? 0,
          serverTime,
        );
      return true;
    }

    const cur = this.db.mapSpanishVocab(existing);
    const incomingStudied = (v.reps ?? 0) > 0 || (v.lapses ?? 0) > 0 || (v.stability ?? 0) > 0;
    const curStudied = cur.reps > 0 || cur.lapses > 0 || cur.stability > 0;

    // Never let an unstudied auto-seed row overwrite real studied FSRS progress
    if (!incomingStudied && curStudied && (v.updatedAt ?? 0) <= cur.updatedAt) {
      return false;
    }

    const shouldApply =
      (v.updatedAt ?? 0) > cur.updatedAt ||
      ((v.updatedAt ?? 0) === cur.updatedAt &&
        v.reps + v.lapses > cur.reps + cur.lapses);

    if (!shouldApply) return false;

    this.db.sqlite
      .prepare(`
        UPDATE spanish_vocab
        SET pos = ?, article = ?, lemma = ?, genderRuleHint = ?, germanTranslation = ?,
            englishTranslation = ?, isCognate = ?, frequencyRank = ?, exampleSpanish = ?,
            exampleClozeTarget = ?, exampleGerman = ?, exampleWordGlossesJson = ?,
            srsAlgorithm = ?, stability = ?, difficulty = ?, dueDate = ?, reps = ?, lapses = ?,
            sourceSetId = ?, sourceSetTitle = ?, contextNotes = ?, updatedAt = ?, serverModifiedAt = ?
        WHERE id = ?
      `)
      .run(
        v.pos,
        v.article,
        v.lemma,
        v.genderRuleHint,
        v.germanTranslation,
        v.englishTranslation,
        v.isCognate ? 1 : 0,
        v.frequencyRank,
        v.exampleSpanish,
        v.exampleClozeTarget,
        v.exampleGerman,
        v.exampleWordGlossesJson || '[]',
        v.srsAlgorithm || 'fsrs',
        v.stability ?? 0,
        v.difficulty ?? 5,
        v.dueDate,
        v.reps ?? 0,
        v.lapses ?? 0,
        v.sourceSetId,
        v.sourceSetTitle,
        v.contextNotes,
        v.updatedAt ?? Date.now(),
        serverTime,
        v.id,
      );
    return true;
  }

  private applyDailyStudyScope(scope: DailyStudyScopeDTO, serverTime: number): boolean {
    const existing = this.db.getDailyStudyScope();
    if (!existing || scope.updatedAt > existing.updatedAt) {
      this.db.setDailyStudyScope(scope, serverTime);
      return true;
    }
    return false;
  }
}

export function mergeBestMatch(a: number, b: number): number {
  if (a > 0 && b > 0) return Math.min(a, b);
  return Math.max(a, b);
}
