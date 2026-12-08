import Storage from 'expo-sqlite/kv-store';

export type Cached<T> = { at: number; data: T };

export function readJSON<T>(key: string, fallback: T): T {
  try {
    const raw = Storage.getItemSync(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

export function writeJSON(key: string, value: unknown) {
  Storage.setItemSync(key, JSON.stringify(value));
}

export function readCache<T>(key: string): Cached<T> | null {
  return readJSON<Cached<T> | null>('cache:' + key, null);
}

export function writeCache<T>(key: string, data: T) {
  writeJSON('cache:' + key, { at: Date.now(), data });
}

/** Fetch with timeout; falls back to the last cached copy when offline or on error. */
export async function cachedFetch<T>(key: string, load: () => Promise<T>): Promise<{ data: T | null; at: number | null; fresh: boolean }> {
  try {
    const data = await load();
    writeCache(key, data);
    return { data, at: Date.now(), fresh: true };
  } catch {
    const c = readCache<T>(key);
    return { data: c ? c.data : null, at: c ? c.at : null, fresh: false };
  }
}

export async function getJSON(url: string, timeoutMs = 12000): Promise<any> {
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const r = await fetch(url, { signal: ctrl.signal, headers: { Accept: 'application/json', 'User-Agent': 'HaberFinans/1.0' } });
    if (!r.ok) throw new Error('HTTP ' + r.status);
    return await r.json();
  } finally {
    clearTimeout(t);
  }
}

export async function getText(url: string, timeoutMs = 12000): Promise<string> {
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const r = await fetch(url, { signal: ctrl.signal, headers: { 'User-Agent': 'HaberFinans/1.0' } });
    if (!r.ok) throw new Error('HTTP ' + r.status);
    return await r.text();
  } finally {
    clearTimeout(t);
  }
}

export function timeAgo(at: number | null): string {
  if (!at) return 'hiç';
  const d = new Date(at);
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  const sameDay = new Date().toDateString() === d.toDateString();
  return sameDay ? `${hh}:${mm}` : `${d.getDate()}.${d.getMonth() + 1} ${hh}:${mm}`;
}
