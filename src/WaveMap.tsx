import React, { useState } from 'react';
import { Pressable, Text, View, useWindowDimensions } from 'react-native';
import Svg, { Circle, Path, Rect } from 'react-native-svg';
import { LAND_PATH, MAP_H, MAP_W } from './worldPath';
import { Wave, WAVE_SCALE, dirName, waveColor } from './api/marine';
import { useSettings } from './settings';
import { Muted } from './ui';

export default function WaveMap({ waves }: { waves: Wave[] }) {
  const { t } = useSettings();
  const { width } = useWindowDimensions();
  const [sel, setSel] = useState<Wave | null>(null);
  const [zoomTr, setZoomTr] = useState(false);
  const w = width - 32 - 24;
  // Full world, or a Türkiye/Mediterranean crop (lon 20..45, lat 33..44).
  const vb = zoomTr ? { x: ((20 + 180) / 360) * MAP_W, y: ((90 - 44) / 180) * MAP_H, w: (25 / 360) * MAP_W, h: (11 / 180) * MAP_H } : { x: 0, y: 30, w: MAP_W, h: MAP_H - 90 };
  const h = (w * vb.h) / vb.w;
  const r = zoomTr ? 1.6 : 7;
  const shown = waves.filter((v) => (zoomTr ? v.region === 'Türkiye' : true));
  return (
    <View style={{ gap: 10 }}>
      <View style={{ flexDirection: 'row', gap: 8 }}>
        {[false, true].map((z) => (
          <Pressable key={String(z)} onPress={() => { setZoomTr(z); setSel(null); }} style={{ flex: 1, height: 36, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: zoomTr === z ? t.accentBg : t.seg }}>
            <Text style={{ fontSize: 13, fontWeight: '600', color: zoomTr === z ? t.onAccent : t.ink }}>{z ? 'Türkiye denizleri' : 'Dünya'}</Text>
          </Pressable>
        ))}
      </View>
      <View style={{ borderRadius: 8, overflow: 'hidden' }}>
        <Svg width={w} height={h} viewBox={`${vb.x} ${vb.y} ${vb.w} ${vb.h}`}>
          <Rect x={0} y={0} width={MAP_W} height={MAP_H} fill={t.dark ? '#13222B' : '#DCEBF0'} />
          <Path d={LAND_PATH} fill={t.dark ? '#2A313B' : '#F3F1EA'} stroke={t.dark ? '#3A434F' : '#C9CDB8'} strokeWidth={zoomTr ? 0.1 : 0.5} />
          {shown.map((v) => (
            <Circle key={v.name} cx={v.x * MAP_W} cy={v.y * MAP_H} r={sel?.name === v.name ? r * 1.5 : r} fill={waveColor(v.height, t.dark)} stroke={t.dark ? '#0F1318' : '#FFFFFF'} strokeWidth={r / 4} onPress={() => setSel(v)} />
          ))}
        </Svg>
      </View>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
        {WAVE_SCALE.map((s) => (
          <View key={s.label} style={{ flexDirection: 'row', alignItems: 'center', gap: 4 }}>
            <View style={{ width: 12, height: 12, borderRadius: 6, backgroundColor: t.dark ? s.dark : s.light }} />
            <Muted>{s.label}</Muted>
          </View>
        ))}
      </View>
      <Text style={{ fontSize: 14, color: t.ink }}>
        {sel ? `${sel.name}: ${sel.height != null ? sel.height.toFixed(1).replace('.', ',') + ' m' : 'veri yok'}${sel.dir != null ? ', ' + dirName(sel.dir) + ' yönünden' : ''}${sel.period != null ? ', periyot ' + Math.round(sel.period) + ' sn' : ''}` : 'Ayrıntı için haritada bir noktaya dokunun.'}
      </Text>
    </View>
  );
}
