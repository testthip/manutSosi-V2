// Forward test logger, run by .github/workflows/forward.yml shortly after every 4H close.
// Evaluates the tested configuration (research/validation.json testedConfig) on the point-in-time Top 30 at each
// closed 4H bar, records READY signals, updates their outcomes with closed 1H bars, and writes a summary.
// Nothing here places orders. Usage: node forward/run.mjs   (FORWARD_DIR overrides the output folder)
import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import { H4, DAY, MONTH, FILLED, isFinal, boundariesToProcess, stepSymbol, outcomeOf, summarize } from './lib.mjs';

const ROOT = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
const OUT = process.env.FORWARD_DIR || path.join(ROOT, 'forward');
const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
const engineSrc = html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0];
const Engine = new Function(engineSrc + '; return Engine;')();
const X = Engine._internal;
const engine = crypto.createHash('sha256').update(engineSrc).digest('hex').slice(0, 12);
const V = JSON.parse(fs.readFileSync(path.join(ROOT, 'research/validation.json'), 'utf8'));
const TC = V.testedConfig;
if (!TC) throw new Error('research/validation.json has no testedConfig');
const cfg = { capital: 100000, fx: 33.9, minVolMeme: 5e6, topN: 30, ...TC, tradeAllowed: false };
const researchUni = JSON.parse(fs.readFileSync(path.join(ROOT, 'research/universe.json'), 'utf8'));

fs.mkdirSync(OUT, { recursive: true });
const read = (f, d) => { try { return JSON.parse(fs.readFileSync(path.join(OUT, f), 'utf8')); } catch (e) { return d; } };
const write = (f, v) => fs.writeFileSync(path.join(OUT, f), JSON.stringify(v, null, 1) + '\n');
const state = read('state.json', {});
const signals = read('signals.json', []);
const runs = read('runs.json', []);
const fwdUni = read('universe.json', {});
const iso = t => new Date(t).toISOString().slice(0, 16) + 'Z';

await Engine.syncTime();
const nowT = Engine.now();
const latest = Math.floor(nowT / H4) * H4; // every bar that closes before this boundary is final
const todo = boundariesToProcess(state.lastT, latest);
const errors = [], fresh = [], closedNow = [];

// 0) tokenized stocks/ETFs (Binance bStocks) are excluded from every universe. The engine carries a snapshot; new listings
// are found from exchangeInfo once a day and kept in tokenized.json, which the app also loads (18 MB is too heavy for a phone).
const tok = read('tokenized.json', { bases: [] });
Engine.addTokenized(tok.bases);
if (!tok.checkedAt || nowT - Date.parse(tok.checkedAt) > 20 * 36e5) {
  try {
    const info = await Engine.get('/api/v3/exchangeInfo?permissions=SPOT');
    const found = X.tokenizedFromInfo(info.symbols);
    const listed = new Set(info.symbols.filter(s => s.quoteAsset === 'USDT').map(s => s.baseAsset));
    const ruleMissed = [...X.TOKENIZED].filter(b => listed.has(b) && !found.includes(b)); // rule drifted if this fills up
    Engine.addTokenized(found);
    const bases = [...new Set([...tok.bases, ...found])].sort();
    write('tokenized.json', { checkedAt: iso(nowT), rule: 'USDT pair, base ends in B, no permission set has TRD_GRP_172/174/188', count: bases.length, bases, ruleMissed });
    if (ruleMissed.length) errors.push(`tokenized rule missed ${ruleMissed.length} known bStocks: ${ruleMissed.slice(0, 10).join(',')}`);
  } catch (e) { errors.push(`exchangeInfo: ${e.message || e}`); }
}
const counts = Object.fromEntries(todo.map(T => [T, { evaluated: 0, READY: 0, WATCH: 0, NO_SETUP: 0, UNAVAILABLE: 0, busy: 0, regime: null }]));

// point-in-time Top 30: research file, then this folder; a new month is ranked once with the same rules and kept
const crypto_ = list => list.filter(x => !Engine.isTokenized(x.s.replace(/USDT$/, '')));
async function uniFor(m) {
  if (researchUni[m]) return crypto_(researchUni[m]);
  if (fwdUni[m]) return crypto_(fwdUni[m]);
  const list = await Engine.pitUniverse(m);
  if (list.length < 10) throw new Error(`ranking for ${iso(m)} returned only ${list.length} symbols`);
  fwdUni[m] = list;
  write('universe.json', fwdUni);
  return list;
}

// 1) evaluate every closed 4H boundary not yet processed
if (todo.length) {
  const uni = {};
  for (const T of todo) for (const m of [MONTH(T), MONTH(T - H4)]) if (!(m in uni)) uni[m] = m === MONTH(T) ? await uniFor(m) : (researchUni[m] || fwdUni[m] ? crypto_(researchUni[m] || fwdUni[m]) : null);
  const syms = [...new Set(todo.flatMap(T => uni[MONTH(T)].map(x => x.s)))];
  const btc = await Engine.klines('BTCUSDT', '1d', 150);
  for (const sym of syms) {
    try {
      const [w1, d1, h4, h1] = await Promise.all([Engine.klines(sym, '1w', 160), Engine.klines(sym, '1d', 220), Engine.klines(sym, '4h', 240), Engine.klines(sym, '1h', 500)]);
      const B = { w1, d1, h4, h1, btc };
      for (const T of todo) {
        const r = stepSymbol(X, cfg, sym, B, T, uni, signals, { meta: { cfgId: TC.id, engine, recordedAt: nowT } });
        if (!r) continue;
        const c = counts[T];
        c.evaluated++; c[r.status] = (c[r.status] || 0) + 1;
        if (r.busy) c.busy++;
        if (r.regime && !c.regime) c.regime = r.regime;
        if (r.rec) fresh.push(r.rec);
      }
    } catch (e) { errors.push(`${sym}: ${e.message || e}`); }
  }
  state.lastT = latest;
}

// 2) update outcomes of unresolved signals with the closed 1H bars since the signal
for (const s of signals) {
  if (isFinal(s.outcome) || fresh.includes(s)) continue;
  try {
    const h1 = await Engine.klines(s.sym, '1h', 1000, s.t);
    const dead = h1.length > 0 && h1.at(-1).t < nowT - 2 * DAY; // data stopped: delisted, sell at last close like research
    const before = s.outcome?.state;
    s.outcome = outcomeOf(X, cfg, s, h1, dead);
    if (isFinal(s.outcome) && before !== s.outcome.state) closedNow.push(s);
  } catch (e) { errors.push(`${s.id}: ${e.message || e}`); }
}
for (const s of fresh) if (isFinal(s.outcome)) closedNow.push(s);

// 3) write results
signals.sort((a, b) => a.t - b.t || a.sym.localeCompare(b.sym));
write('signals.json', signals);
runs.push({ at: iso(nowT), engine, cfgId: TC.id, boundaries: todo.map(T => ({ t: iso(T), ...counts[T] })), newSignals: fresh.map(s => s.id), closed: closedNow.map(s => s.id), errors: errors.slice(0, 20) });
write('runs.json', runs.slice(-3000));
write('state.json', state);
const summary = { updatedAt: iso(nowT), engine, ...summarize(signals, V, nowT, TC.id) };
write('summary.json', summary);
console.log(`boundaries ${todo.map(iso).join(', ') || '-'} | new READY ${fresh.length} | closed ${closedNow.length} | signals ${signals.length} | status ${summary.status} | errors ${errors.length}`);
if (errors.length) console.log(errors.slice(0, 10).join('\n'));

// 4) optional push notification (set repository secret NTFY_TOPIC to your ntfy.sh topic)
const topic = process.env.NTFY_TOPIC;
if (topic && (fresh.length || closedNow.length)) {
  const f = x => (x >= 1 ? x.toFixed(4) : x.toPrecision(4));
  const lines = [
    ...fresh.map(s => `${s.sym.replace('USDT', '')} READY · โซน ${f(s.zLo)}–${f(s.zHi)} · SL ${f(s.sl)} · TP1 ${f(s.tp1)} · TP2 ${f(s.tp2)}`),
    ...closedNow.map(s => `${s.sym.replace('USDT', '')} ปิด: ${s.outcome.state}${s.outcome.c1.R != null ? ` ${s.outcome.c1.R >= 0 ? '+' : ''}${s.outcome.c1.R.toFixed(2)}R` : ''}`)
  ];
  try {
    await fetch('https://ntfy.sh/' + encodeURIComponent(topic), { method: 'POST', body: lines.join('\n') + '\nสัญญาณวิจัย ระบบยังไม่ผ่านการพิสูจน์ ไม่ใช่คำแนะนำ', headers: { Title: 'CoinScout forward test' } });
  } catch (e) { console.log('ntfy failed: ' + (e.message || e)); }
}
if (todo.length && errors.length > 15) process.exitCode = 1; // most symbols failed: show the run as failed
