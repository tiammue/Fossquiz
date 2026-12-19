import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import { defaultSpanishSeedItems } from '../domain/spanish/seedData';
import type {
  Card,
  CardStat,
  DailyStudyScope,
  DifficultCardItem,
  LibrarySet,
  SpanishVocabRow,
  StudySession,
  StudySet,
  SyncChanges,
  Tombstone,
  TombstoneEntityType,
} from '../types';
import { recordCardResultPolicy, setManualDifficultPolicy } from '../domain/difficultWords';

interface FossquizIdbSchema extends DBSchema {
  study_sets: { key: string; value: StudySet };
  cards: { key: string; value: Card; indexes: { by_set: string } };
  card_stats: { key: string; value: CardStat; indexes: { by_set: string } };
  study_history: { key: string; value: StudySession; indexes: { by_set: string } };
  spanish_vocab: { key: string; value: SpanishVocabRow };
  sync_tombstones: { key: string; value: Tombstone & { key: string } };
  meta: { key: string; value: { key: string; value: unknown } };
}

const DB_NAME = 'fossquiz-offline-v1';
const DB_VERSION = 1;

function tombKey(entityType: TombstoneEntityType, entityId: string): string {
  return `${entityType}:${entityId}`;
}

function mergeBestMatch(a: number, b: number): number {
  if (a > 0 && b > 0) return Math.min(a, b);
  return Math.max(a, b);
}

type Listener = () => void;

class LocalDatabase {
  private dbPromise: Promise<IDBPDatabase<FossquizIdbSchema>> | null = null;
  private listeners = new Set<Listener>();
  private mutationListeners = new Set<Listener>();

  public subscribe(fn: Listener): () => void {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  public onLocalMutation(fn: Listener): () => void {
    this.mutationListeners.add(fn);
    return () => this.mutationListeners.delete(fn);
  }

  private emitChange(localMutation: boolean): void {
    for (const fn of this.listeners) fn();
    if (localMutation) {
      for (const fn of this.mutationListeners) fn();
    }
  }

  public async getDb(): Promise<IDBPDatabase<FossquizIdbSchema>> {
    if (!this.dbPromise) {
      this.dbPromise = openDB<FossquizIdbSchema>(DB_NAME, DB_VERSION, {
        upgrade(db) {
          if (!db.objectStoreNames.contains('study_sets')) {
            db.createObjectStore('study_sets', { keyPath: 'id' });
          }
          if (!db.objectStoreNames.contains('cards')) {
            const store = db.createObjectStore('cards', { keyPath: 'id' });
            store.createIndex('by_set', 'setId');
          }
          if (!db.objectStoreNames.contains('card_stats')) {
            const store = db.createObjectStore('card_stats', { keyPath: 'cardId' });
            store.createIndex('by_set', 'setId');
          }
          if (!db.objectStoreNames.contains('study_history')) {
            const store = db.createObjectStore('study_history', { keyPath: 'id' });
            store.createIndex('by_set', 'setId');
          }
          if (!db.objectStoreNames.contains('spanish_vocab')) {
            db.createObjectStore('spanish_vocab', { keyPath: 'id' });
          }
          if (!db.objectStoreNames.contains('sync_tombstones')) {
            db.createObjectStore('sync_tombstones', { keyPath: 'key' });
          }
          if (!db.objectStoreNames.contains('meta')) {
            db.createObjectStore('meta', { keyPath: 'key' });
          }
        },
      });
    }
    const db = await this.dbPromise;
    await this.ensureSpanishSeeded(db);
    return db;
  }

  private async ensureSpanishSeeded(db: IDBPDatabase<FossquizIdbSchema>): Promise<void> {
    const existing = await db.getAll('spanish_vocab');
    const hasStarter = existing.some((v) => !v.sourceSetId);
    if (hasStarter) return;
    const seeds = defaultSpanishSeedItems();
    const tx = db.transaction('spanish_vocab', 'readwrite');
    for (const item of seeds) {
      await tx.store.put(item);
    }
    await tx.done;
  }

  // ---- Meta ----
  public async getMeta<T>(key: string, fallback: T): Promise<T> {
    const db = await this.getDb();
    const row = await db.get('meta', key);
    return row ? (row.value as T) : fallback;
  }

  public async setMeta(key: string, value: unknown): Promise<void> {
    const db = await this.getDb();
    await db.put('meta', { key, value });
  }

  public async getDailyStudyScope(): Promise<DailyStudyScope> {
    return this.getMeta<DailyStudyScope>('daily_study_scope', {
      mode: 'up_to_unit',
      studiedUpToSetId: null,
      selectedSetIds: [],
      includeStarterDeck: true,
      updatedAt: 0,
    });
  }

  public async setDailyStudyScope(scope: Omit<DailyStudyScope, 'updatedAt'>): Promise<DailyStudyScope> {
    const next: DailyStudyScope = { ...scope, updatedAt: Date.now() };
    await this.setMeta('daily_study_scope', next);
    this.emitChange(true);
    return next;
  }

  // ---- Sets & Cards ----
  public async getLibrary(): Promise<LibrarySet[]> {
    const db = await this.getDb();
    const [sets, cards] = await Promise.all([db.getAll('study_sets'), db.getAll('cards')]);
    const bySet = new Map<string, Card[]>();
    for (const c of cards) {
      const arr = bySet.get(c.setId) ?? [];
      arr.push(c);
      bySet.set(c.setId, arr);
    }
    return sets
      .sort((a, b) => b.updatedAt - a.updatedAt)
      .map((set) => ({
        set,
        cards: (bySet.get(set.id) ?? []).sort((a, b) => a.position - b.position),
      }));
  }

  public async getSetWithCards(setId: string): Promise<LibrarySet | null> {
    const db = await this.getDb();
    const set = await db.get('study_sets', setId);
    if (!set) return null;
    const cards = (await db.getAllFromIndex('cards', 'by_set', setId)).sort(
      (a, b) => a.position - b.position,
    );
    return { set, cards };
  }

  public async saveSet(
    setInput: Omit<StudySet, 'updatedAt'> & { updatedAt?: number },
    cardsInput: Array<Omit<Card, 'updatedAt' | 'setId' | 'position'>>,
  ): Promise<string> {
    const db = await this.getDb();
    const now = Date.now();
    const tx = db.transaction(['study_sets', 'cards', 'sync_tombstones'], 'readwrite');
    const set: StudySet = { ...setInput, updatedAt: now };
    await tx.objectStore('study_sets').put(set);
    await tx.objectStore('sync_tombstones').delete(tombKey('study_set', set.id));

    const existingCards = await tx.objectStore('cards').index('by_set').getAll(set.id);
    const keepIds = new Set(cardsInput.map((c) => c.id));
    for (const old of existingCards) {
      if (!keepIds.has(old.id)) {
        await tx.objectStore('cards').delete(old.id);
        await tx.objectStore('sync_tombstones').put({
          key: tombKey('card', old.id),
          entityType: 'card',
          entityId: old.id,
          deletedAt: now,
        });
      }
    }

    for (let i = 0; i < cardsInput.length; i++) {
      const c = cardsInput[i];
      await tx.objectStore('cards').put({
        id: c.id,
        setId: set.id,
        languageA: c.languageA.trim(),
        languageB: c.languageB.trim(),
        notes: c.notes.trim(),
        position: i,
        starred: Boolean(c.starred),
        updatedAt: now,
      });
      await tx.objectStore('sync_tombstones').delete(tombKey('card', c.id));
    }
    await tx.done;
    this.emitChange(true);
    return set.id;
  }

  public async importSets(
    imported: Array<{
      title: string;
      description: string;
      languageAName: string;
      languageBName: string;
      cards: Array<{ languageA: string; languageB: string; notes: string }>;
    }>,
  ): Promise<string[]> {
    const db = await this.getDb();
    const now = Date.now();
    const ids: string[] = [];
    const tx = db.transaction(['study_sets', 'cards'], 'readwrite');
    imported.forEach((imp, idx) => {
      const id = crypto.randomUUID();
      ids.push(id);
      const stamp = now + idx;
      tx.objectStore('study_sets').put({
        id,
        title: imp.title || 'Imported vocabulary',
        description: imp.description || '',
        languageAName: imp.languageAName || 'Language A',
        languageBName: imp.languageBName || 'Language B',
        createdAt: stamp,
        updatedAt: stamp,
        bestMatchMillis: 0,
      });
      imp.cards.forEach((c, pos) => {
        tx.objectStore('cards').put({
          id: crypto.randomUUID(),
          setId: id,
          languageA: c.languageA.trim(),
          languageB: c.languageB.trim(),
          notes: c.notes.trim(),
          position: pos,
          starred: false,
          updatedAt: stamp,
        });
      });
    });
    await tx.done;
    this.emitChange(true);
    return ids;
  }

  public async deleteSet(setId: string): Promise<void> {
    const db = await this.getDb();
    const now = Date.now();
    const tx = db.transaction(['study_sets', 'cards', 'card_stats', 'sync_tombstones'], 'readwrite');
    const cards = await tx.objectStore('cards').index('by_set').getAll(setId);
    for (const c of cards) {
      await tx.objectStore('cards').delete(c.id);
      await tx.objectStore('card_stats').delete(c.id);
    }
    await tx.objectStore('study_sets').delete(setId);
    await tx.objectStore('sync_tombstones').put({
      key: tombKey('study_set', setId),
      entityType: 'study_set',
      entityId: setId,
      deletedAt: now,
    });
    await tx.done;
    this.emitChange(true);
  }

  public async toggleCardStar(cardId: string): Promise<Card | null> {
    const db = await this.getDb();
    const card = await db.get('cards', cardId);
    if (!card) return null;
    const updated: Card = { ...card, starred: !card.starred, updatedAt: Date.now() };
    await db.put('cards', updated);
    this.emitChange(true);
    return updated;
  }

  public async updateBestMatch(setId: string, millis: number): Promise<void> {
    if (millis <= 0) return;
    const db = await this.getDb();
    const set = await db.get('study_sets', setId);
    if (!set) return;
    if (set.bestMatchMillis > 0 && millis >= set.bestMatchMillis) return;
    await db.put('study_sets', { ...set, bestMatchMillis: millis, updatedAt: Date.now() });
    this.emitChange(true);
  }

  // ---- Card Stats / Difficult Words ----
  public async recordCardResult(cardId: string, setId: string, correct: boolean): Promise<CardStat> {
    const db = await this.getDb();
    const existing = (await db.get('card_stats', cardId)) ?? null;
    const updated = recordCardResultPolicy(existing, cardId, setId, correct, Date.now());
    await db.put('card_stats', updated);
    this.emitChange(true);
    return updated;
  }

  public async setCardDifficult(cardId: string, setId: string, difficult: boolean): Promise<CardStat> {
    const db = await this.getDb();
    const existing = (await db.get('card_stats', cardId)) ?? null;
    const updated = setManualDifficultPolicy(existing, cardId, setId, difficult, Date.now());
    await db.put('card_stats', updated);
    this.emitChange(true);
    return updated;
  }

  public async clearDifficultWords(setId?: string | null): Promise<void> {
    const db = await this.getDb();
    const now = Date.now();
    const all = setId
      ? await db.getAllFromIndex('card_stats', 'by_set', setId)
      : await db.getAll('card_stats');
    const tx = db.transaction('card_stats', 'readwrite');
    for (const st of all) {
      if (st.isDifficult) {
        await tx.store.put({
          ...st,
          isDifficult: false,
          consecutiveCorrect: 0,
          lastStudiedAt: now,
          updatedAt: now,
        });
      }
    }
    await tx.done;
    this.emitChange(true);
  }

  public async getDifficultCards(setId?: string | null): Promise<DifficultCardItem[]> {
    const db = await this.getDb();
    const [sets, cards, stats] = await Promise.all([
      db.getAll('study_sets'),
      db.getAll('cards'),
      db.getAll('card_stats'),
    ]);
    const setMap = new Map(sets.map((s) => [s.id, s]));
    const cardMap = new Map(cards.map((c) => [c.id, c]));
    return stats
      .filter((st) => st.isDifficult && (!setId || st.setId === setId))
      .sort((a, b) => b.failCount - a.failCount || b.lastFailedAt - a.lastFailedAt)
      .map((stat) => {
        const card = cardMap.get(stat.cardId);
        if (!card) return null;
        const set = setMap.get(card.setId);
        if (!set) return null;
        return {
          card,
          stat,
          setTitle: set.title,
          languageAName: set.languageAName || 'Language A',
          languageBName: set.languageBName || 'Language B',
        };
      })
      .filter((x): x is DifficultCardItem => x !== null);
  }

  // ---- Study History ----
  public async getSessions(setId?: string | null): Promise<StudySession[]> {
    const db = await this.getDb();
    const list = setId
      ? await db.getAllFromIndex('study_history', 'by_set', setId)
      : await db.getAll('study_history');
    return list.sort((a, b) => b.timestamp - a.timestamp);
  }

  public async logSession(session: Omit<StudySession, 'updatedAt'>): Promise<void> {
    const db = await this.getDb();
    await db.put('study_history', { ...session, updatedAt: Date.now() });
    this.emitChange(true);
  }

  public async updateSessionScore(id: string, correctCount: number, scorePercent: number): Promise<void> {
    const db = await this.getDb();
    const existing = await db.get('study_history', id);
    if (!existing) return;
    await db.put('study_history', {
      ...existing,
      correctCount,
      scorePercent,
      updatedAt: Date.now(),
    });
    this.emitChange(true);
  }

  public async deleteSession(id: string): Promise<void> {
    const db = await this.getDb();
    const now = Date.now();
    const tx = db.transaction(['study_history', 'sync_tombstones'], 'readwrite');
    await tx.objectStore('study_history').delete(id);
    await tx.objectStore('sync_tombstones').put({
      key: tombKey('study_session', id),
      entityType: 'study_session',
      entityId: id,
      deletedAt: now,
    });
    await tx.done;
    this.emitChange(true);
  }

  public async clearHistory(): Promise<void> {
    const db = await this.getDb();
    const now = Date.now();
    const all = await db.getAll('study_history');
    const tx = db.transaction(['study_history', 'sync_tombstones'], 'readwrite');
    for (const s of all) {
      await tx.objectStore('study_history').delete(s.id);
      await tx.objectStore('sync_tombstones').put({
        key: tombKey('study_session', s.id),
        entityType: 'study_session',
        entityId: s.id,
        deletedAt: now,
      });
    }
    await tx.done;
    this.emitChange(true);
  }

  // ---- Spanish Vocab FSRS ----
  public async getAllSpanishVocab(): Promise<SpanishVocabRow[]> {
    const db = await this.getDb();
    const list = await db.getAll('spanish_vocab');
    return list.sort((a, b) => a.frequencyRank - b.frequencyRank);
  }

  public async upsertSpanishVocab(row: SpanishVocabRow): Promise<void> {
    const db = await this.getDb();
    const next: SpanishVocabRow = { ...row, updatedAt: Date.now() };
    const tx = db.transaction(['spanish_vocab', 'sync_tombstones'], 'readwrite');
    await tx.objectStore('spanish_vocab').put(next);
    await tx.objectStore('sync_tombstones').delete(tombKey('spanish_vocab', row.id));
    await tx.done;
    this.emitChange(true);
  }

  public async resetSpanishProgress(): Promise<void> {
    const db = await this.getDb();
    const now = Date.now();
    const fresh = defaultSpanishSeedItems(new Date(now).toISOString()).map((s) => ({
      ...s,
      updatedAt: now,
    }));
    const freshIds = new Set(fresh.map((f) => f.id));
    const existing = await db.getAll('spanish_vocab');
    const tx = db.transaction(['spanish_vocab', 'sync_tombstones'], 'readwrite');
    for (const row of existing) {
      if (!freshIds.has(row.id)) {
        await tx.objectStore('sync_tombstones').put({
          key: tombKey('spanish_vocab', row.id),
          entityType: 'spanish_vocab',
          entityId: row.id,
          deletedAt: now,
        });
      }
      await tx.objectStore('spanish_vocab').delete(row.id);
    }
    for (const item of fresh) {
      await tx.objectStore('spanish_vocab').put(item);
      await tx.objectStore('sync_tombstones').delete(tombKey('spanish_vocab', item.id));
    }
    await tx.done;
    this.emitChange(true);
  }

  // ---- Sync Export & Merge ----
  public async collectOutgoingChanges(sinceLocalAt: number): Promise<SyncChanges> {
    const db = await this.getDb();
    const [sets, cards, cardStats, sessions, spanishVocab, rawTombs, scope] = await Promise.all([
      db.getAll('study_sets'),
      db.getAll('cards'),
      db.getAll('card_stats'),
      db.getAll('study_history'),
      db.getAll('spanish_vocab'),
      db.getAll('sync_tombstones'),
      this.getDailyStudyScope(),
    ]);

    const filterTs = (ts: number) => sinceLocalAt === 0 || ts > sinceLocalAt;

    return {
      sets: sets.filter((s) => filterTs(s.updatedAt)),
      cards: cards.filter((c) => filterTs(c.updatedAt)),
      cardStats: cardStats.filter((st) => filterTs(st.updatedAt)),
      sessions: sessions.filter((s) => filterTs(s.updatedAt)),
      spanishVocab: spanishVocab.filter((v) =>
        sinceLocalAt === 0 ? v.updatedAt > 0 || v.reps > 0 || v.lapses > 0 : v.updatedAt > sinceLocalAt,
      ),
      dailyStudyScope: scope.updatedAt > sinceLocalAt ? scope : null,
      tombstones: rawTombs
        .filter((t) => filterTs(t.deletedAt))
        .map(({ entityType, entityId, deletedAt }) => ({ entityType, entityId, deletedAt })),
    };
  }

  public async mergeIncomingChanges(changes: SyncChanges): Promise<boolean> {
    const db = await this.getDb();
    let changed = false;

    const tx = db.transaction(
      [
        'study_sets',
        'cards',
        'card_stats',
        'study_history',
        'spanish_vocab',
        'sync_tombstones',
        'meta',
      ],
      'readwrite',
    );

    // 1. Tombstones
    for (const t of changes.tombstones ?? []) {
      const key = tombKey(t.entityType, t.entityId);
      const existingTomb = await tx.objectStore('sync_tombstones').get(key);
      if (existingTomb && existingTomb.deletedAt >= t.deletedAt) continue;

      if (t.entityType === 'study_set') {
        const cur = await tx.objectStore('study_sets').get(t.entityId);
        if (!cur || t.deletedAt >= cur.updatedAt) {
          await tx.objectStore('study_sets').delete(t.entityId);
          const cards = await tx.objectStore('cards').index('by_set').getAll(t.entityId);
          for (const c of cards) {
            await tx.objectStore('cards').delete(c.id);
            await tx.objectStore('card_stats').delete(c.id);
          }
          await tx.objectStore('sync_tombstones').put({ ...t, key });
          changed = true;
        }
      } else if (t.entityType === 'card') {
        const cur = await tx.objectStore('cards').get(t.entityId);
        if (!cur || t.deletedAt >= cur.updatedAt) {
          await tx.objectStore('cards').delete(t.entityId);
          await tx.objectStore('card_stats').delete(t.entityId);
          await tx.objectStore('sync_tombstones').put({ ...t, key });
          changed = true;
        }
      } else if (t.entityType === 'study_session') {
        const cur = await tx.objectStore('study_history').get(t.entityId);
        if (!cur || t.deletedAt >= cur.updatedAt) {
          await tx.objectStore('study_history').delete(t.entityId);
          await tx.objectStore('sync_tombstones').put({ ...t, key });
          changed = true;
        }
      } else if (t.entityType === 'spanish_vocab') {
        const cur = await tx.objectStore('spanish_vocab').get(t.entityId);
        if (!cur || t.deletedAt >= cur.updatedAt) {
          await tx.objectStore('spanish_vocab').delete(t.entityId);
          await tx.objectStore('sync_tombstones').put({ ...t, key });
          changed = true;
        }
      }
    }

    // 2. Study sets
    for (const s of changes.sets ?? []) {
      const tomb = await tx.objectStore('sync_tombstones').get(tombKey('study_set', s.id));
      if (tomb && tomb.deletedAt >= s.updatedAt) continue;
      const cur = await tx.objectStore('study_sets').get(s.id);
      if (!cur) {
        if (tomb) await tx.objectStore('sync_tombstones').delete(tombKey('study_set', s.id));
        await tx.objectStore('study_sets').put(s);
        changed = true;
      } else {
        const mergedBest = mergeBestMatch(cur.bestMatchMillis, s.bestMatchMillis);
        if (s.updatedAt > cur.updatedAt) {
          await tx.objectStore('study_sets').put({ ...s, bestMatchMillis: mergedBest });
          changed = true;
        } else if (mergedBest !== cur.bestMatchMillis) {
          await tx.objectStore('study_sets').put({ ...cur, bestMatchMillis: mergedBest });
          changed = true;
        }
      }
    }

    // 3. Cards
    for (const c of changes.cards ?? []) {
      const setTomb = await tx.objectStore('sync_tombstones').get(tombKey('study_set', c.setId));
      if (setTomb && setTomb.deletedAt >= c.updatedAt) continue;
      const cardTomb = await tx.objectStore('sync_tombstones').get(tombKey('card', c.id));
      if (cardTomb && cardTomb.deletedAt >= c.updatedAt) continue;
      const parent = await tx.objectStore('study_sets').get(c.setId);
      if (!parent) continue;
      const cur = await tx.objectStore('cards').get(c.id);
      if (!cur || c.updatedAt > cur.updatedAt) {
        if (cardTomb) await tx.objectStore('sync_tombstones').delete(tombKey('card', c.id));
        await tx.objectStore('cards').put(c);
        changed = true;
      }
    }

    // 4. Card stats
    for (const st of changes.cardStats ?? []) {
      const card = await tx.objectStore('cards').get(st.cardId);
      if (!card) continue;
      const cur = await tx.objectStore('card_stats').get(st.cardId);
      if (!cur) {
        await tx.objectStore('card_stats').put(st);
        changed = true;
      } else {
        const incomingNewer =
          Math.max(st.updatedAt, st.lastStudiedAt) > Math.max(cur.updatedAt, cur.lastStudiedAt);
        const merged: CardStat = {
          cardId: st.cardId,
          setId: st.setId,
          failCount: Math.max(cur.failCount, st.failCount),
          successCount: Math.max(cur.successCount, st.successCount),
          lastFailedAt: Math.max(cur.lastFailedAt, st.lastFailedAt),
          lastStudiedAt: Math.max(cur.lastStudiedAt, st.lastStudiedAt),
          isDifficult: incomingNewer ? st.isDifficult : cur.isDifficult,
          consecutiveCorrect: incomingNewer ? st.consecutiveCorrect : cur.consecutiveCorrect,
          updatedAt: Math.max(cur.updatedAt, st.updatedAt),
        };
        if (JSON.stringify(merged) !== JSON.stringify(cur)) {
          await tx.objectStore('card_stats').put(merged);
          changed = true;
        }
      }
    }

    // 5. Study sessions
    for (const sess of changes.sessions ?? []) {
      const tomb = await tx.objectStore('sync_tombstones').get(tombKey('study_session', sess.id));
      if (tomb && tomb.deletedAt >= sess.updatedAt) continue;
      const cur = await tx.objectStore('study_history').get(sess.id);
      if (!cur || sess.updatedAt > cur.updatedAt) {
        if (tomb) await tx.objectStore('sync_tombstones').delete(tombKey('study_session', sess.id));
        await tx.objectStore('study_history').put(sess);
        changed = true;
      }
    }

    // 6. Spanish vocab
    for (const v of changes.spanishVocab ?? []) {
      const tomb = await tx.objectStore('sync_tombstones').get(tombKey('spanish_vocab', v.id));
      if (tomb && tomb.deletedAt >= v.updatedAt) continue;
      const cur = await tx.objectStore('spanish_vocab').get(v.id);
      if (!cur) {
        if (tomb) await tx.objectStore('sync_tombstones').delete(tombKey('spanish_vocab', v.id));
        await tx.objectStore('spanish_vocab').put(v);
        changed = true;
      } else {
        const incomingStudied = v.reps > 0 || v.lapses > 0 || v.stability > 0;
        const curStudied = cur.reps > 0 || cur.lapses > 0 || cur.stability > 0;
        if (!incomingStudied && curStudied && v.updatedAt <= cur.updatedAt) continue;
        if (
          v.updatedAt > cur.updatedAt ||
          (v.updatedAt === cur.updatedAt && v.reps + v.lapses > cur.reps + cur.lapses)
        ) {
          await tx.objectStore('spanish_vocab').put(v);
          changed = true;
        }
      }
    }

    // 7. Daily study scope
    if (changes.dailyStudyScope) {
      const curRow = await tx.objectStore('meta').get('daily_study_scope');
      const curScope = curRow?.value as DailyStudyScope | undefined;
      if (!curScope || changes.dailyStudyScope.updatedAt > curScope.updatedAt) {
        await tx.objectStore('meta').put({ key: 'daily_study_scope', value: changes.dailyStudyScope });
        changed = true;
      }
    }

    await tx.done;
    if (changed) this.emitChange(false);
    return changed;
  }
}

export const localDb = new LocalDatabase();
