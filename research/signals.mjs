// M2 stage A: generate CoinScout trade candidates over 2021–2026 for one slAtr value (protocol v1, sections 1, 3, 5).
// Uses the exact engine embedded in index.html. Usage: node research/signals.mjs <slAtr> [cacheDir]
import fs from 'fs';
import path from 'path';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();
const { historySignals } = Engine._internal;

const slAtr = +process.argv[2], CACHE = process.argv[3] || '/tmp/tde';
const END = Date.UTC(2026, 11, 26);
const cfg = { mode: 'top', capital: 100000, fx: 33.9, risk: 0.01, fee: 0.001, minRR: 1.5, minVolTop: 5e6, minVolMeme: 5e6, topN: 30,
  minRvol: 1.5, max7d: 1, maxRsi: 75, slAtr, minTp1R: 0, confirmEntry: true, regime: false, hardWeekly: false, rsFilter: false, beAfterTp1: false };
const obj = a => ({ t: a[0], o: a[1], h: a[2], l: a[3], c: a[4], bv: a[5], ct: a[6], v: a[7], n: a[8], tb: a[9] });

const universe = JSON.parse(fs.readFileSync(path.join(CACHE, 'universe.json')));
const volOf = {};
for (const [m, list] of Object.entries(universe)) for (const { s, v } of list) volOf[s + '@' + m] = v;
const btc = JSON.parse(fs.readFileSync(path.join(CACHE, 'btc_d1.json'))).map(obj);
const memberOf = {};
for (const [m, list] of Object.entries(universe)) for (const { s } of list) (memberOf[s] ||= []).push(+m);
const files = fs.readdirSync(path.join(CACHE, 'bars'));
const out = { slAtr, cfg, off: [], on: [], evals: 0 };
const t0 = Date.now();

// the signal loop itself lives in the engine (Engine._internal.historySignals), shared with the app's Backtest tab
for (const [fi, file] of files.entries()) {
  const raw = JSON.parse(fs.readFileSync(path.join(CACHE, 'bars', file)));
  const months = memberOf[raw.s] || [];
  if (!months.length) continue;
  const B = { w1: raw.w1.map(obj), d1: raw.d1.map(obj), h4: raw.h4.map(obj), h1: raw.h1.map(obj), btc };
  const dead = B.h1.length > 0 && B.h1.at(-1).t < END - 2 * 864e5; // data stops early = delisted
  const mem = months.map(m => [m, volOf[raw.s + '@' + m]]);
  const off = historySignals(raw.s, B, mem, cfg, { end: END, costs: [1, 1.5, 2], dead });
  const on = historySignals(raw.s, B, mem, cfg, { end: END, costs: [1, 1.5, 2], dead, onlyBull: true });
  out.off.push(...off.out); out.on.push(...on.out); out.evals += off.evals;
  if ((fi + 1) % 25 === 0) console.log(`slAtr ${slAtr}: ${fi + 1}/${files.length} symbols, ${out.evals} evals, ${out.off.length} candidates, ${((Date.now() - t0) / 1000).toFixed(0)}s`);
}
fs.writeFileSync(path.join(CACHE, `sig_sl${slAtr}.json`), JSON.stringify(out));
console.log(`done slAtr ${slAtr}: evals ${out.evals}, off ${out.off.length}, on ${out.on.length}, ${((Date.now() - t0) / 1000).toFixed(0)}s`);
