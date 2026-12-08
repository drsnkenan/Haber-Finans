import { cachedFetch, getJSON } from '../storage';
import type { City } from '../settings';

export type Forecast = { name: string; temp: number | null; code: number | null; max: number | null; min: number | null; rain: number | null };

export const WMO: Record<number, string> = {
  0: 'Açık', 1: 'Az bulutlu', 2: 'Parçalı bulutlu', 3: 'Kapalı', 45: 'Sisli', 48: 'Kırağılı sis',
  51: 'Hafif çisenti', 53: 'Çisenti', 55: 'Yoğun çisenti', 61: 'Hafif yağmur', 63: 'Yağmur', 65: 'Kuvvetli yağmur',
  66: 'Dondurucu yağmur', 67: 'Dondurucu yağmur', 71: 'Hafif kar', 73: 'Kar', 75: 'Yoğun kar', 77: 'Kar taneleri',
  80: 'Sağanak', 81: 'Sağanak', 82: 'Kuvvetli sağanak', 85: 'Kar sağanağı', 86: 'Kuvvetli kar sağanağı',
  95: 'Gök gürültülü fırtına', 96: 'Dolulu fırtına', 99: 'Dolulu fırtına',
};

/** One Open-Meteo call for all selected cities (comma-separated coordinates). */
export function loadWeather(cities: City[]) {
  return cachedFetch<Forecast[]>('weather', async () => {
    if (!cities.length) return [];
    const lat = cities.map((c) => c.lat).join(',');
    const lon = cities.map((c) => c.lon).join(',');
    const j = await getJSON(
      `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code&forecast_days=1&timezone=Europe%2FIstanbul`
    );
    const arr: any[] = Array.isArray(j) ? j : [j];
    return cities.map((c, i) => {
      const r = arr[i] ?? {};
      return {
        name: c.name,
        temp: r.current?.temperature_2m ?? null,
        code: r.current?.weather_code ?? null,
        max: r.daily?.temperature_2m_max?.[0] ?? null,
        min: r.daily?.temperature_2m_min?.[0] ?? null,
        rain: r.daily?.precipitation_probability_max?.[0] ?? null,
      };
    });
  });
}

export function forecastLine(f: Forecast) {
  const desc = f.code != null ? WMO[f.code] ?? '' : '';
  const parts = [`${f.name}: ${desc}`.trim()];
  if (f.min != null && f.max != null) parts.push(`${Math.round(f.min)}°/${Math.round(f.max)}°`);
  if (f.rain != null && f.rain >= 30) parts.push(`yağış %${f.rain}`);
  return parts.join(', ');
}
