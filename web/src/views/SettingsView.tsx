import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Copy,
  Download,
  Eye,
  EyeOff,
  LogOut,
  RefreshCw,
  RotateCw,
  Smartphone,
  Sparkles,
} from 'lucide-react';
import { syncClient, type SyncStatusState } from '../sync/syncClient';
import type { ThemeMode } from '../types';

const AI_PRESETS = [
  { id: 'openai', name: 'OpenAI', baseUrl: 'https://api.openai.com/v1', model: 'gpt-4o-mini', format: 'openai' as const },
  { id: 'anthropic', name: 'Anthropic (Claude)', baseUrl: 'https://api.anthropic.com/v1', model: 'claude-haiku-4-5', format: 'anthropic' as const },
  { id: 'gemini', name: 'Google Gemini', baseUrl: 'https://generativelanguage.googleapis.com/v1beta', model: 'gemini-2.5-flash', format: 'gemini' as const },
  { id: 'openrouter', name: 'OpenRouter', baseUrl: 'https://openrouter.ai/api/v1', model: 'openai/gpt-4o-mini', format: 'openai' as const },
  { id: 'groq', name: 'Groq', baseUrl: 'https://api.groq.com/openai/v1', model: 'llama-3.3-70b-versatile', format: 'openai' as const },
  { id: 'mistral', name: 'Mistral', baseUrl: 'https://api.mistral.ai/v1', model: 'mistral-small-latest', format: 'openai' as const },
  { id: 'deepseek', name: 'DeepSeek', baseUrl: 'https://api.deepseek.com/v1', model: 'deepseek-chat', format: 'openai' as const },
  { id: 'xai', name: 'xAI (Grok)', baseUrl: 'https://api.x.ai/v1', model: 'grok-3-mini', format: 'openai' as const },
  { id: 'custom', name: 'Custom provider', baseUrl: '', model: '', format: 'openai' as const },
];

interface Props {
  syncState: SyncStatusState;
  theme: ThemeMode;
  onThemeChange: (mode: ThemeMode) => void;
  installPromptAvailable: boolean;
  onInstallPwa: () => void;
  onSignOut: () => void;
  onToast: (msg: string) => void;
}

export const SettingsView: React.FC<Props> = ({
  syncState,
  theme,
  onThemeChange,
  installPromptAvailable,
  onInstallPwa,
  onSignOut,
  onToast,
}) => {
  const [showToken, setShowToken] = useState(false);
  const [aiProvider, setAiProvider] = useState('openai');
  const [aiBaseUrl, setAiBaseUrl] = useState('https://api.openai.com/v1');
  const [aiModel, setAiModel] = useState('gpt-4o-mini');
  const [aiFormat, setAiFormat] = useState<'openai' | 'anthropic' | 'gemini'>('openai');
  const [aiKey, setAiKey] = useState('');
  const [aiHasKey, setAiHasKey] = useState(false);
  const [aiMsg, setAiMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [aiBusy, setAiBusy] = useState(false);

  const serverOrigin = typeof window !== 'undefined' ? window.location.origin : '';

  useEffect(() => {
    if (!syncState.authenticated || syncState.offlineOnlyMode) return;
    void (async () => {
      try {
        const res = await syncClient.authFetch('/api/ai/config');
        if (!res.ok) return;
        const data = (await res.json()) as {
          providerId: string;
          baseUrl: string;
          model: string;
          apiFormat: 'openai' | 'anthropic' | 'gemini';
          hasApiKey: boolean;
        };
        setAiProvider(data.providerId || 'openai');
        setAiBaseUrl(data.baseUrl || '');
        setAiModel(data.model || '');
        setAiFormat(data.apiFormat || 'openai');
        setAiHasKey(Boolean(data.hasApiKey));
      } catch {
        // ignore offline
      }
    })();
  }, [syncState.authenticated, syncState.offlineOnlyMode]);

  async function saveAi(clearApiKey = false) {
    setAiBusy(true);
    setAiMsg(null);
    try {
      const res = await syncClient.authFetch('/api/ai/config', {
        method: 'PUT',
        body: JSON.stringify({
          providerId: aiProvider,
          baseUrl: aiBaseUrl,
          model: aiModel,
          apiFormat: aiFormat,
          ...(aiKey.trim() ? { apiKey: aiKey.trim() } : {}),
          ...(clearApiKey ? { clearApiKey: true } : {}),
        }),
      });
      const data = (await res.json()) as { hasApiKey?: boolean; error?: string };
      if (!res.ok) throw new Error(data.error || 'Failed to save AI settings');
      setAiHasKey(Boolean(data.hasApiKey));
      setAiKey('');
      setAiMsg({ ok: true, text: clearApiKey ? 'API key removed.' : 'AI settings saved on server.' });
    } catch (err) {
      setAiMsg({ ok: false, text: err instanceof Error ? err.message : 'Save failed' });
    } finally {
      setAiBusy(false);
    }
  }

  async function testAi() {
    setAiBusy(true);
    setAiMsg(null);
    try {
      const res = await syncClient.authFetch('/api/ai/test', {
        method: 'POST',
        body: JSON.stringify({
          providerId: aiProvider,
          baseUrl: aiBaseUrl,
          model: aiModel,
          apiFormat: aiFormat,
          ...(aiKey.trim() ? { apiKey: aiKey.trim() } : {}),
        }),
      });
      const data = (await res.json()) as { ok?: boolean; reply?: string; error?: string };
      if (!res.ok || !data.ok) throw new Error(data.error || 'Connection test failed');
      setAiMsg({ ok: true, text: `Connected! Model replied: "${data.reply}"` });
    } catch (err) {
      setAiMsg({ ok: false, text: err instanceof Error ? err.message : 'Connection failed' });
    } finally {
      setAiBusy(false);
    }
  }

  return (
    <div className="stack-lg">
      <h1>Settings & Sync</h1>

      {/* Android Pairing & Sync Card */}
      <div className="card stack-md">
        <div className="row-between">
          <div className="row">
            <Smartphone size={22} color="var(--primary)" />
            <div>
              <h3>Server Sync & Android Pairing</h3>
              <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
                Enter these details in the Android app under <strong>Settings → Cloud / Server Sync</strong>.
              </p>
            </div>
          </div>
          <span className={`badge ${syncState.status === 'synced' ? 'badge-secondary' : ''}`}>
            {syncState.offlineOnlyMode ? 'Offline Only' : syncState.status}
          </span>
        </div>

        <div className="grid-2">
          <div>
            <label className="label">Server URL</label>
            <div className="row">
              <input className="input" readOnly value={serverOrigin} />
              <button
                className="btn btn-outline btn-sm"
                onClick={() => {
                  void navigator.clipboard.writeText(serverOrigin);
                  onToast('Copied Server URL');
                }}
              >
                <Copy size={15} />
              </button>
            </div>
          </div>

          <div>
            <label className="label">Sync Token (for Android App)</label>
            <div className="row">
              <input
                className="input"
                readOnly
                type={showToken ? 'text' : 'password'}
                value={syncState.syncToken ?? 'Sign in to view token'}
              />
              <button className="btn btn-outline btn-sm" onClick={() => setShowToken((v) => !v)}>
                {showToken ? <EyeOff size={15} /> : <Eye size={15} />}
              </button>
              {syncState.syncToken && (
                <button
                  className="btn btn-outline btn-sm"
                  onClick={() => {
                    void navigator.clipboard.writeText(syncState.syncToken!);
                    onToast('Copied Sync Token');
                  }}
                >
                  <Copy size={15} />
                </button>
              )}
            </div>
          </div>
        </div>

        {syncState.lastSyncAt > 0 && (
          <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
            Last synced: {new Date(syncState.lastSyncAt).toLocaleString()}
          </p>
        )}
        {syncState.lastError && <div className="alert alert-err">{syncState.lastError}</div>}

        <div className="row" style={{ flexWrap: 'wrap' }}>
          <button className="btn btn-primary btn-sm" onClick={() => void syncClient.syncNow(false)}>
            <RefreshCw size={15} /> Sync Now
          </button>
          <button className="btn btn-outline btn-sm" onClick={() => void syncClient.syncNow(true)}>
            <RotateCw size={15} /> Full Resync
          </button>
          {syncState.authenticated && !syncState.offlineOnlyMode && (
            <button
              className="btn btn-outline btn-sm"
              onClick={async () => {
                if (!confirm('Rotate Sync Token? You will need to update it on your Android app.')) return;
                await syncClient.rotateSyncToken();
                onToast('Generated a new Sync Token');
              }}
            >
              Rotate Token
            </button>
          )}
          <button className="btn btn-danger btn-sm" onClick={onSignOut}>
            <LogOut size={15} /> {syncState.offlineOnlyMode ? 'Connect to Server' : 'Sign Out'}
          </button>
        </div>
      </div>

      {/* PWA Installation */}
      {installPromptAvailable && (
        <div className="card row-between">
          <div>
            <h3>Install Fossquiz App</h3>
            <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
              Install Fossquiz as an offline-capable desktop or mobile PWA.
            </p>
          </div>
          <button className="btn btn-secondary" onClick={onInstallPwa}>
            <Download size={16} /> Install PWA
          </button>
        </div>
      )}

      {/* Appearance */}
      <div className="card stack-sm">
        <h3>Appearance</h3>
        <div className="chip-row">
          {(['system', 'light', 'dark'] as ThemeMode[]).map((m) => (
            <button key={m} className={`chip ${theme === m ? 'active' : ''}`} onClick={() => onThemeChange(m)}>
              {m[0].toUpperCase() + m.slice(1)}
            </button>
          ))}
        </div>
      </div>

      {/* Server AI Assistant Config */}
      {syncState.authenticated && !syncState.offlineOnlyMode && (
        <div className="card stack-md">
          <div className="row-between">
            <div className="row">
              <Sparkles size={20} color="var(--secondary)" />
              <div>
                <h3>AI Assistant (Server Proxy)</h3>
                <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                  Used inside the Set Editor to fix spelling and add IPA Lautschrift without CORS issues.
                </p>
              </div>
            </div>
            {aiHasKey && (
              <span className="badge badge-secondary">
                <CheckCircle2 size={13} /> Key Saved
              </span>
            )}
          </div>

          <div className="grid-2">
            <div>
              <label className="label">Provider Preset</label>
              <select
                className="select"
                value={aiProvider}
                onChange={(e) => {
                  const p = AI_PRESETS.find((x) => x.id === e.target.value);
                  setAiProvider(e.target.value);
                  if (p && p.id !== 'custom') {
                    setAiBaseUrl(p.baseUrl);
                    setAiModel(p.model);
                    setAiFormat(p.format);
                  }
                }}
              >
                {AI_PRESETS.map((p) => (
                  <option key={p.id} value={p.id}>{p.name}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="label">API Key {aiHasKey ? '(leave blank to keep saved key)' : ''}</label>
              <input
                type="password"
                className="input"
                value={aiKey}
                onChange={(e) => setAiKey(e.target.value)}
                placeholder={aiHasKey ? '••••••••••••' : 'sk-...'}
              />
            </div>
            <div>
              <label className="label">Model</label>
              <input className="input" value={aiModel} onChange={(e) => setAiModel(e.target.value)} />
            </div>
            <div>
              <label className="label">Base URL</label>
              <input className="input" value={aiBaseUrl} onChange={(e) => setAiBaseUrl(e.target.value)} />
            </div>
          </div>

          <div className="chip-row">
            {(['openai', 'anthropic', 'gemini'] as const).map((fmt) => (
              <button key={fmt} className={`chip ${aiFormat === fmt ? 'active' : ''}`} onClick={() => setAiFormat(fmt)}>
                {fmt === 'openai' ? 'OpenAI-compatible' : fmt === 'anthropic' ? 'Anthropic' : 'Gemini'}
              </button>
            ))}
          </div>

          {aiMsg && <div className={`alert ${aiMsg.ok ? 'alert-ok' : 'alert-err'}`}>{aiMsg.text}</div>}

          <div className="row" style={{ flexWrap: 'wrap' }}>
            <button className="btn btn-primary btn-sm" disabled={aiBusy} onClick={() => void saveAi(false)}>
              Save AI Settings
            </button>
            <button className="btn btn-outline btn-sm" disabled={aiBusy} onClick={() => void testAi()}>
              Test Connection
            </button>
            {aiHasKey && (
              <button className="btn btn-danger btn-sm" disabled={aiBusy} onClick={() => void saveAi(true)}>
                Remove Key
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
