import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { useColorScheme } from 'react-native';
import NetInfo from '@react-native-community/netinfo';
import { readJSON, writeJSON } from './storage';
import { Theme, light, dark } from './theme';

export type City = { name: string; lat: number; lon: number; notify: boolean };

export type Settings = {
  theme: 'light' | 'dark' | 'system';
  dataSaver: boolean;
  maxKbpsMobile: 32 | 64 | 128;
  cities: City[];
  notifyHour: number;
  notifyMinute: number;
};

export const ALL_CITIES: Omit<City, 'notify'>[] = [
  { name: 'İstanbul', lat: 41.01, lon: 28.98 },
  { name: 'Ankara', lat: 39.93, lon: 32.86 },
  { name: 'İzmir', lat: 38.42, lon: 27.14 },
  { name: 'Bursa', lat: 40.19, lon: 29.06 },
  { name: 'Antalya', lat: 36.9, lon: 30.7 },
  { name: 'Adana', lat: 37.0, lon: 35.32 },
  { name: 'Konya', lat: 37.87, lon: 32.48 },
  { name: 'Trabzon', lat: 41.0, lon: 39.72 },
  { name: 'Samsun', lat: 41.29, lon: 36.33 },
  { name: 'Gaziantep', lat: 37.07, lon: 37.38 },
  { name: 'Diyarbakır', lat: 37.91, lon: 40.24 },
  { name: 'Erzurum', lat: 39.9, lon: 41.27 },
  { name: 'Eskişehir', lat: 39.78, lon: 30.52 },
  { name: 'Kayseri', lat: 38.73, lon: 35.49 },
  { name: 'Van', lat: 38.49, lon: 43.38 },
];

const DEFAULTS: Settings = {
  theme: 'system',
  dataSaver: true,
  maxKbpsMobile: 64,
  cities: [
    { ...ALL_CITIES[0], notify: true },
    { ...ALL_CITIES[1], notify: false },
    { ...ALL_CITIES[2], notify: false },
  ],
  notifyHour: 7,
  notifyMinute: 30,
};

type Ctx = {
  settings: Settings;
  update: (p: Partial<Settings>) => void;
  t: Theme;
  online: boolean;
  cellular: boolean;
};

const SettingsCtx = createContext<Ctx>(null as any);

export function SettingsProvider({ children }: { children: React.ReactNode }) {
  const [settings, setSettings] = useState<Settings>(() => ({ ...DEFAULTS, ...readJSON<Partial<Settings>>('settings', {}) }));
  const scheme = useColorScheme();
  const [online, setOnline] = useState(true);
  const [cellular, setCellular] = useState(false);

  useEffect(() => {
    const unsub = NetInfo.addEventListener((s) => {
      setOnline(s.isConnected !== false && s.isInternetReachable !== false);
      setCellular(s.type === 'cellular');
    });
    return unsub;
  }, []);

  const update = (p: Partial<Settings>) =>
    setSettings((prev) => {
      const next = { ...prev, ...p };
      writeJSON('settings', next);
      return next;
    });

  const isDark = settings.theme === 'dark' || (settings.theme === 'system' && scheme === 'dark');
  const value = useMemo(() => ({ settings, update, t: isDark ? dark : light, online, cellular }), [settings, isDark, online, cellular]);
  return <SettingsCtx.Provider value={value}>{children}</SettingsCtx.Provider>;
}

export const useSettings = () => useContext(SettingsCtx);
