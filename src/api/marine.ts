import { cachedFetch, getJSON } from '../storage';

export type Sea = { name: string; region: 'Türkiye' | 'Dünya'; lat: number; lon: number; x: number; y: number };
export type Wave = Sea & { height: number | null; dir: number | null; period: number | null };

// Sample points; x,y are equirectangular map coordinates (0..1).
const pt = (name: string, region: Sea['region'], lat: number, lon: number): Sea => ({ name, region, lat, lon, x: (lon + 180) / 360, y: (90 - lat) / 180 });

export const SEAS: Sea[] = [
  pt('Batı Karadeniz', 'Türkiye', 41.9, 30.0),
  pt('Doğu Karadeniz', 'Türkiye', 41.5, 38.5),
  pt('Marmara', 'Türkiye', 40.75, 28.0),
  pt('Kuzey Ege', 'Türkiye', 39.5, 25.5),
  pt('Güney Ege', 'Türkiye', 37.3, 26.5),
  pt('Batı Akdeniz (Antalya)', 'Türkiye', 36.0, 30.5),
  pt('Doğu Akdeniz', 'Türkiye', 36.0, 34.5),
  pt('Batı Akdeniz', 'Dünya', 38.5, 5.0),
  pt('Biscay Körfezi', 'Dünya', 45.5, -5.0),
  pt('Kuzey Denizi', 'Dünya', 56.0, 3.0),
  pt('Kuzey Atlantik', 'Dünya', 50.0, -30.0),
  pt('Kanarya Adaları', 'Dünya', 28.5, -16.0),
  pt('Karayipler', 'Dünya', 15.0, -75.0),
  pt('ABD Doğu Kıyısı', 'Dünya', 37.0, -72.0),
  pt('Kaliforniya', 'Dünya', 34.0, -121.0),
  pt('Hawaii', 'Dünya', 21.5, -158.5),
  pt('Güney Atlantik', 'Dünya', -30.0, -20.0),
  pt('Ümit Burnu', 'Dünya', -35.5, 18.0),
  pt('Kızıldeniz', 'Dünya', 21.0, 38.0),
  pt('Arap Denizi', 'Dünya', 15.0, 65.0),
  pt('Bengal Körfezi', 'Dünya', 15.0, 88.0),
  pt('Güney Çin Denizi', 'Dünya', 14.0, 114.0),
  pt('Japonya Açıkları', 'Dünya', 34.0, 141.0),
  pt('Tasman Denizi', 'Dünya', -38.0, 160.0),
  pt('Güney Okyanusu', 'Dünya', -50.0, 90.0),
];

export function loadWaves() {
  return cachedFetch<Wave[]>('waves', async () => {
    const lat = SEAS.map((s) => s.lat).join(',');
    const lon = SEAS.map((s) => s.lon).join(',');
    const j = await getJSON(`https://marine-api.open-meteo.com/v1/marine?latitude=${lat}&longitude=${lon}&current=wave_height,wave_direction,wave_period`, 20000);
    const arr: any[] = Array.isArray(j) ? j : [j];
    return SEAS.map((s, i) => ({ ...s, height: arr[i]?.current?.wave_height ?? null, dir: arr[i]?.current?.wave_direction ?? null, period: arr[i]?.current?.wave_period ?? null }));
  });
}

export const WAVE_SCALE = [
  { max: 0.5, label: '0–0,5 m', light: '#9ED3E8', dark: '#3E7F99' },
  { max: 1.5, label: '0,5–1,5 m', light: '#4FA3CC', dark: '#4FA3CC' },
  { max: 2.5, label: '1,5–2,5 m', light: '#2B6CA8', dark: '#6C9EE0' },
  { max: Infinity, label: '2,5 m üstü', light: '#C2410C', dark: '#FB923C' },
];

export function waveColor(h: number | null, dark: boolean) {
  if (h == null) return dark ? '#4A5260' : '#B8BFCA';
  const s = WAVE_SCALE.find((x) => h < x.max) ?? WAVE_SCALE[WAVE_SCALE.length - 1];
  return dark ? s.dark : s.light;
}

const DIRS = ['K', 'KD', 'D', 'GD', 'G', 'GB', 'B', 'KB'];
export const dirName = (deg: number | null) => (deg == null ? '' : DIRS[Math.round(deg / 45) % 8]);
