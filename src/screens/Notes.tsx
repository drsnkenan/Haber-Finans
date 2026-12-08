import React, { useState } from 'react';
import { Alert, Pressable, ScrollView, Text, TextInput, View } from 'react-native';
import { useSettings } from '../settings';
import { readJSON, writeJSON } from '../storage';
import { Button, Card, Empty, Muted, Row, Segmented } from '../ui';

type Todo = { id: number; text: string; done: boolean };
type Note = { id: number; title: string; body: string; at: number };

export default function Notes() {
  const { t } = useSettings();
  const [seg, setSeg] = useState<'todos' | 'notes'>('todos');
  const [todos, setTodos] = useState<Todo[]>(() => readJSON<Todo[]>('todos', []));
  const [notes, setNotes] = useState<Note[]>(() => readJSON<Note[]>('notes', []));
  const [text, setText] = useState('');
  const [editing, setEditing] = useState<Note | null>(null);

  const saveTodos = (n: Todo[]) => { setTodos(n); writeJSON('todos', n); };
  const saveNotes = (n: Note[]) => { setNotes(n); writeJSON('notes', n); };

  const input = { height: 44, borderRadius: 10, borderWidth: 1, borderColor: t.line2, paddingHorizontal: 12, fontSize: 15, color: t.ink, backgroundColor: t.surface } as const;

  if (editing) {
    const commit = () => {
      const n = { ...editing, at: Date.now() };
      if (!n.title.trim() && !n.body.trim()) { setEditing(null); return; }
      const exists = notes.some((x) => x.id === n.id);
      saveNotes(exists ? notes.map((x) => (x.id === n.id ? n : x)) : [n, ...notes]);
      setEditing(null);
    };
    return (
      <ScrollView contentContainerStyle={{ padding: 16, gap: 10 }} keyboardShouldPersistTaps="handled">
        <View style={{ flexDirection: 'row', gap: 8 }}>
          <Button style={{ flex: 1 }} label="Kaydet" onPress={commit} />
          <Button style={{ flex: 1 }} kind="secondary" label="Vazgeç" onPress={() => setEditing(null)} />
        </View>
        <TextInput accessibilityLabel="Not başlığı" placeholder="Başlık" placeholderTextColor={t.muted} value={editing.title} onChangeText={(v) => setEditing({ ...editing, title: v })} style={[input, { fontWeight: '600' }]} />
        <TextInput accessibilityLabel="Not metni" placeholder="Notunuzu yazın" placeholderTextColor={t.muted} value={editing.body} onChangeText={(v) => setEditing({ ...editing, body: v })} multiline textAlignVertical="top" style={[input, { height: 360, paddingTop: 10, lineHeight: 22 }]} />
      </ScrollView>
    );
  }

  const addTodo = () => {
    const v = text.trim();
    if (!v) return;
    saveTodos([{ id: Date.now(), text: v, done: false }, ...todos]);
    setText('');
  };

  const open = todos.filter((x) => !x.done), done = todos.filter((x) => x.done);

  return (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled">
      <Segmented options={[['todos', `Yapılacaklar (${open.length})`], ['notes', `Notlar (${notes.length})`]]} value={seg} onChange={setSeg} />
      {seg === 'todos' ? (
        <>
          <View style={{ flexDirection: 'row', gap: 8 }}>
            <TextInput accessibilityLabel="Yeni yapılacak" placeholder="Yeni yapılacak ekle" placeholderTextColor={t.muted} value={text} onChangeText={setText} onSubmitEditing={addTodo} returnKeyType="done" style={[input, { flex: 1 }]} />
            <Button label="Ekle" onPress={addTodo} />
          </View>
          {!todos.length && <Empty text="Henüz yapılacak yok." />}
          {[...open, ...done].length > 0 && (
            <Card>
              {[...open, ...done].map((td, i, arr) => (
                <Row key={td.id} last={i === arr.length - 1} onPress={() => saveTodos(todos.map((x) => (x.id === td.id ? { ...x, done: !x.done } : x)))}>
                  <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12, flex: 1 }}>
                    <View style={{ width: 22, height: 22, borderRadius: 6, borderWidth: 2, borderColor: t.accent, backgroundColor: td.done ? t.accentBg : 'transparent', alignItems: 'center', justifyContent: 'center' }}>
                      {td.done && <Text style={{ color: t.onAccent, fontSize: 13, fontWeight: '700' }}>✓</Text>}
                    </View>
                    <Text style={{ flex: 1, fontSize: 15, color: td.done ? t.muted : t.ink, textDecorationLine: td.done ? 'line-through' : 'none' }}>{td.text}</Text>
                  </View>
                  <Pressable accessibilityLabel="Sil" hitSlop={10} onPress={() => saveTodos(todos.filter((x) => x.id !== td.id))} style={{ paddingHorizontal: 8, paddingVertical: 6 }}>
                    <Text style={{ color: t.muted, fontSize: 18 }}>×</Text>
                  </Pressable>
                </Row>
              ))}
            </Card>
          )}
          {done.length > 0 && <Button kind="secondary" label={`Tamamlananları temizle (${done.length})`} onPress={() => saveTodos(open)} />}
        </>
      ) : (
        <>
          <Button label="Yeni not" onPress={() => setEditing({ id: Date.now(), title: '', body: '', at: Date.now() })} />
          {!notes.length && <Empty text="Henüz not yok." />}
          {notes.map((n) => (
            <Pressable key={n.id} onPress={() => setEditing(n)} onLongPress={() => Alert.alert('Notu sil', n.title || 'Başlıksız not', [{ text: 'Vazgeç', style: 'cancel' }, { text: 'Sil', style: 'destructive', onPress: () => saveNotes(notes.filter((x) => x.id !== n.id)) }])}
              style={{ backgroundColor: t.surface, borderColor: t.line, borderWidth: 1, borderRadius: 12, padding: 14, gap: 4 }}>
              <Text style={{ fontSize: 15, fontWeight: '600', color: t.ink }}>{n.title || 'Başlıksız not'}</Text>
              {!!n.body && <Text style={{ fontSize: 14, color: t.body }} numberOfLines={3}>{n.body}</Text>}
              <Muted>{new Date(n.at).toLocaleDateString('tr-TR')}</Muted>
            </Pressable>
          ))}
          {notes.length > 0 && <Muted>Silmek için nota uzun basın. Notlar yalnız bu telefonda saklanır.</Muted>}
        </>
      )}
    </ScrollView>
  );
}
