// M1: multi-year Binance Spot data with a point-in-time universe (protocol v1, section 2).
// Usage: NODE_USE_ENV_PROXY=1 [RANKS=31-100] node research/data.mjs [cacheDir]
// RANKS picks which ranks of the monthly ranking form the universe (default 1-30; 31-100 = protocol v3).
import fs from 'fs';
import path from 'path';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();

const HOST = 'https://data-api.binance.vision';
const CACHE = process.argv[2] || '/tmp/tde';
const START = Date.UTC(2021, 0, 1), END = Date.UTC(2026, 11, 26);
const DAY = 864e5, IV = { '1w': 7 * DAY, '1d': DAY, '4h': 4 * 36e5, '1h': 36e5 };
const STABLE = new Set(['USDC', 'BUSD', 'TUSD', 'USDP', 'PAX', 'DAI', 'FDUSD', 'USDS', 'USDSB', 'USDSOLD', 'EUR', 'GBP', 'AUD', 'TRY', 'BRL', 'BIDR', 'AEUR', 'EURI', 'USD1', 'BFUSD', 'XUSD', 'RLUSD', 'USDE', 'PYUSD', 'SUSD', 'UST', 'PAXG', 'XAUT', 'EURC', 'U', 'IDRT', 'NGN', 'RUB', 'UAH', 'ZAR', 'JPY', 'ARS', 'MXN', 'COP', 'PLN', 'RON', 'CZK']);
const [RANK_FROM, RANK_TO] = (process.env.RANKS || '1-30').split('-').map(Number), MIN_AVG_VOL = 2e6, MIN_AGE_DAYS = 60;
if (!(RANK_FROM >= 1 && RANK_TO >= RANK_FROM)) throw new Error('RANKS must look like 31-100');

fs.mkdirSync(path.join(CACHE, 'bars'), { recursive: true });
const sleep = ms => new Promise(r => setTimeout(r, ms));
async function get(p) {
  for (let k = 0; k < 6; k++) {
    const r = await fetch(HOST + p);
    if (r.ok) return r.json();
    if (r.status === 400) return null; // symbol never traded in that range
    await sleep(r.status === 429 || r.status === 418 ? 30000 : 2000 * (k + 1));
  }
  throw new Error('failed ' + p);
}
async function klines(sym, iv, from, to) {
  const out = [];
  let st = from;
  while (st < to) {
    const d = await get(`/api/v3/klines?symbol=${sym}&interval=${iv}&limit=1000&startTime=${st}&endTime=${to}`);
    if (!d || !d.length) break;
    for (const k of d) if (k[6] < to) out.push([k[0], +k[1], +k[2], +k[3], +k[4], +k[5], k[6], +k[7], +k[8], +k[9]]);
    if (d.length < 1000) break;
    st = d.at(-1)[0] + IV[iv];
  }
  return out;
}
async function pool(items, n, fn) {
  let i = 0, done = 0;
  await Promise.all(Array.from({ length: n }, async () => {
    while (i < items.length) { const x = items[i++]; await fn(x); if (++done % 50 === 0) console.log(`  ${done}/${items.length}`); }
  }));
}

// 1) all USDT symbols, including delisted (BREAK)
const info = await get('/api/v3/exchangeInfo?permissions=SPOT');
// leveraged tokens come in sibling pairs (BTCUP/BTCDOWN, ETHBULL/ETHBEAR); real coins like JUP or SYRUP have no twin
const bases = new Set(info.symbols.filter(s => s.quoteAsset === 'USDT').map(s => s.baseAsset));
const TWIN = { UP: 'DOWN', DOWN: 'UP', BULL: 'BEAR', BEAR: 'BULL' };
const leveraged = b => { const m = b.match(/^(.*?)(UP|DOWN|BULL|BEAR)$/); return !!m && bases.has(m[1] + TWIN[m[2]]); };
// tokenized stocks/ETFs (Binance bStocks, since 2026-06-12) are not crypto: the engine's snapshot list plus its exchangeInfo rule
const TOK = new Set([...Engine._internal.TOKENIZED, ...Engine._internal.tokenizedFromInfo(info.symbols)]);
const syms = info.symbols.filter(s => s.quoteAsset === 'USDT' && !STABLE.has(s.baseAsset) && !leveraged(s.baseAsset) && !TOK.has(s.baseAsset))
  .map(s => ({ sym: s.symbol, status: s.status }));
const candidate = new Set(syms.map(s => s.sym));
console.log('candidate USDT symbols:', syms.length, 'delisted:', syms.filter(s => s.status !== 'TRADING').length, 'tokenized stocks excluded:', TOK.size);

// 2) daily bars for every candidate
const daily = {};
const dailyFile = path.join(CACHE, 'daily.json');
const tried = new Set();
if (fs.existsSync(dailyFile)) { const c = JSON.parse(fs.readFileSync(dailyFile)); Object.assign(daily, c.daily || c); (c.tried || Object.keys(daily)).forEach(x => tried.add(x)); }
const todo = syms.filter(s => !tried.has(s.sym));
if (todo.length) {
  console.log('downloading daily bars for', todo.length, 'symbols...');
  await pool(todo, 6, async s => { const b = await klines(s.sym, '1d', START - 70 * DAY, END); if (b.length) daily[s.sym] = b; tried.add(s.sym); });
  fs.writeFileSync(dailyFile, JSON.stringify({ daily, tried: [...tried] }));
}
console.log('symbols with daily data:', Object.keys(daily).length);

// 3) point-in-time monthly universe
const months = [];
for (let y = 2021; y <= 2026; y++) for (let m = 0; m < 12; m++) { const t = Date.UTC(y, m, 1); if (t < END) months.push(t); }
const universe = {};
for (const m of months) {
  const ranked = [];
  for (const [sym, b] of Object.entries(daily)) {
    if (!candidate.has(sym)) continue; // the daily cache can hold symbols excluded since it was built
    const first = b[0][0];
    if (m - first < MIN_AGE_DAYS * DAY) continue;
    const win = b.filter(x => x[0] >= m - 30 * DAY && x[0] < m);
    if (win.length < 25) continue;
    const avg = win.reduce((a, x) => a + x[7], 0) / win.length;
    if (avg >= MIN_AVG_VOL) ranked.push([sym, avg]);
  }
  ranked.sort((a, b) => b[1] - a[1]);
  universe[m] = ranked.slice(RANK_FROM - 1, RANK_TO).map(([s, v]) => ({ s, v })); // in rank order, first entry = rank RANK_FROM
}
fs.writeFileSync(path.join(CACHE, 'universe.json'), JSON.stringify(universe));
const members = {};
for (const [m, list] of Object.entries(universe)) for (const { s } of list) (members[s] ||= []).push(+m);
const union = Object.keys(members);
console.log('universe union:', union.length, 'symbols; delisted among them:', union.filter(s => syms.find(x => x.sym === s)?.status !== 'TRADING').length);

// 4) intraday bars for the months each symbol is in the universe (+ warm-up and exit room)
const need = union.map(s => {
  const ms = members[s].sort((a, b) => a - b);
  return { s, from: ms[0], to: Math.min(END, ms.at(-1) + 31 * DAY + 16 * DAY) };
});
need.push({ s: 'BTCUSDT', from: START, to: END });
console.log('downloading 1w/4h/1h for', need.length, 'symbols...');
await pool(need, 4, async ({ s, from, to }) => {
  const f = path.join(CACHE, 'bars', s + '.json');
  if (fs.existsSync(f)) {
    const old = JSON.parse(fs.readFileSync(f));
    const ok = old.h1.length && old.h1[0][0] <= from - 200 * IV['1h'];
    if (ok) { old.members = members[s] || []; fs.writeFileSync(f, JSON.stringify(old)); return; }
  }
  const [w1, h4, h1] = await Promise.all([
    klines(s, '1w', from - 160 * IV['1w'], to), klines(s, '4h', from - 220 * IV['4h'], to), klines(s, '1h', from - 220 * IV['1h'], to)]);
  const d1 = (daily[s] || []).filter(x => x[0] < to);
  fs.writeFileSync(f, JSON.stringify({ s, w1, d1, h4, h1, members: members[s] || [] }));
});
const btcD = await klines('BTCUSDT', '1d', START - 300 * DAY, END);
fs.writeFileSync(path.join(CACHE, 'btc_d1.json'), JSON.stringify(btcD));
console.log('done');
