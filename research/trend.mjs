// Protocol v2 (research/PROTOCOL_V2_BTC_TREND.md): BTC/USDT trend allocation test.
// Usage: NODE_USE_ENV_PROXY=1 node research/trend.mjs [cacheDir]
import fs from 'fs';
import path from 'path';
import crypto from 'crypto';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();
const X = Engine._internal;
const CACHE = process.argv[2] || '/tmp/tde';
const DAY = 864e5, END = Date.UTC(2026, 11, 26), FEE = 0.001, SLIP = 0.0003;
const D = (y, m, d = 1) => Date.UTC(y, m - 1, d);
const PERIODS = { test: [D(2018, 4), D(2026, 1)], A: [D(2018, 4), D(2021, 1)], B: [D(2021, 1), D(2026, 1)], y2026: [D(2026, 1), END], full: [D(2018, 4), END] };

// ---------- data: every BTCUSDT daily bar from the first one ----------
const file = path.join(CACHE, 'btc_full_d1.json');
let raw;
if (fs.existsSync(file)) raw = JSON.parse(fs.readFileSync(file));
else {
  raw = [];
  let st = D(2017, 8);
  for (;;) {
    const r = await fetch(`https://data-api.binance.vision/api/v3/klines?symbol=BTCUSDT&interval=1d&limit=1000&startTime=${st}`);
    if (!r.ok) throw new Error('HTTP ' + r.status);
    const d = await r.json();
    raw.push(...d.filter(k => k[6] < END));
    if (d.length < 1000 || d.at(-1)[6] >= END) break;
    st = d.at(-1)[0] + DAY;
  }
  fs.mkdirSync(CACHE, { recursive: true });
  fs.writeFileSync(file, JSON.stringify(raw));
}
const d1 = raw.map(k => ({ t: k[0], o: +k[1], h: +k[2], l: +k[3], c: +k[4], ct: k[6] }));
for (let i = 1; i < d1.length; i++) if (d1[i].t - d1[i - 1].t !== DAY) throw new Error('gap in daily data at ' + new Date(d1[i].t).toISOString());
const dataHash = crypto.createHash('sha256').update(JSON.stringify(raw)).digest('hex').slice(0, 12);

// ---------- runs ----------
const sigMain = X.regimeSignals(d1);
const sigHold = d1.map(() => true);
const r4 = x => (x == null || !isFinite(x) ? x : Math.round(x * 1e4) / 1e4);
const clean = p => p && Object.fromEntries(Object.entries(p).map(([k, v]) => [k, typeof v === 'number' ? r4(v) : k === 'byYear' ? Object.fromEntries(Object.entries(v).map(([y, x]) => [y, r4(x)])) : v]));
function runPeriod(sig, [start, end], k) {
  const c = { start, end, fee: FEE * k, slip: SLIP * k };
  const rule = X.allocBacktest(d1, sig, c), hold = X.allocBacktest(d1, sigHold, c);
  const mix = X.mixBacktest(d1, rule.exposure, c);
  return { rule, hold, mix, w: rule.exposure, P: { rule: X.perfStats(rule.eq), hold: X.perfStats(hold.eq), mix: X.perfStats(mix.eq) } };
}
function rng(seed) { return () => { seed |= 0; seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
const sharpe = a => { const m = a.reduce((s, x) => s + x, 0) / a.length, sd = Math.sqrt(a.reduce((s, x) => s + (x - m) ** 2, 0) / (a.length - 1)); return sd > 0 ? m / sd * Math.sqrt(365) : 0; };
function bootstrapSharpeDiff(eqA, eqB, B = 10000, seed = 20261227) {
  const ra = eqA.map(([, v], i) => v / (i ? eqA[i - 1][1] : 1) - 1), rb = eqB.map(([, v], i) => v / (i ? eqB[i - 1][1] : 1) - 1);
  const by = new Map();
  eqA.forEach(([t], i) => { const m = new Date(t).toISOString().slice(0, 7); if (!by.has(m)) by.set(m, []); by.get(m).push(i); });
  const months = [...by.values()], rnd = rng(seed), out = [];
  for (let b = 0; b < B; b++) {
    const A = [], Bb = [];
    for (let j = 0; j < months.length; j++) for (const i of months[Math.floor(rnd() * months.length)]) { A.push(ra[i]); Bb.push(rb[i]); }
    out.push(sharpe(A) - sharpe(Bb));
  }
  out.sort((x, y) => x - y);
  return { months: months.length, point: sharpe(ra) - sharpe(rb), p5: out[Math.floor(0.05 * B)], p50: out[Math.floor(0.5 * B)], p95: out[Math.floor(0.95 * B)], pAbove0: out.filter(x => x > 0).length / B };
}

const res = {};
for (const [name, per] of Object.entries(PERIODS)) {
  res[name] = {};
  for (const k of [1, 1.5, 2]) {
    const r = runPeriod(sigMain, per, k);
    res[name][k] = { w: r4(r.w), switches: r.rule.trades, rule: clean(r.P.rule), hold: clean(r.P.hold), mix: clean(r.P.mix), _eq: k === 1.5 ? r : null };
  }
}
const T = res.test[1.5], A = res.A[1.5], Bp = res.B[1.5];
const boot = bootstrapSharpeDiff(T._eq.rule.eq, T._eq.mix.eq);
const sub = (p, name) => ({ name, cagr: p.rule.cagr, ddRatio: r4(p.rule.maxDD / p.hold.maxDD), sharpe: p.rule.sharpe, mixSharpe: p.mix.sharpe,
  pass: p.rule.cagr > 0 && p.rule.maxDD <= 0.75 * p.hold.maxDD && p.rule.sharpe >= p.mix.sharpe });
const criteria = [
  { id: 1, rule: 'test period CAGR > 0', value: T.rule.cagr, pass: T.rule.cagr > 0 },
  { id: 2, rule: 'test period max drawdown <= 60% of BTC buy-and-hold max drawdown', value: { rule: T.rule.maxDD, hold: T.hold.maxDD, ratio: r4(T.rule.maxDD / T.hold.maxDD) }, pass: T.rule.maxDD <= 0.6 * T.hold.maxDD },
  { id: 3, rule: 'test period MAR above BTC buy-and-hold and above the exposure-matched mix', value: { rule: T.rule.mar, hold: T.hold.mar, mix: T.mix.mar, w: T.w }, pass: T.rule.mar > T.hold.mar && T.rule.mar > T.mix.mar },
  { id: 4, rule: 'sub-periods A and B: CAGR > 0, max drawdown <= 75% of BTC, Sharpe >= exposure-matched mix', value: [sub(A, 'A'), sub(Bp, 'B')], pass: sub(A, 'A').pass && sub(Bp, 'B').pass },
  { id: 5, rule: 'bootstrap Sharpe difference (rule - exposure-matched mix), 5th percentile > 0', value: Object.fromEntries(Object.entries(boot).map(([k, v]) => [k, r4(v)])), pass: boot.p5 > 0 }
];
const verdict = criteria.every(c => c.pass) ? 'VALIDATED_BACKTEST' : 'NOT_VALIDATED';

// ---------- sensitivity (never used for the verdict) ----------
const sensitivity = [];
for (const kind of ['ema', 'sma']) for (const n of [20, 50, 100, 200]) {
  const sig = X.maSignals(d1, kind, n), out = { rule: `${kind.toUpperCase()}${n} full history` };
  for (const pn of ['test', 'A', 'B']) {
    const r = runPeriod(sig, PERIODS[pn], 1.5);
    out[pn] = { cagr: r4(r.P.rule.cagr), maxDD: r4(r.P.rule.maxDD), sharpe: r4(r.P.rule.sharpe), mar: r4(r.P.rule.mar), mixSharpe: r4(r.P.mix.sharpe), mixMar: r4(r.P.mix.mar), w: r4(r.w), switches: r.rule.trades };
  }
  sensitivity.push(out);
}

// ---------- current decision and switch dates ----------
const last = d1.length - 1;
const switches = [];
for (let i = 1; i < d1.length; i++) if (sigMain[i] !== null && sigMain[i - 1] !== null && sigMain[i] !== sigMain[i - 1]) switches.push([new Date(d1[i].t).toISOString().slice(0, 10), sigMain[i] ? 'BULL' : 'BEAR']);
for (const p of Object.values(res)) for (const k of Object.keys(p)) delete p[k]._eq;
const report = {
  protocol: 'research/PROTOCOL_V2_BTC_TREND.md', generatedAt: new Date().toISOString(),
  data: { symbol: 'BTCUSDT', interval: '1d', first: new Date(d1[0].t).toISOString().slice(0, 10), last: new Date(d1[last].t).toISOString().slice(0, 10), bars: d1.length, sha256_12: dataHash },
  costs: { feePerSide: FEE, slippagePerSide: SLIP, verdictAt: 1.5 },
  verdict, criteria, periods: res, sensitivity,
  current: { asOfClose: new Date(d1[last].ct + 1).toISOString().slice(0, 10), signal: sigMain[last] ? 'BULL' : 'BEAR', hold: sigMain[last] ? 'BTC' : 'USDT', close: d1[last].c },
  switches: switches.slice(-20), switchesTotal: switches.length
};
fs.writeFileSync(path.join(ROOT, 'research/trend_validation.json'), JSON.stringify(report, null, 1) + '\n');
console.log(JSON.stringify({ verdict, criteria: criteria.map(c => [c.id, c.pass, c.value]), test: res.test, A: res.A[1.5], B: res.B[1.5], y2026: res.y2026[1.5], current: report.current, sensitivity }, null, 1));
