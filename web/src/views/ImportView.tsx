import React, { useMemo, useState } from 'react';
import { Copy, FileSpreadsheet, FileUp, Sparkles, Wand2 } from 'lucide-react';
import { localDb } from '../db/localDb';
import { LLM_PROMPT, parseVocabJson, type ImportedCard, type ImportedSet } from '../domain/vocabJson';
import { syncClient } from '../sync/syncClient';

interface Props {
  onImported: (setIds: string[]) => void;
  onToast: (msg: string) => void;
}

function parseDelimitedText(raw: string, delimiter: 'auto' | '\t' | ',' | ';' | ' - '): ImportedCard[] {
  const lines = raw
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);

  const cards: ImportedCard[] = [];
  for (const line of lines) {
    let parts: string[];
    if (delimiter === 'auto') {
      if (line.includes('\t')) parts = line.split('\t');
      else if (line.includes(';')) parts = line.split(';');
      else if (line.includes(' - ')) parts = line.split(' - ');
      else if (line.includes(',')) parts = line.split(',');
      else continue;
    } else {
      parts = line.split(delimiter);
    }
    const languageA = (parts[0] ?? '').trim().replace(/^"|"$/g, '');
    const languageB = (parts[1] ?? '').trim().replace(/^"|"$/g, '');
    const notes = parts.slice(2).join(' · ').trim().replace(/^"|"$/g, '');
    if (languageA && languageB) {
      cards.push({ languageA, languageB, notes });
    }
  }
  return cards;
}

export const ImportView: React.FC<Props> = ({ onImported, onToast }) => {
  const [tab, setTab] = useState<'json' | 'csv' | 'ai' | 'prompt'>('json');
  const [rawJson, setRawJson] = useState('');
  const [fallbackTitle, setFallbackTitle] = useState('Imported vocabulary');
  const [preview, setPreview] = useState<ImportedSet[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  // CSV / Quizlet tab state
  const [csvTitle, setCsvTitle] = useState('');
  const [csvLangA, setCsvLangA] = useState('German');
  const [csvLangB, setCsvLangB] = useState('Spanish');
  const [csvDelimiter, setCsvDelimiter] = useState<'auto' | '\t' | ',' | ';' | ' - '>('auto');
  const [csvText, setCsvText] = useState('');

  // AI Generate tab state
  const [aiTopic, setAiTopic] = useState('');
  const [aiLangA, setAiLangA] = useState('German');
  const [aiLangB, setAiLangB] = useState('Spanish');
  const [aiCount, setAiCount] = useState(15);
  const [aiNotes, setAiNotes] = useState(true);
  const [aiBusy, setAiBusy] = useState(false);
  const [aiError, setAiError] = useState<string | null>(null);
  const [aiGenerated, setAiGenerated] = useState<ImportedSet | null>(null);

  async function runAiGenerate(e: React.FormEvent) {
    e.preventDefault();
    if (!aiTopic.trim()) return;
    setAiBusy(true);
    setAiError(null);
    setAiGenerated(null);
    try {
      const res = await syncClient.authFetch('/api/ai/generate', {
        method: 'POST',
        body: JSON.stringify({
          topic: aiTopic.trim(),
          languageAName: aiLangA.trim() || 'German',
          languageBName: aiLangB.trim() || 'Spanish',
          count: aiCount,
          includeNotes: aiNotes,
        }),
      });
      const data = (await res.json()) as ImportedSet & { error?: string };
      if (!res.ok) throw new Error(data.error || 'AI generation failed');
      setAiGenerated(data);
    } catch (err) {
      setAiError(err instanceof Error ? err.message : 'AI generation failed');
    } finally {
      setAiBusy(false);
    }
  }

  async function commitAiGenerated() {
    if (!aiGenerated) return;
    const ids = await localDb.importSets([aiGenerated]);
    onToast(`Generated & saved "${aiGenerated.title}" — syncing!`);
    setAiGenerated(null);
    setAiTopic('');
    onImported(ids);
  }

  const csvParsed = useMemo(() => parseDelimitedText(csvText, csvDelimiter), [csvText, csvDelimiter]);

  function handleFile(file: File) {
    const cleanName = file.name.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').trim();
    if (cleanName) setFallbackTitle(cleanName);
    const reader = new FileReader();
    reader.onload = () => {
      const text = String(reader.result ?? '');
      if (file.name.toLowerCase().endsWith('.csv') || file.name.toLowerCase().endsWith('.tsv')) {
        setTab('csv');
        if (cleanName) setCsvTitle(cleanName);
        setCsvText(text);
      } else {
        setRawJson(text);
        tryParse(text, cleanName || 'Imported vocabulary');
      }
    };
    reader.readAsText(file);
  }

  function tryParse(text: string, titleHint = fallbackTitle) {
    setError(null);
    try {
      const parsed = parseVocabJson(text, titleHint);
      setPreview(parsed);
    } catch (err) {
      setPreview(null);
      setError(err instanceof Error ? err.message : 'Failed to parse JSON');
    }
  }

  async function commitJsonImport() {
    if (!preview || preview.length === 0) return;
    const ids = await localDb.importSets(preview);
    onToast(`Imported ${preview.length} set(s) — syncing with Android!`);
    setRawJson('');
    setPreview(null);
    onImported(ids);
  }

  async function commitCsvImport() {
    if (csvParsed.length === 0) {
      onToast('No valid card rows found');
      return;
    }
    const ids = await localDb.importSets([
      {
        title: csvTitle.trim() || 'Imported Vocabulary',
        description: `Imported ${csvParsed.length} cards from text/CSV`,
        languageAName: csvLangA.trim() || 'Language A',
        languageBName: csvLangB.trim() || 'Language B',
        cards: csvParsed,
      },
    ]);
    onToast(`Imported ${csvParsed.length} cards — syncing with Android!`);
    setCsvText('');
    setCsvTitle('');
    onImported(ids);
  }

  return (
    <div className="stack-lg">
      <div className="row-between">
        <div>
          <h1>Import & AI Prompt</h1>
          <p style={{ color: 'var(--ink-muted)' }}>
            Import JSON, CSV/TSV, Quizlet exports, or AI-generated vocabulary lists straight into your synced library.
          </p>
        </div>
        <div className="chip-row">
          <button className={`chip ${tab === 'json' ? 'active' : ''}`} onClick={() => setTab('json')}>
            <FileUp size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> JSON
          </button>
          <button className={`chip ${tab === 'csv' ? 'active' : ''}`} onClick={() => setTab('csv')}>
            <FileSpreadsheet size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> CSV / Quizlet
          </button>
          <button className={`chip ${tab === 'ai' ? 'active' : ''}`} onClick={() => setTab('ai')}>
            <Wand2 size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> AI Generator
          </button>
          <button className={`chip ${tab === 'prompt' ? 'active' : ''}`} onClick={() => setTab('prompt')}>
            <Sparkles size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> AI Prompt
          </button>
        </div>
      </div>

      {tab === 'json' && (
        <div className="stack-md">
          <label
            className="card stack-sm"
            style={{ textAlign: 'center', borderStyle: 'dashed', borderWidth: 2, cursor: 'pointer', padding: 28 }}
            onDragOver={(e) => e.preventDefault()}
            onDrop={(e) => {
              e.preventDefault();
              const file = e.dataTransfer.files?.[0];
              if (file) handleFile(file);
            }}
          >
            <input
              type="file"
              accept=".json,.csv,.tsv,application/json,text/plain,text/csv"
              style={{ display: 'none' }}
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) handleFile(file);
              }}
            />
            <FileUp size={32} color="var(--primary)" style={{ margin: '0 auto' }} />
            <strong>Drop a JSON / CSV / TSV file here or click to browse</strong>
            <span style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
              Supports Fossquiz JSON, multi-set bundles, bare card arrays, and CSV/TSV spreadsheets
            </span>
          </label>

          <div className="card stack-md">
            <div>
              <label className="label">Paste Vocabulary JSON</label>
              <textarea
                className="textarea"
                rows={8}
                value={rawJson}
                onChange={(e) => setRawJson(e.target.value)}
                placeholder='{"title": "Unit 1", "languageAName": "German", "languageBName": "Spanish", "cards": [{"languageA": "das Haus", "languageB": "la casa"}]}'
              />
            </div>
            <div className="row">
              <button className="btn btn-outline" onClick={() => tryParse(rawJson)}>
                Preview Import
              </button>
              {preview && (
                <button className="btn btn-primary" onClick={() => void commitJsonImport()}>
                  Save {preview.length} Set(s) ({preview.reduce((a, s) => a + s.cards.length, 0)} cards)
                </button>
              )}
            </div>
            {error && <div className="alert alert-err">{error}</div>}
          </div>

          {preview && (
            <div className="stack-sm">
              <h3>Preview</h3>
              {preview.map((set, idx) => (
                <div key={idx} className="card stack-sm">
                  <div className="row-between">
                    <strong>{set.title}</strong>
                    <span className="badge badge-secondary">
                      {set.languageAName} ↔ {set.languageBName} · {set.cards.length} cards
                    </span>
                  </div>
                  <div style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
                    {set.cards.slice(0, 6).map((c, i) => (
                      <div key={i}>
                        • <strong>{c.languageA}</strong> — {c.languageB} {c.notes ? `(${c.notes})` : ''}
                      </div>
                    ))}
                    {set.cards.length > 6 && <div>…and {set.cards.length - 6} more</div>}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'csv' && (
        <div className="card stack-md">
          <div className="grid-3">
            <div>
              <label className="label">Set Title</label>
              <input
                className="input"
                value={csvTitle}
                onChange={(e) => setCsvTitle(e.target.value)}
                placeholder="e.g. Unit 4 Vocab"
              />
            </div>
            <div>
              <label className="label">Language A</label>
              <input className="input" value={csvLangA} onChange={(e) => setCsvLangA(e.target.value)} />
            </div>
            <div>
              <label className="label">Language B</label>
              <input className="input" value={csvLangB} onChange={(e) => setCsvLangB(e.target.value)} />
            </div>
          </div>

          <div className="row-between">
            <span className="label" style={{ margin: 0 }}>Separator</span>
            <div className="chip-row">
              {([
                ['auto', 'Auto-detect'],
                ['\t', 'Tab (Quizlet/Excel)'],
                [';', 'Semicolon (;)'],
                [',', 'Comma (,)'],
                [' - ', 'Dash ( - )'],
              ] as const).map(([val, label]) => (
                <button
                  key={val}
                  className={`chip ${csvDelimiter === val ? 'active' : ''}`}
                  style={{ padding: '5px 10px', fontSize: '0.8rem' }}
                  onClick={() => setCsvDelimiter(val)}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label className="label">Paste rows (one card per line: Language A [sep] Language B [sep] optional notes)</label>
            <textarea
              className="textarea"
              rows={8}
              value={csvText}
              onChange={(e) => setCsvText(e.target.value)}
              placeholder={"das Haus\tla casa\tf. noun\nder Tag\tel día\tirregular masculine"}
            />
          </div>

          <div className="row-between">
            <span className="badge badge-secondary">{csvParsed.length} valid cards detected</span>
            <button className="btn btn-primary" disabled={csvParsed.length === 0} onClick={() => void commitCsvImport()}>
              Import {csvParsed.length} Cards
            </button>
          </div>

          {csvParsed.length > 0 && (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>{csvLangA}</th>
                    <th>{csvLangB}</th>
                    <th>Notes</th>
                  </tr>
                </thead>
                <tbody>
                  {csvParsed.slice(0, 8).map((c, i) => (
                    <tr key={i}>
                      <td style={{ fontWeight: 600 }}>{c.languageA}</td>
                      <td>{c.languageB}</td>
                      <td style={{ color: 'var(--ink-muted)' }}>{c.notes}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {tab === 'ai' && (
        <div className="stack-md">
          <form onSubmit={runAiGenerate} className="card stack-md">
            <div>
              <label className="label">Topic or Textbook Unit *</label>
              <input
                className="input"
                value={aiTopic}
                onChange={(e) => setAiTopic(e.target.value)}
                placeholder="e.g. Spanish B1 At the Restaurant & Ordering Food"
              />
            </div>
            <div className="grid-3">
              <div>
                <label className="label">Language A</label>
                <input className="input" value={aiLangA} onChange={(e) => setAiLangA(e.target.value)} />
              </div>
              <div>
                <label className="label">Language B</label>
                <input className="input" value={aiLangB} onChange={(e) => setAiLangB(e.target.value)} />
              </div>
              <div>
                <label className="label">Cards ({aiCount})</label>
                <input
                  type="number"
                  min={5}
                  max={40}
                  className="input"
                  value={aiCount}
                  onChange={(e) => setAiCount(Number(e.target.value) || 15)}
                />
              </div>
            </div>
            <label className="row" style={{ cursor: 'pointer', fontSize: '0.9rem' }}>
              <input type="checkbox" checked={aiNotes} onChange={(e) => setAiNotes(e.target.checked)} />
              Include pronunciation / grammar notes
            </label>
            {aiError && <div className="alert alert-err">{aiError}</div>}
            <button type="submit" className="btn btn-primary" disabled={aiBusy || !aiTopic.trim()}>
              <Wand2 size={16} /> {aiBusy ? 'Generating vocabulary set…' : 'Generate Set with AI'}
            </button>
          </form>

          {aiGenerated && (
            <div className="card stack-md">
              <div className="row-between">
                <div>
                  <h3>{aiGenerated.title}</h3>
                  <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
                    {aiGenerated.description || `${aiGenerated.languageAName} ↔ ${aiGenerated.languageBName}`} · {aiGenerated.cards.length} cards
                  </p>
                </div>
                <button className="btn btn-secondary" onClick={() => void commitAiGenerated()}>
                  Save & Sync Set
                </button>
              </div>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>{aiGenerated.languageAName}</th>
                      <th>{aiGenerated.languageBName}</th>
                      <th>Notes</th>
                    </tr>
                  </thead>
                  <tbody>
                    {aiGenerated.cards.map((c, i) => (
                      <tr key={i}>
                        <td style={{ fontWeight: 600 }}>{c.languageA}</td>
                        <td>{c.languageB}</td>
                        <td style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>{c.notes}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {tab === 'prompt' && (
        <div className="card stack-md">
          <div className="row-between">
            <h3>LLM Photo / PDF Extraction Prompt</h3>
            <button
              className="btn btn-primary btn-sm"
              onClick={() => {
                void navigator.clipboard.writeText(LLM_PROMPT);
                onToast('Copied AI prompt to clipboard');
              }}
            >
              <Copy size={14} /> Copy Prompt
            </button>
          </div>
          <pre
            style={{
              whiteSpace: 'pre-wrap',
              background: 'var(--bg)',
              padding: 16,
              borderRadius: 'var(--radius-sm)',
              border: '1px solid var(--border)',
              fontSize: '0.84rem',
              overflowX: 'auto',
              margin: 0,
            }}
          >
            {LLM_PROMPT}
          </pre>
        </div>
      )}
    </div>
  );
};
