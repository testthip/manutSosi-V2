// M2 stage B + M3: portfolio simulation, walk-forward selection, bootstrap CI, benchmarks, verdict.
// Implements research/RESEARCH_PROTOCOL.md v1 + amendment v1.1. Usage: node research/validate.mjs [cacheDir] [out.json]
import fs from 'fs';
import path from 'path';

const CACHE = process.argv[2] || '/tmp/tde';
const OUT = process.argv[3] || path.join(path.dirname(new URL(import.meta.url).pathname), 'validation.json');
const DAY = 864e5, FEE = 0.001;
const T = (y, m) => Date.UTC(y, m, 1);
const OOS0 = T(2022, 0), OOS1 = T(2026, 0), END = Date.UTC(2026, 11, 26);
const FOLDS = [];
for (let y = 2022; y <= 2025; y++) for (const h of [0, 6]) FOLDS.push({ id: `${y}H${h ? 2 : 1}`, start: T(y, h), end: T(y + (h ? 1 : 0), h ? 0 : 6) });
const COST = { 1: 'c1', 1.5: 'c1.5', 2: 'c2' };
const FILLED = new Set(['loss', 'tp1-then-sl', 'tp1-then-be', 'win', 'timeout', 'data-end']);

// ---------- load ----------
const CFGS = [];
for (const sl of [0.75, 1, 1.5]) {
  const d = JSON.parse(fs.readFileSync(path.join(CACHE, `sig_sl${sl}.json`)));
  for (const reg of ['off', 'on']) {
    const trades = d[reg].filter(c => FILLED.has(c.res.c1.state)).map(c => ({
      sym: c.sym, t: c.t, regime: c.regime, vol: c.vol, state: c.res.c1.state, fillT: c.res.c1.fillT, endT: c.res.c1.endT,
      fillPx: c.res.c1.fillPx, sl: c.sl, planLoss: 1 - (c.sl / c.entry) * (1 - FEE) ** 2,
      R: { 1: c.res.c1.R, 1.5: c.res['c1.5'].R, 2: c.res.c2.R },
      ret: { 1: c.res.c1.ret, 1.5: c.res['c1.5'].ret, 2: c.res.c2.ret },
      loss: { 1: c.res.c1.lossAct, 1.5: c.res['c1.5'].lossAct, 2: c.res.c2.lossAct }
    }));
    CFGS.push({ id: `slAtr${sl}_regime-${reg}`, slAtr: sl, regime: reg, candidates: d[reg].length,
      notFilled: d[reg].length - trades.length, trades });
  }
}
const dailyRaw = JSON.parse(fs.readFileSync(path.join(CACHE, 'daily.json')));
const daily = dailyRaw.daily || dailyRaw;
const closeOf = {}; // sym -> Map(dayOpen -> close)
for (const [s, b] of Object.entries(daily)) closeOf[s] = new Map(b.map(x => [x[0], x[4]]));
const btc = JSON.parse(fs.readFileSync(path.join(CACHE, 'btc_d1.json')));
const universe = JSON.parse(fs.readFileSync(path.join(CACHE, 'universe.json')));

// ---------- statistics ----------
const mean = a => (a.length ? a.reduce((s, x) => s + x, 0) / a.length : null);
const q = (a, p) => { if (!a.length) return null; const s = [...a].sort((x, y) => x - y); return s[Math.min(s.length - 1, Math.floor(p * s.length))]; };
const r4 = x => (x == null || !isFinite(x) ? x : Math.round(x * 1e4) / 1e4);
function stats(tr, k = 1) {
  const R = tr.map(x => x.R[k]);
  const w = R.filter(x => x > 0), l = R.filter(x => x < 0);
  return { n: R.length, meanR: r4(mean(R)), winRate: r4(R.length ? w.length / R.length : null),
    pf: r4(l.length ? w.reduce((a, b) => a + b, 0) / -l.reduce((a, b) => a + b, 0) : null),
    avgWinR: r4(mean(w)), avgLossR: r4(mean(l)) };
}
function rng(seed) { return () => { seed |= 0; seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
function bootstrap(tr, k, B = 10000, seed = 20261226) {
  const by = new Map();
  for (const x of tr) { const m = new Date(x.t).toISOString().slice(0, 7); if (!by.has(m)) by.set(m, []); by.get(m).push(x.R[k]); }
  const blocks = [...by.values()], M = blocks.length, rnd = rng(seed), out = [];
  if (!M) return null;
  for (let b = 0; b < B; b++) {
    let s = 0, n = 0;
    for (let i = 0; i < M; i++) { const blk = blocks[Math.floor(rnd() * M)]; for (const r of blk) { s += r; n++; } }
    if (n) out.push(s / n);
  }
  out.sort((a, b) => a - b);
  return { months: M, lo95: r4(out[Math.floor(0.025 * out.length)]), hi95: r4(out[Math.floor(0.975 * out.length)]) };
}

// ---------- portfolio (amendment v1.1, section 9.2) ----------
function portfolio(tr, k, T0, T1) {
  const ts = tr.filter(x => x.t >= T0 && x.t < T1).sort((a, b) => a.fillT - b.fillT);
  let cash = 1, open = [], peak = 1, truePeak = 1, maxDD = 0, pauseUntil = 0, resetPeak = false, dayStartEq = 1, realizedToday = 0, ei = 0;
  const rejects = {}, curve = [], taken = [];
  const eqNow = () => cash + open.reduce((s, p) => s + p.qty * p.mark, 0);
  const lastExit = ts.length ? Math.max(...ts.map(x => x.endT)) : T1;
  for (let D = Math.floor(T0 / DAY) * DAY; D <= Math.max(T1, lastExit) + DAY; D += DAY) {
    for (;;) {
      const nE = ei < ts.length && ts[ei].fillT < D + DAY ? ts[ei].fillT : Infinity;
      let nX = Infinity, xi = -1;
      open.forEach((p, i) => { if (p.endT < D + DAY && p.endT < nX) { nX = p.endT; xi = i; } });
      if (nE === Infinity && nX === Infinity) break;
      if (nX <= nE) {
        const p = open.splice(xi, 1)[0];
        cash += p.N * (1 + p.ret); realizedToday += p.N * p.ret;
        taken.push({ sym: p.sym, t: p.t, N: r4(p.N), pnl: r4(p.N * p.ret), R: r4(p.R) });
        continue;
      }
      const x = ts[ei++], eq = eqNow(), lossK = x.loss[k];
      let why = null;
      if (x.fillT < pauseUntil) why = 'DRAWDOWN_PAUSE';
      else if (realizedToday <= -0.03 * dayStartEq) why = 'DAILY_LOSS_PAUSE';
      else if (open.some(p => p.sym === x.sym)) why = 'EXISTING_POSITION';
      else if (open.reduce((s, p) => s + p.N * p.loss, 0) + 0.01 * eq > 0.04 * eq + 1e-12) why = 'PORTFOLIO_RISK_LIMIT';
      let N = 0;
      if (!why) {
        const used = open.reduce((s, p) => s + p.N, 0);
        N = Math.min(0.01 * eq / lossK, 0.25 * eq, 0.8 * eq - used, cash);
        if (N < 0.002 * eq) why = 'CAPITAL_FLOOR';
      }
      if (why) { rejects[why] = (rejects[why] || 0) + 1; continue; }
      cash -= N;
      open.push({ sym: x.sym, t: x.t, N, qty: N / x.fillPx, mark: x.fillPx, ret: x.ret[k], loss: lossK, R: x.R[k], endT: x.endT });
    }
    // mark to market on the daily close of day D
    for (const p of open) { const c = closeOf[p.sym]?.get(D); if (c) p.mark = c; }
    const eq = eqNow();
    // peak: for the 15% pause rule (restarts after a pause); truePeak: for the reported max drawdown (never restarts)
    if (resetPeak && D + DAY >= pauseUntil) { peak = eq; resetPeak = false; }
    peak = Math.max(peak, eq); truePeak = Math.max(truePeak, eq);
    const dd = 1 - eq / peak;
    maxDD = Math.max(maxDD, 1 - eq / truePeak);
    if (dd >= 0.15 && D + DAY >= pauseUntil) { pauseUntil = D + DAY + 7 * DAY; resetPeak = true; }
    dayStartEq = eq; realizedToday = 0;
    if (new Date(D).getUTCDay() === 0) curve.push([D, r4(eq)]);
  }
  const final = cash + open.reduce((s, p) => s + p.N, 0);
  const years = (T1 - T0) / (365.25 * DAY);
  return { trades: taken.length, rejects, netReturn: r4(final - 1), cagr: r4(final > 0 ? final ** (1 / years) - 1 : -1),
    maxDrawdown: r4(maxDD), weeklyEquity: curve };
}

// ---------- benchmarks ----------
function btcHold(T0, T1) {
  const b = btc.filter(x => x[0] >= T0 - DAY && x[0] < T1);
  let peak = 0, dd = 0;
  for (const x of b) { peak = Math.max(peak, x[4]); dd = Math.max(dd, 1 - x[4] / peak); }
  return { netReturn: r4(b.at(-1)[4] / b[0][4] - 1), maxDrawdown: r4(dd) };
}
function ewHold(T0, T1) {
  let eq = 1, peak = 1, dd = 0;
  const monthly = [];
  for (const m of Object.keys(universe).map(Number).sort((a, b) => a - b)) {
    if (m < T0 || m >= T1) continue;
    const d = new Date(m), next = Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 1);
    const rs = universe[m].map(({ s }) => {
      const b = daily[s] || [];
      const first = b.filter(x => x[0] < m).at(-1), last = b.filter(x => x[0] < next).at(-1);
      return first && last ? last[4] / first[4] - 1 : null;
    }).filter(x => x !== null);
    const r = mean(rs) * (1 - FEE) ** 2; // rebalance cost once a month
    eq *= 1 + r; peak = Math.max(peak, eq); dd = Math.max(dd, 1 - eq / peak);
    monthly.push([m, r4(r)]);
  }
  return { netReturn: r4(eq - 1), maxDrawdownMonthly: r4(dd) };
}

// ---------- walk-forward ----------
const trainScore = (c, S) => { const tr = c.trades.filter(x => x.endT < S); return tr.length >= 30 ? mean(tr.map(x => x.R[1.5])) : -Infinity; };
function select(S) {
  let best = null, bestS = -Infinity;
  const scores = {};
  for (const c of CFGS) { const s = trainScore(c, S); scores[c.id] = isFinite(s) ? r4(s) : null; if (s > bestS) { bestS = s; best = c; } }
  return { chosen: best && isFinite(bestS) ? best.id : null, trainMeanR15: scores };
}
const folds = FOLDS.map(f => {
  const sel = select(f.start);
  const c = CFGS.find(x => x.id === sel.chosen);
  const tr = c ? c.trades.filter(x => x.t >= f.start && x.t < f.end) : [];
  return { ...f, startISO: new Date(f.start).toISOString().slice(0, 10), endISO: new Date(f.end).toISOString().slice(0, 10), ...sel,
    trades: tr, stats1: stats(tr, 1), stats15: stats(tr, 1.5) };
});
const oos = folds.flatMap(f => f.trades);

// ---------- breakdowns ----------
const group = (tr, key) => { const g = {}; for (const x of tr) (g[key(x)] ||= []).push(x); return Object.fromEntries(Object.entries(g).map(([k, v]) => [k, stats(v, 1)])); };
function concentration(tr) {
  const by = {}; for (const x of tr) by[x.sym] = (by[x.sym] || 0) + x.R[1];
  const tot = Object.values(by).reduce((a, b) => a + b, 0);
  const top = Object.entries(by).sort((a, b) => b[1] - a[1]).slice(0, 5);
  return { totalR: r4(tot), top5: top.map(([s, r]) => [s, r4(r)]), top5Sum: r4(top.reduce((a, b) => a + b[1], 0)),
    totalWithoutTop5: r4(tot - top.reduce((a, b) => a + b[1], 0)), symbols: Object.keys(by).length };
}
const riskAtFill = tr => { const r = tr.map(x => x.loss[1] / x.planLoss); return { median: r4(q(r, 0.5)), p90: r4(q(r, 0.9)), max: r4(Math.max(...r)) }; };

// ---------- criteria ----------
const s1 = stats(oos, 1), s15 = stats(oos, 1.5), s2 = stats(oos, 2);
const ci15 = bootstrap(oos, 1.5), ci1 = bootstrap(oos, 1);
const pf1 = portfolio(oos, 1, OOS0, OOS1), pf15 = portfolio(oos, 1.5, OOS0, OOS1), pf2 = portfolio(oos, 2, OOS0, OOS1);
const foldsPos = folds.filter(f => f.stats1.n > 0 && f.stats1.meanR > 0).length;
const byRegime = group(oos, x => x.regime || 'UNKNOWN');
const regimeChecks = Object.entries(byRegime).filter(([, v]) => v.n >= 30).map(([k, v]) => ({ regime: k, n: v.n, meanR1: v.meanR, pass: v.meanR > 0 }));
const criteria = [
  { id: 1, rule: 'mean net R @1.5x costs > 0 and 95% CI lower bound > 0', value: { meanR: s15.meanR, ci: ci15 }, pass: s15.meanR > 0 && ci15 && ci15.lo95 > 0 },
  { id: 2, rule: '>= 200 OOS trades', value: s1.n, pass: s1.n >= 200 },
  { id: 3, rule: 'mean net R @1x > 0 in >= 5 of 8 folds', value: `${foldsPos}/8`, pass: foldsPos >= 5 },
  { id: 4, rule: 'portfolio @1x: net return > 0 and max drawdown <= 25%', value: { netReturn: pf1.netReturn, maxDrawdown: pf1.maxDrawdown }, pass: pf1.netReturn > 0 && pf1.maxDrawdown <= 0.25 },
  { id: 5, rule: 'profit factor @1.5x >= 1.1 (amendment v1.1)', value: s15.pf, pass: s15.pf >= 1.1 },
  { id: 6, rule: 'mean net R @1x > 0 in each BTC regime with >= 30 OOS trades (amendment v1.1)', value: regimeChecks, pass: regimeChecks.length > 0 && regimeChecks.every(x => x.pass) }
];
const verdict = criteria.every(c => c.pass) ? 'VALIDATED_BACKTEST' : 'NOT_VALIDATED';

// ---------- 2026 (contaminated, report only) ----------
const sel26 = select(OOS1);
const c26 = CFGS.find(x => x.id === sel26.chosen);
const tr26 = c26 ? c26.trades.filter(x => x.t >= OOS1) : [];

// ---------- every configuration, every fold, every cost ----------
const configs = CFGS.map(c => {
  const inOos = c.trades.filter(x => x.t >= OOS0 && x.t < OOS1);
  return { id: c.id, slAtr: c.slAtr, regime: c.regime, candidates: c.candidates, notFilled: c.notFilled,
    all2021_2025: { 1: stats(c.trades.filter(x => x.t < OOS1), 1), 1.5: stats(c.trades.filter(x => x.t < OOS1), 1.5), 2: stats(c.trades.filter(x => x.t < OOS1), 2) },
    folds: Object.fromEntries(FOLDS.map(f => [f.id, stats(c.trades.filter(x => x.t >= f.start && x.t < f.end), 1)])),
    year2021: stats(c.trades.filter(x => x.t < OOS0), 1), year2026: stats(c.trades.filter(x => x.t >= OOS1), 1),
    portfolio2022_2025_1x: (({ weeklyEquity, ...rest }) => rest)(portfolio(inOos, 1, OOS0, OOS1)) };
});

const report = {
  protocol: 'research/RESEARCH_PROTOCOL.md v1 + amendment v1.1',
  generatedAt: new Date().toISOString(),
  data: { from: '2021-01-01', to: new Date(END).toISOString().slice(0, 10), universe: 'monthly point-in-time top 30 incl. delisted',
    universeSymbols: new Set(Object.values(universe).flatMap(l => l.map(x => x.s))).size },
  verdict,
  decision: verdict === 'VALIDATED_BACKTEST' ? 'TRADE_ALLOWED_UNCONFIRMED' : 'NO_TRADE_HOLD_USDT',
  criteria,
  oos: { period: '2022-01-01..2025-12-31', stats: { 1: s1, 1.5: s15, 2: s2 }, bootstrap: { 1: ci1, 1.5: ci15 },
    foldsPositive: foldsPos, portfolio: { 1: pf1, 1.5: (({ weeklyEquity, ...r }) => r)(pf15), 2: (({ weeklyEquity, ...r }) => r)(pf2) },
    byRegime, byExit: group(oos, x => x.state), byYear: group(oos, x => new Date(x.t).getUTCFullYear()),
    concentration: concentration(oos), riskAtFillVsPlan: riskAtFill(oos) },
  benchmarks: { period: '2022-01-01..2025-12-31', btcHold: btcHold(OOS0, OOS1), equalWeightUniverse: ewHold(OOS0, OOS1), usdt: { netReturn: 0, maxDrawdown: 0 } },
  walkForward: folds.map(({ trades, ...f }) => f),
  contaminated2026: { note: 'reported only, not part of the verdict', chosen: sel26.chosen, stats: { 1: stats(tr26, 1), 1.5: stats(tr26, 1.5) },
    portfolio: (({ weeklyEquity, ...r }) => r)(portfolio(tr26, 1, OOS1, END)), btcHold: btcHold(OOS1, END) },
  configs,
  oosTrades: oos.map(x => [x.sym, new Date(x.t).toISOString().slice(0, 13), x.state, x.regime, r4(x.R[1]), r4(x.R[1.5]), r4(x.R[2])])
};
fs.writeFileSync(OUT, JSON.stringify(report));
// CSV for independent cross-check with coinscout_audit.py (entry = fill incl. slippage, exit = VWAP of all exits incl. slippage, before fees)
const iso = t => new Date(t).toISOString().replace('.000Z', '+00:00');
fs.writeFileSync(OUT.replace(/validation\.json$/, 'oos_trades.csv'), 'symbol,entry_time,exit_time,entry,exit,stop\n' +
  oos.map(x => [x.sym, iso(x.fillT), iso(x.endT + 1), x.fillPx, x.fillPx * (1 + x.ret[1]) / (1 - FEE) ** 2, x.sl].join(',')).join('\n') + '\n');
console.log(JSON.stringify({ verdict, criteria: criteria.map(c => [c.id, c.pass, c.value]), oos: { s1, s15, s2, ci15 }, pf1: (({ weeklyEquity, ...r }) => r)(pf1),
  bench: report.benchmarks, wf: report.walkForward.map(f => [f.id, f.chosen, f.stats1.n, f.stats1.meanR]),
  regime: byRegime, exit: report.oos.byExit, year: report.oos.byYear, conc: report.oos.concentration, risk: report.oos.riskAtFillVsPlan,
  c2026: report.contaminated2026, configs: configs.map(c => [c.id, c.all2021_2025[1].n, c.all2021_2025[1].meanR, c.all2021_2025[1.5].meanR, c.portfolio2022_2025_1x.netReturn, c.portfolio2022_2025_1x.maxDrawdown]) }, null, 1));
