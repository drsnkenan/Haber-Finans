import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { FlatList, RefreshControl, Text, TextInput, View } from 'react-native';
import { useSettings } from '../settings';
import { usePlayer } from '../player';
import { Station, loadStations, mbPerHour } from '../api/radio';
import { Empty, Loading, Muted, Pill, Row, SectionLabel } from '../ui';

export default function Radio() {
  const { t, settings, update, cellular } = useSettings();
  const player = usePlayer();
  const [stations, setStations] = useState<Station[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [q, setQ] = useState('');
  const [showAll, setShowAll] = useState(false);

  const refresh = useCallback(async () => {
    setLoading(true);
    const r = await loadStations();
    setStations(r.data ?? []);
    setLoading(false);
  }, []);
  useEffect(() => { refresh(); }, [refresh]);

  const limit = settings.maxKbpsMobile;
  const list = useMemo(() => {
    const s = (stations ?? []).filter((x) => !q || x.name.toLowerCase().includes(q.toLocaleLowerCase('tr')));
    if (showAll || !cellular) return s;
    return s.filter((x) => x.bitrate === 0 || x.bitrate <= limit);
  }, [stations, q, showAll, cellular, limit]);

  return (
    <FlatList
      data={list}
      keyExtractor={(s) => s.id}
      keyboardShouldPersistTaps="handled"
      refreshControl={<RefreshControl refreshing={loading} onRefresh={refresh} colors={[t.accent]} progressBackgroundColor={t.surface} />}
      contentContainerStyle={{ padding: 16, paddingBottom: 24 }}
      ListHeaderComponent={
        <View style={{ gap: 10, marginBottom: 12 }}>
          <SectionLabel>MOBİL VERİDE EN FAZLA</SectionLabel>
          <View style={{ flexDirection: 'row', gap: 8 }}>
            {([32, 64, 128] as const).map((k) => (
              <Pill key={k} style={{ flex: 1, height: 52 }} active={limit === k} label={`${k} kbps\n≈${mbPerHour(k)} MB/saat`} onPress={() => update({ maxKbpsMobile: k })} />
            ))}
          </View>
          <Muted>
            {cellular ? (showAll ? 'Tüm istasyonlar gösteriliyor.' : `Mobil veridesiniz: ${limit} kbps üstü yayınlar gizlendi.`) : 'Wi-Fi bağlı: tüm istasyonlar gösteriliyor.'} Bu ay radyo ≈ {Math.round(player.monthMB)} MB.
          </Muted>
          {cellular && <Pill label={showAll ? 'Yalnız tasarruflu yayınlar' : 'Tümünü göster'} onPress={() => setShowAll(!showAll)} />}
          <TextInput accessibilityLabel="İstasyon ara" placeholder="İstasyon ara" placeholderTextColor={t.muted} value={q} onChangeText={setQ}
            style={{ height: 44, borderRadius: 10, borderWidth: 1, borderColor: t.line2, paddingHorizontal: 12, fontSize: 15, color: t.ink, backgroundColor: t.surface }} />
        </View>
      }
      ListEmptyComponent={stations === null ? <Loading /> : <Empty text="İstasyon listesi alınamadı. İnternet bağlantınızı kontrol edip yenileyin." />}
      renderItem={({ item: s, index }) => {
        const on = player.current?.id === s.id;
        return (
          <View style={{ backgroundColor: t.surface, borderColor: t.line, borderWidth: 1, borderTopWidth: index === 0 ? 1 : 0, borderTopLeftRadius: index === 0 ? 12 : 0, borderTopRightRadius: index === 0 ? 12 : 0, borderBottomLeftRadius: index === list.length - 1 ? 12 : 0, borderBottomRightRadius: index === list.length - 1 ? 12 : 0, overflow: 'hidden' }}>
            <Row last={index === list.length - 1} onPress={() => (on ? player.stop() : player.play(s))} style={{ backgroundColor: on ? t.tint : 'transparent' }}>
              <View style={{ flex: 1, paddingRight: 8 }}>
                <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }} numberOfLines={1}>{s.name}</Text>
                <Muted numberOfLines={1}>{[s.bitrate ? `${s.bitrate} kbps` : 'bit hızı bilinmiyor', s.codec, s.tags].filter(Boolean).join(' · ')}</Muted>
              </View>
              <Text style={{ fontSize: 13, fontWeight: '600', color: t.accent }}>{on ? (player.playing ? 'Durdur' : 'Bağlanıyor…') : 'Dinle'}</Text>
            </Row>
          </View>
        );
      }}
    />
  );
}
