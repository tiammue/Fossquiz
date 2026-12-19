import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  BookOpen,
  Check,
  Copy,
  Download,
  Edit3,
  FileSpreadsheet,
  Gamepad2,
  HelpCircle,
  Layers,
  Plus,
  Printer,
  Star,
  Trash2,
  Volume2,
  X,
} from 'lucide-react';
import { localDb } from '../db/localDb';
import { speakText } from '../domain/tts';
import { exportVocabJson } from '../domain/vocabJson';
import type { LibrarySet, StudyMode } from '../types';

interface Props {
  item: LibrarySet;
  difficultCount: number;
  onBack: () => void;
  onEdit: () => void;
  onStudy: (mode: StudyMode) => void;
  onOpenDifficult: () => void;
  onDeleted: () => void;
  onToast: (msg: string) => void;
}

export const SetDetailView: React.FC<Props> = ({
  item,
  difficultCount,
  onBack,
  onEdit,
  onStudy,
  onOpenDifficult,
  onDeleted,
  onToast,
}) => {
  const [search, setSearch] = useState('');
  const [starredOnly, setStarredOnly] = useState(false);
  const [quickA, setQuickA] = useState('');
  const [quickB, setQuickB] = useState('');
  const [quickNotes, setQuickNotes] = useState('');
  const [editingCardId, setEditingCardId] = useState<string | null>(null);
  const [editA, setEditA] = useState('');
  const [editB, setEditB] = useState('');
  const [editNotes, setEditNotes] = useState('');
  const { set, cards } = item;

  function startInlineEdit(c: { id: string; languageA: string; languageB: string; notes: string }) {
    setEditingCardId(c.id);
    setEditA(c.languageA);
    setEditB(c.languageB);
    setEditNotes(c.notes);
  }

  async function saveInlineEdit(cardId: string) {
    if (!editA.trim() || !editB.trim()) return;
    await localDb.saveSet(
      set,
      cards.map((c) =>
        c.id === cardId
          ? { id: c.id, languageA: editA.trim(), languageB: editB.trim(), notes: editNotes.trim(), starred: c.starred }
          : { id: c.id, languageA: c.languageA, languageB: c.languageB, notes: c.notes, starred: c.starred },
      ),
    );
    setEditingCardId(null);
    onToast('Card updated');
  }

  async function deleteInlineCard(cardId: string) {
    await localDb.saveSet(
      set,
      cards
        .filter((c) => c.id !== cardId)
        .map(({ id, languageA, languageB, notes, starred }) => ({ id, languageA, languageB, notes, starred })),
    );
    onToast('Card removed');
  }

  function handleExportCsv() {
    const esc = (v: string) => `"${v.replace(/"/g, '""')}"`;
    const rows = [
      [set.languageAName, set.languageBName, 'Notes'].map(esc).join(','),
      ...cards.map((c) => [c.languageA, c.languageB, c.notes].map(esc).join(',')),
    ];
    const blob = new Blob(['\uFEFF' + rows.join('\n')], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${set.title.replace(/[^a-zA-Z0-9.-]/g, '_').slice(0, 50) || 'vocabulary'}.csv`;
    a.click();
    URL.revokeObjectURL(url);
    onToast('Exported CSV spreadsheet');
  }

  function handlePrintSheet() {
    const win = window.open('', '_blank', 'width=850,height=950');
    if (!win) {
      onToast('Pop-up blocked — allow pop-ups to print study sheet');
      return;
    }
    const escHtml = (s: string) =>
      s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    const bodyRows = cards
      .map(
        (c, idx) =>
          `<tr><td class="num">${idx + 1}</td><td><strong>${escHtml(c.languageA)}</strong></td><td>${escHtml(c.languageB)}</td><td class="notes">${escHtml(c.notes)}</td></tr>`,
      )
      .join('');
    win.document.write(`<!doctype html><html><head><meta charset="utf-8"><title>${escHtml(set.title)} — Study Sheet</title>
<style>
  body { font-family: Georgia, serif; color: #1C1915; padding: 28px; max-width: 820px; margin: 0 auto; }
  h1 { margin: 0 0 4px; font-size: 24px; }
  .meta { color: #514C45; font-family: system-ui, sans-serif; font-size: 13px; margin-bottom: 18px; }
  table { width: 100%; border-collapse: collapse; font-family: system-ui, sans-serif; font-size: 13px; }
  th, td { border-bottom: 1px solid #D6CEC2; padding: 8px 10px; text-align: left; }
  th { background: #F3EEE4; text-transform: uppercase; font-size: 11px; letter-spacing: .04em; }
  .num { width: 32px; color: #84786C; }
  .notes { color: #514C45; font-size: 12px; }
  @media print { body { padding: 0; } }
</style></head><body>
<h1>${escHtml(set.title)}</h1>
<div class="meta">${escHtml(set.languageAName)} ↔ ${escHtml(set.languageBName)} · ${cards.length} cards${set.description ? ' · ' + escHtml(set.description) : ''}</div>
<table><thead><tr><th>#</th><th>${escHtml(set.languageAName)}</th><th>${escHtml(set.languageBName)}</th><th>Notes</th></tr></thead><tbody>${bodyRows}</tbody></table>
<script>window.onload = () => window.print();</script>
</body></html>`);
    win.document.close();
  }

  const starredCount = useMemo(() => cards.filter((c) => c.starred).length, [cards]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return cards.filter((c) => {
      if (starredOnly && !c.starred) return false;
      if (!q) return true;
      return (
        c.languageA.toLowerCase().includes(q) ||
        c.languageB.toLowerCase().includes(q) ||
        c.notes.toLowerCase().includes(q)
      );
    });
  }, [cards, search, starredOnly]);

  async function handleQuickAdd(e: React.FormEvent) {
    e.preventDefault();
    if (!quickA.trim() || !quickB.trim()) return;
    await localDb.saveSet(
      set,
      [
        ...cards.map(({ id, languageA, languageB, notes, starred }) => ({
          id,
          languageA,
          languageB,
          notes,
          starred,
        })),
        {
          id: crypto.randomUUID(),
          languageA: quickA.trim(),
          languageB: quickB.trim(),
          notes: quickNotes.trim(),
          starred: false,
        },
      ],
    );
    setQuickA('');
    setQuickB('');
    setQuickNotes('');
    onToast('Card added & queued for sync');
  }

  async function handleDuplicate() {
    await localDb.importSets([
      {
        title: `${set.title} (Copy)`,
        description: set.description,
        languageAName: set.languageAName,
        languageBName: set.languageBName,
        cards: cards.map((c) => ({
          languageA: c.languageA,
          languageB: c.languageB,
          notes: c.notes,
        })),
      },
    ]);
    onToast('Set duplicated');
  }

  function handleExport() {
    const json = exportVocabJson({
      title: set.title,
      description: set.description,
      languageAName: set.languageAName,
      languageBName: set.languageBName,
      cards,
    });
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${set.title.replace(/[^a-zA-Z0-9.-]/g, '_').slice(0, 50) || 'vocabulary'}.json`;
    a.click();
    URL.revokeObjectURL(url);
    onToast('Exported JSON file');
  }

  async function handleDelete() {
    if (!confirm(`Delete "${set.title}" and all its cards? This will also sync to Android.`)) return;
    await localDb.deleteSet(set.id);
    onToast('Set deleted');
    onDeleted();
  }

  return (
    <div className="stack-lg">
      <div className="row-between">
        <button className="btn btn-ghost btn-sm" onClick={onBack}>
          <ArrowLeft size={16} /> Back to Sets
        </button>
        <div className="row" style={{ flexWrap: 'wrap' }}>
          <button className="btn btn-sm btn-outline" onClick={handlePrintSheet}>
            <Printer size={15} /> Print Sheet
          </button>
          <button className="btn btn-sm btn-outline" onClick={handleExportCsv}>
            <FileSpreadsheet size={15} /> CSV
          </button>
          <button className="btn btn-sm btn-outline" onClick={() => void handleDuplicate()}>
            <Copy size={15} /> Duplicate
          </button>
          <button className="btn btn-sm btn-outline" onClick={handleExport}>
            <Download size={15} /> JSON
          </button>
          <button className="btn btn-sm btn-outline" onClick={onEdit}>
            <Edit3 size={15} /> Edit
          </button>
          <button className="btn btn-sm btn-danger" onClick={handleDelete}>
            <Trash2 size={15} /> Delete
          </button>
        </div>
      </div>

      <div className="hero-card stack-sm">
        <div className="row-between">
          <span className="badge badge-primary">
            {set.languageAName} ↔ {set.languageBName}
          </span>
          <span className="badge">{cards.length} cards</span>
        </div>
        <h1 style={{ fontSize: '1.8rem' }}>{set.title}</h1>
        {set.description && <p style={{ color: 'var(--ink-muted)' }}>{set.description}</p>}
      </div>

      {/* 4 Study Modes */}
      <div className="grid-4">
        <button className="card card-hover stack-sm" style={{ textAlign: 'left' }} disabled={cards.length === 0} onClick={() => onStudy('flashcards')}>
          <Layers size={22} color="var(--primary)" />
          <h3>Flashcards</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>3D flip cards & self-grading</p>
        </button>
        <button className="card card-hover stack-sm" style={{ textAlign: 'left' }} disabled={cards.length === 0} onClick={() => onStudy('learn')}>
          <BookOpen size={22} color="var(--secondary)" />
          <h3>Learn</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>Mastery rounds until 100%</p>
        </button>
        <button className="card card-hover stack-sm" style={{ textAlign: 'left' }} disabled={cards.length < 2} onClick={() => onStudy('match')}>
          <Gamepad2 size={22} color="var(--tertiary)" />
          <h3>Match</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>
            {set.bestMatchMillis > 0 ? `Best: ${(set.bestMatchMillis / 1000).toFixed(1)}s` : 'Race the clock'}
          </p>
        </button>
        <button className="card card-hover stack-sm" style={{ textAlign: 'left' }} disabled={cards.length === 0} onClick={() => onStudy('test')}>
          <HelpCircle size={22} color="var(--primary)" />
          <h3>Test / Quiz</h3>
          <p style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>Written & multiple choice</p>
        </button>
      </div>

      {difficultCount > 0 && (
        <div className="card card-hover row-between" onClick={onOpenDifficult}>
          <div className="row">
            <AlertTriangle size={20} color="var(--primary)" />
            <span style={{ fontWeight: 600 }}>Practice {difficultCount} difficult words in this set</span>
          </div>
          <span className="badge badge-primary">Open</span>
        </div>
      )}

      {/* Quick Add Card */}
      <form onSubmit={handleQuickAdd} className="card stack-sm" style={{ padding: 14 }}>
        <span className="label">Quick Add Card</span>
        <div className="grid-3">
          <input
            className="input"
            placeholder={set.languageAName}
            value={quickA}
            onChange={(e) => setQuickA(e.target.value)}
          />
          <input
            className="input"
            placeholder={set.languageBName}
            value={quickB}
            onChange={(e) => setQuickB(e.target.value)}
          />
          <div className="row">
            <input
              className="input"
              placeholder="Notes (optional)"
              value={quickNotes}
              onChange={(e) => setQuickNotes(e.target.value)}
            />
            <button type="submit" className="btn btn-primary btn-sm" disabled={!quickA.trim() || !quickB.trim()}>
              <Plus size={16} />
            </button>
          </div>
        </div>
      </form>

      {/* Vocab Table */}
      <div className="stack-sm">
        <div className="row-between">
          <div className="row">
            <h3>Vocabulary ({filtered.length})</h3>
            {starredCount > 0 && (
              <button
                className={`chip ${starredOnly ? 'active' : ''}`}
                style={{ padding: '4px 10px', fontSize: '0.78rem' }}
                onClick={() => setStarredOnly((v) => !v)}
              >
                ★ Starred ({starredCount})
              </button>
            )}
          </div>
          <input
            className="input"
            style={{ maxWidth: 280 }}
            placeholder="Filter cards…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>{set.languageAName}</th>
                <th>{set.languageBName}</th>
                <th>Notes</th>
                <th style={{ width: 96 }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((c) => {
                const isEditing = editingCardId === c.id;
                return (
                  <tr key={c.id}>
                    <td>
                      {isEditing ? (
                        <input className="input" value={editA} onChange={(e) => setEditA(e.target.value)} />
                      ) : (
                        <strong>{c.languageA}</strong>
                      )}
                    </td>
                    <td>
                      {isEditing ? (
                        <input className="input" value={editB} onChange={(e) => setEditB(e.target.value)} />
                      ) : (
                        c.languageB
                      )}
                    </td>
                    <td style={{ color: 'var(--ink-muted)', fontSize: '0.85rem' }}>
                      {isEditing ? (
                        <input className="input" value={editNotes} onChange={(e) => setEditNotes(e.target.value)} />
                      ) : (
                        c.notes
                      )}
                    </td>
                    <td>
                      {isEditing ? (
                        <div className="row" style={{ gap: 2 }}>
                          <button className="btn btn-primary btn-sm" onClick={() => void saveInlineEdit(c.id)} title="Save">
                            <Check size={14} />
                          </button>
                          <button className="btn btn-ghost btn-sm" onClick={() => setEditingCardId(null)} title="Cancel">
                            <X size={14} />
                          </button>
                        </div>
                      ) : (
                        <div className="row" style={{ gap: 2 }}>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => speakText(c.languageB, set.languageBName)}
                            title={`Pronounce (${set.languageBName})`}
                          >
                            <Volume2 size={15} />
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => void localDb.toggleCardStar(c.id)}
                            title="Toggle star"
                          >
                            <Star
                              size={15}
                              fill={c.starred ? 'var(--primary)' : 'none'}
                              color={c.starred ? 'var(--primary)' : 'var(--ink-muted)'}
                            />
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => startInlineEdit(c)}
                            title="Edit card inline"
                          >
                            <Edit3 size={14} />
                          </button>
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => void deleteInlineCard(c.id)}
                            title="Delete card"
                          >
                            <Trash2 size={14} color="var(--error)" />
                          </button>
                        </div>
                      )}
                    </td>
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
