import React, { useEffect, useMemo, useRef, useState } from 'react';
import { ArrowLeft, Check, RotateCw, Shuffle, Star, Volume2, X } from 'lucide-react';
import { localDb } from '../db/localDb';
import {
  buildQuizQuestions,
  gradeWrittenAnswer,
  shuffle,
  splitMatchRounds,
  type QuizDirection,
  type QuizQuestion,
  type QuizTypeMode,
} from '../domain/questions';
import { speakText } from '../domain/tts';
import type { Card, StudyMode } from '../types';

interface Props {
  mode: StudyMode;
  title: string;
  setIdForHistory: string;
  isRealSet: boolean;
  bestMatchMillis?: number;
  languageAName: string;
  languageBName: string;
  cardLanguageNames?: Map<string, { a: string; b: string }>;
  cards: Card[];
  onBack: () => void;
  onModeChange: (mode: StudyMode) => void;
}

export const StudyView: React.FC<Props> = ({
  mode,
  title,
  setIdForHistory,
  isRealSet,
  bestMatchMillis = 0,
  languageAName,
  languageBName,
  cardLanguageNames,
  cards,
  onBack,
  onModeChange,
}) => {
  return (
    <div className="stack-lg">
      <div className="row-between">
        <button className="btn btn-ghost btn-sm" onClick={onBack}>
          <ArrowLeft size={16} /> Back
        </button>
        <div style={{ textAlign: 'center' }}>
          <h2 style={{ fontSize: '1.2rem' }}>{title}</h2>
          <span style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>
            {languageAName} ↔ {languageBName} · {cards.length} cards
          </span>
        </div>
        <div className="chip-row">
          {(['flashcards', 'learn', 'match', 'test'] as StudyMode[]).map((m) => (
            <button
              key={m}
              className={`chip ${mode === m ? 'active' : ''}`}
              style={{ padding: '5px 10px', fontSize: '0.78rem' }}
              onClick={() => onModeChange(m)}
            >
              {m[0].toUpperCase() + m.slice(1)}
            </button>
          ))}
        </div>
      </div>

      {cards.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: 36 }}>
          <p>No cards available for this session.</p>
        </div>
      ) : mode === 'flashcards' ? (
        <FlashcardRunner
          cards={cards}
          title={title}
          setIdForHistory={setIdForHistory}
          isRealSet={isRealSet}
          languageAName={languageAName}
          languageBName={languageBName}
        />
      ) : mode === 'learn' ? (
        <LearnRunner
          cards={cards}
          title={title}
          setIdForHistory={setIdForHistory}
          isRealSet={isRealSet}
          languageAName={languageAName}
          languageBName={languageBName}
          cardLanguageNames={cardLanguageNames}
        />
      ) : mode === 'match' ? (
        <MatchRunner
          cards={cards}
          title={title}
          setIdForHistory={setIdForHistory}
          isRealSet={isRealSet}
          bestMatchMillis={bestMatchMillis}
        />
      ) : (
        <TestRunner
          cards={cards}
          title={title}
          setIdForHistory={setIdForHistory}
          isRealSet={isRealSet}
          languageAName={languageAName}
          languageBName={languageBName}
          cardLanguageNames={cardLanguageNames}
        />
      )}
    </div>
  );
};

// ============================================================================
// FLASHCARDS
// ============================================================================
const FlashcardRunner: React.FC<{
  cards: Card[];
  title: string;
  setIdForHistory: string;
  isRealSet: boolean;
  languageAName: string;
  languageBName: string;
}> = ({ cards, title, setIdForHistory, isRealSet, languageAName, languageBName }) => {
  const [deck, setDeck] = useState<Card[]>(cards);
  const [idx, setIdx] = useState(0);
  const [flipped, setFlipped] = useState(false);
  const [reversed, setReversed] = useState(false);
  const [starredOnly, setStarredOnly] = useState(false);
  const [grades, setGrades] = useState<Record<string, boolean>>({});
  const [finished, setFinished] = useState(false);
  const [dragX, setDragX] = useState(0);
  const touchStartX = useRef<number | null>(null);
  const startedAt = useRef(Date.now());

  const current = deck[idx];
  const starredCount = useMemo(() => cards.filter((c) => c.starred).length, [cards]);

  async function toggleCurrentStar() {
    if (!current || !isRealSet) return;
    const updated = await localDb.toggleCardStar(current.id);
    if (updated) {
      setDeck((prev) => prev.map((c) => (c.id === updated.id ? updated : c)));
    }
  }

  async function grade(correct: boolean) {
    if (!current || finished) return;
    const nextGrades = { ...grades, [current.id]: correct };
    setGrades(nextGrades);
    if (isRealSet) {
      void localDb.recordCardResult(current.id, current.setId, correct);
    }
    if (idx + 1 < deck.length) {
      setFlipped(false);
      setIdx(idx + 1);
    } else {
      setFinished(true);
      const correctCount = Object.values(nextGrades).filter(Boolean).length;
      const totalCount = deck.length;
      const scorePercent = totalCount > 0 ? Math.round((correctCount * 100) / totalCount) : 0;
      await localDb.logSession({
        id: crypto.randomUUID(),
        setId: setIdForHistory,
        setTitle: title,
        mode: 'flashcards',
        correctCount,
        totalCount,
        scorePercent,
        timestamp: Date.now(),
        durationSeconds: Math.max(1, Math.round((Date.now() - startedAt.current) / 1000)),
      });
    }
  }

  useEffect(() => {
    function onKey(e: KeyboardEvent) {
      if (finished || e.metaKey || e.ctrlKey) return;
      if (e.code === 'Space') {
        e.preventDefault();
        setFlipped((v) => !v);
      } else if (e.key === '1') {
        void grade(false);
      } else if (e.key === '2') {
        void grade(true);
      } else if ((e.key === 's' || e.key === 'S') && isRealSet) {
        void toggleCurrentStar();
      } else if ((e.key === 'a' || e.key === 'A') && current) {
        const text = flipped
          ? reversed ? current.languageA : current.languageB
          : reversed ? current.languageB : current.languageA;
        const lang = flipped
          ? reversed ? languageAName : languageBName
          : reversed ? languageBName : languageAName;
        speakText(text, lang);
      } else if (e.key === 'ArrowLeft' && idx > 0) {
        setFlipped(false);
        setIdx(idx - 1);
      } else if (e.key === 'ArrowRight' && idx + 1 < deck.length) {
        setFlipped(false);
        setIdx(idx + 1);
      }
    }
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  });

  function restart(subset: Card[]) {
    setDeck(subset);
    setIdx(0);
    setFlipped(false);
    setGrades({});
    setFinished(false);
    startedAt.current = Date.now();
  }

  if (finished) {
    const missed = deck.filter((c) => grades[c.id] === false);
    const right = deck.length - missed.length;
    const pct = Math.round((right * 100) / Math.max(1, deck.length));
    return (
      <div className="card stack-md" style={{ maxWidth: 640, margin: '0 auto', width: '100%', textAlign: 'center' }}>
        <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.8rem', fontWeight: 700, color: 'var(--primary)' }}>
          {pct}%
        </div>
        <h2>Deck Completed</h2>
        <p style={{ color: 'var(--ink-muted)' }}>
          You got {right} out of {deck.length} cards right.
        </p>
        <div className="row" style={{ justifyContent: 'center', flexWrap: 'wrap' }}>
          {missed.length > 0 && (
            <button className="btn btn-primary" onClick={() => restart(missed)}>
              Practice Missed ({missed.length})
            </button>
          )}
          <button className="btn btn-outline" onClick={() => restart(shuffle(cards))}>
            <Shuffle size={15} /> Shuffle & Retry All
          </button>
        </div>
      </div>
    );
  }

  const frontLang = reversed ? languageBName : languageAName;
  const backLang = reversed ? languageAName : languageBName;
  const frontText = reversed ? current.languageB : current.languageA;
  const backText = reversed ? current.languageA : current.languageB;

  return (
    <div className="stack-md" style={{ maxWidth: 640, margin: '0 auto', width: '100%' }}>
      <div className="progress-track">
        <div className="progress-fill" style={{ width: `${((idx + 1) / deck.length) * 100}%` }} />
      </div>
      <div className="row-between">
        <span style={{ fontWeight: 600, color: 'var(--ink-muted)' }}>
          Card {idx + 1} of {deck.length}
        </span>
        <div className="row" style={{ flexWrap: 'wrap' }}>
          {starredCount > 0 && (
            <button
              className={`btn btn-sm ${starredOnly ? 'btn-primary' : 'btn-ghost'}`}
              onClick={() => {
                const next = !starredOnly;
                setStarredOnly(next);
                restart(next ? cards.filter((c) => c.starred) : cards);
              }}
            >
              <Star size={14} fill={starredOnly ? 'currentColor' : 'none'} /> Starred ({starredCount})
            </button>
          )}
          <button className="btn btn-ghost btn-sm" onClick={() => setReversed((v) => !v)}>
            <RotateCw size={14} /> {reversed ? 'B → A' : 'A → B'}
          </button>
          <button className="btn btn-ghost btn-sm" onClick={() => restart(shuffle(deck))}>
            <Shuffle size={14} /> Shuffle
          </button>
        </div>
      </div>

      <div
        className="fc-scene"
        style={{
          transform: dragX !== 0 ? `translateX(${dragX}px) rotate(${dragX * 0.03}deg)` : undefined,
          transition: dragX === 0 ? 'transform 0.2s ease' : 'none',
        }}
        onTouchStart={(e) => {
          touchStartX.current = e.touches[0]?.clientX ?? null;
        }}
        onTouchMove={(e) => {
          if (touchStartX.current === null) return;
          const dx = (e.touches[0]?.clientX ?? 0) - touchStartX.current;
          setDragX(Math.max(-130, Math.min(130, dx)));
        }}
        onTouchEnd={() => {
          if (dragX > 75) void grade(true);
          else if (dragX < -75) void grade(false);
          touchStartX.current = null;
          setDragX(0);
        }}
        onClick={() => setFlipped((v) => !v)}
      >
        <div className={`fc-card ${flipped ? 'flipped' : ''}`}>
          <div className="fc-face">
            <div className="row-between" style={{ width: '100%' }}>
              <span className="badge">{frontLang}</span>
              <div className="row" onClick={(e) => e.stopPropagation()}>
                <button
                  className="btn btn-ghost btn-sm"
                  title="Listen (A)"
                  onClick={() => speakText(frontText, frontLang)}
                >
                  <Volume2 size={16} />
                </button>
                {isRealSet && (
                  <button
                    className="btn btn-ghost btn-sm"
                    title="Toggle star (S)"
                    onClick={() => void toggleCurrentStar()}
                  >
                    <Star
                      size={16}
                      fill={current.starred ? 'var(--primary)' : 'none'}
                      color={current.starred ? 'var(--primary)' : 'var(--ink-muted)'}
                    />
                  </button>
                )}
              </div>
            </div>
            <div className="fc-word">{frontText}</div>
            <span style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>
              Space flip · Swipe or 1/2 grade · A listen
            </span>
          </div>
          <div className="fc-face fc-back">
            <div className="row-between" style={{ width: '100%' }}>
              <span className="badge badge-secondary">{backLang}</span>
              <div className="row" onClick={(e) => e.stopPropagation()}>
                <button
                  className="btn btn-ghost btn-sm"
                  title="Listen (A)"
                  onClick={() => speakText(backText, backLang)}
                >
                  <Volume2 size={16} />
                </button>
                {isRealSet && (
                  <button
                    className="btn btn-ghost btn-sm"
                    title="Toggle star (S)"
                    onClick={() => void toggleCurrentStar()}
                  >
                    <Star
                      size={16}
                      fill={current.starred ? 'var(--primary)' : 'none'}
                      color={current.starred ? 'var(--primary)' : 'var(--ink-muted)'}
                    />
                  </button>
                )}
              </div>
            </div>
            <div className="stack-sm">
              <div className="fc-word">{backText}</div>
              {current.notes && <p style={{ color: 'var(--ink-muted)', fontSize: '0.92rem' }}>{current.notes}</p>}
            </div>
            <span style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>1 = Missed · 2 = Got it right · S = Star</span>
          </div>
        </div>
      </div>

      <div className="grid-2">
        <button className="btn btn-danger btn-lg" onClick={() => void grade(false)}>
          <X size={18} /> Got it wrong (1)
        </button>
        <button className="btn btn-secondary btn-lg" onClick={() => void grade(true)}>
          <Check size={18} /> Got it right (2)
        </button>
      </div>
    </div>
  );
};

// ============================================================================
// LEARN MASTERY MODE
// ============================================================================
const LearnRunner: React.FC<{
  cards: Card[];
  title: string;
  setIdForHistory: string;
  isRealSet: boolean;
  languageAName: string;
  languageBName: string;
  cardLanguageNames?: Map<string, { a: string; b: string }>;
}> = ({ cards, title, setIdForHistory, isRealSet, languageAName, languageBName, cardLanguageNames }) => {
  const [queue, setQueue] = useState<QuizQuestion[]>(() =>
    buildQuizQuestions({ cards, mode: 'mixed', direction: 'A_TO_B', languageAName, languageBName, cardLanguageNames }),
  );
  const [mastered, setMastered] = useState(0);
  const [attempts, setAttempts] = useState(0);
  const [correctAttempts, setCorrectAttempts] = useState(0);
  const [typed, setTyped] = useState('');
  const [feedback, setFeedback] = useState<{ ok: boolean; answer: string; notes: string } | null>(null);
  const startedAt = useRef(Date.now());
  const loggedRef = useRef(false);

  const current = queue[0];

  function submitAnswer(isCorrect: boolean) {
    if (!current || feedback) return;
    setAttempts((a) => a + 1);
    if (isCorrect) setCorrectAttempts((c) => c + 1);
    if (isRealSet) void localDb.recordCardResult(current.cardId, current.setId, isCorrect);
    setFeedback({ ok: isCorrect, answer: current.answer, notes: current.notes });
  }

  function nextCard() {
    if (!current || !feedback) return;
    const rest = queue.slice(1);
    if (feedback.ok) {
      setMastered((m) => m + 1);
      setQueue(rest);
      if (rest.length === 0 && !loggedRef.current) {
        loggedRef.current = true;
        const pct = Math.round((correctAttempts * 100) / Math.max(1, attempts));
        void localDb.logSession({
          id: crypto.randomUUID(),
          setId: setIdForHistory,
          setTitle: title,
          mode: 'learn',
          correctCount: correctAttempts,
          totalCount: Math.max(1, attempts),
          scorePercent: pct,
          timestamp: Date.now(),
          durationSeconds: Math.max(1, Math.round((Date.now() - startedAt.current) / 1000)),
        });
      }
    } else {
      const insertAt = Math.min(2, rest.length);
      rest.splice(insertAt, 0, { ...current, uid: crypto.randomUUID() });
      setQueue(rest);
    }
    setFeedback(null);
    setTyped('');
  }

  if (!current) {
    return (
      <div className="card stack-md" style={{ maxWidth: 600, margin: '0 auto', textAlign: 'center' }}>
        <h2>All {cards.length} Cards Mastered!</h2>
        <p style={{ color: 'var(--ink-muted)' }}>
          Accuracy: {Math.round((correctAttempts * 100) / Math.max(1, attempts))}% across {attempts} answers.
        </p>
        <button
          className="btn btn-primary"
          onClick={() => {
            loggedRef.current = false;
            startedAt.current = Date.now();
            setMastered(0);
            setAttempts(0);
            setCorrectAttempts(0);
            setQueue(buildQuizQuestions({ cards, mode: 'mixed', direction: 'A_TO_B', languageAName, languageBName, cardLanguageNames }));
          }}
        >
          Practice Again
        </button>
      </div>
    );
  }

  return (
    <div className="card stack-md" style={{ maxWidth: 640, margin: '0 auto', width: '100%' }}>
      <div className="row-between">
        <span className="badge badge-secondary">Mastered {mastered} / {cards.length}</span>
        <span style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>{queue.length} remaining</span>
      </div>
      <div className="progress-track">
        <div className="progress-fill" style={{ width: `${(mastered / Math.max(1, cards.length)) * 100}%` }} />
      </div>

      <span className="label">{current.promptLabel}</span>
      <h2 style={{ fontSize: '1.6rem' }}>{current.prompt}</h2>

      {current.kind === 'choice' && current.options ? (
        <div className="grid-2">
          {current.options.map((opt) => (
            <button
              key={opt}
              className="btn btn-outline"
              style={{ justifyContent: 'flex-start', padding: '13px 14px' }}
              disabled={Boolean(feedback)}
              onClick={() => submitAnswer(opt === current.answer)}
            >
              {opt}
            </button>
          ))}
        </div>
      ) : (
        <form
          className="row"
          onSubmit={(e) => {
            e.preventDefault();
            if (feedback) nextCard();
            else submitAnswer(gradeWrittenAnswer(typed, current.answer));
          }}
        >
          <input
            className="input"
            value={typed}
            onChange={(e) => setTyped(e.target.value)}
            placeholder="Type translation…"
            disabled={Boolean(feedback)}
            autoFocus
          />
          {!feedback && (
            <button type="submit" className="btn btn-primary">Check</button>
          )}
        </form>
      )}

      {feedback && (
        <div className={`alert ${feedback.ok ? 'alert-ok' : 'alert-err'} stack-sm`}>
          <strong>{feedback.ok ? 'Correct!' : 'Not quite — we’ll ask again soon'}</strong>
          <div>Answer: <strong>{feedback.answer}</strong></div>
          {feedback.notes && <div style={{ fontSize: '0.84rem', opacity: 0.9 }}>{feedback.notes}</div>}
          <button className="btn btn-primary btn-sm" style={{ alignSelf: 'flex-start' }} onClick={nextCard}>
            Continue
          </button>
        </div>
      )}
    </div>
  );
};

// ============================================================================
// MATCH GAME
// ============================================================================
interface MatchTile {
  uid: string;
  cardId: string;
  side: 'a' | 'b';
  text: string;
}

const MatchRunner: React.FC<{
  cards: Card[];
  title: string;
  setIdForHistory: string;
  isRealSet: boolean;
  bestMatchMillis: number;
}> = ({ cards, title, setIdForHistory, isRealSet, bestMatchMillis }) => {
  const [rounds, setRounds] = useState<Card[][]>(() => splitMatchRounds(shuffle(cards), 5));
  const [roundIdx, setRoundIdx] = useState(0);
  const [matchedIds, setMatchedIds] = useState<Set<string>>(new Set());
  const [selected, setSelected] = useState<MatchTile | null>(null);
  const [wrongPair, setWrongPair] = useState<string[]>([]);
  const [mistakes, setMistakes] = useState(0);
  const [elapsedMs, setElapsedMs] = useState(0);
  const [won, setWon] = useState(false);
  const [newRecord, setNewRecord] = useState(false);
  const startRef = useRef(Date.now());

  const tiles = useMemo(() => {
    const chunk = rounds[roundIdx] ?? [];
    const list: MatchTile[] = [];
    for (const c of chunk) {
      list.push({ uid: `${c.id}-a`, cardId: c.id, side: 'a', text: c.languageA });
      list.push({ uid: `${c.id}-b`, cardId: c.id, side: 'b', text: c.languageB });
    }
    return shuffle(list);
  }, [rounds, roundIdx]);

  useEffect(() => {
    if (won) return;
    const id = window.setInterval(() => setElapsedMs(Date.now() - startRef.current), 100);
    return () => window.clearInterval(id);
  }, [won]);

  async function tapTile(tile: MatchTile) {
    if (matchedIds.has(tile.cardId) || wrongPair.length > 0) return;
    if (!selected) {
      setSelected(tile);
      return;
    }
    if (selected.uid === tile.uid) {
      setSelected(null);
      return;
    }
    if (selected.cardId === tile.cardId && selected.side !== tile.side) {
      const nextMatched = new Set(matchedIds);
      nextMatched.add(tile.cardId);
      setMatchedIds(nextMatched);
      setSelected(null);

      const roundCards = rounds[roundIdx] ?? [];
      if (nextMatched.size >= roundCards.length) {
        if (roundIdx + 1 < rounds.length) {
          setRoundIdx(roundIdx + 1);
          setMatchedIds(new Set());
        } else {
          const finalMs = Date.now() - startRef.current;
          setElapsedMs(finalMs);
          setWon(true);
          if (isRealSet && (bestMatchMillis === 0 || finalMs < bestMatchMillis)) {
            setNewRecord(true);
            await localDb.updateBestMatch(setIdForHistory, finalMs);
          }
          const total = cards.length;
          const correct = Math.max(0, total - mistakes);
          await localDb.logSession({
            id: crypto.randomUUID(),
            setId: setIdForHistory,
            setTitle: title,
            mode: 'match',
            correctCount: correct,
            totalCount: total,
            scorePercent: Math.round((correct * 100) / Math.max(1, total)),
            timestamp: Date.now(),
            durationSeconds: Math.max(1, Math.round(finalMs / 1000)),
          });
        }
      }
    } else {
      setMistakes((m) => m + 1);
      setWrongPair([selected.uid, tile.uid]);
      setSelected(null);
      window.setTimeout(() => setWrongPair([]), 450);
    }
  }

  function restart() {
    setRounds(splitMatchRounds(shuffle(cards), 5));
    setRoundIdx(0);
    setMatchedIds(new Set());
    setSelected(null);
    setWrongPair([]);
    setMistakes(0);
    setElapsedMs(0);
    setWon(false);
    setNewRecord(false);
    startRef.current = Date.now();
  }

  if (won) {
    return (
      <div className="card stack-md" style={{ maxWidth: 520, margin: '0 auto', textAlign: 'center' }}>
        <h2>Set Cleared!</h2>
        <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.5rem', fontWeight: 700, color: 'var(--primary)' }}>
          {(elapsedMs / 1000).toFixed(1)}s
        </div>
        {newRecord && <span className="badge badge-secondary" style={{ alignSelf: 'center' }}>New Personal Best!</span>}
        <p style={{ color: 'var(--ink-muted)' }}>Mistakes: {mistakes}</p>
        <button className="btn btn-primary" onClick={restart}>Play Again</button>
      </div>
    );
  }

  return (
    <div className="stack-md">
      <div className="row-between">
        <span className="badge badge-primary">Time: {(elapsedMs / 1000).toFixed(1)}s</span>
        <span className="badge">Round {roundIdx + 1} / {rounds.length}</span>
        {bestMatchMillis > 0 && <span className="badge badge-secondary">Best: {(bestMatchMillis / 1000).toFixed(1)}s</span>}
      </div>
      <div className="match-grid">
        {tiles.map((tile) => {
          const isMatched = matchedIds.has(tile.cardId);
          const isSelected = selected?.uid === tile.uid;
          const isWrong = wrongPair.includes(tile.uid);
          return (
            <button
              key={tile.uid}
              className={`match-tile ${isMatched ? 'matched' : ''} ${isSelected ? 'selected' : ''} ${isWrong ? 'wrong' : ''}`}
              onClick={() => void tapTile(tile)}
            >
              {tile.text}
            </button>
          );
        })}
      </div>
    </div>
  );
};

// ============================================================================
// TEST / QUIZ MODE
// ============================================================================
interface TestAnswerRecord {
  question: QuizQuestion;
  userAnswer: string;
  correct: boolean;
}

const TestRunner: React.FC<{
  cards: Card[];
  title: string;
  setIdForHistory: string;
  isRealSet: boolean;
  languageAName: string;
  languageBName: string;
  cardLanguageNames?: Map<string, { a: string; b: string }>;
}> = ({ cards, title, setIdForHistory, isRealSet, languageAName, languageBName, cardLanguageNames }) => {
  const [quizMode, setQuizMode] = useState<QuizTypeMode>('mixed');
  const [direction, setDirection] = useState<QuizDirection>('A_TO_B');
  const [questions, setQuestions] = useState<QuizQuestion[] | null>(null);
  const [idx, setIdx] = useState(0);
  const [typed, setTyped] = useState('');
  const [records, setRecords] = useState<TestAnswerRecord[]>([]);
  const [currentFeedback, setCurrentFeedback] = useState<TestAnswerRecord | null>(null);
  const [sessionId, setSessionId] = useState<string | null>(null);
  const startedAt = useRef(Date.now());

  function start(subset: Card[]) {
    setQuestions(
      buildQuizQuestions({
        cards: subset,
        mode: quizMode,
        direction,
        languageAName,
        languageBName,
        cardLanguageNames,
      }),
    );
    setIdx(0);
    setTyped('');
    setRecords([]);
    setCurrentFeedback(null);
    setSessionId(null);
    startedAt.current = Date.now();
  }

  if (!questions) {
    return (
      <div className="card stack-md" style={{ maxWidth: 560, margin: '0 auto', width: '100%' }}>
        <h2>Quiz Setup</h2>
        <div>
          <label className="label">Question Types</label>
          <div className="chip-row">
            {([
              ['mixed', 'Mixed'],
              ['choice', 'Multiple Choice'],
              ['written', 'Written Only'],
            ] as const).map(([val, label]) => (
              <button key={val} className={`chip ${quizMode === val ? 'active' : ''}`} onClick={() => setQuizMode(val)}>
                {label}
              </button>
            ))}
          </div>
        </div>
        <div>
          <label className="label">Direction</label>
          <div className="chip-row">
            <button className={`chip ${direction === 'A_TO_B' ? 'active' : ''}`} onClick={() => setDirection('A_TO_B')}>
              {languageAName} → {languageBName}
            </button>
            <button className={`chip ${direction === 'B_TO_A' ? 'active' : ''}`} onClick={() => setDirection('B_TO_A')}>
              {languageBName} → {languageAName}
            </button>
          </div>
        </div>
        <button className="btn btn-primary btn-lg" onClick={() => start(cards)}>
          Start Test ({cards.length} questions)
        </button>
      </div>
    );
  }

  const finished = idx >= questions.length;
  if (finished) {
    const correctCount = records.filter((r) => r.correct).length;
    const pct = Math.round((correctCount * 100) / Math.max(1, records.length));
    const missedCardIds = new Set(records.filter((r) => !r.correct).map((r) => r.question.cardId));
    const missedCards = cards.filter((c) => missedCardIds.has(c.id));

    async function overrideRight(recIdx: number) {
      const updated = records.map((r, i) => (i === recIdx ? { ...r, correct: true } : r));
      setRecords(updated);
      const nextRight = updated.filter((r) => r.correct).length;
      const nextPct = Math.round((nextRight * 100) / Math.max(1, updated.length));
      if (sessionId) await localDb.updateSessionScore(sessionId, nextRight, nextPct);
    }

    return (
      <div className="stack-md" style={{ maxWidth: 680, margin: '0 auto', width: '100%' }}>
        <div className="card stack-sm" style={{ textAlign: 'center' }}>
          <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.8rem', fontWeight: 700, color: 'var(--primary)' }}>
            {pct}%
          </div>
          <h2>Test Results</h2>
          <p style={{ color: 'var(--ink-muted)' }}>
            {correctCount} of {records.length} correct
          </p>
          <div className="row" style={{ justifyContent: 'center', flexWrap: 'wrap', marginTop: 8 }}>
            {missedCards.length > 0 && (
              <button className="btn btn-primary" onClick={() => start(missedCards)}>
                Retry Missed ({missedCards.length})
              </button>
            )}
            <button className="btn btn-outline" onClick={() => setQuestions(null)}>
              New Test
            </button>
          </div>
        </div>

        <div className="stack-sm">
          {records.map((r, i) => (
            <div key={r.question.uid} className={`alert ${r.correct ? 'alert-ok' : 'alert-err'} row-between`}>
              <div>
                <strong>{r.question.prompt}</strong> → <strong>{r.question.answer}</strong>
                {!r.correct && <div style={{ fontSize: '0.84rem' }}>Your answer: {r.userAnswer || '(blank)'}</div>}
              </div>
              {!r.correct && (
                <button className="btn btn-sm btn-outline" onClick={() => void overrideRight(i)}>
                  I was right
                </button>
              )}
            </div>
          ))}
        </div>
      </div>
    );
  }

  const activeQuestions = questions;
  const q = activeQuestions[idx];

  function submit(userAnswer: string, isCorrect: boolean) {
    if (currentFeedback) return;
    if (isRealSet) void localDb.recordCardResult(q.cardId, q.setId, isCorrect);
    setCurrentFeedback({ question: q, userAnswer, correct: isCorrect });
  }

  async function advance() {
    if (!currentFeedback) return;
    const nextRecords = [...records, currentFeedback];
    setRecords(nextRecords);
    setCurrentFeedback(null);
    setTyped('');
    const nextIdx = idx + 1;
    setIdx(nextIdx);

    if (nextIdx >= activeQuestions.length) {
      const right = nextRecords.filter((r) => r.correct).length;
      const sid = crypto.randomUUID();
      setSessionId(sid);
      await localDb.logSession({
        id: sid,
        setId: setIdForHistory,
        setTitle: title,
        mode: 'test',
        correctCount: right,
        totalCount: nextRecords.length,
        scorePercent: Math.round((right * 100) / Math.max(1, nextRecords.length)),
        timestamp: Date.now(),
        durationSeconds: Math.max(1, Math.round((Date.now() - startedAt.current) / 1000)),
      });
    }
  }

  return (
    <div className="card stack-md" style={{ maxWidth: 640, margin: '0 auto', width: '100%' }}>
      <div className="row-between">
        <span className="badge">Question {idx + 1} / {questions.length}</span>
        <span className="badge badge-secondary">
          Score: {records.filter((r) => r.correct).length} / {records.length}
        </span>
      </div>
      <div className="progress-track">
        <div className="progress-fill" style={{ width: `${((idx + 1) / questions.length) * 100}%` }} />
      </div>

      <span className="label">{q.promptLabel}</span>
      <h2 style={{ fontSize: '1.6rem' }}>{q.prompt}</h2>

      {q.kind === 'choice' && q.options ? (
        <div className="grid-2">
          {q.options.map((opt, optIdx) => (
            <button
              key={opt}
              className="btn btn-outline"
              style={{ justifyContent: 'flex-start', padding: '13px 14px' }}
              disabled={Boolean(currentFeedback)}
              onClick={() => submit(opt, opt === q.answer)}
            >
              <span className="badge" style={{ marginRight: 6 }}>{optIdx + 1}</span>
              {opt}
            </button>
          ))}
        </div>
      ) : (
        <form
          className="row"
          onSubmit={(e) => {
            e.preventDefault();
            if (currentFeedback) void advance();
            else submit(typed, gradeWrittenAnswer(typed, q.answer));
          }}
        >
          <input
            className="input"
            value={typed}
            onChange={(e) => setTyped(e.target.value)}
            placeholder="Type your answer…"
            disabled={Boolean(currentFeedback)}
            autoFocus
          />
          {!currentFeedback && (
            <button type="submit" className="btn btn-primary">Check</button>
          )}
        </form>
      )}

      {currentFeedback && (
        <div className={`alert ${currentFeedback.correct ? 'alert-ok' : 'alert-err'} stack-sm`}>
          <strong>{currentFeedback.correct ? 'Correct!' : 'Incorrect'}</strong>
          <div>Expected: <strong>{q.answer}</strong></div>
          {q.notes && <div style={{ fontSize: '0.84rem' }}>{q.notes}</div>}
          <button className="btn btn-primary btn-sm" style={{ alignSelf: 'flex-start' }} onClick={() => void advance()}>
            {idx + 1 < questions.length ? 'Next Question' : 'View Results'}
          </button>
        </div>
      )}
    </div>
  );
};
