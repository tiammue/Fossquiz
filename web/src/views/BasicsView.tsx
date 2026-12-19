import React, { useMemo, useState } from 'react';
import { ArrowLeft, ArrowLeftRight, BookmarkPlus } from 'lucide-react';
import { localDb } from '../db/localDb';
import {
  BASICS_LANGUAGES,
  getBasicsTopics,
  type BasicsLangCode,
  type BasicsTopic,
} from '../domain/basics/catalog';
import type { Card, StudyMode } from '../types';

interface Props {
  onStudyBasics: (
    mode: StudyMode,
    payload: { title: string; languageAName: string; languageBName: string; cards: Card[] },
  ) => void;
  onSavedSet: (setId: string) => void;
  onToast: (msg: string) => void;
}

export const BasicsView: React.FC<Props> = ({ onStudyBasics, onSavedSet, onToast }) => {
  const [fromLang, setFromLang] = useState<BasicsLangCode>('de');
  const [toLang, setToLang] = useState<BasicsLangCode>('es');
  const [activeTopicId, setActiveTopicId] = useState<string | null>(null);
  const [subGroup, setSubGroup] = useState<string>('');

  const topics = useMemo(() => getBasicsTopics(fromLang, toLang), [fromLang, toLang]);
  const activeTopic: BasicsTopic | null = useMemo(
    () => topics.find((t) => t.id === activeTopicId) ?? null,
    [topics, activeTopicId],
  );

  const fromObj = BASICS_LANGUAGES.find((l) => l.code === fromLang)!;
  const toObj = BASICS_LANGUAGES.find((l) => l.code === toLang)!;

  function swap() {
    setFromLang(toLang);
    setToLang(fromLang);
  }

  if (activeTopic) {
    const shownCards = subGroup
      ? activeTopic.cards.filter((c) => c.subGroupId === subGroup)
      : activeTopic.cards;

    const studyCards: Card[] = shownCards.map((c, idx) => ({
      id: c.id,
      setId: activeTopic.id,
      languageA: c.languageA,
      languageB: c.languageB,
      notes: c.notes,
      position: idx,
      starred: false,
      updatedAt: 0,
    }));

    async function saveAsSet() {
      const ids = await localDb.importSets([
        {
          title: `${activeTopic!.title} (${fromObj.shortBadge} → ${toObj.shortBadge})`,
          description: activeTopic!.subtitle,
          languageAName: fromObj.displayName,
          languageBName: toObj.displayName,
          cards: shownCards.map((c) => ({
            languageA: c.languageA,
            languageB: c.languageB,
            notes: c.notes,
          })),
        },
      ]);
      onToast('Saved as study set & synced!');
      if (ids[0]) onSavedSet(ids[0]);
    }

    return (
      <div className="stack-lg">
        <div className="row-between">
          <button
            className="btn btn-ghost btn-sm"
            onClick={() => {
              setActiveTopicId(null);
              setSubGroup('');
            }}
          >
            <ArrowLeft size={16} /> All Basics & Grammar
          </button>
          <button className="btn btn-sm btn-outline" onClick={() => void saveAsSet()}>
            <BookmarkPlus size={15} /> Save as Study Set
          </button>
        </div>

        <div className="hero-card stack-sm">
          <span className="badge badge-secondary">
            {fromObj.displayName} → {toObj.displayName} · {shownCards.length} cards
          </span>
          <h1>{activeTopic.title}</h1>
          <p style={{ color: 'var(--ink-muted)' }}>{activeTopic.subtitle}</p>
          <div className="row" style={{ flexWrap: 'wrap', marginTop: 6 }}>
            {(['flashcards', 'learn', 'match', 'test'] as StudyMode[]).map((m) => (
              <button
                key={m}
                className="btn btn-sm btn-primary"
                onClick={() =>
                  onStudyBasics(m, {
                    title: activeTopic.title,
                    languageAName: fromObj.displayName,
                    languageBName: toObj.displayName,
                    cards: studyCards,
                  })
                }
              >
                {m[0].toUpperCase() + m.slice(1)}
              </button>
            ))}
          </div>
        </div>

        {activeTopic.subGroups.length > 0 && (
          <div className="chip-row">
            <button className={`chip ${subGroup === '' ? 'active' : ''}`} onClick={() => setSubGroup('')}>
              All ({activeTopic.cards.length})
            </button>
            {activeTopic.subGroups.map((sg) => (
              <button
                key={sg.id}
                className={`chip ${subGroup === sg.id ? 'active' : ''}`}
                onClick={() => setSubGroup(sg.id)}
              >
                {sg.label}
              </button>
            ))}
          </div>
        )}

        {activeTopic.rules.length > 0 && (
          <div className="stack-md">
            {activeTopic.rules.map((r, i) => (
              <div key={i} className="card stack-sm">
                <h3>{r.title}</h3>
                <p style={{ color: 'var(--ink-muted)', fontSize: '0.92rem' }}>{r.summary}</p>
                {r.tableHeader && r.tableRows && (
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>{r.tableHeader.map((h) => <th key={h}>{h}</th>)}</tr>
                      </thead>
                      <tbody>
                        {r.tableRows.map((row, rIdx) => (
                          <tr key={rIdx}>
                            {row.map((cell, cIdx) => (
                              <td key={cIdx} style={cIdx === 0 ? { fontWeight: 700 } : undefined}>
                                {cell}
                              </td>
                            ))}
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>{fromObj.displayName}</th>
                <th>{toObj.displayName}</th>
                <th>Notes</th>
              </tr>
            </thead>
            <tbody>
              {shownCards.map((c) => (
                <tr key={c.id}>
                  <td>
                    <div className="row">
                      {c.colorHex && (
                        <span
                          style={{
                            width: 16,
                            height: 16,
                            borderRadius: 99,
                            background: c.colorHex,
                            border: '1px solid var(--border)',
                            display: 'inline-block',
                          }}
                        />
                      )}
                      <strong>{c.languageA}</strong>
                    </div>
                  </td>
                  <td>{c.languageB}</td>
                  <td style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>{c.notes}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    );
  }

  const basicsList = topics.filter((t) => t.section === 'BASICS');
  const grammarList = topics.filter((t) => t.section === 'GRAMMAR');

  return (
    <div className="stack-lg">
      <div className="row-between">
        <div>
          <h1>Basics & Grammar</h1>
          <p style={{ color: 'var(--ink-muted)' }}>
            Built-in vocabulary essentials and grammar reference tables — study directly or save to your synced library.
          </p>
        </div>
        <div className="row">
          <select
            className="select"
            style={{ width: 'auto' }}
            value={fromLang}
            onChange={(e) => {
              const next = e.target.value as BasicsLangCode;
              setFromLang(next);
              if (next === toLang) setToLang(fromLang);
            }}
          >
            {BASICS_LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>{l.displayName}</option>
            ))}
          </select>
          <button className="btn btn-outline btn-sm" onClick={swap} title="Swap languages">
            <ArrowLeftRight size={15} />
          </button>
          <select
            className="select"
            style={{ width: 'auto' }}
            value={toLang}
            onChange={(e) => {
              const next = e.target.value as BasicsLangCode;
              setToLang(next);
              if (next === fromLang) setFromLang(toLang);
            }}
          >
            {BASICS_LANGUAGES.map((l) => (
              <option key={l.code} value={l.code}>{l.displayName}</option>
            ))}
          </select>
        </div>
      </div>

      <div className="stack-sm">
        <h3>Core Basics</h3>
        <div className="grid-3">
          {basicsList.map((t) => (
            <div key={t.id} className="card card-hover stack-sm" onClick={() => setActiveTopicId(t.id)}>
              <div className="row-between">
                <h3>{t.title}</h3>
                <span className="badge badge-primary">{t.cards.length}</span>
              </div>
              <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>{t.subtitle}</p>
            </div>
          ))}
        </div>
      </div>

      <div className="stack-sm">
        <h3>Grammar ({toObj.displayName})</h3>
        <div className="grid-3">
          {grammarList.map((t) => (
            <div key={t.id} className="card card-hover stack-sm" onClick={() => setActiveTopicId(t.id)}>
              <div className="row-between">
                <h3>{t.title}</h3>
                <span className="badge badge-secondary">{t.cards.length}</span>
              </div>
              <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>{t.subtitle}</p>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
