import React, { useEffect, useState } from 'react';
import { BackHandler, Pressable, Text, View } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import * as SystemUI from 'expo-system-ui';
import { SafeAreaProvider, useSafeAreaInsets } from 'react-native-safe-area-context';
import Svg, { Circle, Path } from 'react-native-svg';
import { SettingsProvider, useSettings } from './src/settings';
import { PlayerProvider, usePlayer } from './src/player';
import { registerBackground, refreshWeatherNotification } from './src/notify';
import News from './src/screens/News';
import Markets from './src/screens/Markets';
import Notes from './src/screens/Notes';
import Radio from './src/screens/Radio';
import More from './src/screens/More';

type Tab = 'news' | 'markets' | 'notes' | 'radio' | 'more';
const TABS: [Tab, string][] = [['news', 'Haberler'], ['markets', 'Piyasalar'], ['notes', 'Notlar'], ['radio', 'Radyo'], ['more', 'Daha fazla']];
const TITLES: Record<Tab, string> = { news: 'Haberler', markets: 'Piyasalar', notes: 'Notlar', radio: 'Radyolar', more: 'Daha fazla' };

function Shell() {
  const { t, online, settings, update } = useSettings();
  const player = usePlayer();
  const insets = useSafeAreaInsets();
  const [tab, setTab] = useState<Tab>('news');
  const [reading, setReading] = useState(false);
  const [newsKey, setNewsKey] = useState(0);

  useEffect(() => { SystemUI.setBackgroundColorAsync(t.bg).catch(() => {}); }, [t.bg]);
  useEffect(() => {
    registerBackground();
    refreshWeatherNotification(settings).catch(() => {});
  }, []);
  useEffect(() => {
    const sub = BackHandler.addEventListener('hardwareBackPress', () => {
      if (tab === 'news' && reading) { setNewsKey((k) => k + 1); setReading(false); return true; }
      if (tab !== 'news') { setTab('news'); return true; }
      return false;
    });
    return () => sub.remove();
  }, [tab, reading]);

  const isDark = t.dark;
  return (
    <View style={{ flex: 1, backgroundColor: t.bg, paddingTop: insets.top }}>
      <StatusBar style={isDark ? 'light' : 'dark'} />
      <View style={{ height: 56, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 16, backgroundColor: t.surface, borderBottomWidth: 1, borderBottomColor: t.line }}>
        <Text style={{ fontSize: 20, fontWeight: '700', color: t.ink }}>{tab === 'news' && reading ? 'Okuma modu' : TITLES[tab]}</Text>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Pressable accessibilityLabel={isDark ? 'Gündüz temasına geç' : 'Gece temasına geç'} onPress={() => update({ theme: isDark ? 'light' : 'dark' })}
            style={{ width: 40, height: 40, borderRadius: 20, borderWidth: 1, borderColor: t.line2, alignItems: 'center', justifyContent: 'center' }}>
            <Svg width={18} height={18} viewBox="0 0 24 24" fill="none" stroke={t.ink} strokeWidth={2}>
              {isDark ? (<><Circle cx={12} cy={12} r={4} /><Path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" /></>) : <Path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />}
            </Svg>
          </Pressable>
          <View style={{ height: 30, paddingHorizontal: 10, borderRadius: 15, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: online ? (isDark ? '#12301E' : '#EAF6EE') : t.warnBg }}>
            <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: online ? t.up : t.warnInk }} />
            <Text style={{ fontSize: 13, fontWeight: '600', color: online ? t.up : t.warnInk }}>{online ? 'Çevrimiçi' : 'Çevrimdışı'}</Text>
          </View>
        </View>
      </View>
      {!online && (
        <View style={{ backgroundColor: t.warnBg, paddingHorizontal: 16, paddingVertical: 8 }}>
          <Text style={{ color: t.warnInk, fontSize: 13 }}>Çevrimdışısınız. Son indirilen veriler gösteriliyor.</Text>
        </View>
      )}

      <View style={{ flex: 1 }}>
        {tab === 'news' && <News key={newsKey} onReading={setReading} />}
        {tab === 'markets' && <Markets />}
        {tab === 'notes' && <Notes />}
        {tab === 'radio' && <Radio />}
        {tab === 'more' && <More />}
      </View>

      {player.current && (
        <View style={{ height: 56, backgroundColor: '#0D1117', flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 16 }}>
          <View style={{ flex: 1, paddingRight: 8 }}>
            <Text numberOfLines={1} style={{ color: '#FFFFFF', fontSize: 14, fontWeight: '600' }}>{player.current.name}</Text>
            <Text style={{ color: '#C3C9D2', fontSize: 12 }}>
              {player.playing ? 'Canlı' : 'Bağlanıyor…'} · {player.current.bitrate ? `${player.current.bitrate} kbps` : 'bit hızı bilinmiyor'} · bu oturum ≈{player.sessionMB.toFixed(1).replace('.', ',')} MB
            </Text>
          </View>
          <Pressable onPress={player.stop} style={{ height: 36, paddingHorizontal: 14, borderRadius: 18, borderWidth: 1, borderColor: '#5A6372', justifyContent: 'center' }}>
            <Text style={{ color: '#FFFFFF', fontSize: 13, fontWeight: '600' }}>Durdur</Text>
          </Pressable>
        </View>
      )}

      <View style={{ flexDirection: 'row', backgroundColor: t.surface, borderTopWidth: 1, borderTopColor: t.line, paddingBottom: insets.bottom }}>
        {TABS.map(([id, label]) => {
          const on = tab === id;
          return (
            <Pressable key={id} accessibilityRole="tab" accessibilityState={{ selected: on }} onPress={() => { setTab(id); if (id !== 'news') setReading(false); }} style={{ flex: 1, height: 60, alignItems: 'center', justifyContent: 'center', gap: 5 }}>
              <View style={{ width: 24, height: 4, borderRadius: 2, backgroundColor: on ? t.accent : 'transparent' }} />
              <Text style={{ fontSize: 12, fontWeight: '600', color: on ? t.accent : t.muted }}>{label}</Text>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

export default function App() {
  return (
    <SafeAreaProvider>
      <SettingsProvider>
        <PlayerProvider>
          <Shell />
        </PlayerProvider>
      </SettingsProvider>
    </SafeAreaProvider>
  );
}
