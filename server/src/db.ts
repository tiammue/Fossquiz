import fs from 'node:fs';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { defaultSpanishSeedItems } from './spanishSeedData.js';
import type {
  BackupSnapshotDTO,
  CardDTO,
  CardStatDTO,
  DailyStudyScopeDTO,
  ServerStatsDTO,
  SpanishVocabDTO,
  StudySessionDTO,
  StudySetDTO,
  SyncDeviceDTO,
  TombstoneDTO,
  TombstoneEntityType,
} from './types.js';

export class FossquizDb {
  public readonly sqlite: DatabaseSync;
  public readonly dbPath: string;
  private lastServerTime = 0;

  constructor(dbPath: string) {
    this.dbPath = dbPath;
    if (dbPath !== ':memory:') {
      fs.mkdirSync(path.dirname(dbPath), { recursive: true });
    }
    this.sqlite = new DatabaseSync(dbPath);
    if (dbPath !== ':memory:') {
      this.sqlite.exec('PRAGMA journal_mode = WAL;');
    }
    this.sqlite.exec('PRAGMA foreign_keys = ON;');
    this.sqlite.exec('PRAGMA busy_timeout = 5000;');
    this.migrate();
    this.ensureSpanishStarterSeeded();
  }

  /** Monotonic server timestamp in milliseconds so sync cursors never miss concurrent writes. */
  public nextServerTime(): number {
    const now = Date.now();
    this.lastServerTime = now > this.lastServerTime ? now : this.lastServerTime + 1;
    return this.lastServerTime;
  }

  public transaction<T>(fn: () => T): T {
    this.sqlite.exec('BEGIN IMMEDIATE');
    try {
      const result = fn();
      this.sqlite.exec('COMMIT');
      return result;
    } catch (err) {
      try {
        this.sqlite.exec('ROLLBACK');
      } catch {
        // ignore rollback failure
      }
      throw err;
    }
  }

  public close(): void {
    this.sqlite.close();
  }

  private migrate(): void {
    this.sqlite.exec(`
      CREATE TABLE IF NOT EXISTS study_sets (
        id TEXT NOT NULL PRIMARY KEY,
        title TEXT NOT NULL,
        description TEXT NOT NULL DEFAULT '',
        languageAName TEXT NOT NULL DEFAULT 'Language A',
        languageBName TEXT NOT NULL DEFAULT 'Language B',
        createdAt INTEGER NOT NULL,
        updatedAt INTEGER NOT NULL,
        bestMatchMillis INTEGER NOT NULL DEFAULT 0,
        serverModifiedAt INTEGER NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_study_sets_server_mod ON study_sets(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS cards (
        id TEXT NOT NULL PRIMARY KEY,
        setId TEXT NOT NULL,
        languageA TEXT NOT NULL,
        languageB TEXT NOT NULL,
        notes TEXT NOT NULL DEFAULT '',
        position INTEGER NOT NULL,
        starred INTEGER NOT NULL DEFAULT 0,
        updatedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL,
        FOREIGN KEY(setId) REFERENCES study_sets(id) ON DELETE CASCADE
      );
      CREATE INDEX IF NOT EXISTS idx_cards_setId ON cards(setId);
      CREATE INDEX IF NOT EXISTS idx_cards_server_mod ON cards(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS card_stats (
        cardId TEXT NOT NULL PRIMARY KEY,
        setId TEXT NOT NULL,
        failCount INTEGER NOT NULL DEFAULT 0,
        successCount INTEGER NOT NULL DEFAULT 0,
        consecutiveCorrect INTEGER NOT NULL DEFAULT 0,
        isDifficult INTEGER NOT NULL DEFAULT 0,
        lastFailedAt INTEGER NOT NULL DEFAULT 0,
        lastStudiedAt INTEGER NOT NULL DEFAULT 0,
        updatedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL,
        FOREIGN KEY(cardId) REFERENCES cards(id) ON DELETE CASCADE
      );
      CREATE INDEX IF NOT EXISTS idx_card_stats_setId ON card_stats(setId);
      CREATE INDEX IF NOT EXISTS idx_card_stats_isDifficult ON card_stats(isDifficult);
      CREATE INDEX IF NOT EXISTS idx_card_stats_server_mod ON card_stats(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS study_history (
        id TEXT NOT NULL PRIMARY KEY,
        setId TEXT NOT NULL,
        setTitle TEXT NOT NULL,
        mode TEXT NOT NULL,
        correctCount INTEGER NOT NULL,
        totalCount INTEGER NOT NULL,
        scorePercent INTEGER NOT NULL,
        timestamp INTEGER NOT NULL,
        durationSeconds INTEGER NOT NULL DEFAULT 0,
        updatedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_study_history_setId ON study_history(setId);
      CREATE INDEX IF NOT EXISTS idx_study_history_timestamp ON study_history(timestamp);
      CREATE INDEX IF NOT EXISTS idx_study_history_server_mod ON study_history(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS spanish_vocab (
        id TEXT NOT NULL PRIMARY KEY,
        pos TEXT NOT NULL,
        article TEXT,
        lemma TEXT NOT NULL,
        genderRuleHint TEXT,
        germanTranslation TEXT NOT NULL,
        englishTranslation TEXT,
        isCognate INTEGER NOT NULL DEFAULT 0,
        frequencyRank INTEGER NOT NULL,
        exampleSpanish TEXT NOT NULL,
        exampleClozeTarget TEXT NOT NULL,
        exampleGerman TEXT NOT NULL,
        exampleWordGlossesJson TEXT NOT NULL DEFAULT '[]',
        srsAlgorithm TEXT NOT NULL DEFAULT 'fsrs',
        stability REAL NOT NULL DEFAULT 0,
        difficulty REAL NOT NULL DEFAULT 5,
        dueDate TEXT NOT NULL,
        reps INTEGER NOT NULL DEFAULT 0,
        lapses INTEGER NOT NULL DEFAULT 0,
        sourceSetId TEXT,
        sourceSetTitle TEXT,
        contextNotes TEXT,
        updatedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_spanish_vocab_rank ON spanish_vocab(frequencyRank);
      CREATE INDEX IF NOT EXISTS idx_spanish_vocab_due ON spanish_vocab(dueDate);
      CREATE INDEX IF NOT EXISTS idx_spanish_vocab_server_mod ON spanish_vocab(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS sync_tombstones (
        entityType TEXT NOT NULL,
        entityId TEXT NOT NULL,
        deletedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL,
        PRIMARY KEY(entityType, entityId)
      );
      CREATE INDEX IF NOT EXISTS idx_tombstones_server_mod ON sync_tombstones(serverModifiedAt);

      CREATE TABLE IF NOT EXISTS kv_settings (
        key TEXT NOT NULL PRIMARY KEY,
        value TEXT NOT NULL,
        updatedAt INTEGER NOT NULL,
        serverModifiedAt INTEGER NOT NULL
      );

      CREATE TABLE IF NOT EXISTS sync_devices (
        clientId TEXT NOT NULL PRIMARY KEY,
        deviceName TEXT NOT NULL,
        platform TEXT NOT NULL,
        lastSyncAt INTEGER NOT NULL,
        syncCount INTEGER NOT NULL DEFAULT 1
      );
    `);
  }

  public ensureSpanishStarterSeeded(): void {
    const row = this.sqlite
      .prepare('SELECT COUNT(*) as cnt FROM spanish_vocab WHERE sourceSetId IS NULL')
      .get() as { cnt: number };
    if (row.cnt > 0) return;

    const seeds = defaultSpanishSeedItems();
    const stmt = this.sqlite.prepare(`
      INSERT OR IGNORE INTO spanish_vocab (
        id, pos, article, lemma, genderRuleHint, germanTranslation, englishTranslation,
        isCognate, frequencyRank, exampleSpanish, exampleClozeTarget, exampleGerman,
        exampleWordGlossesJson, srsAlgorithm, stability, difficulty, dueDate, reps, lapses,
        sourceSetId, sourceSetTitle, contextNotes, updatedAt, serverModifiedAt
      ) VALUES (
        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
      )
    `);
    this.transaction(() => {
      for (const s of seeds) {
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
          0,
          1,
        );
      }
    });
  }

  // ---- KV settings ----
  public getKv(key: string): { value: string; updatedAt: number; serverModifiedAt: number } | null {
    const row = this.sqlite
      .prepare('SELECT value, updatedAt, serverModifiedAt FROM kv_settings WHERE key = ?')
      .get(key) as { value: string; updatedAt: number; serverModifiedAt: number } | undefined;
    return row ?? null;
  }

  public setKv(key: string, value: string, updatedAt: number, serverModifiedAt = this.nextServerTime()): void {
    this.sqlite
      .prepare(`
        INSERT INTO kv_settings (key, value, updatedAt, serverModifiedAt)
        VALUES (?, ?, ?, ?)
        ON CONFLICT(key) DO UPDATE SET
          value = excluded.value,
          updatedAt = excluded.updatedAt,
          serverModifiedAt = excluded.serverModifiedAt
      `)
      .run(key, value, updatedAt, serverModifiedAt);
  }

  public getDailyStudyScope(): DailyStudyScopeDTO | null {
    const row = this.getKv('daily_study_scope');
    if (!row) return null;
    try {
      const parsed = JSON.parse(row.value) as Partial<DailyStudyScopeDTO>;
      return {
        mode: parsed.mode === 'custom_units' ? 'custom_units' : 'up_to_unit',
        studiedUpToSetId: parsed.studiedUpToSetId ?? null,
        selectedSetIds: Array.isArray(parsed.selectedSetIds) ? parsed.selectedSetIds : [],
        includeStarterDeck: parsed.includeStarterDeck ?? true,
        updatedAt: row.updatedAt,
      };
    } catch {
      return null;
    }
  }

  public setDailyStudyScope(scope: DailyStudyScopeDTO, serverModifiedAt = this.nextServerTime()): void {
    this.setKv(
      'daily_study_scope',
      JSON.stringify({
        mode: scope.mode,
        studiedUpToSetId: scope.studiedUpToSetId,
        selectedSetIds: scope.selectedSetIds,
        includeStarterDeck: scope.includeStarterDeck,
      }),
      scope.updatedAt,
      serverModifiedAt,
    );
  }

  // ---- Tombstones ----
  public getTombstone(entityType: TombstoneEntityType, entityId: string): TombstoneDTO | null {
    const row = this.sqlite
      .prepare('SELECT entityType, entityId, deletedAt FROM sync_tombstones WHERE entityType = ? AND entityId = ?')
      .get(entityType, entityId) as Record<string, unknown> | undefined;
    if (!row) return null;
    return {
      entityType: String(row.entityType) as TombstoneEntityType,
      entityId: String(row.entityId),
      deletedAt: Number(row.deletedAt),
    };
  }

  public upsertTombstone(
    entityType: TombstoneEntityType,
    entityId: string,
    deletedAt: number,
    serverModifiedAt = this.nextServerTime(),
  ): void {
    this.sqlite
      .prepare(`
        INSERT INTO sync_tombstones (entityType, entityId, deletedAt, serverModifiedAt)
        VALUES (?, ?, ?, ?)
        ON CONFLICT(entityType, entityId) DO UPDATE SET
          deletedAt = MAX(sync_tombstones.deletedAt, excluded.deletedAt),
          serverModifiedAt = excluded.serverModifiedAt
      `)
      .run(entityType, entityId, deletedAt, serverModifiedAt);
  }

  public clearTombstone(entityType: TombstoneEntityType, entityId: string): void {
    this.sqlite
      .prepare('DELETE FROM sync_tombstones WHERE entityType = ? AND entityId = ?')
      .run(entityType, entityId);
  }

  public pruneOldTombstones(olderThanMs: number): number {
    const res = this.sqlite
      .prepare('DELETE FROM sync_tombstones WHERE serverModifiedAt < ?')
      .run(olderThanMs);
    return Number(res.changes ?? 0);
  }

  // ---- Device tracking & stats & backups ----
  public recordDeviceSync(clientId: string, deviceName?: string, now = Date.now()): void {
    if (!clientId || clientId === 'unknown') return;
    const lower = clientId.toLowerCase();
    const platform: SyncDeviceDTO['platform'] = lower.startsWith('android')
      ? 'android'
      : lower.startsWith('pwa')
        ? 'pwa'
        : 'other';
    const cleanName =
      deviceName?.trim() ||
      (platform === 'android' ? 'Android Device' : platform === 'pwa' ? 'Web Browser (PWA)' : clientId);

    this.sqlite
      .prepare(`
        INSERT INTO sync_devices (clientId, deviceName, platform, lastSyncAt, syncCount)
        VALUES (?, ?, ?, ?, 1)
        ON CONFLICT(clientId) DO UPDATE SET
          deviceName = excluded.deviceName,
          platform = excluded.platform,
          lastSyncAt = excluded.lastSyncAt,
          syncCount = sync_devices.syncCount + 1
      `)
      .run(clientId, cleanName, platform, now);
  }

  public listSyncDevices(): SyncDeviceDTO[] {
    return (
      this.sqlite
        .prepare('SELECT clientId, deviceName, platform, lastSyncAt, syncCount FROM sync_devices ORDER BY lastSyncAt DESC')
        .all() as Record<string, unknown>[]
    ).map((r) => ({
      clientId: String(r.clientId),
      deviceName: String(r.deviceName),
      platform: (r.platform === 'android' || r.platform === 'pwa' ? r.platform : 'other') as SyncDeviceDTO['platform'],
      lastSyncAt: Number(r.lastSyncAt),
      syncCount: Number(r.syncCount),
    }));
  }

  public removeSyncDevice(clientId: string): void {
    this.sqlite.prepare('DELETE FROM sync_devices WHERE clientId = ?').run(clientId);
  }

  public getServerStats(): ServerStatsDTO {
    const countOf = (sql: string) => Number((this.sqlite.prepare(sql).get() as { cnt: number }).cnt);
    let dbSizeBytes = 0;
    if (this.dbPath !== ':memory:' && fs.existsSync(this.dbPath)) {
      try {
        dbSizeBytes = fs.statSync(this.dbPath).size;
      } catch {
        dbSizeBytes = 0;
      }
    }
    return {
      setsCount: countOf('SELECT COUNT(*) as cnt FROM study_sets'),
      cardsCount: countOf('SELECT COUNT(*) as cnt FROM cards'),
      difficultCount: countOf('SELECT COUNT(*) as cnt FROM card_stats WHERE isDifficult = 1'),
      sessionsCount: countOf('SELECT COUNT(*) as cnt FROM study_history'),
      spanishVocabCount: countOf('SELECT COUNT(*) as cnt FROM spanish_vocab'),
      tombstonesCount: countOf('SELECT COUNT(*) as cnt FROM sync_tombstones'),
      devicesCount: countOf('SELECT COUNT(*) as cnt FROM sync_devices'),
      dbSizeBytes,
    };
  }

  public exportFullBackup(): BackupSnapshotDTO {
    const sets = (
      this.sqlite.prepare('SELECT * FROM study_sets ORDER BY updatedAt DESC').all() as Record<string, unknown>[]
    ).map((r) => this.mapSet(r));
    const cards = (
      this.sqlite.prepare('SELECT * FROM cards ORDER BY setId, position ASC').all() as Record<string, unknown>[]
    ).map((r) => this.mapCard(r));
    const cardStats = (
      this.sqlite.prepare('SELECT * FROM card_stats').all() as Record<string, unknown>[]
    ).map((r) => this.mapCardStat(r));
    const sessions = (
      this.sqlite.prepare('SELECT * FROM study_history ORDER BY timestamp DESC').all() as Record<string, unknown>[]
    ).map((r) => this.mapSession(r));
    const spanishVocab = (
      this.sqlite.prepare('SELECT * FROM spanish_vocab ORDER BY frequencyRank ASC').all() as Record<string, unknown>[]
    ).map((r) => this.mapSpanishVocab(r));
    const tombstones: TombstoneDTO[] = (
      this.sqlite.prepare('SELECT entityType, entityId, deletedAt FROM sync_tombstones').all() as Record<string, unknown>[]
    ).map((r) => ({
      entityType: String(r.entityType) as TombstoneEntityType,
      entityId: String(r.entityId),
      deletedAt: Number(r.deletedAt),
    }));

    return {
      format: 'fossquiz-backup-v1',
      exportedAt: Date.now(),
      changes: {
        sets,
        cards,
        cardStats,
        sessions,
        spanishVocab,
        dailyStudyScope: this.getDailyStudyScope(),
        tombstones,
      },
    };
  }

  // ---- Row mappers ----
  public mapSet(row: Record<string, unknown>): StudySetDTO {
    return {
      id: String(row.id),
      title: String(row.title),
      description: String(row.description ?? ''),
      languageAName: String(row.languageAName || 'Language A'),
      languageBName: String(row.languageBName || 'Language B'),
      createdAt: Number(row.createdAt),
      updatedAt: Number(row.updatedAt),
      bestMatchMillis: Number(row.bestMatchMillis ?? 0),
    };
  }

  public mapCard(row: Record<string, unknown>): CardDTO {
    return {
      id: String(row.id),
      setId: String(row.setId),
      languageA: String(row.languageA),
      languageB: String(row.languageB),
      notes: String(row.notes ?? ''),
      position: Number(row.position),
      starred: Boolean(row.starred),
      updatedAt: Number(row.updatedAt),
    };
  }

  public mapCardStat(row: Record<string, unknown>): CardStatDTO {
    return {
      cardId: String(row.cardId),
      setId: String(row.setId),
      failCount: Number(row.failCount ?? 0),
      successCount: Number(row.successCount ?? 0),
      consecutiveCorrect: Number(row.consecutiveCorrect ?? 0),
      isDifficult: Boolean(row.isDifficult),
      lastFailedAt: Number(row.lastFailedAt ?? 0),
      lastStudiedAt: Number(row.lastStudiedAt ?? 0),
      updatedAt: Number(row.updatedAt),
    };
  }

  public mapSession(row: Record<string, unknown>): StudySessionDTO {
    return {
      id: String(row.id),
      setId: String(row.setId),
      setTitle: String(row.setTitle),
      mode: String(row.mode),
      correctCount: Number(row.correctCount ?? 0),
      totalCount: Number(row.totalCount ?? 0),
      scorePercent: Number(row.scorePercent ?? 0),
      timestamp: Number(row.timestamp),
      durationSeconds: Number(row.durationSeconds ?? 0),
      updatedAt: Number(row.updatedAt),
    };
  }

  public mapSpanishVocab(row: Record<string, unknown>): SpanishVocabDTO {
    return {
      id: String(row.id),
      pos: String(row.pos),
      article: row.article === null || row.article === undefined ? null : String(row.article),
      lemma: String(row.lemma),
      genderRuleHint: row.genderRuleHint == null ? null : String(row.genderRuleHint),
      germanTranslation: String(row.germanTranslation),
      englishTranslation: row.englishTranslation == null ? null : String(row.englishTranslation),
      isCognate: Boolean(row.isCognate),
      frequencyRank: Number(row.frequencyRank),
      exampleSpanish: String(row.exampleSpanish ?? ''),
      exampleClozeTarget: String(row.exampleClozeTarget ?? ''),
      exampleGerman: String(row.exampleGerman ?? ''),
      exampleWordGlossesJson: String(row.exampleWordGlossesJson ?? '[]'),
      srsAlgorithm: String(row.srsAlgorithm || 'fsrs'),
      stability: Number(row.stability ?? 0),
      difficulty: Number(row.difficulty ?? 5),
      dueDate: String(row.dueDate),
      reps: Number(row.reps ?? 0),
      lapses: Number(row.lapses ?? 0),
      sourceSetId: row.sourceSetId == null ? null : String(row.sourceSetId),
      sourceSetTitle: row.sourceSetTitle == null ? null : String(row.sourceSetTitle),
      contextNotes: row.contextNotes == null ? null : String(row.contextNotes),
      updatedAt: Number(row.updatedAt ?? 0),
    };
  }

  public getAllSetsWithCards(): Array<StudySetDTO & { cards: CardDTO[]; cardCount: number }> {
    const sets = (this.sqlite.prepare('SELECT * FROM study_sets ORDER BY updatedAt DESC').all() as Record<string, unknown>[]).map((r) =>
      this.mapSet(r),
    );
    const cards = (
      this.sqlite.prepare('SELECT * FROM cards ORDER BY setId, position ASC').all() as Record<string, unknown>[]
    ).map((r) => this.mapCard(r));
    const bySet = new Map<string, CardDTO[]>();
    for (const c of cards) {
      const list = bySet.get(c.setId) ?? [];
      list.push(c);
      bySet.set(c.setId, list);
    }
    return sets.map((s) => {
      const setCards = bySet.get(s.id) ?? [];
      return { ...s, cards: setCards, cardCount: setCards.length };
    });
  }
}
