import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { recordCardResultPolicy } from '../src/domain/difficultWords.ts';
import { gradeWrittenAnswer, splitMatchRounds } from '../src/domain/questions.ts';
import {
  fastTrackCognate,
  gradeSpanishReview,
  resolveStudyScope,
  scheduleFsrs,
  stageFor,
} from '../src/domain/spanish/fsrs.ts';
import { defaultSpanishSeedItems } from '../src/domain/spanish/seedData.ts';
import { calculateStreak } from '../src/domain/streak.ts';
import { parseVocabJson } from '../src/domain/vocabJson.ts';
import type { LibrarySet } from '../src/types.ts';

describe('PWA Domain Logic', () => {
  it('schedules FSRS reviews, boosts cognates, and enforces article lapses', () => {
    const seeds = defaultSpanishSeedItems('2026-12-19T10:00:00.000Z');
    const problema = seeds.find((s) => s.lemma === 'problema')!;
    assert.equal(stageFor(problema), 1);

    const good = scheduleFsrs(problema, 3, {
      nowMs: Date.parse('2026-12-19T10:00:00.000Z'),
      isCognate: true,
    });
    // Cognate boost pushes stability >= 4.0 -> Stage 2 immediately!
    assert.ok(good.nextState.stability >= 4.0);
    assert.equal(stageFor(good.nextState), 2);

    // Article lapse caps interval to <= 1d and flags requeue
    const lapse = scheduleFsrs(problema, 4, {
      nowMs: Date.parse('2026-12-19T10:00:00.000Z'),
      articleLapse: true,
    });
    assert.equal(lapse.requeueInSession, true);
    assert.ok(lapse.intervalDays <= 1);

    // Fast-track cognate jumps directly into Stage 2 with >= 5d interval
    const fast = fastTrackCognate(problema, Date.parse('2026-12-19T10:00:00.000Z'));
    assert.ok(fast.intervalDays >= 5);
    assert.equal(stageFor(fast.nextState), 2);
  });

  it('grades Spanish nouns strictly for articles and meaning-changing accents', () => {
    const seeds = defaultSpanishSeedItems();
    const problema = seeds.find((s) => s.lemma === 'problema')!;
    const dia = seeds.find((s) => s.lemma === 'día')!;

    assert.equal(gradeSpanishReview(problema, 1, null, 'el problema').status, 'EXACT');
    assert.equal(gradeSpanishReview(problema, 1, 'el', 'problema').status, 'EXACT');
    assert.equal(gradeSpanishReview(problema, 1, null, 'problema').status, 'ARTICLE_LAPSE');
    assert.equal(gradeSpanishReview(problema, 1, 'la', 'problema').status, 'ARTICLE_LAPSE');
    assert.equal(gradeSpanishReview(problema, 1, null, 'él problema').status, 'INCORRECT');
    assert.equal(gradeSpanishReview(dia, 1, null, 'el dia').status, 'CORRECT_WITH_ACCENT_WARNING');
  });

  it('sorts units in natural curriculum order and applies up_to_unit scope', () => {
    const mkSet = (id: string, title: string): LibrarySet => ({
      set: {
        id,
        title,
        description: '',
        languageAName: 'German',
        languageBName: 'Spanish',
        createdAt: 1000,
        updatedAt: 1000,
        bestMatchMillis: 0,
      },
      cards: [],
    });
    const sets = [mkSet('u10', 'Unit 10'), mkSet('u2', 'Unit 2'), mkSet('u1', 'Unit 1')];
    const resolved = resolveStudyScope(sets, {
      mode: 'up_to_unit',
      studiedUpToSetId: 'u2',
      selectedSetIds: [],
      includeStarterDeck: true,
      updatedAt: 0,
    });
    assert.deepEqual(
      resolved.orderedUnits.map((u) => u.set.title),
      ['Unit 1', 'Unit 2', 'Unit 10'],
    );
    assert.deepEqual(
      resolved.includedUnits.map((u) => u.set.title),
      ['Unit 1', 'Unit 2'],
    );
  });

  it('tracks Difficult Words and graduates after 2 consecutive right answers', () => {
    let st = recordCardResultPolicy(null, 'c1', 's1', false, 1000);
    assert.equal(st.isDifficult, false);
    st = recordCardResultPolicy(st, 'c1', 's1', false, 2000);
    assert.equal(st.isDifficult, true);
    st = recordCardResultPolicy(st, 'c1', 's1', true, 3000);
    assert.equal(st.isDifficult, true);
    st = recordCardResultPolicy(st, 'c1', 's1', true, 4000);
    assert.equal(st.isDifficult, false);
  });

  it('computes streaks, match rounds, written grading, and flexible VocabJson imports', () => {
    const day = 86_400_000;
    const base = new Date(2026, 11, 19, 12, 0, 0).getTime();
    const streak = calculateStreak(
      [
        { id: '1', setId: 's', setTitle: 'S', mode: 'test', correctCount: 5, totalCount: 5, scorePercent: 100, timestamp: base, durationSeconds: 20, updatedAt: base },
        { id: '2', setId: 's', setTitle: 'S', mode: 'test', correctCount: 5, totalCount: 5, scorePercent: 100, timestamp: base - day, durationSeconds: 20, updatedAt: base - day },
      ],
      base,
    );
    assert.equal(streak.currentStreak, 2);
    assert.equal(streak.bestStreak, 2);

    // Avoid degenerate 1-card final round for 6 items -> [3, 3]
    const rounds = splitMatchRounds([1, 2, 3, 4, 5, 6], 5);
    assert.deepEqual(rounds, [[1, 2, 3], [4, 5, 6]]);

    assert.equal(gradeWrittenAnswer('el dia', 'el día'), true);
    assert.equal(gradeWrittenAnswer('train station', 'station; train station'), true);

    const parsed = parseVocabJson('```json\n[["das Haus","la casa","f."],["der Tag","el día"]]\n```', 'Sample');
    assert.equal(parsed.length, 1);
    assert.equal(parsed[0].cards.length, 2);
  });
});
