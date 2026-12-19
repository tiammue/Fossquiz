import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  BookOpen,
  CheckSquare,
  Flame,
  GraduationCap,
  Layers,
  Plus,
  Search,
  Square,
  Upload,
} from 'lucide-react';
import { calculateStreak } from '../domain/streak';
import type { LibrarySet, StudyMode, StudySession } from '../types';

interface Props {
  library: LibrarySet[];
  sessions: StudySession[];
  difficultCount: number;
  spanishDueCount: number;
  spanishNewCount: number;
  onOpenSet: (setId: string) => void;
  onCreateSet: () => void;
  onImport: () => void;
  onOpenSpanish: () => void;
  onOpenDifficult: () => void;
  onOpenBasics: () => void;
  onStudyMulti: (mode: StudyMode, setIds: string[]) => void;
  onMergeSets: (setIds: string[]) => void;
}

export const HomeView: React.FC<Props> = ({
  library,
  sessions,
  difficultCount,
  spanishDueCount,
  spanishNewCount,
  onOpenSet,
  onCreateSet,
  onImport,
  onOpenSpanish,
  onOpenDifficult,
  onOpenBasics,
  onStudyMulti,
  onMergeSets,
}) => {
  const [query, setQuery] = useState('');
  const [selectMode, setSelectMode] = useState(false);
  const [selectedIds, setSelectedIds] = useState<string[]>([]);

  const streak = useMemo(() => calculateStreak(sessions), [sessions]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return library;
    return library.filter(
      ({ set }) =>
        set.title.toLowerCase().includes(q) ||
        set.description.toLowerCase().includes(q) ||
        set.languageAName.toLowerCase().includes(q) ||
        set.languageBName.toLowerCase().includes(q),
    );
  }, [library, query]);

  function toggleSelect(id: string) {
    setSelectedIds((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));
  }

  return (
    <div className="stack-lg">
      {/* Top Hero Cards: Streak & Spanish FSRS */}
      <div className="grid-2">
        <div className="hero-card stack-sm">
          <div className="row-between">
            <span className="badge badge-primary">
              <Flame size={14} /> Daily Streak
            </span>
            <span style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>
              Best: {streak.bestStreak}d · {streak.totalSessions} sessions
            </span>
          </div>
          <div className="row" style={{ alignItems: 'baseline', gap: 10 }}>
            <span style={{ fontFamily: 'var(--font-serif)', fontSize: '2.3rem', fontWeight: 700, color: 'var(--primary)' }}>
              {streak.currentStreak}
            </span>
            <span style={{ color: 'var(--ink-muted)', fontWeight: 600 }}>
              {streak.currentStreak === 1 ? 'day' : 'days'} · {streak.cardsToday} cards today
            </span>
          </div>
          <p style={{ fontSize: '0.88rem', color: 'var(--ink-muted)' }}>
            {streak.studiedToday
              ? 'Great work — you already studied today!'
              : 'Complete any quick session to keep your streak alive.'}
          </p>
        </div>

        <div className="spanish-hero stack-sm card-hover" onClick={onOpenSpanish}>
          <div className="row-between">
            <span className="badge badge-secondary">
              <GraduationCap size={14} /> Spanish FSRS SRS
            </span>
            <span className="badge">{spanishDueCount} due · {spanishNewCount} new</span>
          </div>
          <h2 style={{ fontSize: '1.35rem' }}>Daily Spanish Session</h2>
          <p style={{ fontSize: '0.88rem', color: 'var(--ink-muted)' }}>
            3-stage FSRS review with gender articles, contextual cloze, cognates & unit scope synced with Android.
          </p>
        </div>
      </div>

      {/* Quick Shortcuts */}
      <div className="grid-2">
        <div className="card card-hover row-between" onClick={onOpenDifficult}>
          <div className="row">
            <AlertTriangle size={22} color="var(--primary)" />
            <div>
              <h3 style={{ fontSize: '1.05rem' }}>Difficult Words</h3>
              <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                Auto-tracked missed words that graduate after 2 correct answers
              </p>
            </div>
          </div>
          <span className="badge badge-primary">{difficultCount}</span>
        </div>

        <div className="card card-hover row-between" onClick={onOpenBasics}>
          <div className="row">
            <BookOpen size={22} color="var(--secondary)" />
            <div>
              <h3 style={{ fontSize: '1.05rem' }}>Basics & Grammar</h3>
              <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                Colors, numbers, pronouns, Tempus, Ser vs. Estar & more
              </p>
            </div>
          </div>
          <span className="badge badge-secondary">6 langs</span>
        </div>
      </div>

      {/* Library Header */}
      <div className="stack-md">
        <div className="row-between">
          <div>
            <h2>Your Study Sets</h2>
            <p style={{ color: 'var(--ink-muted)', fontSize: '0.9rem' }}>
              {library.length} {library.length === 1 ? 'set' : 'sets'} stored offline & synced
            </p>
          </div>
          <div className="row" style={{ flexWrap: 'wrap' }}>
            {library.length >= 2 && (
              <button
                className={`btn btn-sm ${selectMode ? 'btn-secondary' : 'btn-outline'}`}
                onClick={() => {
                  setSelectMode((v) => !v);
                  setSelectedIds([]);
                }}
              >
                <Layers size={15} /> {selectMode ? 'Cancel Multi-Unit' : 'Multi-Unit Study'}
              </button>
            )}
            <button className="btn btn-sm btn-outline" onClick={onImport}>
              <Upload size={15} /> Import JSON
            </button>
            <button className="btn btn-sm btn-primary" onClick={onCreateSet}>
              <Plus size={16} /> New Set
            </button>
          </div>
        </div>

        {selectMode && (
          <div className="card row-between" style={{ borderColor: 'var(--secondary)' }}>
            <span style={{ fontWeight: 600 }}>
              {selectedIds.length} {selectedIds.length === 1 ? 'set' : 'sets'} selected
            </span>
            <div className="row" style={{ flexWrap: 'wrap' }}>
              {(['flashcards', 'learn', 'match', 'test'] as StudyMode[]).map((m) => (
                <button
                  key={m}
                  className="btn btn-sm btn-secondary"
                  disabled={selectedIds.length === 0}
                  onClick={() => onStudyMulti(m, selectedIds)}
                >
                  {m[0].toUpperCase() + m.slice(1)}
                </button>
              ))}
              {selectedIds.length >= 2 && (
                <button
                  className="btn btn-sm btn-outline"
                  onClick={() => {
                    onMergeSets(selectedIds);
                    setSelectMode(false);
                    setSelectedIds([]);
                  }}
                >
                  Merge into New Set
                </button>
              )}
            </div>
          </div>
        )}

        {/* Search */}
        <div style={{ position: 'relative' }}>
          <Search
            size={17}
            style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)', color: 'var(--ink-muted)' }}
          />
          <input
            className="input"
            style={{ paddingLeft: 38 }}
            placeholder="Search sets by title, description, or language…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>

        {/* Sets Grid */}
        {filtered.length === 0 ? (
          <div className="card stack-md" style={{ textAlign: 'center', padding: 36 }}>
            <h3>{library.length === 0 ? 'No study sets yet' : 'No matching sets'}</h3>
            <p style={{ color: 'var(--ink-muted)' }}>
              Create a vocabulary set, import a JSON file, or sync with your Android app.
            </p>
            <div className="row" style={{ justifyContent: 'center' }}>
              <button className="btn btn-primary" onClick={onCreateSet}>
                <Plus size={16} /> Create Set
              </button>
              <button className="btn btn-outline" onClick={onImport}>
                <Upload size={16} /> Import JSON
              </button>
            </div>
          </div>
        ) : (
          <div className="grid-2">
            {filtered.map(({ set, cards }) => {
              const selected = selectedIds.includes(set.id);
              return (
                <div
                  key={set.id}
                  className="card card-hover stack-sm"
                  style={selected ? { borderColor: 'var(--secondary)', borderWidth: 2 } : undefined}
                  onClick={() => (selectMode ? toggleSelect(set.id) : onOpenSet(set.id))}
                >
                  <div className="row-between">
                    <h3 style={{ fontSize: '1.15rem' }}>{set.title}</h3>
                    {selectMode ? (
                      selected ? <CheckSquare size={20} color="var(--secondary)" /> : <Square size={20} color="var(--ink-muted)" />
                    ) : (
                      <span className="badge badge-primary">{cards.length} cards</span>
                    )}
                  </div>
                  {set.description && (
                    <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>{set.description}</p>
                  )}
                  <div className="row-between" style={{ marginTop: 4 }}>
                    <span className="badge">
                      {set.languageAName} ↔ {set.languageBName}
                    </span>
                    {set.bestMatchMillis > 0 && (
                      <span style={{ fontSize: '0.78rem', color: 'var(--ink-muted)' }}>
                        Best Match: {(set.bestMatchMillis / 1000).toFixed(1)}s
                      </span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
