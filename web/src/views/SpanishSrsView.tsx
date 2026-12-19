import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  FastForward,
  Play,
  RotateCcw,
  SlidersHorizontal,
  Volume2,
  Zap,
} from 'lucide-react';
import { localDb } from '../db/localDb';
import {
  adaptUnitsToSpanishVocab,
  buildDailySessionPlan,
  buildPracticeAheadPlan,
  displaySpanish,
  fastTrackCognate,
  gradeSpanishReview,
  hasExampleSentence,
  parseWordGlosses,
  resolveStudyScope,
  scheduleFsrs,
  speakSpanish,
  stageFor,
  type SpanishGradeResult,
} from '../domain/spanish/fsrs';
import type {
  DailyStudyScope,
  LibrarySet,
  SpanishArticle,
  SpanishVocabRow,
  SrsRating,
} from '../types';

interface Props {
  library: LibrarySet[];
  spanishRows: SpanishVocabRow[];
  scope: DailyStudyScope;
  onToast: (msg: string) => void;
}

export const SpanishSrsView: React.FC<Props> = ({ library, spanishRows, scope, onToast }) => {
  const [reviewQueue, setReviewQueue] = useState<SpanishVocabRow[] | null>(null);
  const [showScopeConfig, setShowScopeConfig] = useState(false);
  const [maxDue, setMaxDue] = useState<number>(() => Number(localStorage.getItem('fq_es_max_due') || 20));
  const [maxNew, setMaxNew] = useState<number>(() => Number(localStorage.getItem('fq_es_max_new') || 8));

  const snapshot = useMemo(() => {
    const resolved = resolveStudyScope(library, scope);
    const persisted = new Map(spanishRows.map((r) => [r.id, r]));
    const unitItems = adaptUnitsToSpanishVocab(resolved.includedUnits, persisted);
    const starterItems = resolved.includeStarterDeck
      ? spanishRows.filter((r) => !r.sourceSetId)
      : [];
    const combined = [...unitItems, ...starterItems];
    const dailyPlan = buildDailySessionPlan(combined, { maxDue, maxNew });

    // 7-day due forecast
    const now = new Date();
    const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
    const forecast = Array.from({ length: 7 }, (_, i) => {
      const dayStart = todayStart + i * 86400000;
      const dayEnd = dayStart + 86400000;
      const dueCount = combined.filter((item) => {
        if (item.reps <= 0) return false;
        const dueMs = Date.parse(item.dueDate);
        if (Number.isNaN(dueMs)) return i === 0;
        return i === 0 ? dueMs < dayEnd : dueMs >= dayStart && dueMs < dayEnd;
      }).length;
      const label = i === 0 ? 'Today' : new Date(dayStart).toLocaleDateString(undefined, { weekday: 'short' });
      return { label, dueCount };
    });

    return { resolved, combined, dailyPlan, forecast };
  }, [library, spanishRows, scope, maxDue, maxNew]);

  async function setUpToUnit(setId: string | null) {
    await localDb.setDailyStudyScope({
      ...scope,
      mode: 'up_to_unit',
      studiedUpToSetId: setId,
    });
  }

  async function toggleCustomUnit(setId: string) {
    const base =
      scope.mode === 'custom_units'
        ? new Set(scope.selectedSetIds)
        : new Set(snapshot.resolved.includedUnitIds);
    if (base.has(setId)) base.delete(setId);
    else base.add(setId);
    await localDb.setDailyStudyScope({
      ...scope,
      mode: 'custom_units',
      selectedSetIds: Array.from(base),
    });
  }

  async function toggleStarter() {
    await localDb.setDailyStudyScope({
      ...scope,
      includeStarterDeck: !scope.includeStarterDeck,
    });
  }

  async function handleReset() {
    if (!confirm('Reset all Spanish FSRS review progress? This will sync to Android as well.')) return;
    await localDb.resetSpanishProgress();
    onToast('Spanish SRS progress reset');
  }

  if (reviewQueue) {
    return (
      <SpanishReviewSession
        initialQueue={reviewQueue}
        onFinish={() => setReviewQueue(null)}
        onToast={onToast}
      />
    );
  }

  const stageCounts = snapshot.combined.reduce(
    (acc, item) => {
      const st = stageFor(item);
      acc[st]++;
      return acc;
    },
    { 1: 0, 2: 0, 3: 0 } as Record<1 | 2 | 3, number>,
  );

  return (
    <div className="stack-lg">
      <div className="spanish-hero stack-md">
        <div className="row-between">
          <div>
            <span className="badge badge-secondary">FSRS-4.5 Spaced Repetition</span>
            <h1 style={{ marginTop: 6 }}>Spanish SRS (DE → ES)</h1>
            <p style={{ color: 'var(--ink-muted)', marginTop: 4 }}>
              Scope: <strong>{snapshot.resolved.summaryLabel}</strong> · {snapshot.combined.length} active items
            </p>
          </div>
          <button className="btn btn-outline btn-sm" onClick={() => setShowScopeConfig((v) => !v)}>
            <SlidersHorizontal size={15} /> {showScopeConfig ? 'Hide Scope' : 'Studied Up To…'}
          </button>
        </div>

        <div className="grid-3">
          <div className="card" style={{ padding: 14 }}>
            <span className="label">Due Today</span>
            <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2rem', fontWeight: 700, color: 'var(--primary)' }}>
              {snapshot.dailyPlan.totalDueAvailable}
            </div>
          </div>
          <div className="card" style={{ padding: 14 }}>
            <span className="label">New Available</span>
            <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2rem', fontWeight: 700, color: 'var(--secondary)' }}>
              {snapshot.dailyPlan.totalNewAvailable}
            </div>
          </div>
          <div className="card" style={{ padding: 14 }}>
            <span className="label">Stages (S1 / S2 / S3)</span>
            <div style={{ fontFamily: 'var(--font-serif)', fontSize: '1.5rem', fontWeight: 700 }}>
              {stageCounts[1]} / {stageCounts[2]} / {stageCounts[3]}
            </div>
          </div>
        </div>

        <div className="row" style={{ flexWrap: 'wrap' }}>
          <button
            className="btn btn-primary btn-lg"
            disabled={snapshot.dailyPlan.queue.length === 0}
            onClick={() => setReviewQueue(snapshot.dailyPlan.queue)}
          >
            <Play size={18} /> Start Daily Session ({snapshot.dailyPlan.queue.length} cards)
          </button>
          <button
            className="btn btn-outline"
            disabled={snapshot.combined.length === 0}
            onClick={() => setReviewQueue(buildPracticeAheadPlan(snapshot.combined, 10).queue)}
          >
            <FastForward size={16} /> Practice Ahead (10)
          </button>
          <button className="btn btn-ghost btn-sm" onClick={() => void handleReset()}>
            <RotateCcw size={15} /> Reset Progress
          </button>
        </div>
      </div>

      {/* 7-Day Review Forecast & Session Limits */}
      <div className="grid-2">
        <div className="card stack-sm">
          <div className="row-between">
            <h3>7-Day Review Forecast</h3>
            <span style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>Upcoming FSRS workload</span>
          </div>
          {(() => {
            const maxF = Math.max(1, ...snapshot.forecast.map((f) => f.dueCount));
            return (
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8, alignItems: 'end', height: 96, paddingTop: 8 }}>
                {snapshot.forecast.map((f, i) => (
                  <div key={i} style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4, height: '100%', justifyContent: 'flex-end' }}>
                    <span style={{ fontSize: '0.72rem', color: 'var(--ink-muted)' }}>{f.dueCount || ''}</span>
                    <div
                      style={{
                        width: '100%',
                        maxWidth: 28,
                        height: `${Math.max(5, (f.dueCount / maxF) * 58)}px`,
                        background: i === 0 ? 'var(--primary)' : f.dueCount > 0 ? 'var(--secondary)' : 'var(--surface-variant)',
                        borderRadius: 6,
                      }}
                    />
                    <span style={{ fontSize: '0.72rem', color: 'var(--ink-muted)' }}>{f.label}</span>
                  </div>
                ))}
              </div>
            );
          })()}
        </div>

        <div className="card stack-sm">
          <h3>Daily Session Limits</h3>
          <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
            Tune how many due & new cards appear in each daily review session.
          </p>
          <div className="grid-2">
            <div>
              <label className="label">Max Due Cards ({maxDue})</label>
              <input
                type="range"
                min={5}
                max={60}
                step={5}
                value={maxDue}
                onChange={(e) => {
                  const v = Number(e.target.value);
                  setMaxDue(v);
                  localStorage.setItem('fq_es_max_due', String(v));
                }}
                style={{ width: '100%' }}
              />
            </div>
            <div>
              <label className="label">Max New Cards ({maxNew})</label>
              <input
                type="range"
                min={0}
                max={30}
                step={2}
                value={maxNew}
                onChange={(e) => {
                  const v = Number(e.target.value);
                  setMaxNew(v);
                  localStorage.setItem('fq_es_max_new', String(v));
                }}
                style={{ width: '100%' }}
              />
            </div>
          </div>
        </div>
      </div>

      {/* Unit Scope Selector (Studied Up To / Custom Units + Starter Deck) */}
      {showScopeConfig && (
        <div className="card stack-md">
          <div className="row-between">
            <div>
              <h3>Daily Session Unit Scope</h3>
              <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
                Synced with Android — choose how far you have studied in your curriculum.
              </p>
            </div>
            <label className="row" style={{ cursor: 'pointer', fontWeight: 600, fontSize: '0.88rem' }}>
              <input type="checkbox" checked={scope.includeStarterDeck} onChange={() => void toggleStarter()} />
              Include Starter Deck (20 core nouns)
            </label>
          </div>

          <div className="chip-row">
            <button
              className={`chip ${scope.mode === 'up_to_unit' ? 'active' : ''}`}
              onClick={() => void setUpToUnit(scope.studiedUpToSetId)}
            >
              Studied Up To Unit
            </button>
            <button
              className={`chip ${scope.mode === 'custom_units' ? 'active' : ''}`}
              onClick={() =>
                void localDb.setDailyStudyScope({
                  ...scope,
                  mode: 'custom_units',
                  selectedSetIds:
                    scope.selectedSetIds.length > 0
                      ? scope.selectedSetIds
                      : Array.from(snapshot.resolved.includedUnitIds),
                })
              }
            >
              Custom Unit Selection
            </button>
          </div>

          {snapshot.resolved.orderedUnits.length === 0 ? (
            <p style={{ color: 'var(--ink-muted)', fontSize: '0.9rem' }}>
              Import or create vocabulary sets to include curriculum units here.
            </p>
          ) : scope.mode === 'up_to_unit' ? (
            <div className="chip-row">
              {snapshot.resolved.orderedUnits.map((unit, idx) => {
                const included = snapshot.resolved.studiedUpToIndex !== null && idx <= snapshot.resolved.studiedUpToIndex;
                const isCutoff = snapshot.resolved.studiedUpToIndex === idx;
                return (
                  <button
                    key={unit.set.id}
                    className={`chip ${isCutoff ? 'active' : ''}`}
                    style={included && !isCutoff ? { borderColor: 'var(--secondary)', color: 'var(--secondary)' } : undefined}
                    onClick={() => void setUpToUnit(unit.set.id)}
                  >
                    {idx + 1}. {unit.set.title} ({unit.cards.length})
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="chip-row">
              {snapshot.resolved.orderedUnits.map((unit) => {
                const active = snapshot.resolved.includedUnitIds.has(unit.set.id);
                return (
                  <button
                    key={unit.set.id}
                    className={`chip ${active ? 'active' : ''}`}
                    onClick={() => void toggleCustomUnit(unit.set.id)}
                  >
                    {unit.set.title} ({unit.cards.length})
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* Deck Preview Table */}
      <div className="stack-sm">
        <h3>Active Vocabulary ({snapshot.combined.length})</h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Spanish</th>
                <th>German</th>
                <th>Unit</th>
                <th>Stage</th>
                <th>Stability</th>
              </tr>
            </thead>
            <tbody>
              {snapshot.combined.slice(0, 60).map((item) => {
                const st = stageFor(item);
                const isMasc = item.article === 'el' || item.article === 'los';
                const isFem = item.article === 'la' || item.article === 'las';
                return (
                  <tr key={item.id}>
                    <td>
                      <span className={`badge ${isMasc ? 'badge-masc' : isFem ? 'badge-fem' : ''}`}>
                        {displaySpanish(item)}
                      </span>
                    </td>
                    <td>{item.germanTranslation}</td>
                    <td style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>
                      {item.sourceSetTitle || 'Starter Deck'}
                    </td>
                    <td>Stage {st}</td>
                    <td>{item.reps > 0 ? `${item.stability.toFixed(1)}d` : 'New'}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

// ============================================================================
// INTERACTIVE 3-STAGE FSRS REVIEW SESSION
// ============================================================================
const SpanishReviewSession: React.FC<{
  initialQueue: SpanishVocabRow[];
  onFinish: () => void;
  onToast: (msg: string) => void;
}> = ({ initialQueue, onFinish, onToast }) => {
  const [queue, setQueue] = useState<SpanishVocabRow[]>(initialQueue);
  const [idx, setIdx] = useState(0);
  const [selectedArticle, setSelectedArticle] = useState<SpanishArticle | null>(null);
  const [typed, setTyped] = useState('');
  const [gradeResult, setGradeResult] = useState<SpanishGradeResult | null>(null);
  const [showGlosses, setShowGlosses] = useState(false);
  const [correctCount, setCorrectCount] = useState(0);
  const [totalRated, setTotalRated] = useState(0);
  const startedAt = useRef(Date.now());
  const inputRef = useRef<HTMLInputElement | null>(null);

  const current = queue[idx];
  const stage = current ? stageFor(current) : 1;

  function insertAccent(ch: string) {
    const el = inputRef.current;
    if (!el) {
      setTyped((v) => v + ch);
      return;
    }
    const start = el.selectionStart ?? typed.length;
    const end = el.selectionEnd ?? typed.length;
    const next = typed.slice(0, start) + ch + typed.slice(end);
    setTyped(next);
    window.requestAnimationFrame(() => {
      el.focus();
      el.setSelectionRange(start + ch.length, start + ch.length);
    });
  }

  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (!current) return;
      if (e.altKey && (e.key === 'a' || e.key === 'A')) {
        e.preventDefault();
        speakSpanish(stage === 3 && hasExampleSentence(current) ? current.exampleSpanish : displaySpanish(current));
        return;
      }
      if (!gradeResult) return;
      if (e.key === '1' || e.key === '2' || e.key === '3' || e.key === '4') {
        e.preventDefault();
        void applyRating(Number(e.key) as SrsRating);
      }
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  });

  function handleCheck(e: React.FormEvent) {
    e.preventDefault();
    if (!current || gradeResult) return;
    const res = gradeSpanishReview(current, stage, selectedArticle, typed);
    setGradeResult(res);
    speakSpanish(stage === 3 && hasExampleSentence(current) ? current.exampleSpanish : displaySpanish(current));
  }

  async function applyRating(rating: SrsRating) {
    if (!current) return;
    const articleLapse = Boolean(gradeResult?.isArticleLapse);
    const scheduled = scheduleFsrs(current, rating, {
      isCognate: current.isCognate,
      articleLapse,
    });
    const updated: SpanishVocabRow = {
      ...current,
      ...scheduled.nextState,
      updatedAt: Date.now(),
    };
    await localDb.upsertSpanishVocab(updated);

    const nextRated = totalRated + 1;
    const nextCorrect = correctCount + (rating >= 3 && !articleLapse ? 1 : 0);
    setTotalRated(nextRated);
    setCorrectCount(nextCorrect);

    const nextQueue = [...queue];
    if (scheduled.requeueInSession) {
      const insertAt = Math.min(idx + 4, nextQueue.length);
      nextQueue.splice(insertAt, 0, updated);
      setQueue(nextQueue);
    }

    advanceOrFinish(nextIdx(idx), nextQueue.length, nextCorrect, nextRated);
  }

  async function handleFastTrack() {
    if (!current) return;
    const scheduled = fastTrackCognate(current);
    const updated: SpanishVocabRow = {
      ...current,
      ...scheduled.nextState,
      updatedAt: Date.now(),
    };
    await localDb.upsertSpanishVocab(updated);
    onToast(`Fast-tracked cognate (${scheduled.intervalLabel})`);
    const nextRated = totalRated + 1;
    const nextCorrect = correctCount + 1;
    setTotalRated(nextRated);
    setCorrectCount(nextCorrect);
    advanceOrFinish(idx + 1, queue.length, nextCorrect, nextRated);
  }

  function nextIdx(cur: number) {
    return cur + 1;
  }

  function advanceOrFinish(next: number, len: number, corr: number, tot: number) {
    setSelectedArticle(null);
    setTyped('');
    setGradeResult(null);
    setShowGlosses(false);
    setIdx(next);

    if (next >= len && tot > 0) {
      void localDb.logSession({
        id: crypto.randomUUID(),
        setId: 'spanish-srs-core',
        setTitle: 'Spanish SRS (DE → ES)',
        mode: 'spanish_srs',
        correctCount: corr,
        totalCount: tot,
        scorePercent: Math.round((corr * 100) / tot),
        timestamp: Date.now(),
        durationSeconds: Math.max(1, Math.round((Date.now() - startedAt.current) / 1000)),
      });
    }
  }

  if (!current) {
    return (
      <div className="card stack-md" style={{ maxWidth: 560, margin: '0 auto', textAlign: 'center' }}>
        <h2>Spanish Session Complete!</h2>
        <p style={{ color: 'var(--ink-muted)' }}>
          Reviewed {totalRated} cards ({Math.round((correctCount * 100) / Math.max(1, totalRated))}% accuracy). Progress synced!
        </p>
        <button className="btn btn-primary" onClick={onFinish}>Back to Dashboard</button>
      </div>
    );
  }

  const glosses = parseWordGlosses(current);
  const isNoun = current.pos === 'noun' && Boolean(current.article);
  const useSentence = hasExampleSentence(current);
  const clozeParts = useSentence
    ? (() => {
        const target = current.exampleClozeTarget;
        const pos = current.exampleSpanish.toLowerCase().indexOf(target.toLowerCase());
        if (pos < 0) return null;
        return {
          before: current.exampleSpanish.slice(0, pos),
          after: current.exampleSpanish.slice(pos + target.length),
        };
      })()
    : null;

  const previews = ([1, 2, 3, 4] as SrsRating[]).map((r) => ({
    rating: r,
    label: ['', 'Again', 'Hard', 'Good', 'Easy'][r],
    interval: scheduleFsrs(current, r, {
      isCognate: current.isCognate,
      articleLapse: Boolean(gradeResult?.isArticleLapse),
    }).intervalLabel,
  }));

  return (
    <div className="stack-md" style={{ maxWidth: 680, margin: '0 auto', width: '100%' }}>
      <div className="row-between">
        <button className="btn btn-ghost btn-sm" onClick={onFinish}>
          <ArrowLeft size={16} /> End Session
        </button>
        <span className="badge badge-secondary">
          Stage {stage} · {stage === 1 ? 'Article + Meaning' : stage === 2 ? 'Contextual Cloze' : 'Free Production'}
        </span>
        <span className="badge">{idx + 1} / {queue.length}</span>
      </div>

      <div className="progress-track">
        <div className="progress-fill" style={{ width: `${((idx + 1) / queue.length) * 100}%` }} />
      </div>

      <div className="card stack-md">
        <div className="row-between">
          <span className="badge">{current.sourceSetTitle || 'Starter Deck'}</span>
          <div className="row">
            {current.isCognate && stage === 1 && !gradeResult && (
              <button className="btn btn-sm btn-outline" onClick={() => void handleFastTrack()}>
                <Zap size={14} /> Known Cognate
              </button>
            )}
            <button
              className="btn btn-ghost btn-sm"
              onClick={() => speakSpanish(stage === 3 && useSentence ? current.exampleSpanish : displaySpanish(current))}
              title="Listen (Spanish TTS)"
            >
              <Volume2 size={17} />
            </button>
          </div>
        </div>

        {/* Prompt */}
        {stage === 1 && (
          <div className="stack-sm">
            <span className="label">Translate into Spanish {isNoun ? '(include article!)' : ''}</span>
            <h2 style={{ fontSize: '1.8rem' }}>{current.germanTranslation}</h2>
            {current.englishTranslation && (
              <span style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>EN: {current.englishTranslation}</span>
            )}
            {current.contextNotes && (
              <span style={{ color: 'var(--ink-muted)', fontSize: '0.85rem' }}>{current.contextNotes}</span>
            )}
          </div>
        )}

        {stage === 2 && (
          <div className="stack-sm">
            <span className="label">Complete the Spanish context</span>
            {clozeParts ? (
              <h2 style={{ fontSize: '1.45rem' }}>
                {clozeParts.before}
                <span style={{ borderBottom: '2px solid var(--primary)', padding: '0 14px', color: 'var(--primary)' }}>
                  ____
                </span>
                {clozeParts.after}
              </h2>
            ) : (
              <h2 style={{ fontSize: '1.6rem' }}>{current.germanTranslation}</h2>
            )}
            {current.exampleGerman && (
              <p style={{ color: 'var(--ink-muted)' }}>{current.exampleGerman}</p>
            )}
          </div>
        )}

        {stage === 3 && (
          <div className="stack-sm">
            <span className="label">Produce the full Spanish {useSentence ? 'sentence' : 'phrase'}</span>
            <h2 style={{ fontSize: '1.5rem' }}>{useSentence ? current.exampleGerman : current.germanTranslation}</h2>
          </div>
        )}

        {/* Word-by-word gloss toggle */}
        {glosses.length > 0 && (
          <div>
            <button className="btn btn-ghost btn-sm" onClick={() => setShowGlosses((v) => !v)}>
              {showGlosses ? 'Hide word hints' : 'Show word-by-word hints'}
            </button>
            {showGlosses && (
              <div className="chip-row" style={{ marginTop: 8 }}>
                {glosses.map((g, i) => (
                  <span key={i} className="badge">
                    {g.germanWord} = {g.isClozeTarget && !gradeResult ? '___' : g.spanishWord}
                    {g.grammarNote ? ` (${g.grammarNote})` : ''}
                  </span>
                ))}
              </div>
            )}
          </div>
        )}

        {/* Stage 1 Article Chips */}
        {stage === 1 && isNoun && !gradeResult && (
          <div className="chip-row">
            {(['el', 'la', 'los', 'las'] as SpanishArticle[]).map((art) => (
              <button
                key={art}
                type="button"
                className={`chip ${selectedArticle === art ? 'active' : ''}`}
                onClick={() => setSelectedArticle(selectedArticle === art ? null : art)}
              >
                {art}
              </button>
            ))}
          </div>
        )}

        {/* Input Form + Spanish Accent Toolbar */}
        {!gradeResult ? (
          <div className="stack-sm">
            <form onSubmit={handleCheck} className="row">
              <input
                ref={inputRef}
                className="input"
                value={typed}
                onChange={(e) => setTyped(e.target.value)}
                placeholder={
                  stage === 1 && isNoun
                    ? selectedArticle
                      ? `${selectedArticle} ...`
                      : 'Type article + noun (e.g. el problema)'
                    : 'Type Spanish answer…'
                }
                autoFocus
              />
              <button type="submit" className="btn btn-primary">Check</button>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() =>
                  setGradeResult(gradeSpanishReview(current, stage, selectedArticle, ''))
                }
              >
                Reveal
              </button>
            </form>
            <div className="chip-row" style={{ gap: 6 }}>
              {['á', 'é', 'í', 'ó', 'ú', 'ü', 'ñ', '¿', '¡'].map((ch) => (
                <button
                  key={ch}
                  type="button"
                  className="chip"
                  style={{ padding: '4px 10px', fontSize: '0.88rem' }}
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => insertAccent(ch)}
                >
                  {ch}
                </button>
              ))}
            </div>
          </div>
        ) : (
          <div className="stack-md">
            <div
              className={`alert ${
                gradeResult.isCorrect
                  ? 'alert-ok'
                  : gradeResult.isArticleLapse
                    ? 'alert-warn'
                    : 'alert-err'
              } stack-sm`}
            >
              <strong>
                {gradeResult.status === 'EXACT'
                  ? 'Exact match!'
                  : gradeResult.status === 'CORRECT_WITH_ACCENT_WARNING'
                    ? 'Correct (check accent)'
                    : gradeResult.isArticleLapse
                      ? 'Article Lapse — right noun, check gender!'
                      : 'Keep practicing'}
              </strong>
              <div style={{ fontSize: '1.15rem', fontWeight: 700 }}>{gradeResult.expectedDisplay}</div>
              {gradeResult.accentWarning && <div>{gradeResult.accentWarning}</div>}
              {gradeResult.meaningChangingAccentError && <div>{gradeResult.meaningChangingAccentError}</div>}
              {gradeResult.articleFeedback && <div>{gradeResult.articleFeedback}</div>}
              {gradeResult.genderRuleHint && (
                <div style={{ fontSize: '0.86rem', opacity: 0.92 }}>Rule: {gradeResult.genderRuleHint}</div>
              )}
              {useSentence && (
                <div style={{ fontSize: '0.88rem', marginTop: 4 }}>
                  <em>{current.exampleSpanish}</em> — {current.exampleGerman}
                </div>
              )}
            </div>

            <div>
              <span className="label">Rate recall — press 1–4 (FSRS next interval)</span>
              <div className="grid-4">
                {previews.map((p) => (
                  <button
                    key={p.rating}
                    className={`btn ${
                      p.rating === 1
                        ? 'btn-danger'
                        : p.rating === gradeResult.suggestedRating
                          ? 'btn-primary'
                          : 'btn-outline'
                    }`}
                    onClick={() => void applyRating(p.rating)}
                  >
                    <span>{p.rating}. {p.label}</span>
                    <span style={{ opacity: 0.8, fontSize: '0.78rem' }}>{p.interval}</span>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
