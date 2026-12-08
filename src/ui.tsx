import React from 'react';
import { Pressable, Text, View, StyleSheet, ViewStyle, TextStyle, ActivityIndicator } from 'react-native';
import { useSettings } from './settings';

export function SectionLabel({ children }: { children: React.ReactNode }) {
  const { t } = useSettings();
  return <Text style={{ fontSize: 13, fontWeight: '600', color: t.muted, marginTop: 4, letterSpacing: 0.3 }}>{children}</Text>;
}

export function Card({ children, style }: { children: React.ReactNode; style?: ViewStyle }) {
  const { t } = useSettings();
  return <View style={[{ backgroundColor: t.surface, borderColor: t.line, borderWidth: 1, borderRadius: 12, overflow: 'hidden' }, style]}>{children}</View>;
}

export function Row({ children, onPress, style, last }: { children: React.ReactNode; onPress?: () => void; style?: ViewStyle; last?: boolean }) {
  const { t } = useSettings();
  const base: ViewStyle = { minHeight: 52, paddingHorizontal: 14, paddingVertical: 10, flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', borderBottomWidth: last ? 0 : StyleSheet.hairlineWidth * 2, borderBottomColor: t.line };
  if (!onPress) return <View style={[base, style]}>{children}</View>;
  return (
    <Pressable onPress={onPress} android_ripple={{ color: t.seg }} style={[base, style]}>
      {children}
    </Pressable>
  );
}

export function Pill({ label, active, onPress, style }: { label: string; active?: boolean; onPress: () => void; style?: ViewStyle }) {
  const { t } = useSettings();
  return (
    <Pressable onPress={onPress} style={[{ height: 36, paddingHorizontal: 14, borderRadius: 18, borderWidth: 1, justifyContent: 'center', alignItems: 'center', backgroundColor: active ? t.accentBg : t.surface, borderColor: active ? t.accentBg : t.line2 }, style]}>
      <Text style={{ fontSize: 14, fontWeight: '500', textAlign: 'center', color: active ? t.onAccent : t.ink }}>{label}</Text>
    </Pressable>
  );
}

export function Segmented<T extends string | number>({ options, value, onChange }: { options: [T, string][]; value: T; onChange: (v: T) => void }) {
  const { t } = useSettings();
  return (
    <View style={{ flexDirection: 'row', backgroundColor: t.seg, borderRadius: 10, padding: 4, gap: 4 }}>
      {options.map(([v, label]) => (
        <Pressable key={String(v)} onPress={() => onChange(v)} style={{ flex: 1, height: 38, borderRadius: 8, alignItems: 'center', justifyContent: 'center', backgroundColor: v === value ? t.surface : 'transparent' }}>
          <Text style={{ fontSize: 14, fontWeight: '600', color: t.ink }}>{label}</Text>
        </Pressable>
      ))}
    </View>
  );
}

export function Toggle({ on }: { on: boolean }) {
  const { t } = useSettings();
  return (
    <View style={{ width: 44, height: 26, borderRadius: 13, padding: 3, backgroundColor: on ? t.accentBg : t.off, alignItems: on ? 'flex-end' : 'flex-start' }}>
      <View style={{ width: 20, height: 20, borderRadius: 10, backgroundColor: '#FFFFFF' }} />
    </View>
  );
}

export function Button({ label, onPress, kind = 'primary', style }: { label: string; onPress: () => void; kind?: 'primary' | 'secondary'; style?: ViewStyle }) {
  const { t } = useSettings();
  const primary = kind === 'primary';
  return (
    <Pressable onPress={onPress} style={[{ height: 44, borderRadius: 10, paddingHorizontal: 16, alignItems: 'center', justifyContent: 'center', backgroundColor: primary ? t.accentBg : 'transparent', borderWidth: primary ? 0 : 1, borderColor: t.line2 }, style]}>
      <Text style={{ fontSize: 15, fontWeight: '600', color: primary ? t.onAccent : t.accent }}>{label}</Text>
    </Pressable>
  );
}

export function Muted({ children, style, numberOfLines }: { children: React.ReactNode; style?: TextStyle; numberOfLines?: number }) {
  const { t } = useSettings();
  return <Text numberOfLines={numberOfLines} style={[{ fontSize: 12, color: t.muted }, style]}>{children}</Text>;
}

export function Loading() {
  const { t } = useSettings();
  return <ActivityIndicator color={t.accent} style={{ marginVertical: 24 }} />;
}

export function Empty({ text }: { text: string }) {
  const { t } = useSettings();
  return <Text style={{ color: t.muted, fontSize: 14, textAlign: 'center', marginVertical: 24 }}>{text}</Text>;
}
