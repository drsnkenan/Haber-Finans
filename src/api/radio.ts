import { cachedFetch, getJSON } from '../storage';

export type Station = { id: string; name: string; url: string; bitrate: number; codec: string; tags: string };

const SERVERS = ['https://de1.api.radio-browser.info', 'https://de2.api.radio-browser.info', 'https://fi1.api.radio-browser.info', 'https://nl1.api.radio-browser.info'];

async function tryServers(path: string) {
  let lastErr: unknown;
  for (const s of [...SERVERS].sort(() => Math.random() - 0.5)) {
    try {
      return await getJSON(s + path);
    } catch (e) {
      lastErr = e;
    }
  }
  throw lastErr;
}

export function loadStations() {
  return cachedFetch<Station[]>('stations', async () => {
    const j: any[] = await tryServers('/json/stations/search?countrycode=TR&hidebroken=true&order=clickcount&reverse=true&limit=200');
    const byName = new Map<string, Station>();
    for (const s of j) {
      const name = String(s.name || '').trim();
      const url = s.url_resolved || s.url;
      if (!name || !url) continue;
      const st: Station = { id: s.stationuuid, name, url, bitrate: Number(s.bitrate) || 0, codec: String(s.codec || ''), tags: String(s.tags || '').split(',').slice(0, 2).join(', ') };
      const key = name.toLowerCase().replace(/\s+/g, ' ');
      const prev = byName.get(key);
      // keep the lowest known bitrate stream for the same station name (data saving)
      if (!prev || (st.bitrate && (!prev.bitrate || st.bitrate < prev.bitrate))) byName.set(key, st);
    }
    return [...byName.values()];
  });
}

/** Radio Browser asks clients to report each play click. */
export function reportClick(id: string) {
  tryServers('/json/url/' + id).catch(() => {});
}

export const mbPerHour = (kbps: number) => Math.round((kbps * 3600) / 8 / 1000);
