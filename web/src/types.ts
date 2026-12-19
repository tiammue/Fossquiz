export interface StudySet {
  id: string;
  title: string;
  description: string;
  languageAName: string;
  languageBName: string;
  createdAt: number;
  updatedAt: number;
  bestMatchMillis: number;
}

export interface Card {
  id: string;
  setId: string;
  languageA: string;
  languageB: string;
  notes: string;
  position: number;
  starred: boolean;
  updatedAt: number;
}

export interface LibrarySet {
  set: StudySet;
  cards: Card[];
}

export interface CardStat {
  cardId: string;
  setId: string;
  failCount: number;
  successCount: number;
  consecutiveCorrect: number;
  isDifficult: boolean;
  lastFailedAt: number;
  lastStudiedAt: number;
  updatedAt: number;
}

export interface DifficultCardItem {
  card: Card;
  stat: CardStat;
  setTitle: string;
  languageAName: string;
  languageBName: string;
}

export interface StudySession {
  id: string;
  setId: string;
  setTitle: string;
  mode: string; // 'flashcards' | 'test' | 'learn' | 'match' | 'spanish_srs'
  correctCount: number;
  totalCount: number;
  scorePercent: number;
  timestamp: number;
  durationSeconds: number;
  updatedAt: number;
}

export type PartOfSpeech = 'noun' | 'verb' | 'adjective' | 'phrase';
export type SpanishArticle = 'el' | 'la' | 'los' | 'las';
export type SrsRating = 1 | 2 | 3 | 4; // 1=Again, 2=Hard, 3=Good, 4=Easy

export interface SentenceWordGloss {
  germanWord: string;
  spanishWord: string;
  grammarNote?: string | null;
  isClozeTarget?: boolean;
}

export interface SpanishVocabRow {
  id: string;
  pos: string;
  article: string | null;
  lemma: string;
  genderRuleHint: string | null;
  germanTranslation: string;
  englishTranslation: string | null;
  isCognate: boolean;
  frequencyRank: number;
  exampleSpanish: string;
  exampleClozeTarget: string;
  exampleGerman: string;
  exampleWordGlossesJson: string;
  srsAlgorithm: string;
  stability: number;
  difficulty: number;
  dueDate: string;
  reps: number;
  lapses: number;
  sourceSetId: string | null;
  sourceSetTitle: string | null;
  contextNotes: string | null;
  updatedAt: number;
}

export interface DailyStudyScope {
  mode: 'up_to_unit' | 'custom_units';
  studiedUpToSetId: string | null;
  selectedSetIds: string[];
  includeStarterDeck: boolean;
  updatedAt: number;
}

export type TombstoneEntityType = 'study_set' | 'card' | 'study_session' | 'spanish_vocab';

export interface Tombstone {
  entityType: TombstoneEntityType;
  entityId: string;
  deletedAt: number;
}

export interface SyncChanges {
  sets: StudySet[];
  cards: Card[];
  cardStats: CardStat[];
  sessions: StudySession[];
  spanishVocab: SpanishVocabRow[];
  dailyStudyScope: DailyStudyScope | null;
  tombstones: Tombstone[];
}

export interface SyncResponse {
  serverTime: number;
  changes: SyncChanges;
  stats: {
    applied: Record<string, number>;
    returned: Record<string, number>;
  };
}

export type ThemeMode = 'system' | 'light' | 'dark';

export type StudyMode = 'flashcards' | 'learn' | 'match' | 'test';

export type StudySource =
  | { kind: 'single'; setId: string; missedOnly?: boolean }
  | { kind: 'multi'; setIds: string[] }
  | { kind: 'difficult'; setId?: string | null }
  | { kind: 'basics'; title: string; languageAName: string; languageBName: string; cards: Card[] };
