// M2 stage A: generate CoinScout trade candidates over 2021–2026 for one slAtr value (protocol v1, sections 1, 3, 5).
// Uses the exact engine embedded in index.html. Usage: node research/signals.mjs <slAtr> [cacheDir]
import fs from 'fs';
import path from 'path';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();
const { evaluate, finalize, simulate, upto, IV, ASSUMED_LIQ } = Engine._internal;

const slAtr = +process.argv[2], CACHE = process.argv[3] || '/tmp/tde';
const END = Date.UTC(2026, 11, 26);
const cfg = { mode: 'top', capital: 100000, fx: 33.9, risk: 0.01, fee: 0.001, minRR: 1.5, minVolTop: 5e6, minVolMeme: 5e6, topN: 30,
  minRvol: 1.5, max7d: 1, maxRsi: 75, slAtr, minTp1R: 0, confirmEntry: true, regime: false, hardWeekly: false, rsFilter: false, beAfterTp1: false };
const tier = v => (v >= 2e8 ? [0.0003, 0.0006] : v >= 5e7 ? [0.0006, 0.0012] : v >= 1e7 ? [0.0012, 0.0024] : [0.0025, 0.005]);
const obj = a => ({ t: a[0], o: a[1], h: a[2], l: a[3], c: a[4], bv: a[5], ct: a[6], v: a[7], n: a[8], tb: a[9] });

const universe = JSON.parse(fs.readFileSync(path.join(CACHE, 'universe.json')));
const volOf = {};
for (const [m, list] of Object.entries(universe)) for (const { s, v } of list) volOf[s + '@' + m] = v;
const btc = JSON.parse(fs.readFileSync(path.join(CACHE, 'btc_d1.json'))).map(obj);
const memberOf = {};
for (const [m, list] of Object.entries(universe)) for (const { s } of list) (memberOf[s] ||= []).push(+m);
const files = fs.readdirSync(path.join(CACHE, 'bars'));
const out = { slAtr, off: [], on: [], evals: 0 };
const t0 = Date.now();

for (const [fi, file] of files.entries()) {
  const raw = JSON.parse(fs.readFileSync(path.join(CACHE, 'bars', file)));
  raw.members = memberOf[raw.s] || [];
  if (!raw.members.length) continue;
  const w1 = raw.w1.map(obj), d1 = raw.d1.map(obj), h4 = raw.h4.map(obj), h1 = raw.h1.map(obj);
  const dead = h1.length > 0 && h1.at(-1).t < END - 2 * 864e5; // data stops early = delisted
  let prev = {}, busyOff = 0, busyOn = 0, lastM = null;
  for (const m of raw.members.sort((a, b) => a - b)) {
    const mEnd = Math.min(END, Date.UTC(new Date(m).getUTCFullYear(), new Date(m).getUTCMonth() + 1, 1));
    if (lastM !== null && m - lastM > 32 * 864e5) prev = {};
    lastM = m;
    const [slipIn, slipStop] = tier(volOf[raw.s + '@' + m]);
    for (let t = Math.ceil(m / IV['4h']) * IV['4h']; t < mEnd; t += IV['4h']) {
      const H1 = upto(h1, t, 200);
      if (H1.length < 120) continue;
      const D = { w1: upto(w1, t, 150), d1: upto(d1, t, 200), h4: upto(h4, t, 200), h1: H1, btc: upto(btc, t, 120) };
      const last24 = H1.slice(-24);
      D.price = H1.at(-1).c; D.vol = last24.reduce((a, x) => a + x.v, 0); D.hi24 = Math.max(...last24.map(x => x.h));
      let x = evaluate(raw.s, D, cfg, prev, t);
      out.evals++;
      prev = { cand: !!x.candidate };
      if (x.status) continue;
      x = finalize(x, ASSUMED_LIQ, cfg);
      if (x.status !== 'READY' || !x.plan.entry || x.plan.verdict === 'skip') continue;
      const wantOff = t >= busyOff, wantOn = t >= busyOn && x.regime === 'BULL';
      if (!wantOff && !wantOn) continue;
      const from = h1.findIndex(b => b.t >= t);
      if (from < 0) continue;
      const res = {};
      for (const k of [1, 1.5, 2]) res['c' + k] = simulate(x.plan, x.zone, h1, from, { ...cfg, slipIn, slipStop, tpThrough: true, costMult: k, forceCloseAtEnd: dead });
      const c = { sym: raw.s, t, month: m, vol: volOf[raw.s + '@' + m], regime: x.regime, priority: x.priority.final,
        entry: x.plan.entry, sl: x.plan.sl, tp1: x.plan.tp1, tp2: x.plan.tp2, res };
      const endT = res.c1.endT === Infinity ? END : res.c1.endT;
      if (wantOff) { out.off.push(c); busyOff = endT; }
      if (wantOn) { out.on.push(c); busyOn = endT; }
    }
  }
  if ((fi + 1) % 25 === 0) console.log(`slAtr ${slAtr}: ${fi + 1}/${files.length} symbols, ${out.evals} evals, ${out.off.length} candidates, ${((Date.now() - t0) / 1000).toFixed(0)}s`);
}
fs.writeFileSync(path.join(CACHE, `sig_sl${slAtr}.json`), JSON.stringify(out));
console.log(`done slAtr ${slAtr}: evals ${out.evals}, off ${out.off.length}, on ${out.on.length}, ${((Date.now() - t0) / 1000).toFixed(0)}s`);
