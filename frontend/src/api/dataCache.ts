import { apiRequest } from './client';

let activeUserId: string | null = null;
const store = new Map<string, unknown>();
const inFlight = new Map<string, Promise<unknown>>();

export function setCacheUser(userId: string | null) {
  if (activeUserId !== userId) {
    store.clear();
    inFlight.clear();
    activeUserId = userId;
  }
}

export function clearAllCache() {
  store.clear();
  inFlight.clear();
  activeUserId = null;
}

export function getCachedData<T>(key: string): T | undefined {
  return store.get(key) as T | undefined;
}

export function setCachedData<T>(key: string, value: T) {
  if (!activeUserId) return;
  store.set(key, value);
}

export function invalidateCachePrefixes(...prefixes: string[]) {
  for (const key of Array.from(store.keys())) {
    if (prefixes.some(p => key.startsWith(p))) {
      store.delete(key);
    }
  }
}

export async function fetchWithCache<T>(key: string, path: string): Promise<T> {
  const existing = inFlight.get(key) as Promise<T> | undefined;
  if (existing) return existing;

  const promise = apiRequest<T>(path)
    .then(data => {
      if (activeUserId) {
        store.set(key, data);
      }
      return data;
    })
    .finally(() => {
      inFlight.delete(key);
    });

  inFlight.set(key, promise);
  return promise;
}
