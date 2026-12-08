import { XMLParser } from 'fast-xml-parser';
import { cachedFetch, getText } from '../storage';

export type Article = { id: string; title: string; summary: string; body: string; link: string; source: string; cat: string; date: number };

export const CATEGORIES = ['Tümü', 'Gündem', 'Dünya', 'Ekonomi'] as const;

// Feeds: headline + description + link only (no full-text copying).
const FEEDS: { url: string; source: string; cat: string }[] = [
  { url: 'https://www.trthaber.com/manset_articles.rss', source: 'TRT Haber', cat: 'Gündem' },
  { url: 'https://www.trthaber.com/gundem_articles.rss', source: 'TRT Haber', cat: 'Gündem' },
  { url: 'https://www.trthaber.com/dunya_articles.rss', source: 'TRT Haber', cat: 'Dünya' },
  { url: 'https://feeds.bbci.co.uk/turkce/rss.xml', source: 'BBC Türkçe', cat: 'Dünya' },
  { url: 'https://rss.dw.com/rdf/rss-tur-all', source: 'DW Türkçe', cat: 'Dünya' },
  { url: 'https://www.trthaber.com/ekonomi_articles.rss', source: 'TRT Haber', cat: 'Ekonomi' },
];

const parser = new XMLParser({ ignoreAttributes: false, attributeNamePrefix: '@', textNodeName: '#text' });

const ENTITIES: Record<string, string> = { '&amp;': '&', '&lt;': '<', '&gt;': '>', '&quot;': '"', '&#39;': "'", '&apos;': "'", '&nbsp;': ' ' };

export function cleanText(v: unknown): string {
  let s = typeof v === 'string' ? v : v && typeof v === 'object' && '#text' in (v as any) ? String((v as any)['#text']) : v == null ? '' : String(v);
  s = s.replace(/<!\[CDATA\[|\]\]>/g, '').replace(/<[^>]+>/g, ' ');
  s = s.replace(/&#(\d+);/g, (_, n) => String.fromCharCode(Number(n))).replace(/&[a-z#0-9]+;/gi, (e) => ENTITIES[e] ?? ' ');
  return s.replace(/\s+/g, ' ').trim();
}

function shortSummary(text: string, maxSentences = 2, maxChars = 240): string {
  const parts = text.match(/[^.!?]+[.!?]+/g) || [text];
  let out = parts.slice(0, maxSentences).join(' ').trim();
  if (out.length > maxChars) out = out.slice(0, maxChars).replace(/\s+\S*$/, '') + '…';
  return out;
}

function hash(s: string) {
  let h = 0;
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) | 0;
  return String(h >>> 0);
}

async function loadFeed(f: (typeof FEEDS)[number]): Promise<Article[]> {
  const xml = await getText(f.url);
  const doc = parser.parse(xml);
  const items: any[] = doc?.rss?.channel?.item ?? doc?.['rdf:RDF']?.item ?? doc?.feed?.entry ?? [];
  const arr = Array.isArray(items) ? items : [items];
  return arr.slice(0, 25).map((it) => {
    const title = cleanText(it.title);
    const body = cleanText(it.description ?? it['content:encoded'] ?? it.summary ?? '');
    const link = typeof it.link === 'string' ? it.link : it.link?.['@href'] ?? it.guid?.['#text'] ?? it.guid ?? '';
    const dateStr = it.pubDate ?? it['dc:date'] ?? it.updated ?? '';
    const date = Date.parse(dateStr) || Date.now();
    return { id: hash(String(link) + title), title, body, summary: shortSummary(body), link: String(link), source: f.source, cat: f.cat, date };
  });
}

export async function loadNews() {
  return cachedFetch<Article[]>('news', async () => {
    const results = await Promise.allSettled(FEEDS.map(loadFeed));
    const all: Article[] = [];
    results.forEach((r) => r.status === 'fulfilled' && all.push(...r.value));
    if (!all.length) throw new Error('no news');
    // de-duplicate by title, newest first
    const seen = new Set<string>();
    return all
      .sort((a, b) => b.date - a.date)
      .filter((a) => {
        const k = a.title.toLowerCase();
        if (!a.title || seen.has(k)) return false;
        seen.add(k);
        return true;
      })
      .slice(0, 120);
  });
}
