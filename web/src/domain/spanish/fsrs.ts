import type {
  DailyStudyScope,
  LibrarySet,
  SentenceWordGloss,
  SpanishArticle,
  SpanishVocabRow,
  SrsRating,
} from '../../types';

// ============================================================================
// FSRS-4.5 SCHEDULER (Exact parity with FsrsScheduler.kt)
// ============================================================================
const W = [
  0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192, 1.01925,
  1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
];
const DECAY = -0.5;
const FACTOR = 19 / 81;
const REQUEST_RETENTION = 0.9;
const SECONDS_PER_DAY = 86400;
const MAX_INTERVAL_DAYS = 3650;
export const STAGE_2_MIN_STABILITY = 4.0;
export const STAGE_3_MIN_STABILITY = 21.0;
const COGNATE_INITIAL_BOOST = 1.45;
const COGNATE_FAST_TRACK_DAYS = 5.0;

export type ReviewStage = 1 | 2 | 3;

export interface SrsState {
  srsAlgorithm?: string;
  stability: number;
  difficulty: number;
  dueDate: string;
  reps: number;
  lapses: number;
}

export interface ScheduleResult {
  nextState: SrsState;
  intervalDays: number;
  intervalLabel: string;
  requeueInSession: boolean;
}

const clamp = (v: number, lo: number, hi: number) => Math.max(lo, Math.min(hi, v));
const round2 = (v: number) => Math.round(v * 100) / 100;

export function stageFor(state: SrsState): ReviewStage {
  if (state.reps <= 0 || state.stability < STAGE_2_MIN_STABILITY) return 1;
  if (state.reps >= 2 && state.stability >= STAGE_3_MIN_STABILITY) return 3;
  return 2;
}

export function isDue(state: SrsState, nowMs = Date.now()): boolean {
  if (state.reps <= 0) return false;
  const dueMs = Date.parse(state.dueDate);
  if (Number.isNaN(dueMs)) return true;
  return dueMs <= nowMs;
}

function retrievability(elapsedDays: number, stability: number): number {
  if (stability <= 0) return 0;
  return Math.pow(1 + (FACTOR * Math.max(0, elapsedDays)) / stability, DECAY);
}

function initialStability(rating: SrsRating): number {
  return W[rating - 1];
}

function initialDifficulty(rating: SrsRating): number {
  return W[4] - Math.exp(W[5] * (rating - 1)) + 1;
}

function nextDifficulty(currentD: number, rating: SrsRating): number {
  const d0Good = initialDifficulty(3);
  const delta = -W[6] * (rating - 3);
  const damped = currentD + delta * ((10 - currentD) / 9);
  return clamp(W[7] * d0Good + (1 - W[7]) * damped, 1, 10);
}

function postRecallStability(d: number, s: number, r: number, rating: SrsRating): number {
  const hardPenalty = rating === 2 ? W[15] : 1;
  const easyBonus = rating === 4 ? W[16] : 1;
  const factor =
    Math.exp(W[8]) *
    (11 - d) *
    Math.pow(s, -W[9]) *
    (Math.exp(W[10] * (1 - r)) - 1) *
    hardPenalty *
    easyBonus;
  return Math.max(s + 0.1, s * (factor + 1));
}

function postLapseStability(d: number, s: number, r: number): number {
  const raw =
    W[11] * Math.pow(d, -W[12]) * (Math.pow(s + 1, W[13]) - 1) * Math.exp(W[14] * (1 - r));
  return Math.min(raw, s);
}

function intervalDaysFromStability(s: number): number {
  const raw = (s / FACTOR) * (Math.pow(REQUEST_RETENTION, 1 / DECAY) - 1);
  return clamp(raw, 1, MAX_INTERVAL_DAYS);
}

export function formatInterval(days: number, isAgain: boolean): string {
  if (isAgain || days <= 0) return '<10m';
  const rounded = Math.max(1, Math.round(days));
  if (rounded < 30) return `${rounded}d`;
  if (rounded < 365) return `${(Math.round((rounded / 30) * 10) / 10).toString().replace(/\.0$/, '')}mo`;
  return `${(Math.round((rounded / 365) * 10) / 10).toString().replace(/\.0$/, '')}y`;
}

export function scheduleFsrs(
  current: SrsState,
  rating: SrsRating,
  opts: { nowMs?: number; isCognate?: boolean; articleLapse?: boolean } = {},
): ScheduleResult {
  const nowMs = opts.nowMs ?? Date.now();
  const isCognate = opts.isCognate ?? false;
  const articleLapse = opts.articleLapse ?? false;

  const effectiveRating: SrsRating =
    articleLapse && (rating === 3 || rating === 4) ? 2 : rating;

  const isNew = current.reps <= 0 || current.stability <= 0;
  let nextDiff: number;
  let nextStab: number;
  let nextReps: number;
  let nextLapses: number;

  if (isNew) {
    const baseStab = initialStability(effectiveRating);
    const mult = isCognate && effectiveRating !== 1 && !articleLapse ? COGNATE_INITIAL_BOOST : 1;
    nextStab = clamp(baseStab * mult, 0.1, MAX_INTERVAL_DAYS);
    nextDiff = clamp(
      initialDifficulty(effectiveRating) - (isCognate && effectiveRating !== 1 ? 0.4 : 0),
      1,
      10,
    );
    nextReps = effectiveRating === 1 ? 0 : 1;
    nextLapses = current.lapses + (effectiveRating === 1 || articleLapse ? 1 : 0);
  } else {
    const dueMs = Date.parse(current.dueDate);
    const scheduledInterval = Math.max(1, intervalDaysFromStability(current.stability));
    const overdueDays = Number.isNaN(dueMs) ? 0 : (nowMs - dueMs) / (SECONDS_PER_DAY * 1000);
    const elapsedDays = Math.max(0, scheduledInterval + overdueDays);
    const r = retrievability(elapsedDays, current.stability);

    nextDiff = nextDifficulty(current.difficulty, effectiveRating);
    if (effectiveRating === 1) {
      nextStab = clamp(postLapseStability(nextDiff, current.stability, r), 0.1, MAX_INTERVAL_DAYS);
      nextReps = current.reps;
      nextLapses = current.lapses + 1;
    } else {
      const recallStab = postRecallStability(nextDiff, current.stability, r, effectiveRating);
      nextStab = clamp(
        articleLapse ? Math.min(recallStab, Math.max(current.stability * 0.85, 1)) : recallStab,
        0.1,
        MAX_INTERVAL_DAYS,
      );
      nextReps = current.reps + 1;
      nextLapses = current.lapses + (articleLapse ? 1 : 0);
    }
  }

  let intervalDays = 0;
  if (effectiveRating !== 1) {
    const baseDays = Math.max(1, Math.round(intervalDaysFromStability(nextStab)));
    if (articleLapse) {
      intervalDays = Math.min(baseDays, 1);
    } else if (effectiveRating === 2) {
      intervalDays = isNew
        ? Math.max(1, baseDays)
        : Math.max(1, Math.min(baseDays, Math.round(Math.max(1, current.stability * 1.2))));
    } else if (effectiveRating === 3) {
      intervalDays = Math.max(1, baseDays);
    } else {
      intervalDays = Math.max(
        baseDays,
        Math.round(intervalDaysFromStability(Math.max(nextStab, current.stability)) + 1),
      );
    }
    intervalDays = Math.min(intervalDays, MAX_INTERVAL_DAYS);
  }

  const nextDueMs =
    effectiveRating === 1
      ? nowMs + 10 * 60 * 1000
      : nowMs + Math.max(3600, Math.round(intervalDays * SECONDS_PER_DAY)) * 1000;

  return {
    nextState: {
      srsAlgorithm: 'fsrs',
      stability: round2(nextStab),
      difficulty: round2(nextDiff),
      dueDate: new Date(nextDueMs).toISOString(),
      reps: nextReps,
      lapses: nextLapses,
    },
    intervalDays,
    intervalLabel: formatInterval(intervalDays, effectiveRating === 1),
    requeueInSession: effectiveRating === 1 || articleLapse,
  };
}

export function fastTrackCognate(current: SrsState, nowMs = Date.now()): ScheduleResult {
  const promotedStability = Math.max(current.stability, COGNATE_FAST_TRACK_DAYS);
  const promotedDifficulty = clamp(Math.min(current.difficulty, 3), 1, 10);
  const intervalDays = Math.max(COGNATE_FAST_TRACK_DAYS, intervalDaysFromStability(promotedStability));
  const nextDueMs = nowMs + Math.round(intervalDays * SECONDS_PER_DAY) * 1000;
  return {
    nextState: {
      srsAlgorithm: 'fsrs',
      stability: round2(promotedStability),
      difficulty: round2(promotedDifficulty),
      dueDate: new Date(nextDueMs).toISOString(),
      reps: Math.max(1, current.reps + 1),
      lapses: current.lapses,
    },
    intervalDays,
    intervalLabel: formatInterval(intervalDays, false),
    requeueInSession: false,
  };
}

// ============================================================================
// UNIT SCOPE & CARD ADAPTER (Exact parity with UnitStudyScopeHelper / UnitCardAdapter)
// ============================================================================
function compareNatural(a: string, b: string): number {
  const pa = a.toLowerCase().match(/(\d+|\D+)/g) ?? [];
  const pb = b.toLowerCase().match(/(\d+|\D+)/g) ?? [];
  const len = Math.min(pa.length, pb.length);
  for (let i = 0; i < len; i++) {
    if (pa[i] === pb[i]) continue;
    const na = /^\d+$/.test(pa[i]) ? Number(pa[i]) : null;
    const nb = /^\d+$/.test(pb[i]) ? Number(pb[i]) : null;
    if (na !== null && nb !== null) {
      if (na !== nb) return na - nb;
    } else {
      return pa[i].localeCompare(pb[i]);
    }
  }
  return pa.length - pb.length;
}

export function sortUnitsInCurriculumOrder(sets: LibrarySet[]): LibrarySet[] {
  return [...sets].sort((a, b) => {
    const cmp = compareNatural(a.set.title.trim(), b.set.title.trim());
    return cmp !== 0 ? cmp : a.set.createdAt - b.set.createdAt;
  });
}

export interface ResolvedStudyScope {
  orderedUnits: LibrarySet[];
  includedUnits: LibrarySet[];
  includedUnitIds: Set<string>;
  studiedUpToIndex: number | null;
  includeStarterDeck: boolean;
  summaryLabel: string;
}

export function resolveStudyScope(allSets: LibrarySet[], scope: DailyStudyScope): ResolvedStudyScope {
  const ordered = sortUnitsInCurriculumOrder(allSets);
  if (ordered.length === 0) {
    return {
      orderedUnits: [],
      includedUnits: [],
      includedUnitIds: new Set(),
      studiedUpToIndex: null,
      includeStarterDeck: scope.includeStarterDeck,
      summaryLabel: scope.includeStarterDeck ? 'Starter Deck (20 nouns)' : 'No units selected',
    };
  }

  let included: LibrarySet[];
  let upToIdx: number | null = null;

  if (scope.mode === 'up_to_unit') {
    const found = scope.studiedUpToSetId
      ? ordered.findIndex((u) => u.set.id === scope.studiedUpToSetId)
      : -1;
    if (found >= 0) {
      upToIdx = found;
      included = ordered.slice(0, found + 1);
    } else {
      upToIdx = ordered.length - 1;
      included = ordered;
    }
  } else {
    const selected = new Set(scope.selectedSetIds);
    included = ordered.filter((u) => selected.has(u.set.id));
  }

  let unitPart: string | null = null;
  if (included.length > 0) {
    if (scope.mode === 'up_to_unit' && upToIdx !== null) {
      const cutoff = ordered[upToIdx].set.title;
      unitPart =
        included.length === ordered.length && !scope.studiedUpToSetId
          ? `All ${ordered.length} ${ordered.length === 1 ? 'unit' : 'units'}`
          : `Up to ${cutoff} (${included.length}/${ordered.length})`;
    } else if (included.length === ordered.length) {
      unitPart = `All ${ordered.length} units`;
    } else if (included.length === 1) {
      unitPart = included[0].set.title;
    } else {
      unitPart = `${included.length} of ${ordered.length} units`;
    }
  }

  const summaryLabel =
    unitPart && scope.includeStarterDeck
      ? `${unitPart} + Starter`
      : unitPart ?? (scope.includeStarterDeck ? 'Starter Deck only' : 'No units selected');

  return {
    orderedUnits: ordered,
    includedUnits: included,
    includedUnitIds: new Set(included.map((u) => u.set.id)),
    studiedUpToIndex: upToIdx,
    includeStarterDeck: scope.includeStarterDeck,
    summaryLabel,
  };
}

const GREEK_MA = new Set([
  'problema', 'sistema', 'tema', 'programa', 'idioma', 'clima', 'poema', 'dilema',
  'diploma', 'drama', 'fantasma', 'panorama', 'esquema', 'sintoma', 'síntoma',
  'telegrama', 'diagrama', 'mapa', 'planeta', 'cometa', 'poeta', 'sofá', 'sofa',
]);
const STRESSED_A = new Set([
  'agua', 'alma', 'águila', 'aguila', 'hacha', 'área', 'area', 'hambre', 'arma', 'ala',
]);
const IRREG_FEM_O = new Set(['mano', 'foto', 'moto', 'radio']);

function parseArticle(raw: string | null | undefined): SpanishArticle | null {
  const s = (raw ?? '').trim().toLowerCase();
  if (s === 'el' || s === 'la' || s === 'los' || s === 'las') return s;
  return null;
}

export function stripDiacritics(v: string): string {
  return v.normalize('NFD').replace(/[\u0300-\u036f]/g, '');
}

function inferGenderHint(article: SpanishArticle, lemma: string): string | null {
  const l = lemma.toLowerCase();
  if (article === 'el' && STRESSED_A.has(l)) return 'Stressed a- exception → el in singular, feminine adjectives';
  if (article === 'el' && (l === 'día' || l === 'dia')) return 'Irregular -a ending → masculine (el), plural los días';
  if (article === 'el' && GREEK_MA.has(l)) return 'Greek -ma/-pa/-ta root → masculine (el)';
  if (article === 'la' && IRREG_FEM_O.has(l)) return 'Irregular -o ending → feminine (la)';
  if ((article === 'la' || article === 'las') && /(ci[oó]n|si[oó]n)$/.test(l)) {
    return 'Ending -ción/-sión (DE -tion) → always feminine (la)';
  }
  if ((article === 'la' || article === 'las') && /(dad|tad)$/.test(l)) {
    return 'Ending -dad/-tad (DE -tät) → always feminine (la)';
  }
  if ((article === 'el' || article === 'los') && (l.endsWith('o') || l.endsWith('os'))) {
    return `Standard -o ending → masculine (${article})`;
  }
  if ((article === 'la' || article === 'las') && (l.endsWith('a') || l.endsWith('as'))) {
    return `Standard -a ending → feminine (${article})`;
  }
  return null;
}

function detectCognate(spanishLemma: string, translationRaw: string): boolean {
  const es = stripDiacritics(spanishLemma.toLowerCase()).trim();
  if (es.length < 4 || es.includes(' ')) return false;
  const tr = stripDiacritics(translationRaw.toLowerCase())
    .replace(/^(der|die|das|the)\s+/, '')
    .split(/[\/,]/)[0]
    .trim();
  if (tr.length < 4) return false;
  if (es.endsWith('cion') && tr.endsWith('tion')) return true;
  if (es.endsWith('dad') && tr.endsWith('tat')) return true;
  if (es.endsWith('ma') && es.slice(0, 4) === tr.slice(0, 4)) return true;
  const p = Math.min(5, es.length, tr.length);
  return p >= 5 && es.slice(0, p) === tr.slice(0, p);
}

function isSpanishOnSideB(langAName: string, langBName: string): boolean {
  const a = langAName.toLowerCase();
  const b = langBName.toLowerCase();
  const aEs = a.includes('span') || a.includes('espa') || a.trim() === 'es';
  const bEs = b.includes('span') || b.includes('espa') || b.trim() === 'es';
  if (bEs && !aEs) return true;
  if (aEs && !bEs) return false;
  const aDe = a.includes('german') || a.includes('deutsch') || a.includes('engl') || a.trim() === 'de' || a.trim() === 'en';
  const bDe = b.includes('german') || b.includes('deutsch') || b.includes('engl') || b.trim() === 'de' || b.trim() === 'en';
  return aDe && !bDe;
}

export function adaptUnitsToSpanishVocab(
  includedUnits: LibrarySet[],
  existingMap: Map<string, SpanishVocabRow>,
  nowIso = new Date().toISOString(),
): SpanishVocabRow[] {
  const out: SpanishVocabRow[] = [];
  includedUnits.forEach((lib, uIdx) => {
    const esIsB = isSpanishOnSideB(lib.set.languageAName, lib.set.languageBName);
    lib.cards.forEach((card, cIdx) => {
      const esRaw = (esIsB ? card.languageB : card.languageA).trim();
      const promptRaw = (esIsB ? card.languageA : card.languageB).trim();
      if (!esRaw || !promptRaw) return;
      const id = `unit-card-${card.id}`;
      const existing = existingMap.get(id);
      const tokens = esRaw.split(/\s+/).filter(Boolean);
      const art = tokens.length >= 2 ? parseArticle(tokens[0]) : null;
      const lemma = art ? tokens.slice(1).join(' ') : esRaw;
      const pos = art
        ? 'noun'
        : tokens.length === 1 && /(ar|er|ir)$/i.test(esRaw)
          ? 'verb'
          : 'phrase';
      const display = art ? `${art} ${lemma}` : lemma;

      out.push({
        id,
        pos,
        article: art,
        lemma,
        genderRuleHint: art ? inferGenderHint(art, lemma) : null,
        germanTranslation: promptRaw,
        englishTranslation: null,
        isCognate: detectCognate(lemma, promptRaw),
        frequencyRank: (uIdx + 1) * 1000 + cIdx + 1,
        exampleSpanish: '',
        exampleClozeTarget: display,
        exampleGerman: '',
        exampleWordGlossesJson: '[]',
        srsAlgorithm: existing?.srsAlgorithm ?? 'fsrs',
        stability: existing?.stability ?? 0,
        difficulty: existing?.difficulty ?? 5,
        dueDate: existing?.dueDate ?? nowIso,
        reps: existing?.reps ?? 0,
        lapses: existing?.lapses ?? 0,
        sourceSetId: lib.set.id,
        sourceSetTitle: lib.set.title,
        contextNotes: card.notes.trim() || null,
        updatedAt: existing?.updatedAt ?? 0,
      });
    });
  });
  return out;
}

export function buildDailySessionPlan(
  allItems: SpanishVocabRow[],
  opts: { maxDue?: number; maxNew?: number; nowMs?: number } = {},
) {
  const nowMs = opts.nowMs ?? Date.now();
  const maxDue = opts.maxDue ?? 20;
  const maxNew = opts.maxNew ?? 8;

  const dueAll = allItems
    .filter((it) => isDue(it, nowMs))
    .sort((a, b) => (Date.parse(a.dueDate) || 0) - (Date.parse(b.dueDate) || 0) || a.frequencyRank - b.frequencyRank);

  const newAll = allItems
    .filter((it) => it.reps <= 0)
    .sort((a, b) => a.frequencyRank - b.frequencyRank);

  const dueCards = dueAll.slice(0, maxDue);
  const newCards = newAll.slice(0, maxNew);
  return {
    dueCards,
    newCards,
    queue: [...dueCards, ...newCards],
    totalDueAvailable: dueAll.length,
    totalNewAvailable: newAll.length,
    isPracticeAhead: false,
  };
}

export function buildPracticeAheadPlan(allItems: SpanishVocabRow[], limit = 10) {
  const upcoming = [...allItems]
    .sort((a, b) => (Date.parse(a.dueDate) || 0) - (Date.parse(b.dueDate) || 0) || a.frequencyRank - b.frequencyRank)
    .slice(0, limit);
  return {
    dueCards: upcoming,
    newCards: [] as SpanishVocabRow[],
    queue: upcoming,
    totalDueAvailable: 0,
    totalNewAvailable: 0,
    isPracticeAhead: true,
  };
}

export function displaySpanish(item: SpanishVocabRow): string {
  return item.article ? `${item.article} ${item.lemma}` : item.lemma;
}

export function hasExampleSentence(item: SpanishVocabRow): boolean {
  return Boolean(
    item.exampleSpanish.trim() &&
      item.exampleGerman.trim() &&
      item.exampleSpanish.trim().toLowerCase() !== displaySpanish(item).trim().toLowerCase(),
  );
}

export function parseWordGlosses(item: SpanishVocabRow): SentenceWordGloss[] {
  try {
    const parsed = JSON.parse(item.exampleWordGlossesJson);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

// ============================================================================
// SPANISH ANSWER GRADER (Exact parity with SpanishAnswerGrader.kt)
// ============================================================================
export type SpanishGradeStatus = 'EXACT' | 'CORRECT_WITH_ACCENT_WARNING' | 'ARTICLE_LAPSE' | 'INCORRECT';

export interface SpanishGradeResult {
  status: SpanishGradeStatus;
  isCorrect: boolean;
  isArticleLapse: boolean;
  expectedDisplay: string;
  accentWarning?: string;
  meaningChangingAccentError?: string;
  articleFeedback?: string;
  genderRuleHint?: string | null;
  suggestedRating: SrsRating;
}

const MEANING_PAIRS: Array<[string, string, string]> = [
  ['el', 'él', 'el (the) vs. él (he)'],
  ['tu', 'tú', 'tu (your) vs. tú (you)'],
  ['mi', 'mí', 'mi (my) vs. mí (me)'],
  ['si', 'sí', 'si (if) vs. sí (yes)'],
  ['se', 'sé', 'se (reflexive) vs. sé (I know)'],
  ['te', 'té', 'te (you) vs. té (tea)'],
  ['de', 'dé', 'de (of) vs. dé (give)'],
  ['mas', 'más', 'mas (but) vs. más (more)'],
  ['esta', 'está', 'esta (this) vs. está (is)'],
  ['papa', 'papá', 'papa (potato) vs. papá (dad)'],
  ['ano', 'año', 'ano vs. año (year)'],
  ['que', 'qué', 'que (that) vs. qué (what)'],
  ['como', 'cómo', 'como (like/as) vs. cómo (how)'],
  ['cuando', ' cuándo'.trim(), 'cuando (when) vs. cuándo (when?)'],
  ['donde', 'dónde', 'donde (where) vs. dónde (where?)'],
  ['quien', 'quién', 'quien (who) vs. quién (who?)'],
  ['cual', 'cuál', 'cual (which) vs. cuál (which?)'],
  ['cuanto', 'cuánto', 'cuanto (as much) vs. cuánto (how much?)'],
];

const MEANING_MAP = new Map<string, string>();
for (const [a, b, gloss] of MEANING_PAIRS) {
  MEANING_MAP.set(`${a}|${b}`, gloss);
  MEANING_MAP.set(`${b}|${a}`, gloss);
}

function normalizeBasic(raw: string): string {
  return raw
    .replace(/\u00A0/g, ' ')
    .trim()
    .toLowerCase()
    .replace(/\s+/g, ' ')
    .split(' ')
    .map((t) => t.replace(/^[.,;:!?¡¿"'‘’“”]+|[.,;:!?¡¿"'‘’“”]+$/g, ''))
    .filter(Boolean)
    .join(' ');
}

function compareWithAccents(userNorm: string, expectedNorm: string): {
  matched: boolean;
  accentWarning?: string;
  meaningChangingError?: string;
} {
  if (userNorm === expectedNorm) return { matched: true };
  const uTokens = userNorm.split(' ').filter(Boolean);
  const eTokens = expectedNorm.split(' ').filter(Boolean);
  if (uTokens.length !== eTokens.length) return { matched: false };

  const warnings: string[] = [];
  for (let i = 0; i < uTokens.length; i++) {
    const u = uTokens[i];
    const e = eTokens[i];
    if (u === e) continue;
    if (stripDiacritics(u) !== stripDiacritics(e)) return { matched: false };
    const meaning = MEANING_MAP.get(`${u}|${e}`);
    if (meaning) return { matched: false, meaningChangingError: `Accent changes meaning: ${meaning}` };
    warnings.push(`'${e}' (not '${u}')`);
  }
  return { matched: true, accentWarning: warnings.length ? warnings.join(', ') : undefined };
}

function makeGrade(
  status: SpanishGradeStatus,
  expectedDisplay: string,
  extra: Partial<SpanishGradeResult> = {},
): SpanishGradeResult {
  const isCorrect = status === 'EXACT' || status === 'CORRECT_WITH_ACCENT_WARNING';
  return {
    status,
    isCorrect,
    isArticleLapse: status === 'ARTICLE_LAPSE',
    expectedDisplay,
    suggestedRating: isCorrect ? 3 : 1,
    ...extra,
  };
}

function gradeText(userRaw: string, expectedRaw: string, expectedDisplay: string, hint: string | null) {
  const u = normalizeBasic(userRaw);
  const e = normalizeBasic(expectedRaw);
  if (!u) return makeGrade('INCORRECT', expectedDisplay, { genderRuleHint: hint });
  const cmp = compareWithAccents(u, e);
  if (cmp.meaningChangingError) {
    return makeGrade('INCORRECT', expectedDisplay, {
      meaningChangingAccentError: cmp.meaningChangingError,
      genderRuleHint: hint,
    });
  }
  if (cmp.matched) {
    return cmp.accentWarning
      ? makeGrade('CORRECT_WITH_ACCENT_WARNING', expectedDisplay, {
          accentWarning: `Correct! Watch the accent: ${cmp.accentWarning}`,
          genderRuleHint: hint,
        })
      : makeGrade('EXACT', expectedDisplay, { genderRuleHint: hint });
  }
  return makeGrade('INCORRECT', expectedDisplay, { genderRuleHint: hint });
}

export function gradeSpanishReview(
  item: SpanishVocabRow,
  stage: ReviewStage,
  selectedArticle: SpanishArticle | null,
  typedInput: string,
): SpanishGradeResult {
  const expected = displaySpanish(item);
  const cleaned = normalizeBasic(typedInput);

  if (stage === 1) {
    if (!cleaned) return makeGrade('INCORRECT', expected, { genderRuleHint: item.genderRuleHint });
    const itemArt = parseArticle(item.article);
    if (item.pos !== 'noun' || !itemArt) {
      return gradeText(typedInput, expected, expected, item.genderRuleHint);
    }
    const tokens = cleaned.split(' ').filter(Boolean);
    if (tokens[0] === 'él' && tokens.length >= 2) {
      return makeGrade('INCORRECT', expected, {
        meaningChangingAccentError: 'Accent changes meaning: el (the) vs. él (he)',
        genderRuleHint: item.genderRuleHint,
      });
    }
    const typedArt = tokens.length >= 2 ? parseArticle(tokens[0]) : null;
    const effectiveArt = typedArt ?? selectedArticle;
    const typedNoun = typedArt ? tokens.slice(1).join(' ') : cleaned;
    const cmp = compareWithAccents(typedNoun, normalizeBasic(item.lemma));
    if (cmp.meaningChangingError) {
      return makeGrade('INCORRECT', expected, {
        meaningChangingAccentError: cmp.meaningChangingError,
        genderRuleHint: item.genderRuleHint,
      });
    }
    if (cmp.matched) {
      if (!effectiveArt) {
        return makeGrade('ARTICLE_LAPSE', expected, {
          articleFeedback: `Include the article! Never practice bare nouns — expected '${expected}'.`,
          accentWarning: cmp.accentWarning ? `Also watch the accent: ${item.lemma}` : undefined,
          genderRuleHint: item.genderRuleHint,
        });
      }
      if (effectiveArt !== itemArt) {
        return makeGrade('ARTICLE_LAPSE', expected, {
          articleFeedback: `Right noun, wrong article: '${effectiveArt} ${item.lemma}' → should be '${expected}'.`,
          accentWarning: cmp.accentWarning ? `Also watch the accent: ${item.lemma}` : undefined,
          genderRuleHint: item.genderRuleHint,
        });
      }
      return cmp.accentWarning
        ? makeGrade('CORRECT_WITH_ACCENT_WARNING', expected, {
            accentWarning: `Correct! Watch the accent: ${expected}`,
            genderRuleHint: item.genderRuleHint,
          })
        : makeGrade('EXACT', expected, { genderRuleHint: item.genderRuleHint });
    }
    return makeGrade('INCORRECT', expected, { genderRuleHint: item.genderRuleHint });
  }

  // Stage 2 (Cloze) or Stage 3 (Production)
  const useSentence = stage === 3 && hasExampleSentence(item);
  const target = useSentence ? item.exampleSpanish : item.exampleClozeTarget || expected;
  const base = gradeText(typedInput, target, target, item.genderRuleHint);
  if (base.isCorrect || base.meaningChangingAccentError) return base;

  const itemArt = parseArticle(item.article);
  if (!useSentence && item.pos === 'noun' && itemArt) {
    const tokens = cleaned.split(' ').filter(Boolean);
    if (tokens.length === 1) {
      const cmp = compareWithAccents(tokens[0], normalizeBasic(item.lemma));
      if (cmp.matched && !cmp.meaningChangingError) {
        return makeGrade('ARTICLE_LAPSE', target, {
          articleFeedback: `Missing article! Expected '${target}' instead of bare '${item.lemma}'.`,
          genderRuleHint: item.genderRuleHint,
        });
      }
    } else if (tokens.length >= 2) {
      const givenArt = parseArticle(tokens[0]);
      if (givenArt && givenArt !== itemArt) {
        const cmp = compareWithAccents(tokens.slice(1).join(' '), normalizeBasic(item.lemma));
        if (cmp.matched && !cmp.meaningChangingError) {
          return makeGrade('ARTICLE_LAPSE', target, {
            articleFeedback: `Right noun, wrong article: '${givenArt} ${item.lemma}' → '${expected}'.`,
            genderRuleHint: item.genderRuleHint,
          });
        }
      }
    }
  }
  return base;
}

export function speakSpanish(text: string): void {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = 'es-ES';
    utter.rate = 0.92;
    window.speechSynthesis.speak(utter);
  } catch {
    // ignore unsupported TTS
  }
}
