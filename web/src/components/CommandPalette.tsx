import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  BarChart3,
  BookOpen,
  GraduationCap,
  Library,
  Plus,
  RefreshCw,
  Search,
  Settings,
  Upload,
} from 'lucide-react';
import type { LibrarySet } from '../types';

export interface CommandAction {
  id: string;
  label: string;
  subtitle?: string;
  group: string;
  icon: React.ReactNode;
  run: () => void;
}

interface Props {
  open: boolean;
  onClose: () => void;
  library: LibrarySet[];
  onNavigate: (target: string, setId?: string) => void;
  onSyncNow: () => void;
}

export const CommandPalette: React.FC<Props> = ({
  open,
  onClose,
  library,
  onNavigate,
  onSyncNow,
}) => {
  const [query, setQuery] = useState('');
  const [selectedIdx, setSelectedIdx] = useState(0);

  useEffect(() => {
    if (open) {
      setQuery('');
      setSelectedIdx(0);
    }
  }, [open]);

  const actions = useMemo<CommandAction[]>(() => {
    const base: CommandAction[] = [
      {
        id: 'act-spanish',
        label: 'Spanish FSRS SRS',
        subtitle: 'Daily spaced repetition session',
        group: 'Quick Actions',
        icon: <GraduationCap size={16} />,
        run: () => onNavigate('spanish'),
      },
      {
        id: 'act-new',
        label: 'Create New Study Set',
        subtitle: 'Build a vocabulary deck',
        group: 'Quick Actions',
        icon: <Plus size={16} />,
        run: () => onNavigate('edit'),
      },
      {
        id: 'act-sync',
        label: 'Sync Now with Server',
        subtitle: 'Push & pull Android + PWA changes',
        group: 'Quick Actions',
        icon: <RefreshCw size={16} />,
        run: onSyncNow,
      },
      {
        id: 'act-difficult',
        label: 'Difficult Words',
        subtitle: 'Review missed cards',
        group: 'Quick Actions',
        icon: <AlertTriangle size={16} />,
        run: () => onNavigate('difficult'),
      },
      {
        id: 'act-basics',
        label: 'Basics & Grammar',
        subtitle: 'Colors, numbers, Tempus, Ser vs. Estar',
        group: 'Quick Actions',
        icon: <BookOpen size={16} />,
        run: () => onNavigate('basics'),
      },
      {
        id: 'act-history',
        label: 'History & Analytics',
        subtitle: 'Streaks, charts & heatmap',
        group: 'Quick Actions',
        icon: <BarChart3 size={16} />,
        run: () => onNavigate('history'),
      },
      {
        id: 'act-import',
        label: 'Import JSON / CSV / Quizlet',
        subtitle: 'Add vocabulary from files or AI',
        group: 'Quick Actions',
        icon: <Upload size={16} />,
        run: () => onNavigate('import'),
      },
      {
        id: 'act-settings',
        label: 'Settings, QR Pairing & Backup',
        subtitle: 'Pair Android, AI keys, backups',
        group: 'Quick Actions',
        icon: <Settings size={16} />,
        run: () => onNavigate('settings'),
      },
    ];

    const setActions: CommandAction[] = library.map(({ set, cards }) => ({
      id: `set-${set.id}`,
      label: set.title,
      subtitle: `${set.languageAName} ↔ ${set.languageBName} · ${cards.length} cards`,
      group: 'Study Sets',
      icon: <Library size={16} />,
      run: () => onNavigate('set', set.id),
    }));

    const q = query.trim().toLowerCase();
    if (!q) return [...base, ...setActions.slice(0, 8)];

    const matchedSetsAndActions = [...base, ...setActions].filter(
      (a) =>
        a.label.toLowerCase().includes(q) || (a.subtitle?.toLowerCase().includes(q) ?? false),
    );

    const cardMatches: CommandAction[] = [];
    for (const { set, cards } of library) {
      for (const c of cards) {
        if (
          c.languageA.toLowerCase().includes(q) ||
          c.languageB.toLowerCase().includes(q) ||
          c.notes.toLowerCase().includes(q)
        ) {
          cardMatches.push({
            id: `card-${c.id}`,
            label: `${c.languageA} → ${c.languageB}`,
            subtitle: `in ${set.title}${c.notes ? ` · ${c.notes}` : ''}`,
            group: 'Matching Cards',
            icon: <Search size={15} />,
            run: () => onNavigate('set', set.id),
          });
          if (cardMatches.length >= 8) break;
        }
      }
      if (cardMatches.length >= 8) break;
    }

    return [...matchedSetsAndActions, ...cardMatches].slice(0, 14);
  }, [library, query, onNavigate, onSyncNow]);

  useEffect(() => {
    setSelectedIdx(0);
  }, [query]);

  if (!open) return null;

  function handleKeyDown(e: React.KeyboardEvent) {
    if (e.key === 'Escape') {
      e.preventDefault();
      onClose();
    } else if (e.key === 'ArrowDown') {
      e.preventDefault();
      setSelectedIdx((i) => Math.min(actions.length - 1, i + 1));
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setSelectedIdx((i) => Math.max(0, i - 1));
    } else if (e.key === 'Enter' && actions[selectedIdx]) {
      e.preventDefault();
      actions[selectedIdx].run();
      onClose();
    }
  }

  return (
    <div
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 100,
        background: 'rgba(0, 0, 0, 0.45)',
        backdropFilter: 'blur(3px)',
        display: 'flex',
        alignItems: 'flex-start',
        justifyContent: 'center',
        padding: '10vh 16px 16px',
      }}
      onClick={onClose}
    >
      <div
        className="card stack-sm"
        style={{ width: '100%', maxWidth: 560, padding: 14, boxShadow: 'var(--shadow-lg)' }}
        onClick={(e) => e.stopPropagation()}
        onKeyDown={handleKeyDown}
      >
        <div className="row" style={{ borderBottom: '1px solid var(--border)', paddingBottom: 10 }}>
          <Search size={18} color="var(--ink-muted)" />
          <input
            autoFocus
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search sets, cards, or jump anywhere… (Esc to close)"
            style={{
              border: 'none',
              outline: 'none',
              background: 'transparent',
              width: '100%',
              fontSize: '0.98rem',
            }}
          />
          <span className="badge">⌘K</span>
        </div>

        <div className="stack-sm" style={{ maxHeight: '55vh', overflowY: 'auto', gap: 4 }}>
          {actions.length === 0 ? (
            <div style={{ padding: 20, textAlign: 'center', color: 'var(--ink-muted)', fontSize: '0.9rem' }}>
              No matching sets, cards, or commands.
            </div>
          ) : (
            actions.map((act, idx) => (
              <button
                key={act.id}
                onMouseEnter={() => setSelectedIdx(idx)}
                onClick={() => {
                  act.run();
                  onClose();
                }}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: 10,
                  width: '100%',
                  textAlign: 'left',
                  padding: '9px 12px',
                  borderRadius: 'var(--radius-sm)',
                  border: 'none',
                  cursor: 'pointer',
                  background: idx === selectedIdx ? 'var(--primary-soft)' : 'transparent',
                  color: idx === selectedIdx ? 'var(--primary-on-soft)' : 'var(--ink)',
                }}
              >
                <div className="row" style={{ minWidth: 0 }}>
                  {act.icon}
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 600, fontSize: '0.92rem' }}>{act.label}</div>
                    {act.subtitle && (
                      <div style={{ fontSize: '0.78rem', opacity: 0.78, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                        {act.subtitle}
                      </div>
                    )}
                  </div>
                </div>
                <span className="badge" style={{ flexShrink: 0 }}>{act.group}</span>
              </button>
            ))
          )}
        </div>
      </div>
    </div>
  );
};
