import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { FlatList, Pressable, RefreshControl, ScrollView, Text, View } from 'react-native';
import * as WebBrowser from 'expo-web-browser';
import { useSettings } from '../settings';
import { Article, CATEGORIES, loadNews } from '../api/news';
import { readJSON, writeJSON, timeAgo } from '../storage';
import { Button, Empty, Loading, Muted, Pill, Segmented } from '../ui';

type Saved = Record<string, Article>;

export default function News({ onReading }: { onReading: (open: boolean) => void }) {
  const { t, online } = useSettings();
  const [items, setItems] = useState<Article[] | null>(null);
  const [at, setAt] = useState<number | null>(null);
  const [fresh, setFresh] = useState(true);
  const [loading, setLoading] = useState(false);
  const [cat, setCat] = useState<string>('Tümü');
  const [saved, setSaved] = useState<Saved>(() => readJSON<Saved>('saved', {}));
  const [reading, setReading] = useState<Article | null>(null);
  const [fontSize, setFontSize] = useState<number>(() => readJSON<number>('readerFont', 18));

  const refresh = useCallback(async () => {
    setLoading(true);
    const r = await loadNews();
    setItems(r.data ?? []);
    setAt(r.at);
    setFresh(r.fresh);
    setLoading(false);
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const toggleSave = (a: Article) => {
    const next = { ...saved };
    if (next[a.id]) delete next[a.id];
    else next[a.id] = a;
    setSaved(next);
    writeJSON('saved', next);
  };

  const open = (a: Article | null) => {
    setReading(a);
    onReading(!!a);
  };

  const list = useMemo(() => {
    if (cat === 'Kaydedilenler') return Object.values(saved).sort((a, b) => b.date - a.date);
    return (items ?? []).filter((a) => cat === 'Tümü' || a.cat === cat);
  }, [items, cat, saved]);

  if (reading) {
    const isSaved = !!saved[reading.id];
    return (
      <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
          <Button kind="secondary" label="← Haberler" onPress={() => open(null)} />
          <View style={{ flexDirection: 'row', gap: 8 }}>
            <Button kind="secondary" label="A−" onPress={() => { const f = Math.max(14, fontSize - 2); setFontSize(f); writeJSON('readerFont', f); }} />
            <Button kind="secondary" label="A+" onPress={() => { const f = Math.min(28, fontSize + 2); setFontSize(f); writeJSON('readerFont', f); }} />
          </View>
        </View>
        <Muted style={{ fontSize: 13 }}>{reading.cat} · {reading.source} · {timeAgo(reading.date)}</Muted>
        <Text style={{ fontSize: fontSize + 6, lineHeight: (fontSize + 6) * 1.3, fontWeight: '700', color: t.ink }}>{reading.title}</Text>
        <Text style={{ fontSize, lineHeight: fontSize * 1.6, color: t.body }}>{reading.body || reading.summary || 'Bu haberin özeti yok. Tam metin için kaynağa gidin.'}</Text>
        <View style={{ flexDirection: 'row', gap: 8 }}>
          <Button style={{ flex: 1 }} label={isSaved ? 'Kaydedildi ✓' : 'Sonra oku'} onPress={() => toggleSave(reading)} />
          <Button style={{ flex: 1 }} kind="secondary" label="Kaynağa git" onPress={() => reading.link && WebBrowser.openBrowserAsync(reading.link)} />
        </View>
        <Muted>Haber metni {reading.source} kaynağına aittir. Kaydedilen haberler internet olmadan da açılır.</Muted>
      </ScrollView>
    );
  }

  return (
    <FlatList
      data={list}
      keyExtractor={(a) => a.id}
      contentContainerStyle={{ padding: 16, gap: 12 }}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={refresh} colors={[t.accent]} progressBackgroundColor={t.surface} />}
      ListHeaderComponent={
        <View style={{ gap: 10 }}>
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 8 }}>
            {[...CATEGORIES, 'Kaydedilenler'].map((c) => (
              <Pill key={c} label={c === 'Kaydedilenler' ? `Kaydedilenler (${Object.keys(saved).length})` : c} active={cat === c} onPress={() => setCat(c)} />
            ))}
          </ScrollView>
          <Muted>{fresh ? `Güncellendi ${timeAgo(at)}` : `${online ? 'Kaynaklara ulaşılamadı' : 'Çevrimdışı'}, son indirilen haberler (${timeAgo(at)})`} · aşağı çekerek yenileyin</Muted>
        </View>
      }
      ListEmptyComponent={items === null ? <Loading /> : <Empty text={cat === 'Kaydedilenler' ? 'Kaydedilen haber yok. Okuma modunda "Sonra oku"ya dokunun.' : 'Haber bulunamadı. İnternet bağlantınızı kontrol edip yenileyin.'} />}
      renderItem={({ item: a }) => (
        <Pressable onPress={() => open(a)} android_ripple={{ color: t.seg }} style={{ backgroundColor: t.surface, borderColor: t.line, borderWidth: 1, borderRadius: 12, padding: 14, gap: 6 }}>
          <Muted style={{ fontWeight: '500' }}>{a.cat} · {a.source} · {timeAgo(a.date)}{saved[a.id] ? ' · kaydedildi' : ''}</Muted>
          <Text style={{ fontSize: 16, lineHeight: 22, fontWeight: '600', color: t.ink }}>{a.title}</Text>
          {!!a.summary && <Text style={{ fontSize: 14, lineHeight: 20, color: t.body }} numberOfLines={3}>{a.summary}</Text>}
        </Pressable>
      )}
    />
  );
}
