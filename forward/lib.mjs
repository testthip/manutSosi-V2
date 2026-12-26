// Forward test core (protocol v1 section 7): pure functions shared by forward/run.mjs, the replay check and the tests.
// Uses the engine embedded in index.html, so live forward signals follow exactly the research rules.

export const H4 = 4 * 36e5;
export const DAY = 864e5;
export const MONTH = t => { const d = new Date(t); return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), 1); };
export const FILLED = ['loss', 'tp1-then-sl', 'tp1-then-be', 'win', 'timeout', 'data-end'];
const FINAL = new Set([...FILLED, 'expired', 'cancelled']);
export const isFinal = o => !!o && FINAL.has(o.state);

// 4H boundaries still to evaluate. First run starts at the latest closed bar (no backfill into the past);
// later runs catch up on missed boundaries (GitHub cron can be late or skip), at most `cap` of them.
export function boundariesToProcess(lastT, latest, cap = 24) {
  if (lastT == null) return [latest];
  const out = [];
  for (let t = lastT + H4; t <= latest; t += H4) out.push(t);
  return out.slice(-cap);
}

// Research does not take a new signal on a symbol while its previous trade is unresolved (busy until its end).
export function busyUntil(signals, sym) {
  let last = null;
  for (const s of signals) if (s.sym === sym && (!last || s.t > last.t)) last = s;
  if (!last) return -Infinity;
  if (!isFinal(last.outcome)) return Infinity;
  return last.outcome.endT ?? -Infinity;
}

// Outcome at 1x, 1.5x and 2x costs, exactly as research/signals.mjs computes it (slippage tier from the month's volume).
export function outcomeOf(X, cfg, rec, h1, dead = false) {
  const from = X.lowerBound(h1, 't', rec.t);
  const [slipIn, slipStop] = X.slipTier(rec.vol);
  const o = {};
  for (const k of [1, 1.5, 2]) {
    o['c' + k] = X.simulate({ entry: rec.entry, sl: rec.sl, tp1: rec.tp1, tp2: rec.tp2 }, { lo: rec.zLo, hi: rec.zHi }, h1, from,
      { ...cfg, slipIn, slipStop, tpThrough: true, costMult: k, forceCloseAtEnd: dead });
  }
  return { state: o.c1.state, endT: o.c1.endT, ...o };
}

// One symbol at one closed 4H boundary T. uni = { monthStart: [{ s, v }] } (point-in-time Top 30).
// Lifecycle: research resets its memory when a symbol (re)enters the list after a gap; same rule here.
export function stepSymbol(X, cfg, sym, B, T, uni, signals, opts = {}) {
  const m = MONTH(T), mem = (uni[m] || []).find(x => x.s === sym);
  if (!mem) return null;
  const D = X.snapshot(B, T);
  if (!D) return null;
  const pm = MONTH(T - H4), reset = pm !== m && !(uni[pm] || []).some(x => x.s === sym);
  const Dp = reset ? null : X.snapshot(B, T - H4);
  const prev = Dp ? { cand: !!X.evaluate(sym, Dp, cfg, {}, T - H4).candidate } : {};
  let x = X.evaluate(sym, D, cfg, prev, T);
  if (x.status) return { status: x.status };
  x = X.finalize(x, X.ASSUMED_LIQ, cfg);
  if (x.status !== 'READY' || !x.plan.entry || x.plan.verdict === 'skip') return { status: x.status, regime: x.regime };
  if (T < busyUntil(signals, sym)) return { status: 'READY', regime: x.regime, busy: true };
  const rec = { id: `${sym}-${T}`, sym, t: T, month: m, vol: mem.v, regime: x.regime, priority: x.priority.final,
    entry: x.plan.entry, sl: x.plan.sl, tp1: x.plan.tp1, tp2: x.plan.tp2, zLo: x.zone.lo, zHi: x.zone.hi, ...(opts.meta || {}) };
  rec.outcome = outcomeOf(X, cfg, rec, B.h1, !!opts.dead);
  signals.push(rec);
  return { status: 'READY', regime: x.regime, rec };
}

const mean = a => (a.length ? a.reduce((s, x) => s + x, 0) / a.length : null);
// Forward result vs the research expectation (walk-forward OOS mean R at 1x costs and its 95% CI).
export function summarize(signals, V, nowT, cfgId) {
  const mine = signals.filter(s => s.cfgId === cfgId);
  const closed = mine.filter(s => FILLED.includes(s.outcome?.state));
  const R1 = closed.map(s => s.outcome.c1.R), R15 = closed.map(s => s.outcome['c1.5'].R);
  const byState = {};
  for (const s of mine) byState[s.outcome?.state || 'pending'] = (byState[s.outcome?.state || 'pending'] || 0) + 1;
  const first = mine.length ? Math.min(...mine.map(s => s.t)) : null;
  const weeks = first ? (nowT - first) / (7 * DAY) : 0;
  const ref = V?.oos?.stats?.[1], ci = V?.oos?.bootstrap?.[1];
  const m1 = mean(R1);
  let status = 'COLLECTING';
  if (closed.length >= 30 && weeks >= 8 && ci) status = m1 < ci.lo95 ? 'WORSE_THAN_RESEARCH' : m1 > ci.hi95 ? 'BETTER_THAN_RESEARCH' : 'CONSISTENT_WITH_RESEARCH';
  return {
    cfgId, startedAt: first, weeks: +weeks.toFixed(2), signals: mine.length, closed: closed.length, byState,
    meanR1: m1, meanR15: mean(R15), winRate: closed.length ? R1.filter(r => r > 0).length / closed.length : null,
    research: { verdict: V?.verdict, meanR1: ref?.meanR ?? null, ci95: ci ? [ci.lo95, ci.hi95] : null },
    status, liveEligible: V?.verdict === 'VALIDATED_BACKTEST' && status === 'CONSISTENT_WITH_RESEARCH',
    rule: 'LIVE_ELIGIBLE needs a VALIDATED_BACKTEST verdict plus >= 30 closed forward trades over >= 8 weeks with mean R (1x) inside the research 95% CI'
  };
}
