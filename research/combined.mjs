// Protocol v3 section 6.3 (reported only): portfolio of ranks 1-100 combined vs ranks 1-30 alone vs ranks 31-100 alone,
// fixed configuration, 2022-2025, with the shared portfolio rules (Engine._internal.simulatePortfolio).
// Usage: node research/combined.mjs <top30 cache> <rank31-100 cache> <out.json>
import fs from 'fs';
import path from 'path';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();
const [A, B, OUT] = process.argv.slice(2);
const FEE = 0.001, SL = 1.5, REG = 'on';
const T0 = Date.UTC(2022, 0, 1), T1 = Date.UTC(2026, 0, 1);
const FILLED = new Set(['loss', 'tp1-then-sl', 'tp1-then-be', 'win', 'timeout', 'data-end']);
const r4 = x => (x == null || !isFinite(x) ? x : Math.round(x * 1e4) / 1e4);

// same trade records as research/validate.mjs
const trades = dir => JSON.parse(fs.readFileSync(path.join(dir, `sig_sl${SL}.json`)))[REG]
  .filter(c => FILLED.has(c.res.c1.state) && c.t >= T0 && c.t < T1).map(c => ({
    sym: c.sym, t: c.t, regime: c.regime, vol: c.vol, state: c.res.c1.state, fillT: c.res.c1.fillT, endT: c.res.c1.endT,
    fillPx: c.res.c1.fillPx, sl: c.sl, planLoss: 1 - (c.sl / c.entry) * (1 - FEE) ** 2,
    R: { 1: c.res.c1.R, 1.5: c.res['c1.5'].R, 2: c.res.c2.R },
    ret: { 1: c.res.c1.ret, 1.5: c.res['c1.5'].ret, 2: c.res.c2.ret },
    loss: { 1: c.res.c1.lossAct, 1.5: c.res['c1.5'].lossAct, 2: c.res.c2.lossAct }
  }));
const closeOf = {};
for (const dir of [A, B]) {
  const raw = JSON.parse(fs.readFileSync(path.join(dir, 'daily.json')));
  for (const [s, b] of Object.entries(raw.daily || raw)) closeOf[s] ||= new Map(b.map(x => [x[0], x[4]]));
}
const top = trades(A), low = trades(B);
const clash = top.filter(x => low.some(y => y.sym === x.sym && Math.abs(y.t - x.t) < 31 * 864e5)).length;
const run = (tr, k) => { const r = Engine._internal.simulatePortfolio(tr, k, T0, T1, closeOf); return { trades: r.trades, rejects: r.rejects, netReturn: r4(r.netReturn), cagr: r4(r.cagr), maxDrawdown: r4(r.maxDrawdown) }; };
const btc = JSON.parse(fs.readFileSync(path.join(A, 'btc_d1.json'))).filter(x => x[0] >= T0 - 864e5 && x[0] < T1);
let peak = 0, dd = 0;
for (const x of btc) { peak = Math.max(peak, x[4]); dd = Math.max(dd, 1 - x[4] / peak); }
const out = {
  protocol: 'research/PROTOCOL_V3_RANK31_100.md section 6.3 (reported only)', config: `slAtr${SL}_regime-${REG}`, period: '2022-01-01..2025-12-31',
  signals: { ranks1_30: top.length, ranks31_100: low.length, sameSymbolWithin31Days: clash },
  portfolio: Object.fromEntries([1, 1.5].map(k => [k, { ranks1_30: run(top, k), ranks31_100: run(low, k), ranks1_100: run([...top, ...low], k) }])),
  btcHold: { netReturn: r4(btc.at(-1)[4] / btc[0][4] - 1), maxDrawdown: r4(dd) },
  generatedAt: new Date().toISOString()
};
fs.writeFileSync(OUT, JSON.stringify(out, null, 1) + '\n');
console.log(JSON.stringify(out, null, 1));
