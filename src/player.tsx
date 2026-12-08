import React, { createContext, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { AudioPlayer, createAudioPlayer, setAudioModeAsync } from 'expo-audio';
import { Station, reportClick } from './api/radio';
import { readJSON, writeJSON } from './storage';

type Ctx = { current: Station | null; playing: boolean; buffering: boolean; error: boolean; sessionMB: number; monthMB: number; play: (s: Station) => void; stop: () => void };
const PlayerCtx = createContext<Ctx>(null as any);

let player: AudioPlayer | null = null;
function getPlayer() {
  if (!player) player = createAudioPlayer(null, { updateInterval: 1000 });
  return player;
}
const monthKey = () => { const d = new Date(); return `radioMB:${d.getFullYear()}-${d.getMonth() + 1}`; };

export function PlayerProvider({ children }: { children: React.ReactNode }) {
  const [status, setStatus] = useState({ playing: false, isBuffering: false });
  const [current, setCurrent] = useState<Station | null>(null);
  const [sessionMB, setSessionMB] = useState(0);
  const [monthMB, setMonthMB] = useState(() => readJSON<number>(monthKey(), 0));
  const [error, setError] = useState(false);
  const lastTick = useRef<number | null>(null);

  // Poll the lazily created player instead of subscribing at startup.
  useEffect(() => {
    const id = setInterval(() => {
      if (!player) return;
      const st = { playing: !!player.playing, isBuffering: !!player.isBuffering };
      setStatus((prev) => (prev.playing === st.playing && prev.isBuffering === st.isBuffering ? prev : st));
    }, 1000);
    return () => clearInterval(id);
  }, []);

  useEffect(() => {
    setAudioModeAsync({ shouldPlayInBackground: true, playsInSilentMode: true, interruptionMode: 'doNotMix' }).catch(() => {});
  }, []);

  // Estimate data use from bitrate × listening time (unknown bitrate counted as 128 kbps).
  useEffect(() => {
    const id = setInterval(() => {
      const now = Date.now();
      if (current && status.playing && lastTick.current) {
        const mb = ((current.bitrate || 128) * ((now - lastTick.current) / 1000)) / 8 / 1000;
        setSessionMB((v) => v + mb);
        setMonthMB((v) => { const n = v + mb; writeJSON(monthKey(), n); return n; });
      }
      lastTick.current = now;
    }, 5000);
    return () => clearInterval(id);
  }, [current, status.playing]);

  const value = useMemo<Ctx>(() => ({
    current,
    playing: status.playing,
    buffering: !!current && (status.isBuffering || (!status.playing && !error)),
    error,
    sessionMB,
    monthMB,
    play: (s: Station) => {
      setError(false);
      setCurrent(s);
      setSessionMB(0);
      try {
        const p = getPlayer();
        p.replace({ uri: s.url });
        p.play();
        try { p.setActiveForLockScreen?.(true, { title: s.name, artist: 'Canlı yayın' }); } catch {}
        reportClick(s.id);
      } catch {
        setError(true);
      }
    },
    stop: () => {
      try {
        player?.pause();
        player?.setActiveForLockScreen?.(false);
      } catch {}
      setCurrent(null);
    },
  }), [current, status.playing, status.isBuffering, error, sessionMB, monthMB]);

  return <PlayerCtx.Provider value={value}>{children}</PlayerCtx.Provider>;
}

export const usePlayer = () => useContext(PlayerCtx);
