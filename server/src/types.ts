export interface StudySetDTO {
  id: string;
  title: string;
  description: string;
  languageAName: string;
  languageBName: string;
  createdAt: number;
  updatedAt: number;
  bestMatchMillis: number;
}

export interface CardDTO {
  id: string;
  setId: string;
  languageA: string;
  languageB: string;
  notes: string;
  position: number;
  starred: boolean;
  updatedAt: number;
}

export interface CardStatDTO {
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

export interface StudySessionDTO {
  id: string;
  setId: string;
  setTitle: string;
  mode: string;
  correctCount: number;
  totalCount: number;
  scorePercent: number;
  timestamp: number;
  durationSeconds: number;
  updatedAt: number;
}

export interface SpanishVocabDTO {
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

export interface DailyStudyScopeDTO {
  mode: 'up_to_unit' | 'custom_units';
  studiedUpToSetId: string | null;
  selectedSetIds: string[];
  includeStarterDeck: boolean;
  updatedAt: number;
}

export type TombstoneEntityType =
  | 'study_set'
  | 'card'
  | 'study_session'
  | 'spanish_vocab';

export interface TombstoneDTO {
  entityType: TombstoneEntityType;
  entityId: string;
  deletedAt: number;
}

export interface SyncChangesPayload {
  sets?: StudySetDTO[];
  cards?: CardDTO[];
  cardStats?: CardStatDTO[];
  sessions?: StudySessionDTO[];
  spanishVocab?: SpanishVocabDTO[];
  dailyStudyScope?: DailyStudyScopeDTO | null;
  tombstones?: TombstoneDTO[];
}

export interface SyncRequestPayload {
  clientId: string;
  deviceName?: string;
  lastSyncAt: number;
  changes?: SyncChangesPayload;
}

export interface SyncDeviceDTO {
  clientId: string;
  deviceName: string;
  platform: 'android' | 'pwa' | 'other';
  lastSyncAt: number;
  syncCount: number;
}

export interface ServerStatsDTO {
  setsCount: number;
  cardsCount: number;
  difficultCount: number;
  sessionsCount: number;
  spanishVocabCount: number;
  tombstonesCount: number;
  devicesCount: number;
  dbSizeBytes: number;
}

export interface BackupSnapshotDTO {
  format: 'fossquiz-backup-v1';
  exportedAt: number;
  changes: Required<Omit<SyncChangesPayload, 'dailyStudyScope'>> & {
    dailyStudyScope: DailyStudyScopeDTO | null;
  };
}

export interface SyncCountBreakdown {
  sets: number;
  cards: number;
  cardStats: number;
  sessions: number;
  spanishVocab: number;
  dailyStudyScope: number;
  tombstones: number;
}

export interface SyncResponsePayload {
  serverTime: number;
  changes: Required<Omit<SyncChangesPayload, 'dailyStudyScope'>> & {
    dailyStudyScope: DailyStudyScopeDTO | null;
  };
  stats: {
    applied: SyncCountBreakdown;
    returned: SyncCountBreakdown;
  };
}

export type AiApiFormat = 'openai' | 'anthropic' | 'gemini';
export type AiVocabAction = 'FIX_ALL' | 'ADD_LAUTSCHRIFT' | 'FIX_AND_LAUTSCHRIFT';
export type LautschriftTarget = 'LANGUAGE_A' | 'LANGUAGE_B' | 'BOTH';

export interface AiConfigDTO {
  providerId: string;
  apiKey: string;
  baseUrl: string;
  model: string;
  apiFormat: AiApiFormat;
}

export interface AiVocabCardInput {
  id: string;
  languageA: string;
  languageB: string;
  notes: string;
}

export interface AiVocabResult {
  languageAName: string | null;
  languageBName: string | null;
  cards: AiVocabCardInput[];
}
