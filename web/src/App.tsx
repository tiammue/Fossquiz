import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  BarChart3,
  BookOpen,
  CloudOff,
  GraduationCap,
  Library,
  Moon,
  RefreshCw,
  Search,
  Settings,
  Sun,
  Upload,
} from 'lucide-react';
import { AuthGate } from './components/AuthGate';
import { CommandPalette } from './components/CommandPalette';
import { localDb } from './db/localDb';
import {
  adaptUnitsToSpanishVocab,
  buildDailySessionPlan,
  resolveStudyScope,
} from './domain/spanish/fsrs';
import { syncClient, type SyncStatusState } from './sync/syncClient';
import type {
  Card,
  DailyStudyScope,
  DifficultCardItem,
  LibrarySet,
  SpanishVocabRow,
  StudyMode,
  StudySession,
  ThemeMode,
} from './types';
import { BasicsView } from './views/BasicsView';
import { DifficultWordsView } from './views/DifficultWordsView';
import { EditSetView } from './views/EditSetView';
import { HistoryView } from './views/HistoryView';
import { HomeView } from './views/HomeView';
import { ImportView } from './views/ImportView';
import { SetDetailView } from './views/SetDetailView';
import { SettingsView } from './views/SettingsView';
import { SpanishSrsView } from './views/SpanishSrsView';
import { StudyView } from './views/StudyView';

type Route =
  | { name: 'home' }
  | { name: 'set'; setId: string }
  | { name: 'edit'; setId: string | null }
  | {
      name: 'study';
      mode: StudyMode;
      title: string;
      setIdForHistory: string;
      isRealSet: boolean;
      bestMatchMillis?: number;
      languageAName: string;
      languageBName: string;
      cardLanguageNames?: Map<string, { a: string; b: string }>;
      cards: Card[];
    }
  | { name: 'spanish' }
  | { name: 'difficult'; setId?: string | null }
  | { name: 'basics' }
  | { name: 'history' }
  | { name: 'import' }
  | { name: 'settings' };

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
}

export const App: React.FC = () => {
  const [authReady, setAuthReady] = useState(
    () => syncClient.getState().authenticated || syncClient.getState().offlineOnlyMode,
  );
  const [syncState, setSyncState] = useState<SyncStatusState>(() => syncClient.getState());
  const [route, setRoute] = useState<Route>({ name: 'home' });
  const [theme, setTheme] = useState<ThemeMode>(
    () => (localStorage.getItem('fossquiz_theme') as ThemeMode) || 'system',
  );
  const [toast, setToast] = useState<string | null>(null);
  const [installEvent, setInstallEvent] = useState<BeforeInstallPromptEvent | null>(null);
  const [cmdOpen, setCmdOpen] = useState(false);

  // Local offline-first data state
  const [library, setLibrary] = useState<LibrarySet[]>([]);
  const [sessions, setSessions] = useState<StudySession[]>([]);
  const [difficult, setDifficult] = useState<DifficultCardItem[]>([]);
  const [spanishRows, setSpanishRows] = useState<SpanishVocabRow[]>([]);
  const [scope, setScope] = useState<DailyStudyScope>({
    mode: 'up_to_unit',
    studiedUpToSetId: null,
    selectedSetIds: [],
    includeStarterDeck: true,
    updatedAt: 0,
  });

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 2800);
  }, []);

  const reloadLocal = useCallback(async () => {
    const [lib, sess, diff, sp, sc] = await Promise.all([
      localDb.getLibrary(),
      localDb.getSessions(),
      localDb.getDifficultCards(),
      localDb.getAllSpanishVocab(),
      localDb.getDailyStudyScope(),
    ]);
    setLibrary(lib);
    setSessions(sess);
    setDifficult(diff);
    setSpanishRows(sp);
    setScope(sc);
  }, []);

  useEffect(() => {
    syncClient.init();
    const unsubSync = syncClient.subscribe((st) => {
      setSyncState(st);
      if (st.status === 'unauthenticated' && !st.offlineOnlyMode) {
        setAuthReady(false);
      }
    });
    const unsubDb = localDb.subscribe(() => {
      void reloadLocal();
    });
    void reloadLocal();

    const onInstallPrompt = (e: Event) => {
      e.preventDefault();
      setInstallEvent(e as BeforeInstallPromptEvent);
    };
    const onGlobalKey = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setCmdOpen((v) => !v);
      }
    };
    window.addEventListener('beforeinstallprompt', onInstallPrompt);
    window.addEventListener('keydown', onGlobalKey);
    return () => {
      unsubSync();
      unsubDb();
      window.removeEventListener('beforeinstallprompt', onInstallPrompt);
      window.removeEventListener('keydown', onGlobalKey);
    };
  }, [reloadLocal]);

  useEffect(() => {
    localStorage.setItem('fossquiz_theme', theme);
    const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
    const isDark = theme === 'dark' || (theme === 'system' && prefersDark);
    document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
  }, [theme]);

  const spanishCounts = useMemo(() => {
    const resolved = resolveStudyScope(library, scope);
    const persisted = new Map(spanishRows.map((r) => [r.id, r]));
    const unitItems = adaptUnitsToSpanishVocab(resolved.includedUnits, persisted);
    const starterItems = resolved.includeStarterDeck ? spanishRows.filter((r) => !r.sourceSetId) : [];
    const plan = buildDailySessionPlan([...unitItems, ...starterItems]);
    return { due: plan.totalDueAvailable, newCount: plan.totalNewAvailable };
  }, [library, spanishRows, scope]);

  if (!authReady) {
    return <AuthGate onReady={() => { setAuthReady(true); void reloadLocal(); }} />;
  }

  function startSetStudy(setId: string, mode: StudyMode) {
    const found = library.find((l) => l.set.id === setId);
    if (!found) return;
    setRoute({
      name: 'study',
      mode,
      title: found.set.title,
      setIdForHistory: found.set.id,
      isRealSet: true,
      bestMatchMillis: found.set.bestMatchMillis,
      languageAName: found.set.languageAName,
      languageBName: found.set.languageBName,
      cards: found.cards,
    });
  }

  function startMultiStudy(mode: StudyMode, setIds: string[]) {
    const picked = library.filter((l) => setIds.includes(l.set.id));
    if (picked.length === 0) return;
    if (picked.length === 1) {
      startSetStudy(picked[0].set.id, mode);
      return;
    }
    const langMap = new Map(
      picked.map((p) => [p.set.id, { a: p.set.languageAName, b: p.set.languageBName }]),
    );
    setRoute({
      name: 'study',
      mode,
      title: `${picked.length} Units Combined`,
      setIdForHistory: `multi:${picked.map((p) => p.set.id).join(',')}`,
      isRealSet: true,
      languageAName: picked[0].set.languageAName,
      languageBName: picked[0].set.languageBName,
      cardLanguageNames: langMap,
      cards: picked.flatMap((p) => p.cards),
    });
  }

  function startDifficultStudy(mode: StudyMode, filterSetId: string | null) {
    const picked = filterSetId ? difficult.filter((d) => d.card.setId === filterSetId) : difficult;
    if (picked.length === 0) return;
    const langMap = new Map(
      picked.map((p) => [p.card.setId, { a: p.languageAName, b: p.languageBName }]),
    );
    setRoute({
      name: 'study',
      mode,
      title: filterSetId ? `Difficult — ${picked[0].setTitle}` : 'All Difficult Words',
      setIdForHistory: filterSetId || 'difficult-words',
      isRealSet: true,
      languageAName: picked[0].languageAName,
      languageBName: picked[0].languageBName,
      cardLanguageNames: langMap,
      cards: picked.map((p) => p.card),
    });
  }

  const navItems = [
    { key: 'home', label: 'Sets', icon: Library, onClick: () => setRoute({ name: 'home' }) },
    { key: 'spanish', label: 'Spanish SRS', icon: GraduationCap, onClick: () => setRoute({ name: 'spanish' }) },
    { key: 'difficult', label: 'Difficult', icon: AlertTriangle, onClick: () => setRoute({ name: 'difficult' }) },
    { key: 'basics', label: 'Basics', icon: BookOpen, onClick: () => setRoute({ name: 'basics' }) },
    { key: 'history', label: 'History', icon: BarChart3, onClick: () => setRoute({ name: 'history' }) },
    { key: 'import', label: 'Import', icon: Upload, onClick: () => setRoute({ name: 'import' }) },
    { key: 'settings', label: 'Sync', icon: Settings, onClick: () => setRoute({ name: 'settings' }) },
  ] as const;

  const activeNav = route.name === 'set' || route.name === 'edit' || route.name === 'study' ? 'home' : route.name;

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <button className="brand" onClick={() => setRoute({ name: 'home' })}>
            <img src="/icon.svg" alt="Fossquiz" width={30} height={30} style={{ borderRadius: 8 }} />
            <span className="brand-title">Fossquiz</span>
          </button>

          <nav className="desktop-nav">
            {navItems.map((n) => {
              const Icon = n.icon;
              return (
                <button
                  key={n.key}
                  className={`nav-pill ${activeNav === n.key ? 'active' : ''}`}
                  onClick={n.onClick}
                >
                  <Icon size={15} /> {n.label}
                </button>
              );
            })}
          </nav>

          <div className="topbar-right">
            <button
              className="btn btn-ghost btn-sm"
              onClick={() => setCmdOpen(true)}
              title="Quick Search (Ctrl+K / ⌘K)"
            >
              <Search size={15} />
            </button>
            <button
              className={`sync-chip ${syncState.status}`}
              onClick={() => {
                if (syncState.offlineOnlyMode) setRoute({ name: 'settings' });
                else void syncClient.syncNow(false);
              }}
              title="Click to sync with server"
            >
              {syncState.offlineOnlyMode || !syncState.online ? (
                <CloudOff size={14} />
              ) : (
                <RefreshCw size={14} className={syncState.status === 'syncing' ? 'spin' : ''} />
              )}
              <span>
                {syncState.offlineOnlyMode
                  ? 'Offline'
                  : syncState.status === 'syncing'
                    ? 'Syncing'
                    : syncState.pendingMutations > 0
                      ? `${syncState.pendingMutations} pending`
                      : syncState.status === 'synced'
                        ? 'Synced'
                        : syncState.status === 'error'
                          ? 'Sync Err'
                          : 'Sync'}
              </span>
            </button>

            <button
              className="btn btn-ghost btn-sm"
              onClick={() => setRoute({ name: 'settings' })}
              title="Settings & Sync"
            >
              <Settings size={16} />
            </button>
            <button
              className="btn btn-ghost btn-sm"
              onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}
              title="Toggle theme"
            >
              {theme === 'dark' ? <Sun size={16} /> : <Moon size={16} />}
            </button>
          </div>
        </div>
      </header>

      <main className="main-content">
        {route.name === 'home' && (
          <HomeView
            library={library}
            sessions={sessions}
            difficultCount={difficult.length}
            spanishDueCount={spanishCounts.due}
            spanishNewCount={spanishCounts.newCount}
            onOpenSet={(setId) => setRoute({ name: 'set', setId })}
            onCreateSet={() => setRoute({ name: 'edit', setId: null })}
            onImport={() => setRoute({ name: 'import' })}
            onOpenSpanish={() => setRoute({ name: 'spanish' })}
            onOpenDifficult={() => setRoute({ name: 'difficult' })}
            onOpenBasics={() => setRoute({ name: 'basics' })}
            onStudyMulti={startMultiStudy}
            onMergeSets={async (setIds) => {
              const picked = library.filter((l) => setIds.includes(l.set.id));
              if (picked.length < 2) return;
              const seen = new Set<string>();
              const mergedCards: Array<{ languageA: string; languageB: string; notes: string }> = [];
              for (const p of picked) {
                for (const c of p.cards) {
                  const key = `${c.languageA.trim().toLowerCase()}|${c.languageB.trim().toLowerCase()}`;
                  if (seen.has(key)) continue;
                  seen.add(key);
                  mergedCards.push({ languageA: c.languageA, languageB: c.languageB, notes: c.notes });
                }
              }
              const ids = await localDb.importSets([
                {
                  title: picked.map((p) => p.set.title).join(' + ').slice(0, 64),
                  description: `Merged from ${picked.length} sets (${mergedCards.length} unique cards)`,
                  languageAName: picked[0].set.languageAName,
                  languageBName: picked[0].set.languageBName,
                  cards: mergedCards,
                },
              ]);
              showToast(`Merged ${picked.length} sets (${mergedCards.length} unique cards)`);
              if (ids[0]) setRoute({ name: 'set', setId: ids[0] });
            }}
          />
        )}

        {route.name === 'set' && (() => {
          const item = library.find((l) => l.set.id === route.setId);
          if (!item) {
            return (
              <div className="card">
                <p>Set not found.</p>
                <button className="btn btn-outline btn-sm" onClick={() => setRoute({ name: 'home' })}>Back</button>
              </div>
            );
          }
          return (
            <SetDetailView
              item={item}
              difficultCount={difficult.filter((d) => d.card.setId === item.set.id).length}
              onBack={() => setRoute({ name: 'home' })}
              onEdit={() => setRoute({ name: 'edit', setId: item.set.id })}
              onStudy={(m) => startSetStudy(item.set.id, m)}
              onOpenDifficult={() => setRoute({ name: 'difficult', setId: item.set.id })}
              onDeleted={() => setRoute({ name: 'home' })}
              onToast={showToast}
            />
          );
        })()}

        {route.name === 'edit' && (
          <EditSetView
            existing={route.setId ? library.find((l) => l.set.id === route.setId) ?? null : null}
            onBack={() => setRoute(route.setId ? { name: 'set', setId: route.setId } : { name: 'home' })}
            onSaved={(id) => setRoute({ name: 'set', setId: id })}
            onToast={showToast}
          />
        )}

        {route.name === 'study' && (
          <StudyView
            mode={route.mode}
            title={route.title}
            setIdForHistory={route.setIdForHistory}
            isRealSet={route.isRealSet}
            bestMatchMillis={route.bestMatchMillis}
            languageAName={route.languageAName}
            languageBName={route.languageBName}
            cardLanguageNames={route.cardLanguageNames}
            cards={route.cards}
            onBack={() => setRoute({ name: 'home' })}
            onModeChange={(nextMode) => setRoute({ ...route, mode: nextMode })}
          />
        )}

        {route.name === 'spanish' && (
          <SpanishSrsView
            library={library}
            spanishRows={spanishRows}
            scope={scope}
            onToast={showToast}
          />
        )}

        {route.name === 'difficult' && (
          <DifficultWordsView
            items={difficult}
            library={library}
            initialSetId={route.setId ?? null}
            onStudy={startDifficultStudy}
            onToast={showToast}
          />
        )}

        {route.name === 'basics' && (
          <BasicsView
            onStudyBasics={(mode, payload) =>
              setRoute({
                name: 'study',
                mode,
                title: payload.title,
                setIdForHistory: `basics:${payload.title}`,
                isRealSet: false,
                languageAName: payload.languageAName,
                languageBName: payload.languageBName,
                cards: payload.cards,
              })
            }
            onSavedSet={(id) => setRoute({ name: 'set', setId: id })}
            onToast={showToast}
          />
        )}

        {route.name === 'history' && (
          <HistoryView sessions={sessions} library={library} onToast={showToast} />
        )}

        {route.name === 'import' && (
          <ImportView
            onImported={(ids) => {
              if (ids.length === 1) setRoute({ name: 'set', setId: ids[0] });
              else setRoute({ name: 'home' });
            }}
            onToast={showToast}
          />
        )}

        {route.name === 'settings' && (
          <SettingsView
            syncState={syncState}
            theme={theme}
            onThemeChange={setTheme}
            installPromptAvailable={Boolean(installEvent)}
            onInstallPwa={async () => {
              if (!installEvent) return;
              await installEvent.prompt();
              setInstallEvent(null);
            }}
            onSignOut={() => {
              syncClient.signOut();
              setAuthReady(false);
            }}
            onToast={showToast}
          />
        )}
      </main>

      {/* Mobile Bottom Nav */}
      <nav className="bottom-nav">
        <div className="bottom-nav-inner">
          {navItems.slice(0, 6).map((n) => {
            const Icon = n.icon;
            return (
              <button
                key={n.key}
                className={`bottom-nav-btn ${activeNav === n.key ? 'active' : ''}`}
                onClick={n.onClick}
              >
                <Icon size={18} />
                <span>{n.label.split(' ')[0]}</span>
              </button>
            );
          })}
        </div>
      </nav>

      <CommandPalette
        open={cmdOpen}
        onClose={() => setCmdOpen(false)}
        library={library}
        onSyncNow={() => {
          void syncClient.syncNow(false);
          showToast('Syncing with server…');
        }}
        onNavigate={(target, setId) => {
          if (target === 'set' && setId) setRoute({ name: 'set', setId });
          else if (target === 'edit') setRoute({ name: 'edit', setId: null });
          else if (target === 'spanish') setRoute({ name: 'spanish' });
          else if (target === 'difficult') setRoute({ name: 'difficult' });
          else if (target === 'basics') setRoute({ name: 'basics' });
          else if (target === 'history') setRoute({ name: 'history' });
          else if (target === 'import') setRoute({ name: 'import' });
          else if (target === 'settings') setRoute({ name: 'settings' });
          else setRoute({ name: 'home' });
        }}
      />

      {toast && <div className="toast">{toast}</div>}
    </div>
  );
};
