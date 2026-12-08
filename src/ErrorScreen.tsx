import React from 'react';
import { ScrollView, Text, View } from 'react-native';

export function ErrorScreen({ error }: { error: unknown }) {
  const e = error as any;
  const msg = e?.message ? String(e.message) : String(error);
  const stack = e?.stack ? String(e.stack).split('\n').slice(0, 12).join('\n') : '';
  return (
    <View style={{ flex: 1, backgroundColor: '#FFFFFF', paddingTop: 48 }}>
      <ScrollView contentContainerStyle={{ padding: 20, gap: 12 }}>
        <Text style={{ fontSize: 20, fontWeight: '700', color: '#151A22' }}>Uygulama bir hatayla karşılaştı</Text>
        <Text style={{ fontSize: 15, color: '#3D4552' }}>Bu ekranın görüntüsünü alıp gönderin; hatayı düzeltmek için gerekli bilgi aşağıda.</Text>
        <Text selectable style={{ fontSize: 14, color: '#B42318', fontWeight: '600' }}>{msg}</Text>
        {!!stack && <Text selectable style={{ fontSize: 11, color: '#5A6372', fontFamily: 'monospace' }}>{stack}</Text>}
      </ScrollView>
    </View>
  );
}

export class ErrorBoundary extends React.Component<{ children: React.ReactNode }, { error: unknown }> {
  state = { error: null as unknown };
  static getDerivedStateFromError(error: unknown) {
    return { error };
  }
  componentDidCatch(error: unknown) {
    console.error('Render error', error);
  }
  render() {
    return this.state.error ? <ErrorScreen error={this.state.error} /> : this.props.children;
  }
}
