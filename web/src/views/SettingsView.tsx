import React, { useCallback, useEffect, useState } from 'react';
import QRCode from 'qrcode';
import {
  CheckCircle2,
  Copy,
  Database,
  Download,
  Eye,
  EyeOff,
  HardDriveUpload,
  KeyRound,
  Laptop,
  LogOut,
  QrCode,
  RefreshCw,
  RotateCw,
  Smartphone,
  Sparkles,
  Trash2,
} from 'lucide-react';
import {
  syncClient,
  type ServerStatsInfo,
  type SyncDeviceInfo,
  type SyncStatusState,
} from '../sync/syncClient';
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
  const defaultOrigin = typeof window !== 'undefined' ? window.location.origin : '';
  const [pairingUrl, setPairingUrl] = useState(defaultOrigin);
  const [showToken, setShowToken] = useState(false);
  const [showQr, setShowQr] = useState(true);
  const [qrDataUrl, setQrDataUrl] = useState<string | null>(null);

  const [devices, setDevices] = useState<SyncDeviceInfo[]>([]);
  const [serverStats, setServerStats] = useState<ServerStatsInfo | null>(null);
  const [backupBusy, setBackupBusy] = useState(false);

  const [newPassword, setNewPassword] = useState('');
  const [pwBusy, setPwBusy] = useState(false);

  const [aiProvider, setAiProvider] = useState('openai');
  const [aiBaseUrl, setAiBaseUrl] = useState('https://api.openai.com/v1');
  const [aiModel, setAiModel] = useState('gpt-4o-mini');
  const [aiFormat, setAiFormat] = useState<'openai' | 'anthropic' | 'gemini'>('openai');
  const [aiKey, setAiKey] = useState('');
  const [aiHasKey, setAiHasKey] = useState(false);
  const [aiMsg, setAiMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [aiBusy, setAiBusy] = useState(false);

  const cleanPairingUrl = pairingUrl.trim().replace(/\/+$/, '');
  const pairingLink =
    syncState.syncToken && cleanPairingUrl
      ? `fossquiz://pair?url=${encodeURIComponent(cleanPairingUrl)}&token=${encodeURIComponent(syncState.syncToken)}`
      : '';

  const isLocalhostUrl = /^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(cleanPairingUrl);

  useEffect(() => {
    if (!pairingLink || !showQr) {
      setQrDataUrl(null);
      return;
    }
    void QRCode.toDataURL(pairingLink, {
      width: 220,
      margin: 2,
      color: { dark: '#1C1915', light: '#FFFBF5' },
    })
      .then(setQrDataUrl)
      .catch(() => setQrDataUrl(null));
  }, [pairingLink, showQr]);

  const loadServerMeta = useCallback(async () => {
    if (!syncState.authenticated || syncState.offlineOnlyMode) return;
    try {
      const [devRes, statsRes, aiRes] = await Promise.all([
        syncClient.authFetch('/api/sync/devices'),
        syncClient.authFetch('/api/stats'),
        syncClient.authFetch('/api/ai/config'),
      ]);
      if (devRes.ok) {
        const d = (await devRes.json()) as { devices?: SyncDeviceInfo[] };
        setDevices(d.devices ?? []);
      }
      if (statsRes.ok) {
        setServerStats((await statsRes.json()) as ServerStatsInfo);
      }
      if (aiRes.ok) {
        const data = (await aiRes.json()) as {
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
      }
    } catch {
      // offline
    }
  }, [syncState.authenticated, syncState.offlineOnlyMode]);

  useEffect(() => {
    void loadServerMeta();
  }, [loadServerMeta, syncState.lastSyncAt]);

  async function handleDownloadBackup() {
    setBackupBusy(true);
    try {
      const res = await syncClient.authFetch('/api/backup/export');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const text = await res.text();
      const blob = new Blob([text], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `fossquiz-backup-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      URL.revokeObjectURL(url);
      onToast('Downloaded full server backup');
    } catch (err) {
      onToast(err instanceof Error ? err.message : 'Backup download failed');
    } finally {
      setBackupBusy(false);
    }
  }

  async function handleRestoreBackup(file: File) {
    setBackupBusy(true);
    try {
      const text = await file.text();
      const res = await syncClient.authFetch('/api/backup/import', {
        method: 'POST',
        body: text,
      });
      const data = (await res.json()) as { ok?: boolean; error?: string };
      if (!res.ok || !data.ok) throw new Error(data.error || 'Backup restore failed');
      await syncClient.syncNow(true);
      await loadServerMeta();
      onToast('Backup restored and synced!');
    } catch (err) {
      onToast(err instanceof Error ? err.message : 'Backup restore failed');
    } finally {
      setBackupBusy(false);
    }
  }

  async function handleChangePassword(e: React.FormEvent) {
    e.preventDefault();
    if (newPassword.trim().length < 4) {
      onToast('Password must be at least 4 characters');
      return;
    }
    setPwBusy(true);
    try {
      const res = await syncClient.authFetch('/api/auth/change-password', {
        method: 'POST',
        body: JSON.stringify({ newPassword: newPassword.trim() }),
      });
      const data = (await res.json()) as { ok?: boolean; error?: string };
      if (!res.ok || !data.ok) throw new Error(data.error || 'Failed to update password');
      setNewPassword('');
      onToast('Server password updated');
    } catch (err) {
      onToast(err instanceof Error ? err.message : 'Password change failed');
    } finally {
      setPwBusy(false);
    }
  }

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

      {/* Android Pairing & QR Code Card */}
      <div className="card stack-md">
        <div className="row-between">
          <div className="row">
            <Smartphone size={22} color="var(--primary)" />
            <div>
              <h3>Server Sync & One-Tap Android Pairing</h3>
              <p style={{ fontSize: '0.86rem', color: 'var(--ink-muted)' }}>
                Scan this QR code with your Android camera to pair Fossquiz in one tap, or paste the URL & Token in Settings.
              </p>
            </div>
          </div>
          <span className={`badge ${syncState.status === 'synced' ? 'badge-secondary' : ''}`}>
            {syncState.offlineOnlyMode
              ? 'Offline Only'
              : syncState.pendingMutations > 0
                ? `${syncState.pendingMutations} pending`
                : syncState.status}
          </span>
        </div>

        <div className="grid-2" style={{ alignItems: 'start' }}>
          <div className="stack-md">
            <div>
              <label className="label">Reachable Server URL (for Android)</label>
              <div className="row">
                <input
                  className="input"
                  value={pairingUrl}
                  onChange={(e) => setPairingUrl(e.target.value)}
                  placeholder="https://quiz.example.com or http://192.168.1.50:3000"
                />
                <button
                  className="btn btn-outline btn-sm"
                  onClick={() => {
                    void navigator.clipboard.writeText(cleanPairingUrl);
                    onToast('Copied Server URL');
                  }}
                >
                  <Copy size={15} />
                </button>
              </div>
              {isLocalhostUrl && (
                <p style={{ fontSize: '0.78rem', color: 'var(--primary)', marginTop: 4 }}>
                  Tip: Replace localhost with your computer’s LAN IP, Tailscale IP, or domain before scanning from your phone.
                </p>
              )}
            </div>

            <div>
              <label className="label">Sync Token</label>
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

            {pairingLink && (
              <div className="row" style={{ flexWrap: 'wrap' }}>
                <button
                  className="btn btn-outline btn-sm"
                  onClick={() => {
                    void navigator.clipboard.writeText(pairingLink);
                    onToast('Copied fossquiz://pair link');
                  }}
                >
                  <Copy size={14} /> Copy Pairing Link
                </button>
                <button className="btn btn-ghost btn-sm" onClick={() => setShowQr((v) => !v)}>
                  <QrCode size={14} /> {showQr ? 'Hide QR' : 'Show QR'}
                </button>
              </div>
            )}
          </div>

          {qrDataUrl && (
            <div
              className="stack-sm"
              style={{
                alignItems: 'center',
                justifyContent: 'center',
                background: 'var(--bg)',
                borderRadius: 'var(--radius-md)',
                padding: 16,
                border: '1px solid var(--border)',
              }}
            >
              <img src={qrDataUrl} alt="Android Pairing QR Code" width={196} height={196} style={{ borderRadius: 10 }} />
              <span style={{ fontSize: '0.78rem', color: 'var(--ink-muted)', textAlign: 'center' }}>
                Point Android Camera at QR → opens Fossquiz & syncs
              </span>
            </div>
          )}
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
                if (!confirm('Rotate Sync Token? You will need to re-pair your Android app.')) return;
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

      {/* Linked Devices & Server Health */}
      {syncState.authenticated && !syncState.offlineOnlyMode && (
        <div className="card stack-md">
          <div className="row-between">
            <div className="row">
              <Database size={20} color="var(--secondary)" />
              <div>
                <h3>Linked Devices & Full Backup</h3>
                <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                  {serverStats
                    ? `${serverStats.setsCount} sets · ${serverStats.cardsCount} cards · ${serverStats.sessionsCount} sessions · ${(serverStats.dbSizeBytes / 1024).toFixed(1)} KB SQLite`
                    : 'Server database overview & snapshot backups'}
                </p>
              </div>
            </div>
            <div className="row" style={{ flexWrap: 'wrap' }}>
              <button className="btn btn-outline btn-sm" disabled={backupBusy} onClick={() => void handleDownloadBackup()}>
                <Download size={14} /> Export Full Backup
              </button>
              <label className="btn btn-outline btn-sm" style={{ cursor: 'pointer' }}>
                <HardDriveUpload size={14} /> Restore Backup
                <input
                  type="file"
                  accept=".json,application/json"
                  style={{ display: 'none' }}
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) void handleRestoreBackup(f);
                    e.target.value = '';
                  }}
                />
              </label>
            </div>
          </div>

          {devices.length > 0 && (
            <div className="stack-sm">
              {devices.map((d) => (
                <div
                  key={d.clientId}
                  className="row-between"
                  style={{
                    padding: '10px 12px',
                    borderRadius: 'var(--radius-sm)',
                    background: 'var(--bg)',
                    border: '1px solid var(--border)',
                  }}
                >
                  <div className="row">
                    {d.platform === 'android' ? (
                      <Smartphone size={17} color="var(--secondary)" />
                    ) : (
                      <Laptop size={17} color="var(--primary)" />
                    )}
                    <div>
                      <div style={{ fontWeight: 600, fontSize: '0.9rem' }}>{d.deviceName}</div>
                      <div style={{ fontSize: '0.78rem', color: 'var(--ink-muted)' }}>
                        Last synced {new Date(d.lastSyncAt).toLocaleString()} · {d.syncCount} syncs
                      </div>
                    </div>
                  </div>
                  <button
                    className="btn btn-ghost btn-sm"
                    title="Forget device"
                    onClick={async () => {
                      await syncClient.authFetch(`/api/sync/devices/${encodeURIComponent(d.clientId)}`, {
                        method: 'DELETE',
                      });
                      setDevices((prev) => prev.filter((x) => x.clientId !== d.clientId));
                    }}
                  >
                    <Trash2 size={14} color="var(--ink-muted)" />
                  </button>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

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

      {/* Appearance & Password */}
      <div className="grid-2">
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

        {syncState.authenticated && !syncState.offlineOnlyMode && (
          <form className="card stack-sm" onSubmit={handleChangePassword}>
            <div className="row">
              <KeyRound size={17} color="var(--primary)" />
              <h3>Change Server Password</h3>
            </div>
            <div className="row">
              <input
                type="password"
                className="input"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="New password (min 4 chars)"
              />
              <button type="submit" className="btn btn-outline btn-sm" disabled={pwBusy || newPassword.trim().length < 4}>
                Update
              </button>
            </div>
          </form>
        )}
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
