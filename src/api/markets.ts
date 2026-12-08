import { cachedFetch, getJSON } from '../storage';

export type Quote = { sym: string; name: string; price: number | null; change: number | null };

const COINS = [
  { sym: 'BTC', name: 'Bitcoin', pair: 'BTCTRY', gecko: 'bitcoin' },
  { sym: 'ETH', name: 'Ethereum', pair: 'ETHTRY', gecko: 'ethereum' },
  { sym: 'SOL', name: 'Solana', pair: 'SOLTRY', gecko: 'solana' },
  { sym: 'XRP', name: 'XRP', pair: 'XRPTRY', gecko: 'ripple' },
  { sym: 'AVAX', name: 'Avalanche', pair: 'AVAXTRY', gecko: 'avalanche-2' },
  { sym: 'USDT', name: 'Tether', pair: 'USDTTRY', gecko: 'tether' },
];

/** TRY prices from BtcTurk public ticker (one call for all pairs). */
export function loadCryptoTry() {
  return cachedFetch<Quote[]>('crypto-try', async () => {
    const j = await getJSON('https://api.btcturk.com/api/v2/ticker');
    const rows: any[] = j?.data ?? [];
    return COINS.map((c) => {
      const r = rows.find((x) => x.pair === c.pair || x.pairNormalized === c.sym + '_TRY');
      return { sym: c.sym, name: c.name, price: r ? Number(r.last) : null, change: r ? Number(r.dailyPercent) : null };
    });
  });
}

/** USD prices from CoinGecko keyless API (attribution shown in UI). */
export function loadCryptoUsd() {
  return cachedFetch<Quote[]>('crypto-usd', async () => {
    const ids = COINS.map((c) => c.gecko).join(',');
    const j = await getJSON(`https://api.coingecko.com/api/v3/simple/price?ids=${ids}&vs_currencies=usd&include_24hr_change=true`);
    return COINS.map((c) => ({ sym: c.sym, name: c.name, price: j?.[c.gecko]?.usd ?? null, change: j?.[c.gecko]?.usd_24h_change ?? null }));
  });
}

const INDICES = [
  { sym: 'XU100.IS', name: 'BIST 100' },
  { sym: 'XU030.IS', name: 'BIST 30' },
  { sym: 'XBANK.IS', name: 'BIST Banka' },
  { sym: 'XUSIN.IS', name: 'BIST Sınai' },
  { sym: 'USDTRY=X', name: 'USD/TRY' },
  { sym: 'EURTRY=X', name: 'EUR/TRY' },
];

/** Delayed index levels from a public chart endpoint; personal use only. */
export function loadBist() {
  return cachedFetch<Quote[]>('bist', async () => {
    const out = await Promise.all(
      INDICES.map(async (ix) => {
        try {
          const j = await getJSON(`https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(ix.sym)}?range=1d&interval=1d`);
          const m = j?.chart?.result?.[0]?.meta;
          const price = m?.regularMarketPrice ?? null;
          const prev = m?.chartPreviousClose ?? m?.previousClose ?? null;
          return { sym: ix.sym, name: ix.name, price, change: price != null && prev ? ((price - prev) / prev) * 100 : null };
        } catch {
          return { sym: ix.sym, name: ix.name, price: null, change: null };
        }
      })
    );
    if (out.every((q) => q.price == null)) throw new Error('no data');
    return out;
  });
}

export function fmtNum(n: number | null, digits?: number) {
  if (n == null || isNaN(n)) return '—';
  const d = digits ?? (n >= 1000 ? 0 : n >= 1 ? 2 : 4);
  return n.toLocaleString('tr-TR', { minimumFractionDigits: d, maximumFractionDigits: d });
}

export function fmtPct(n: number | null) {
  if (n == null || isNaN(n)) return '—';
  return (n >= 0 ? '+' : '') + n.toLocaleString('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + '%';
}
