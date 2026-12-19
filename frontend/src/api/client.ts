const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

export function apiUrl(path: string): string {
  if (/^https?:\/\//i.test(path)) return path;
  return `${API_BASE}${path}`;
}

let accessToken: string | null = null;
let tokenProvider: ((forceRefresh?: boolean) => Promise<string | null>) | null = null;
let onUnauthorized: (() => void) | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function setTokenProvider(provider: ((forceRefresh?: boolean) => Promise<string | null>) | null) {
  tokenProvider = provider;
}

export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

async function resolveToken(forceRefresh = false): Promise<string | null> {
  if (tokenProvider) {
    const fresh = await tokenProvider(forceRefresh);
    if (fresh) {
      accessToken = fresh;
      return fresh;
    }
  }
  return accessToken;
}

async function tryRefresh(): Promise<boolean> {
  if (tokenProvider) {
    const refreshed = await tokenProvider(true);
    if (refreshed) {
      accessToken = refreshed;
      return true;
    }
  }
  try {
    const res = await fetch(apiUrl('/api/auth/refresh'), {
      method: 'POST',
      credentials: 'include',
    });
    if (!res.ok) return false;
    const data = await res.json();
    accessToken = data.accessToken;
    return true;
  } catch {
    return false;
  }
}

export async function apiRequest<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers || {});
  if (!(options.body instanceof FormData) && !headers.has('Content-Type') && options.body) {
    headers.set('Content-Type', 'application/json');
  }
  const token = await resolveToken(false);
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  let res = await fetch(apiUrl(path), { ...options, headers, credentials: 'include' });

  if (res.status === 401 && (!path.startsWith('/api/auth/') || path === '/api/auth/me')) {
    const refreshed = await tryRefresh();
    if (refreshed && accessToken) {
      headers.set('Authorization', `Bearer ${accessToken}`);
      res = await fetch(apiUrl(path), { ...options, headers, credentials: 'include' });
    } else {
      accessToken = null;
      onUnauthorized?.();
      throw new Error('Session expired. Please sign in again.');
    }
  }

  if (res.status === 204) {
    return undefined as T;
  }

  const contentType = res.headers.get('content-type') || '';
  if (!res.ok) {
    if (contentType.includes('application/json')) {
      const err = await res.json();
      throw new Error(err.error || `Request failed (${res.status})`);
    }
    throw new Error(`Request failed (${res.status})`);
  }

  if (contentType.includes('application/json')) {
    return res.json() as Promise<T>;
  }
  return res.blob() as unknown as T;
}

export async function downloadFile(path: string, filename: string) {
  const send = async (forceRefresh = false) => {
    const headers = new Headers();
    const token = await resolveToken(forceRefresh);
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
    return fetch(apiUrl(path), { headers, credentials: 'include' });
  };

  let res = await send(false);
  if (res.status === 401) {
    const refreshed = await tryRefresh();
    if (refreshed && accessToken) {
      res = await send(false);
    } else {
      accessToken = null;
      onUnauthorized?.();
      throw new Error('Session expired. Please sign in again.');
    }
  }
  if (!res.ok) {
    throw new Error(`Download failed (${res.status})`);
  }

  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
