import { localDb } from '../db/localDb';
import type { SyncResponse } from '../types';

export type SyncStatusKind = 'idle' | 'syncing' | 'synced' | 'offline' | 'error' | 'unauthenticated';

export interface SyncStatusState {
  status: SyncStatusKind;
  lastSyncAt: number;
  lastError: string | null;
  online: boolean;
  authenticated: boolean;
  offlineOnlyMode: boolean;
  syncToken: string | null;
  pendingMutations: number;
}

export interface SyncDeviceInfo {
  clientId: string;
  deviceName: string;
  platform: 'android' | 'pwa' | 'other';
  lastSyncAt: number;
  syncCount: number;
}

export interface ServerStatsInfo {
  setsCount: number;
  cardsCount: number;
  difficultCount: number;
  sessionsCount: number;
  spanishVocabCount: number;
  tombstonesCount: number;
  devicesCount: number;
  dbSizeBytes: number;
}

function detectBrowserDeviceName(): string {
  if (typeof navigator === 'undefined') return 'Web PWA';
  const ua = navigator.userAgent;
  const browser = ua.includes('Edg/')
    ? 'Edge'
    : ua.includes('Firefox/')
      ? 'Firefox'
      : ua.includes('Chrome/')
        ? 'Chrome'
        : ua.includes('Safari/')
          ? 'Safari'
          : 'Browser';
  const os = ua.includes('Windows')
    ? 'Windows'
    : ua.includes('Mac OS X')
      ? 'macOS'
      : ua.includes('Android')
        ? 'Android'
        : ua.includes('iPhone') || ua.includes('iPad')
          ? 'iOS'
          : ua.includes('Linux')
            ? 'Linux'
            : 'Web';
  return `${browser} on ${os}`;
}

const KEY_AUTH_TOKEN = 'fossquiz_auth_token';
const KEY_SYNC_TOKEN = 'fossquiz_sync_token';
const KEY_CLIENT_ID = 'fossquiz_client_id';
const KEY_LAST_SERVER_SYNC = 'fossquiz_last_server_sync';
const KEY_LAST_LOCAL_PUSH = 'fossquiz_last_local_push';
const KEY_OFFLINE_ONLY = 'fossquiz_offline_only';

function getOrCreateClientId(): string {
  let id = localStorage.getItem(KEY_CLIENT_ID);
  if (!id) {
    id = `pwa-${crypto.randomUUID()}`;
    localStorage.setItem(KEY_CLIENT_ID, id);
  }
  return id;
}

type StatusListener = (s: SyncStatusState) => void;

class SyncClient {
  private state: SyncStatusState = {
    status: 'idle',
    lastSyncAt: Number(localStorage.getItem(KEY_LAST_SERVER_SYNC) || 0),
    lastError: null,
    online: typeof navigator !== 'undefined' ? navigator.onLine : true,
    authenticated: Boolean(localStorage.getItem(KEY_AUTH_TOKEN)),
    offlineOnlyMode: localStorage.getItem(KEY_OFFLINE_ONLY) === '1',
    syncToken: localStorage.getItem(KEY_SYNC_TOKEN),
    pendingMutations: 0,
  };

  private listeners = new Set<StatusListener>();
  private inFlight: Promise<boolean> | null = null;
  private debounceTimer: number | null = null;
  private eventSource: EventSource | null = null;
  private initialized = false;

  public getState(): SyncStatusState {
    return this.state;
  }

  public getAuthToken(): string | null {
    return localStorage.getItem(KEY_AUTH_TOKEN);
  }

  public subscribe(fn: StatusListener): () => void {
    this.listeners.add(fn);
    fn(this.state);
    return () => this.listeners.delete(fn);
  }

  private setState(partial: Partial<SyncStatusState>): void {
    this.state = { ...this.state, ...partial };
    for (const fn of this.listeners) fn(this.state);
  }

  public init(): void {
    if (this.initialized) return;
    this.initialized = true;

    window.addEventListener('online', () => {
      this.setState({ online: true });
      if (this.state.authenticated && !this.state.offlineOnlyMode) {
        this.connectEvents();
        void this.syncNow();
      }
    });
    window.addEventListener('offline', () => {
      this.setState({ online: false, status: 'offline' });
      this.disconnectEvents();
    });
    window.addEventListener('focus', () => {
      if (this.state.online && this.state.authenticated && !this.state.offlineOnlyMode) {
        void this.syncNow();
      }
    });

    localDb.onLocalMutation(() => {
      this.setState({ pendingMutations: this.state.pendingMutations + 1 });
      this.scheduleDebouncedSync();
    });

    if (this.state.authenticated && !this.state.offlineOnlyMode && this.state.online) {
      this.connectEvents();
      void this.syncNow();
    }
  }

  public async checkAuthStatus(): Promise<{
    authenticated: boolean;
    passwordConfigured: boolean;
    reachable: boolean;
  }> {
    try {
      const token = this.getAuthToken();
      const res = await fetch('/api/auth/status', {
        headers: token ? { Authorization: `Bearer ${token}` } : {},
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as {
        authenticated: boolean;
        passwordConfigured: boolean;
        syncToken?: string;
      };
      if (data.authenticated) {
        if (data.syncToken) localStorage.setItem(KEY_SYNC_TOKEN, data.syncToken);
        this.setState({
          authenticated: true,
          syncToken: data.syncToken ?? this.state.syncToken,
          offlineOnlyMode: false,
        });
        this.connectEvents();
      } else {
        this.setState({ authenticated: false });
      }
      return {
        authenticated: data.authenticated,
        passwordConfigured: data.passwordConfigured,
        reachable: true,
      };
    } catch {
      return {
        authenticated: this.state.authenticated,
        passwordConfigured: true,
        reachable: false,
      };
    }
  }

  public async setupPassword(password: string): Promise<void> {
    const res = await fetch('/api/auth/setup', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ password }),
    });
    const data = (await res.json()) as { token?: string; syncToken?: string; error?: string };
    if (!res.ok || !data.token) throw new Error(data.error || 'Setup failed');
    this.saveAuth(data.token, data.syncToken ?? null);
    await this.syncNow(true);
  }

  public async login(opts: { password?: string; token?: string }): Promise<void> {
    const res = await fetch('/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(opts),
    });
    const data = (await res.json()) as { token?: string; syncToken?: string; error?: string };
    if (!res.ok || !data.token) throw new Error(data.error || 'Sign-in failed');
    this.saveAuth(data.token, data.syncToken ?? null);
    await this.syncNow(true);
  }

  public enableOfflineOnly(): void {
    localStorage.setItem(KEY_OFFLINE_ONLY, '1');
    this.disconnectEvents();
    this.setState({ offlineOnlyMode: true, status: 'offline' });
  }

  public signOut(): void {
    localStorage.removeItem(KEY_AUTH_TOKEN);
    localStorage.removeItem(KEY_SYNC_TOKEN);
    localStorage.removeItem(KEY_OFFLINE_ONLY);
    this.disconnectEvents();
    this.setState({
      authenticated: false,
      offlineOnlyMode: false,
      syncToken: null,
      status: 'unauthenticated',
    });
  }

  public async rotateSyncToken(): Promise<string> {
    const res = await this.authFetch('/api/auth/rotate-token', { method: 'POST' });
    const data = (await res.json()) as { syncToken?: string; error?: string };
    if (!res.ok || !data.syncToken) throw new Error(data.error || 'Failed to rotate token');
    localStorage.setItem(KEY_SYNC_TOKEN, data.syncToken);
    this.setState({ syncToken: data.syncToken });
    return data.syncToken;
  }

  public async authFetch(input: string, init: RequestInit = {}): Promise<Response> {
    const token = this.getAuthToken();
    const headers = new Headers(init.headers);
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (init.body && !headers.has('Content-Type')) {
      headers.set('Content-Type', 'application/json');
    }
    return fetch(input, { ...init, headers });
  }

  private saveAuth(token: string, syncToken: string | null): void {
    localStorage.setItem(KEY_AUTH_TOKEN, token);
    localStorage.removeItem(KEY_OFFLINE_ONLY);
    if (syncToken) localStorage.setItem(KEY_SYNC_TOKEN, syncToken);
    this.setState({
      authenticated: true,
      offlineOnlyMode: false,
      syncToken: syncToken ?? this.state.syncToken,
      lastError: null,
    });
    this.connectEvents();
  }

  private scheduleDebouncedSync(): void {
    if (!this.state.authenticated || this.state.offlineOnlyMode || !this.state.online) return;
    if (this.debounceTimer !== null) window.clearTimeout(this.debounceTimer);
    this.debounceTimer = window.setTimeout(() => {
      this.debounceTimer = null;
      void this.syncNow();
    }, 800);
  }

  public async syncNow(forceFull = false): Promise<boolean> {
    if (this.state.offlineOnlyMode) return false;
    const token = this.getAuthToken();
    if (!token) {
      this.setState({ status: 'unauthenticated', authenticated: false });
      return false;
    }
    if (!navigator.onLine) {
      this.setState({ online: false, status: 'offline' });
      return false;
    }
    if (this.inFlight) return this.inFlight;

    this.inFlight = this.doSync(forceFull).finally(() => {
      this.inFlight = null;
    });
    return this.inFlight;
  }

  private async doSync(forceFull: boolean): Promise<boolean> {
    this.setState({ status: 'syncing', lastError: null });
    try {
      const lastServerSync = forceFull ? 0 : Number(localStorage.getItem(KEY_LAST_SERVER_SYNC) || 0);
      const lastLocalPush = forceFull ? 0 : Number(localStorage.getItem(KEY_LAST_LOCAL_PUSH) || 0);
      const pushStartedAt = Date.now();
      const outgoing = await localDb.collectOutgoingChanges(lastLocalPush);

      const res = await this.authFetch('/api/sync', {
        method: 'POST',
        body: JSON.stringify({
          clientId: getOrCreateClientId(),
          deviceName: detectBrowserDeviceName(),
          lastSyncAt: lastServerSync,
          changes: outgoing,
        }),
      });

      if (res.status === 401) {
        this.signOut();
        return false;
      }
      if (!res.ok) {
        const errBody = (await res.json().catch(() => ({}))) as { error?: string };
        throw new Error(errBody.error || `Sync failed (HTTP ${res.status})`);
      }

      const data = (await res.json()) as SyncResponse;
      await localDb.mergeIncomingChanges(data.changes);

      localStorage.setItem(KEY_LAST_SERVER_SYNC, String(data.serverTime));
      localStorage.setItem(KEY_LAST_LOCAL_PUSH, String(pushStartedAt));
      this.setState({
        status: 'synced',
        lastSyncAt: data.serverTime,
        lastError: null,
        online: true,
        pendingMutations: 0,
      });
      return true;
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Sync failed';
      this.setState({
        status: navigator.onLine ? 'error' : 'offline',
        lastError: message,
      });
      return false;
    }
  }

  private connectEvents(): void {
    this.disconnectEvents();
    const token = this.getAuthToken();
    if (!token || !navigator.onLine || this.state.offlineOnlyMode) return;
    try {
      const clientId = getOrCreateClientId();
      const url = `/api/sync/events?token=${encodeURIComponent(token)}&clientId=${encodeURIComponent(clientId)}`;
      const es = new EventSource(url);
      es.addEventListener('sync', () => {
        void this.syncNow();
      });
      es.onerror = () => {
        // Browser auto-reconnects EventSource automatically
      };
      this.eventSource = es;
    } catch {
      // SSE optional
    }
  }

  private disconnectEvents(): void {
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
    }
  }
}

export const syncClient = new SyncClient();
