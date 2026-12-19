import React, { useMemo, useState } from 'react';
import { Trash2 } from 'lucide-react';
import { localDb } from '../db/localDb';
import { calculateStreak } from '../domain/streak';
import type { LibrarySet, StudySession } from '../types';

interface Props {
  sessions: StudySession[];
  library: LibrarySet[];
  onToast: (msg: string) => void;
}

export const HistoryView: React.FC<Props> = ({ sessions, library, onToast }) => {
  const [setFilter, setSetFilter] = useState('');
  const [modeFilter, setModeFilter] = useState('');

  const filtered = useMemo(
    () =>
      sessions.filter(
        (s) => (!setFilter || s.setId === setFilter) && (!modeFilter || s.mode === modeFilter),
      ),
    [sessions, setFilter, modeFilter],
  );

  const streak = useMemo(() => calculateStreak(sessions), [sessions]);
  const avgScore = useMemo(() => {
    if (filtered.length === 0) return 0;
    return Math.round(filtered.reduce((a, s) => a + s.scorePercent, 0) / filtered.length);
  }, [filtered]);

  const totalCards = useMemo(() => filtered.reduce((a, s) => a + s.totalCount, 0), [filtered]);
  const totalCorrect = useMemo(() => filtered.reduce((a, s) => a + s.correctCount, 0), [filtered]);
  const totalWrong = Math.max(0, totalCards - totalCorrect);

  // Last 7 days bar data
  const last7Days = useMemo(() => {
    const out: Array<{ label: string; cards: number }> = [];
    const now = new Date();
    for (let i = 6; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      const start = d.getTime();
      const end = start + 86400000;
      const cards = filtered
        .filter((s) => s.timestamp >= start && s.timestamp < end)
        .reduce((a, s) => a + s.totalCount, 0);
      out.push({
        label: d.toLocaleDateString(undefined, { weekday: 'short' }),
        cards,
      });
    }
    return out;
  }, [filtered]);

  const trendPoints = useMemo(() => [...filtered].slice(0, 14).reverse(), [filtered]);

  // 12-week (84 days) activity heatmap
  const heatmapDays = useMemo(() => {
    const out: Array<{ key: string; label: string; cards: number; sessions: number }> = [];
    const now = new Date();
    const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
    const map = new Map<string, { cards: number; sessions: number }>();
    for (const s of filtered) {
      const d = new Date(s.timestamp);
      const k = `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
      const cur = map.get(k) ?? { cards: 0, sessions: 0 };
      cur.cards += s.totalCount;
      cur.sessions += 1;
      map.set(k, cur);
    }
    for (let i = 83; i >= 0; i--) {
      const dt = new Date(todayStart - i * 86400000);
      const k = `${dt.getFullYear()}-${dt.getMonth()}-${dt.getDate()}`;
      const val = map.get(k) ?? { cards: 0, sessions: 0 };
      out.push({
        key: k,
        label: dt.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }),
        cards: val.cards,
        sessions: val.sessions,
      });
    }
    return out;
  }, [filtered]);

  async function handleClear() {
    if (!confirm('Clear all study history? Deletions will sync to Android.')) return;
    await localDb.clearHistory();
    onToast('Study history cleared');
  }

  const maxDayCards = Math.max(1, ...last7Days.map((d) => d.cards));
  const correctRatio = totalCards > 0 ? totalCorrect / totalCards : 0;
  const donutDash = 2 * Math.PI * 36;

  return (
    <div className="stack-lg">
      <div className="row-between">
        <div>
          <h1>History & Analytics</h1>
          <p style={{ color: 'var(--ink-muted)' }}>Performance trends, accuracy, and streaks across Android & Web.</p>
        </div>
        {sessions.length > 0 && (
          <button className="btn btn-sm btn-danger" onClick={() => void handleClear()}>
            <Trash2 size={14} /> Clear All
          </button>
        )}
      </div>

      <div className="row" style={{ flexWrap: 'wrap' }}>
        <select className="select" style={{ maxWidth: 260 }} value={setFilter} onChange={(e) => setSetFilter(e.target.value)}>
          <option value="">All Sets</option>
          {library.map(({ set }) => (
            <option key={set.id} value={set.id}>{set.title}</option>
          ))}
          <option value="spanish-srs-core">Spanish SRS</option>
        </select>
        <select className="select" style={{ maxWidth: 200 }} value={modeFilter} onChange={(e) => setModeFilter(e.target.value)}>
          <option value="">All Modes</option>
          <option value="flashcards">Flashcards</option>
          <option value="test">Test / Quiz</option>
          <option value="learn">Learn</option>
          <option value="match">Match</option>
          <option value="spanish_srs">Spanish SRS</option>
        </select>
      </div>

      <div className="grid-3">
        <div className="card">
          <span className="label">Average Score</span>
          <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.1rem', fontWeight: 700, color: 'var(--primary)' }}>
            {avgScore}%
          </div>
          <span style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>{totalCorrect} / {totalCards} cards right</span>
        </div>
        <div className="card">
          <span className="label">Sessions</span>
          <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.1rem', fontWeight: 700, color: 'var(--secondary)' }}>
            {filtered.length}
          </div>
          <span style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>{totalCards} cards reviewed</span>
        </div>
        <div className="card">
          <span className="label">Study Streak</span>
          <div style={{ fontFamily: 'var(--font-serif)', fontSize: '2.1rem', fontWeight: 700, color: 'var(--primary)' }}>
            {streak.currentStreak}d
          </div>
          <span style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>Best streak: {streak.bestStreak} days</span>
        </div>
      </div>

      {/* Charts */}
      <div className="grid-2">
        <div className="card stack-sm">
          <h3>Score Trend</h3>
          {trendPoints.length < 2 ? (
            <p style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>Complete at least 2 sessions to view trend.</p>
          ) : (
            <svg viewBox="0 0 320 120" style={{ width: '100%', height: 130 }}>
              <polyline
                fill="none"
                stroke="var(--primary)"
                strokeWidth="3"
                strokeLinecap="round"
                strokeLinejoin="round"
                points={trendPoints
                  .map((p, i) => {
                    const x = 12 + (i * 296) / (trendPoints.length - 1);
                    const y = 108 - (p.scorePercent / 100) * 92;
                    return `${x},${y}`;
                  })
                  .join(' ')}
              />
              {trendPoints.map((p, i) => {
                const x = 12 + (i * 296) / (trendPoints.length - 1);
                const y = 108 - (p.scorePercent / 100) * 92;
                return <circle key={p.id} cx={x} cy={y} r="4" fill="var(--secondary)" />;
              })}
            </svg>
          )}
        </div>

        <div className="card stack-sm">
          <h3>Right vs. Wrong</h3>
          <div className="row" style={{ gap: 20 }}>
            <svg width="100" height="100" viewBox="0 0 100 100">
              <circle cx="50" cy="50" r="36" fill="none" stroke="var(--error-soft)" strokeWidth="14" />
              <circle
                cx="50"
                cy="50"
                r="36"
                fill="none"
                stroke="var(--secondary)"
                strokeWidth="14"
                strokeDasharray={`${donutDash * correctRatio} ${donutDash}`}
                transform="rotate(-90 50 50)"
              />
              <text x="50" y="54" textAnchor="middle" fontSize="15" fontWeight="700" fill="var(--ink)">
                {Math.round(correctRatio * 100)}%
              </text>
            </svg>
            <div className="stack-sm">
              <span className="badge badge-secondary">Correct: {totalCorrect}</span>
              <span className="badge badge-error">Missed: {totalWrong}</span>
            </div>
          </div>
        </div>
      </div>

      {/* 12-Week Study Heatmap */}
      <div className="card stack-sm">
        <div className="row-between">
          <h3>12-Week Consistency Heatmap</h3>
          <span style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>Last 84 days</span>
        </div>
        <div
          style={{
            display: 'grid',
            gridTemplateRows: 'repeat(7, 14px)',
            gridAutoFlow: 'column',
            gap: 4,
            overflowX: 'auto',
            paddingBottom: 4,
          }}
        >
          {heatmapDays.map((d) => {
            const bg =
              d.cards === 0
                ? 'var(--surface-variant)'
                : d.cards < 10
                  ? 'color-mix(in srgb, var(--secondary) 35%, var(--surface))'
                  : d.cards < 25
                    ? 'color-mix(in srgb, var(--secondary) 68%, var(--surface))'
                    : 'var(--secondary)';
            return (
              <div
                key={d.key}
                title={`${d.label}: ${d.cards} cards (${d.sessions} sessions)`}
                style={{
                  width: 14,
                  height: 14,
                  borderRadius: 3,
                  background: bg,
                }}
              />
            );
          })}
        </div>
      </div>

      {/* 7-day activity */}
      <div className="card stack-sm">
        <h3>Last 7 Days Activity</h3>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8, alignItems: 'end', height: 110, paddingTop: 10 }}>
          {last7Days.map((d, i) => (
            <div key={i} style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4, height: '100%', justifyContent: 'flex-end' }}>
              <span style={{ fontSize: '0.72rem', color: 'var(--ink-muted)' }}>{d.cards || ''}</span>
              <div
                style={{
                  width: '100%',
                  maxWidth: 34,
                  height: `${Math.max(6, (d.cards / maxDayCards) * 72)}px`,
                  background: d.cards > 0 ? 'var(--primary)' : 'var(--surface-variant)',
                  borderRadius: 6,
                }}
              />
              <span style={{ fontSize: '0.76rem', color: 'var(--ink-muted)' }}>{d.label}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Recent sessions table */}
      <div className="stack-sm">
        <h3>Recent Sessions ({filtered.length})</h3>
        {filtered.length === 0 ? (
          <div className="card" style={{ textAlign: 'center', color: 'var(--ink-muted)' }}>No study sessions recorded yet.</div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Set</th>
                  <th>Mode</th>
                  <th>Score</th>
                  <th>Duration</th>
                  <th style={{ width: 52 }}></th>
                </tr>
              </thead>
              <tbody>
                {filtered.slice(0, 80).map((s) => (
                  <tr key={s.id}>
                    <td style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                      {new Date(s.timestamp).toLocaleString()}
                    </td>
                    <td style={{ fontWeight: 600 }}>{s.setTitle}</td>
                    <td><span className="badge">{s.mode}</span></td>
                    <td>
                      <strong>{s.scorePercent}%</strong> ({s.correctCount}/{s.totalCount})
                    </td>
                    <td style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>{s.durationSeconds}s</td>
                    <td>
                      <button
                        className="btn btn-ghost btn-sm"
                        onClick={() => void localDb.deleteSession(s.id)}
                        title="Delete session"
                      >
                        <Trash2 size={14} color="var(--error)" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
