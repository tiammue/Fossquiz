import React, { useState } from 'react';
import { ArrowLeft, Plus, Save, Sparkles, Trash2 } from 'lucide-react';
import { localDb } from '../db/localDb';
import { syncClient } from '../sync/syncClient';
import type { LibrarySet } from '../types';

interface DraftCard {
  id: string;
  languageA: string;
  languageB: string;
  notes: string;
  starred: boolean;
}

interface Props {
  existing: LibrarySet | null;
  onBack: () => void;
  onSaved: (setId: string) => void;
  onToast: (msg: string) => void;
}

export const EditSetView: React.FC<Props> = ({ existing, onBack, onSaved, onToast }) => {
  const [title, setTitle] = useState(existing?.set.title ?? '');
  const [description, setDescription] = useState(existing?.set.description ?? '');
  const [langA, setLangA] = useState(existing?.set.languageAName ?? 'German');
  const [langB, setLangB] = useState(existing?.set.languageBName ?? 'Spanish');
  const [cards, setCards] = useState<DraftCard[]>(
    existing && existing.cards.length > 0
      ? existing.cards.map((c) => ({
          id: c.id,
          languageA: c.languageA,
          languageB: c.languageB,
          notes: c.notes,
          starred: c.starred,
        }))
      : [
          { id: crypto.randomUUID(), languageA: '', languageB: '', notes: '', starred: false },
          { id: crypto.randomUUID(), languageA: '', languageB: '', notes: '', starred: false },
        ],
  );
  const [aiBusy, setAiBusy] = useState(false);
  const [aiTarget, setAiTarget] = useState<'LANGUAGE_A' | 'LANGUAGE_B' | 'BOTH'>('LANGUAGE_B');
  const [aiError, setAiError] = useState<string | null>(null);

  function updateCard(idx: number, patch: Partial<DraftCard>) {
    setCards((prev) => prev.map((c, i) => (i === idx ? { ...c, ...patch } : c)));
  }

  function addRow() {
    setCards((prev) => [
      ...prev,
      { id: crypto.randomUUID(), languageA: '', languageB: '', notes: '', starred: false },
    ]);
  }

  function removeRow(idx: number) {
    setCards((prev) => prev.filter((_, i) => i !== idx));
  }

  async function runAi(action: 'FIX_ALL' | 'ADD_LAUTSCHRIFT' | 'FIX_AND_LAUTSCHRIFT') {
    setAiError(null);
    setAiBusy(true);
    try {
      const res = await syncClient.authFetch('/api/ai/process', {
        method: 'POST',
        body: JSON.stringify({
          action,
          lautschriftTarget: aiTarget,
          title: title || 'Vocabulary Set',
          languageAName: langA || 'Language A',
          languageBName: langB || 'Language B',
          cards: cards.map(({ id, languageA, languageB, notes }) => ({
            id,
            languageA,
            languageB,
            notes,
          })),
        }),
      });
      const data = (await res.json()) as {
        error?: string;
        languageAName?: string | null;
        languageBName?: string | null;
        cards?: Array<{ id: string; languageA: string; languageB: string; notes: string }>;
      };
      if (!res.ok) throw new Error(data.error || 'AI request failed');
      if (data.languageAName) setLangA(data.languageAName);
      if (data.languageBName) setLangB(data.languageBName);
      if (Array.isArray(data.cards)) {
        const map = new Map(data.cards.map((c) => [c.id, c]));
        setCards((prev) =>
          prev.map((orig) => {
            const upd = map.get(orig.id);
            return upd ? { ...orig, ...upd } : orig;
          }),
        );
      }
      onToast('AI updated your cards — review and click Save Set');
    } catch (err) {
      setAiError(err instanceof Error ? err.message : 'AI assistant error');
    } finally {
      setAiBusy(false);
    }
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    const validCards = cards.filter((c) => c.languageA.trim() && c.languageB.trim());
    if (!title.trim()) {
      onToast('Please enter a set title');
      return;
    }
    if (validCards.length === 0) {
      onToast('Add at least one complete card');
      return;
    }
    const id = existing?.set.id ?? crypto.randomUUID();
    const now = Date.now();
    await localDb.saveSet(
      {
        id,
        title: title.trim(),
        description: description.trim(),
        languageAName: langA.trim() || 'Language A',
        languageBName: langB.trim() || 'Language B',
        createdAt: existing?.set.createdAt ?? now,
        bestMatchMillis: existing?.set.bestMatchMillis ?? 0,
      },
      validCards,
    );
    onToast(existing ? 'Set updated & queued for sync' : 'Set created & queued for sync');
    onSaved(id);
  }

  return (
    <form onSubmit={handleSave} className="stack-lg">
      <div className="row-between">
        <button type="button" className="btn btn-ghost btn-sm" onClick={onBack}>
          <ArrowLeft size={16} /> Cancel
        </button>
        <h2>{existing ? 'Edit Study Set' : 'New Study Set'}</h2>
        <button type="submit" className="btn btn-primary btn-sm">
          <Save size={15} /> Save Set
        </button>
      </div>

      <div className="card stack-md">
        <div className="grid-2">
          <div>
            <label className="label">Set Title *</label>
            <input
              className="input"
              placeholder="e.g. Unit 3 — Travel & Directions"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>
          <div>
            <label className="label">Description</label>
            <input
              className="input"
              placeholder="Optional summary or textbook chapter"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
          </div>
        </div>
        <div className="grid-2">
          <div>
            <label className="label">Language A (Front)</label>
            <input className="input" value={langA} onChange={(e) => setLangA(e.target.value)} />
          </div>
          <div>
            <label className="label">Language B (Back)</label>
            <input className="input" value={langB} onChange={(e) => setLangB(e.target.value)} />
          </div>
        </div>
      </div>

      {/* AI Vocabulary Assistant */}
      <div className="card stack-sm" style={{ borderColor: 'color-mix(in srgb, var(--secondary) 40%, var(--border))' }}>
        <div className="row-between">
          <div className="row">
            <Sparkles size={18} color="var(--secondary)" />
            <h3 style={{ fontSize: '1.05rem' }}>AI Vocabulary Assistant</h3>
          </div>
          <select
            className="select"
            style={{ width: 'auto', padding: '5px 10px', fontSize: '0.82rem' }}
            value={aiTarget}
            onChange={(e) => setAiTarget(e.target.value as 'LANGUAGE_A' | 'LANGUAGE_B' | 'BOTH')}
          >
            <option value="LANGUAGE_A">Lautschrift: {langA || 'Lang A'}</option>
            <option value="LANGUAGE_B">Lautschrift: {langB || 'Lang B'}</option>
            <option value="BOTH">Lautschrift: Both</option>
          </select>
        </div>
        <div className="row" style={{ flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-sm btn-outline" disabled={aiBusy} onClick={() => void runAi('FIX_ALL')}>
            {aiBusy ? 'Working…' : 'Fix Spelling & Translations'}
          </button>
          <button type="button" className="btn btn-sm btn-outline" disabled={aiBusy} onClick={() => void runAi('ADD_LAUTSCHRIFT')}>
            Add IPA Lautschrift
          </button>
          <button type="button" className="btn btn-sm btn-secondary" disabled={aiBusy} onClick={() => void runAi('FIX_AND_LAUTSCHRIFT')}>
            Fix All + Lautschrift
          </button>
        </div>
        {aiError && <div className="alert alert-err">{aiError}</div>}
      </div>

      {/* Cards list */}
      <div className="stack-sm">
        <div className="row-between">
          <h3>Cards ({cards.length})</h3>
          <button type="button" className="btn btn-sm btn-outline" onClick={addRow}>
            <Plus size={15} /> Add Card
          </button>
        </div>

        {cards.map((c, idx) => (
          <div key={c.id} className="card stack-sm" style={{ padding: 14 }}>
            <div className="row-between">
              <span className="badge">#{idx + 1}</span>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => removeRow(idx)}
                title="Remove card"
              >
                <Trash2 size={15} color="var(--error)" />
              </button>
            </div>
            <div className="grid-3">
              <input
                className="input"
                placeholder={langA || 'Language A'}
                value={c.languageA}
                onChange={(e) => updateCard(idx, { languageA: e.target.value })}
              />
              <input
                className="input"
                placeholder={langB || 'Language B'}
                value={c.languageB}
                onChange={(e) => updateCard(idx, { languageB: e.target.value })}
              />
              <input
                className="input"
                placeholder="Notes / Lautschrift / Hint"
                value={c.notes}
                onChange={(e) => updateCard(idx, { notes: e.target.value })}
              />
            </div>
          </div>
        ))}

        <button type="button" className="btn btn-outline" onClick={addRow}>
          <Plus size={16} /> Add Another Card
        </button>
      </div>
    </form>
  );
};
