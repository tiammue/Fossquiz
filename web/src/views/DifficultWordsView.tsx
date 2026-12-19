import React, { useMemo, useState } from 'react';
import { AlertTriangle, CheckCircle2, Trash2 } from 'lucide-react';
import { localDb } from '../db/localDb';
import type { DifficultCardItem, LibrarySet, StudyMode } from '../types';

interface Props {
  items: DifficultCardItem[];
  library: LibrarySet[];
  initialSetId?: string | null;
  onStudy: (mode: StudyMode, setId: string | null) => void;
  onToast: (msg: string) => void;
}

export const DifficultWordsView: React.FC<Props> = ({
  items,
  library,
  initialSetId = null,
  onStudy,
  onToast,
}) => {
  const [filterSetId, setFilterSetId] = useState<string>(initialSetId ?? '');

  const filtered = useMemo(
    () => (filterSetId ? items.filter((i) => i.card.setId === filterSetId) : items),
    [items, filterSetId],
  );

  async function graduateOne(item: DifficultCardItem) {
    await localDb.setCardDifficult(item.card.id, item.card.setId, false);
    onToast(`Removed "${item.card.languageA}" from Difficult Words`);
  }

  async function clearAll() {
    if (!confirm('Clear difficult status for all shown cards?')) return;
    await localDb.clearDifficultWords(filterSetId || null);
    onToast('Cleared difficult words');
  }

  return (
    <div className="stack-lg">
      <div className="row-between">
        <div>
          <h1>Difficult Words</h1>
          <p style={{ color: 'var(--ink-muted)' }}>
            Words missed twice appear here automatically and graduate after 2 consecutive correct answers.
          </p>
        </div>
        {filtered.length > 0 && (
          <button className="btn btn-sm btn-danger" onClick={() => void clearAll()}>
            <Trash2 size={14} /> Clear Difficult Flags
          </button>
        )}
      </div>

      <div className="row-between">
        <select
          className="select"
          style={{ maxWidth: 320 }}
          value={filterSetId}
          onChange={(e) => setFilterSetId(e.target.value)}
        >
          <option value="">All Sets ({items.length})</option>
          {library.map(({ set }) => (
            <option key={set.id} value={set.id}>
              {set.title}
            </option>
          ))}
        </select>

        {filtered.length > 0 && (
          <div className="row" style={{ flexWrap: 'wrap' }}>
            {(['flashcards', 'learn', 'match', 'test'] as StudyMode[]).map((m) => (
              <button
                key={m}
                className="btn btn-sm btn-primary"
                disabled={m === 'match' && filtered.length < 2}
                onClick={() => onStudy(m, filterSetId || null)}
              >
                {m[0].toUpperCase() + m.slice(1)}
              </button>
            ))}
          </div>
        )}
      </div>

      {filtered.length === 0 ? (
        <div className="card stack-sm" style={{ textAlign: 'center', padding: 36 }}>
          <CheckCircle2 size={36} color="var(--secondary)" style={{ margin: '0 auto' }} />
          <h3>No difficult words right now!</h3>
          <p style={{ color: 'var(--ink-muted)' }}>
            Keep practicing — any cards you miss twice will automatically collect here for targeted review.
          </p>
        </div>
      ) : (
        <div className="stack-sm">
          {filtered.map((item) => (
            <div key={item.card.id} className="card row-between">
              <div className="stack-sm" style={{ gap: 4 }}>
                <div className="row">
                  <AlertTriangle size={16} color="var(--primary)" />
                  <strong>{item.card.languageA}</strong>
                  <span style={{ color: 'var(--ink-muted)' }}>→</span>
                  <span>{item.card.languageB}</span>
                </div>
                <div className="row" style={{ flexWrap: 'wrap' }}>
                  <span className="badge">{item.setTitle}</span>
                  <span className="badge badge-error">{item.stat.failCount} misses</span>
                  <span className="badge badge-secondary">Streak {item.stat.consecutiveCorrect}/2</span>
                </div>
              </div>
              <button className="btn btn-sm btn-outline" onClick={() => void graduateOne(item)}>
                Mark Mastered
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
