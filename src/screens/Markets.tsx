import React, { useCallback, useEffect, useRef, useState } from 'react';
import { RefreshControl, ScrollView, Text, View, AppState } from 'react-native';
import { useSettings } from '../settings';
import { Quote, loadBist, loadCryptoTry, loadCryptoUsd, fmtNum, fmtPct } from '../api/markets';
import { timeAgo } from '../storage';
import { Card, Muted, Row, SectionLabel, Segmented } from '../ui';

type Block = { data: Quote[] | null; at: number | null; fresh: boolean };
const empty: Block = { data: null, at: null, fresh: true };

export default function Markets() {
  const { t, cellular, settings } = useSettings();
  const [cur, setCur] = useState<'TRY' | 'USD'>('TRY');
  const [crypto, setCrypto] = useState<Block>(empty);
  const [bist, setBist] = useState<Block>(empty);
  const [loading, setLoading] = useState(false);
  const curRef = useRef(cur);
  curRef.current = cur;

  const refresh = useCallback(async () => {
    setLoading(true);
    const [c, b] = await Promise.all([curRef.current === 'TRY' ? loadCryptoTry() : loadCryptoUsd(), loadBist()]);
    setCrypto(c);
    setBist(b);
    setLoading(false);
  }, []);

  useEffect(() => {
    refresh();
  }, [cur, refresh]);

  // Live refresh only while the screen is visible: 30 s on Wi-Fi, 60 s on mobile, never in background.
  useEffect(() => {
    const every = cellular || settings.dataSaver ? 60000 : 30000;
    const id = setInterval(() => AppState.currentState === 'active' && refresh(), every);
    return () => clearInterval(id);
  }, [cellular, settings.dataSaver, refresh]);

  const rows = (b: Block, prefix: string) =>
    (b.data ?? []).map((q, i, arr) => (
      <Row key={q.sym} last={i === arr.length - 1}>
        <View>
          <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }}>{q.name.startsWith('BIST') || q.name.includes('/') ? q.name : q.sym}</Text>
          {!q.name.startsWith('BIST') && !q.name.includes('/') && <Muted>{q.name}</Muted>}
        </View>
        <View style={{ alignItems: 'flex-end' }}>
          <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }}>{prefix}{fmtNum(q.price, q.name.includes('/') ? 4 : undefined)}</Text>
          <Text style={{ fontSize: 12, fontWeight: '600', color: q.change == null ? t.muted : q.change >= 0 ? t.up : t.down }}>{fmtPct(q.change)}</Text>
        </View>
      </Row>
    ));

  const status = (b: Block) => (b.fresh ? `Güncellendi ${timeAgo(b.at)}` : `Son kayıtlı veri (${timeAgo(b.at)})`);

  return (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 10 }} refreshControl={<RefreshControl refreshing={loading} onRefresh={refresh} colors={[t.accent]} progressBackgroundColor={t.surface} />}>
      <SectionLabel>KRİPTO PARALAR</SectionLabel>
      <Segmented options={[['TRY', '₺ TL (BtcTurk)'], ['USD', '$ USD (CoinGecko)']]} value={cur} onChange={setCur} />
      <Card>{crypto.data ? rows(crypto, cur === 'TRY' ? '₺' : '$') : <Row last><Muted>{loading ? 'Yükleniyor…' : 'Veri yok, aşağı çekip yenileyin'}</Muted></Row>}</Card>
      <Muted>{status(crypto)}{cur === 'USD' ? ' · Veriler: CoinGecko' : ' · Veriler: BtcTurk'}</Muted>

      <SectionLabel>BORSA İSTANBUL VE DÖVİZ</SectionLabel>
      <Card>{bist.data ? rows(bist, '') : <Row last><Muted>{loading ? 'Yükleniyor…' : 'Veri yok, aşağı çekip yenileyin'}</Muted></Row>}</Card>
      <Muted>{status(bist)} · En az 15 dk gecikmeli, kişisel kullanım içindir. Yatırım tavsiyesi değildir.</Muted>
    </ScrollView>
  );
}
