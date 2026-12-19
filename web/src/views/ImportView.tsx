import React, { useState } from 'react';
import { Copy, FileUp, Sparkles } from 'lucide-react';
import { localDb } from '../db/localDb';
import { LLM_PROMPT, parseVocabJson, type ImportedSet } from '../domain/vocabJson';

interface Props {
  onImported: (setIds: string[]) => void;
  onToast: (msg: string) => void;
}

export const ImportView: React.FC<Props> = ({ onImported, onToast }) => {
  const [tab, setTab] = useState<'import' | 'prompt'>('import');
  const [rawJson, setRawJson] = useState('');
  const [fallbackTitle, setFallbackTitle] = useState('Imported vocabulary');
  const [preview, setPreview] = useState<ImportedSet[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  function handleFile(file: File) {
    const cleanName = file.name.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').trim();
    if (cleanName) setFallbackTitle(cleanName);
    const reader = new FileReader();
    reader.onload = () => {
      const text = String(reader.result ?? '');
      setRawJson(text);
      tryParse(text, cleanName || 'Imported vocabulary');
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

  async function commitImport() {
    if (!preview || preview.length === 0) return;
    const ids = await localDb.importSets(preview);
    onToast(`Imported ${preview.length} set(s) — syncing with Android!`);
    setRawJson('');
    setPreview(null);
    onImported(ids);
  }

  return (
    <div className="stack-lg">
      <div className="row-between">
        <div>
          <h1>Import & AI Prompt</h1>
          <p style={{ color: 'var(--ink-muted)' }}>
            Import JSON files or AI-generated vocabulary lists directly into your synced library.
          </p>
        </div>
        <div className="chip-row">
          <button className={`chip ${tab === 'import' ? 'active' : ''}`} onClick={() => setTab('import')}>
            <FileUp size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> Import JSON
          </button>
          <button className={`chip ${tab === 'prompt' ? 'active' : ''}`} onClick={() => setTab('prompt')}>
            <Sparkles size={14} style={{ verticalAlign: -2, marginRight: 5 }} /> AI Extraction Prompt
          </button>
        </div>
      </div>

      {tab === 'import' ? (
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
              accept=".json,application/json,text/plain"
              style={{ display: 'none' }}
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) handleFile(file);
              }}
            />
            <FileUp size={32} color="var(--primary)" style={{ margin: '0 auto' }} />
            <strong>Drop a JSON file here or click to browse</strong>
            <span style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
              Supports Fossquiz JSON, multi-set bundles, bare card arrays, or [A, B, notes] pairs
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
                <button className="btn btn-primary" onClick={() => void commitImport()}>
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
      ) : (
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
