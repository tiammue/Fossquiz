import React, { useEffect, useState } from 'react';
import { KeyRound, Lock, WifiOff } from 'lucide-react';
import { syncClient } from '../sync/syncClient';

interface Props {
  onReady: () => void;
}

export const AuthGate: React.FC<Props> = ({ onReady }) => {
  const [loading, setLoading] = useState(true);
  const [passwordConfigured, setPasswordConfigured] = useState(true);
  const [reachable, setReachable] = useState(true);
  const [mode, setMode] = useState<'password' | 'token'>('password');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [token, setToken] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    void (async () => {
      const status = await syncClient.checkAuthStatus();
      setPasswordConfigured(status.passwordConfigured);
      setReachable(status.reachable);
      setLoading(false);
      if (status.authenticated || syncClient.getState().offlineOnlyMode) {
        onReady();
      }
    })();
  }, [onReady]);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      if (!passwordConfigured) {
        if (password.trim().length < 4) throw new Error('Password must be at least 4 characters.');
        if (password !== confirmPassword) throw new Error('Passwords do not match.');
        await syncClient.setupPassword(password.trim());
      } else if (mode === 'password') {
        await syncClient.login({ password });
      } else {
        await syncClient.login({ token: token.trim() });
      }
      onReady();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return (
      <div className="auth-wrap">
        <div className="card auth-card" style={{ textAlign: 'center' }}>
          <h2>Fossquiz</h2>
          <p style={{ color: 'var(--ink-muted)', marginTop: 8 }}>Connecting to server…</p>
        </div>
      </div>
    );
  }

  return (
    <div className="auth-wrap">
      <div className="card auth-card stack-md">
        <div className="row">
          <img src="/icon.svg" alt="Fossquiz" width={40} height={40} style={{ borderRadius: 10 }} />
          <div>
            <h2>Fossquiz</h2>
            <p style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>
              {!passwordConfigured
                ? 'First-run setup — create your server password'
                : 'Sign in to sync your vocabulary & Spanish SRS'}
            </p>
          </div>
        </div>

        {!reachable && (
          <div className="alert alert-warn">
            Server is currently unreachable. You can still study offline using cached local data.
          </div>
        )}

        {passwordConfigured && (
          <div className="chip-row">
            <button
              type="button"
              className={`chip ${mode === 'password' ? 'active' : ''}`}
              onClick={() => setMode('password')}
            >
              <Lock size={14} style={{ verticalAlign: -2, marginRight: 5 }} />
              Password
            </button>
            <button
              type="button"
              className={`chip ${mode === 'token' ? 'active' : ''}`}
              onClick={() => setMode('token')}
            >
              <KeyRound size={14} style={{ verticalAlign: -2, marginRight: 5 }} />
              Sync Token
            </button>
          </div>
        )}

        <form onSubmit={handleSubmit} className="stack-md">
          {!passwordConfigured ? (
            <>
              <div>
                <label className="label">New Server Password</label>
                <input
                  type="password"
                  className="input"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="At least 4 characters"
                  autoFocus
                />
              </div>
              <div>
                <label className="label">Confirm Password</label>
                <input
                  type="password"
                  className="input"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Repeat password"
                />
              </div>
            </>
          ) : mode === 'password' ? (
            <div>
              <label className="label">Server Password</label>
              <input
                type="password"
                className="input"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your Fossquiz server password"
                autoFocus
              />
            </div>
          ) : (
            <div>
              <label className="label">Sync Token</label>
              <input
                type="text"
                className="input"
                value={token}
                onChange={(e) => setToken(e.target.value)}
                placeholder="fq_..."
                autoFocus
              />
            </div>
          )}

          {error && <div className="alert alert-err">{error}</div>}

          <button type="submit" className="btn btn-primary btn-lg" disabled={busy || !reachable}>
            {busy ? 'Signing in…' : !passwordConfigured ? 'Create Password & Start' : 'Sign In & Sync'}
          </button>
        </form>

        <div style={{ borderTop: '1px solid var(--border)', paddingTop: 12 }}>
          <button
            type="button"
            className="btn btn-ghost"
            style={{ width: '100%' }}
            onClick={() => {
              syncClient.enableOfflineOnly();
              onReady();
            }}
          >
            <WifiOff size={16} /> Continue Offline Only (Local Browser Storage)
          </button>
        </div>
      </div>
    </div>
  );
};
