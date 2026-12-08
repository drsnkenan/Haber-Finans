import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Pressable, RefreshControl, ScrollView, Text, View } from 'react-native';
import * as WebBrowser from 'expo-web-browser';
import { ALL_CITIES, useSettings } from '../settings';
import { Forecast, WMO, loadWeather } from '../api/weather';
import { Wave, loadWaves } from '../api/marine';
import { ensurePermission, refreshWeatherNotification } from '../notify';
import { timeAgo } from '../storage';
import WaveMap from '../WaveMap';
import { Card, Muted, Pill, Row, SectionLabel, Segmented, Toggle, Button } from '../ui';

const TIMES: [number, number][] = [[6, 30], [7, 0], [7, 30], [8, 0], [9, 0]];

export default function More() {
  const { t, settings, update } = useSettings();
  const [wx, setWx] = useState<{ data: Forecast[] | null; at: number | null }>({ data: null, at: null });
  const [waves, setWaves] = useState<{ data: Wave[] | null; at: number | null }>({ data: null, at: null });
  const [loading, setLoading] = useState(false);
  const [adding, setAdding] = useState(false);

  const refresh = useCallback(async () => {
    setLoading(true);
    const [a, b] = await Promise.all([loadWeather(settings.cities), loadWaves()]);
    setWx(a);
    setWaves(b);
    setLoading(false);
  }, [settings.cities]);
  useEffect(() => { refresh(); }, [refresh]);

  const saveCities = async (cities: typeof settings.cities, needPerm = false) => {
    if (needPerm && !(await ensurePermission())) {
      Alert.alert('Bildirim izni', 'Hava bildirimleri için Android ayarlarından bildirim iznini açın.');
      return;
    }
    const next = { ...settings, cities };
    update({ cities });
    refreshWeatherNotification(next).catch(() => {});
  };

  const setTime = (hm: [number, number]) => {
    update({ notifyHour: hm[0], notifyMinute: hm[1] });
    refreshWeatherNotification({ ...settings, notifyHour: hm[0], notifyMinute: hm[1] }).catch(() => {});
  };

  const pad = (n: number) => String(n).padStart(2, '0');

  return (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 10, paddingBottom: 32 }} refreshControl={<RefreshControl refreshing={loading} onRefresh={refresh} colors={[t.accent]} progressBackgroundColor={t.surface} />}>
      <SectionLabel>HAVA DURUMU VE BİLDİRİMLER</SectionLabel>
      <Card>
        {settings.cities.map((c, i) => {
          const f = wx.data?.find((x) => x.name === c.name);
          return (
            <Row key={c.name} last={i === settings.cities.length - 1} onPress={() => saveCities(settings.cities.map((x) => (x.name === c.name ? { ...x, notify: !x.notify } : x)), !c.notify)}>
              <View style={{ flex: 1 }}>
                <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }}>{c.name}{f?.temp != null ? `  ${Math.round(f.temp)}°` : ''}</Text>
                <Muted>{f ? `${f.code != null ? WMO[f.code] ?? '' : ''}${f.min != null ? ` · ${Math.round(f.min)}° / ${Math.round(f.max ?? 0)}°` : ''}${f.rain != null ? ` · yağış %${f.rain}` : ''}` : 'Veri bekleniyor'}{c.notify ? ' · bildirim açık' : ''}</Muted>
              </View>
              <Toggle on={c.notify} />
            </Row>
          );
        })}
      </Card>
      <Muted>Son güncelleme {timeAgo(wx.at)} · Veriler: Open-Meteo (CC BY 4.0). Bildirimi açmak/kapatmak için şehre dokunun.</Muted>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {TIMES.map((hm) => (
          <Pill key={hm.join()} label={`${pad(hm[0])}:${pad(hm[1])}`} active={settings.notifyHour === hm[0] && settings.notifyMinute === hm[1]} onPress={() => setTime(hm)} />
        ))}
      </View>
      <Button kind="secondary" label={adding ? 'Şehir eklemeyi kapat' : 'Şehir ekle / çıkar'} onPress={() => setAdding(!adding)} />
      {adding && (
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
          {ALL_CITIES.map((c) => {
            const on = settings.cities.some((x) => x.name === c.name);
            return <Pill key={c.name} label={c.name} active={on} onPress={() => saveCities(on ? settings.cities.filter((x) => x.name !== c.name) : [...settings.cities, { ...c, notify: false }])} />;
          })}
        </View>
      )}

      <SectionLabel>DENİZLERDE DALGA DURUMU</SectionLabel>
      <Card style={{ padding: 12 }}>
        {waves.data ? <WaveMap waves={waves.data} /> : <Muted>{loading ? 'Yükleniyor…' : 'Dalga verisi alınamadı. Aşağı çekip yenileyin.'}</Muted>}
      </Card>
      <Muted>Anlık dalga yüksekliği · Son güncelleme {timeAgo(waves.at)} · Veriler: Open-Meteo Marine. Seyir için resmî uyarıları esas alın.</Muted>

      <SectionLabel>TEMA</SectionLabel>
      <Segmented options={[['light', 'Gündüz'], ['dark', 'Gece'], ['system', 'Sistem']]} value={settings.theme} onChange={(v) => update({ theme: v })} />
      <Muted>Sistem: telefonun gece/gündüz ayarını izler.</Muted>

      <SectionLabel>VERİ KULLANIMI</SectionLabel>
      <Card>
        <Row last onPress={() => update({ dataSaver: !settings.dataSaver })}>
          <View style={{ flex: 1 }}>
            <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }}>Veri tasarrufu</Text>
            <Muted>Açıkken piyasalar 60 sn'de bir yenilenir, görsel yüklenmez.</Muted>
          </View>
          <Toggle on={settings.dataSaver} />
        </Row>
      </Card>

      <SectionLabel>KAYNAKLAR</SectionLabel>
      <Muted>Haberler: TRT Haber, BBC Türkçe, DW Türkçe RSS beslemeleri; metinlerin hakları kaynaklarına aittir. Kripto: BtcTurk, CoinGecko. Endeksler gecikmelidir ve yalnız bilgi amaçlıdır. Radyolar: Radio Browser. Harita: Natural Earth.</Muted>
      <Pressable onPress={() => WebBrowser.openBrowserAsync('https://open-meteo.com/')}><Text style={{ color: t.accent, fontSize: 13 }}>open-meteo.com</Text></Pressable>
    </ScrollView>
  );
}
