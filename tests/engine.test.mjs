// Engine regression tests (G15). Run: node tests/engine.test.mjs [path/to/index.html]
import fs from 'fs';
import assert from 'assert/strict';
const file = process.argv[2] || new URL('../index.html', import.meta.url).pathname;
const html = fs.readFileSync(file, 'utf8');
const Engine = new Function(html.split('/*ENGINE-START*/')[1].split('/*ENGINE-END*/')[0] + '; return Engine;')();
const { finalize, simulate, isLeveraged, isStable, slipTier } = Engine._internal;
let n = 0;
const t = (name, fn) => { fn(); n++; console.log('  ผ่าน', name); };

const cfg = { minRR: 1.5, confirmEntry: true, regime: false, hardWeekly: false, rsFilter: false, fee: 0.001 };
const plan = () => ({ entry: 1, sl: 0.95, tp1: 1.05, tp2: 1.1, rr2: 2, dist: 0.5, riskSize: 50000, verdict: 'go' });
const base = (final, dq = 100) => ({ dq, priority: { final, conflict: 0 }, plan: plan(), regime: 'BULL', wBear: false, rs30: 0.1 });
const liqOk = { fails: [], slipSize: 0.002 };

t('G04 order book ดึงไม่ได้ + คะแนน 45 = UNAVAILABLE ไม่ throw', () => assert.equal(finalize(base(45), null, cfg).status, 'UNAVAILABLE'));
t('G04 order book ดึงไม่ได้ + คะแนน 10 ไม่ถูกทับเป็น NO_SETUP', () => assert.equal(finalize(base(10), null, cfg).status, 'UNAVAILABLE'));
t('G04 ผ่านครบได้ READY', () => assert.equal(finalize(base(80), liqOk, cfg).status, 'READY'));
t('G04 คะแนน 45 ได้ WATCH', () => assert.equal(finalize(base(45), liqOk, cfg).status, 'WATCH'));
t('G04 คะแนน 10 ได้ NO_SETUP', () => assert.equal(finalize(base(10), liqOk, cfg).status, 'NO_SETUP'));
t('G03 เปิดตัวกรอง BTC แล้ว BEAR ลดเป็น WATCH', () => {
  const r = finalize({ ...base(80), regime: 'BEAR' }, liqOk, { ...cfg, regime: true });
  assert.equal(r.status, 'WATCH'); assert.deepEqual(r.statusReasons, ['MARKET_REGIME_BEAR']);
});
t('G05 book ไม่พอขนาดไม้ (slipSize null) = ไม่ให้ตั้งไม้', () => {
  const r = finalize(base(80), { fails: [], slipSize: null }, cfg);
  assert.equal(r.plan.verdict, 'wait'); assert.equal(r.plan.vText, 'ไม้ใหญ่เกินสภาพคล่อง');
});
t('G05 slippage เกิน 1% = ไม่ให้ตั้งไม้', () => assert.equal(finalize(base(80), { fails: [], slipSize: 0.02 }, cfg).plan.verdict, 'wait'));
const tick = new Set(['BTCUP', 'BTCDOWN', 'ETHBULL', 'ETHBEAR', 'BULL', 'BEAR', 'JUP', 'SYRUP', 'J']);
const has = b => tick.has(b);
t('G12 JUP, SYRUP ไม่ใช่ leveraged token', () => { assert.equal(isLeveraged('JUP', has), false); assert.equal(isLeveraged('SYRUP', has), false); });
t('G12 BTCUP, ETHBEAR, BULL เป็น leveraged token', () => ['BTCUP', 'ETHBEAR', 'BULL'].forEach(b => assert.equal(isLeveraged(b, has), true)));
t('G12 stablecoin ถูกตัด เหรียญจริงราคา $1 ไม่ถูกตัด', () => { assert.ok(isStable('USDC', 1) && isStable('RWUSD', 0.999)); assert.ok(!isStable('ARB', 1)); });

// simulate: synthetic 1H bars
const bars = (rows, t0 = 0) => rows.map(([o, h, l, c], i) => ({ t: t0 + i * 36e5, ct: t0 + (i + 1) * 36e5 - 1, o, h, l, c, v: 1e6 }));
const zone = { lo: 0.98, hi: 1.0 }, p = { entry: 1, sl: 0.95, tp1: 1.05, tp2: 1.1 };
const path = bars([[1.01, 1.01, 0.99, 0.995], [0.995, 1.012, 0.995, 1.01], [1.01, 1.06, 1.0, 1.05], [1.05, 1.11, 1.04, 1.1]]);
t('simulate: แตะโซนแล้วแท่งเขียวยืนยัน เข้าที่ราคาปิด ได้ TP1+TP2', () => {
  const r = simulate(p, zone, path, 0, { ...cfg, confirmEntry: true });
  assert.equal(r.state, 'win'); assert.ok(r.R > 1);
});
t('simulate: TP ต้องทะลุเกิน limit ถ้าเปิด tpThrough', () => {
  const flat = bars([[1.01, 1.01, 0.99, 0.995], [0.995, 1.012, 0.995, 1.01], [1.01, 1.05, 1.0, 1.04], ...Array(400).fill([1.04, 1.045, 1.03, 1.04])]);
  // high แตะ 1.05 พอดี: แบบเดิมนับว่าขาย TP1 ได้, แบบ tpThrough ไม่นับ (คิวคำสั่งอาจยังไม่ถึง)
  const a = simulate(p, zone, flat, 0, { ...cfg, tpThrough: false }), b = simulate(p, zone, flat, 0, { ...cfg, tpThrough: true });
  assert.equal(b.state, 'timeout'); assert.ok(a.R > b.R);
});
t('simulate: ต้นทุนสูงขึ้น R ต้องลดลง (costMult)', () => {
  const c = { ...cfg, slipIn: 0.001, slipStop: 0.002, tpThrough: true };
  assert.ok(simulate(p, zone, path, 0, { ...c, costMult: 2 }).R < simulate(p, zone, path, 0, { ...c, costMult: 1 }).R);
});
t('simulate: SL กระโดดข้าม (gap) ขายที่ราคาเปิด ไม่ใช่ราคา SL', () => {
  const gap = bars([[1.01, 1.01, 0.99, 0.995], [0.995, 1.012, 0.995, 1.01], [0.9, 0.91, 0.89, 0.9]]);
  const r = simulate(p, zone, gap, 0, cfg);
  assert.equal(r.state, 'loss'); assert.ok(r.R < -1.5);
});
t('slippage tier ตามวอลุ่ม', () => { assert.deepEqual(slipTier(3e8), [0.0003, 0.0006]); assert.deepEqual(slipTier(3e6), [0.0025, 0.005]); });
// M4 decision gate
{
  const { finalize: fin } = Engine._internal;
  const mk = () => ({ dq: 100, priority: { final: 80, conflict: 0 }, plan: { entry: 1, sl: 0.95, tp1: 1.05, tp2: 1.1, rr2: 2, dist: 0.5, riskSize: 50000, verdict: 'go' }, regime: 'BULL' });
  const c0 = { minRR: 1.5, confirmEntry: true, fee: 0.001 };
  const a = fin(mk(), { fails: [], slipSize: 0.002 }, c0);
  assert.equal(a.status, 'READY'); assert.equal(a.plan.size, 0); assert.equal(a.plan.research, true);
  const b = fin(mk(), { fails: [], slipSize: 0.002 }, { ...c0, tradeAllowed: true });
  assert.equal(b.plan.size, 50000); assert.ok(!b.plan.research);
  n++; console.log('  ผ่าน M4 ไม่ผ่านการพิสูจน์ = READY ไม่มีขนาดไม้, ผ่าน = มีขนาดไม้');
}

// ---------- รอบแก้ A01 A05 A06 A08 A09 A11 ----------
{
  const X = Engine._internal, H = 36e5, DAY = 864e5;
  const root = new URL('..', import.meta.url).pathname;
  // แท่งเทียนสังเคราะห์แบบ random walk (seed คงที่)
  let seed = 7;
  const rnd = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
  function mk(iv, n, t0) { const out = []; let p = 1; for (let i = 0; i < n; i++) { const o = p; p = Math.max(0.01, p * (1 + (rnd() - 0.5) * 0.02)); out.push({ t: t0 + i * iv, ct: t0 + (i + 1) * iv - 1, o, h: Math.max(o, p) * 1.003, l: Math.min(o, p) * 0.997, c: p, bv: 1e6, v: 1e6 * p, n: 500, tb: 5e5 }); } return out; }
  const T0 = Date.UTC(2026, 0, 1);
  const B = { w1: mk(7 * DAY, 160, T0 - 160 * 7 * DAY), d1: mk(DAY, 400, T0 - 300 * DAY), h4: mk(4 * H, 1500, T0 - 1000 * 4 * H), h1: mk(H, 5000, T0 - 3000 * H), btc: mk(DAY, 400, T0 - 300 * DAY) };

  t('A11 snapshot ณ แท่ง 4H ใช้เฉพาะแท่งที่ปิดก่อนเวลานั้น', () => {
    const T = T0 + 400 * 4 * H, D = X.snapshot(B, T);
    assert.ok(D.h1.at(-1).ct < T && D.h4.at(-1).ct < T && D.d1.at(-1).ct < T);
    assert.equal(D.price, D.h1.at(-1).c);
    assert.equal(D.vol, D.h1.slice(-24).reduce((a, x) => a + x.v, 0));
  });
  t('A11 สแกนเวลาไหนก็ได้ในช่วง 4H เดียวกัน ได้ข้อมูลประเมินชุดเดิม', () => {
    const T = T0 + 400 * 4 * H, cut = arr => arr.filter(b => b.ct < T + 3 * H); // มีแท่ง 1H ใหม่ปิดแล้ว 3 แท่งหลัง T
    const later = { w1: cut(B.w1), d1: cut(B.d1), h4: cut(B.h4), h1: cut(B.h1), btc: cut(B.btc) };
    const early = { w1: B.w1.filter(b => b.ct < T), d1: B.d1.filter(b => b.ct < T), h4: B.h4.filter(b => b.ct < T), h1: B.h1.filter(b => b.ct < T), btc: B.btc.filter(b => b.ct < T) };
    assert.equal(JSON.stringify(X.snapshot(later, T)), JSON.stringify(X.snapshot(early, T)));
  });

  t('A06 ความเสี่ยงรวมเกิน 4% = ไม่เปิดไม้', () => {
    const r = X.sizePosition({ eq: 100, cash: 100, open: [{ sym: 'A', N: 20, risk: 3.5 }], sym: 'B', lossFrac: 0.05 });
    assert.equal(r.why, 'PORTFOLIO_RISK_LIMIT');
  });
  t('A06 ต่อเหรียญไม่เกิน 25% และลงรวมไม่เกิน 80%', () => {
    assert.equal(X.sizePosition({ eq: 100, cash: 100, open: [], sym: 'B', lossFrac: 0.02 }).N, 25);
    const r = X.sizePosition({ eq: 100, cash: 100, open: [{ sym: 'A', N: 70, risk: 1 }], sym: 'B', lossFrac: 0.05 });
    assert.ok(Math.abs(r.N - 10) < 1e-9);
  });
  t('A06 เหรียญเดิมซ้ำ และช่วงพัก ไม่เปิดไม้', () => {
    assert.equal(X.sizePosition({ eq: 100, cash: 100, open: [{ sym: 'A', N: 10, risk: 1 }], sym: 'A', lossFrac: 0.05 }).why, 'EXISTING_POSITION');
    assert.equal(X.sizePosition({ eq: 100, cash: 100, open: [], sym: 'A', lossFrac: 0.05, paused: 'DRAWDOWN_PAUSE' }).why, 'DRAWDOWN_PAUSE');
  });
  t('A06 ออร์เดอร์ตั้งเองโดนเพดานเดียวกัน (ไม่มี SL = เสียได้ทั้งก้อน)', () => {
    assert.equal(X.checkManual({ eq: 100, cash: 100, open: [], sym: 'A', N: 5, lossFrac: 1 }), 'PORTFOLIO_RISK_LIMIT');
    assert.equal(X.checkManual({ eq: 100, cash: 100, open: [], sym: 'A', N: 30, lossFrac: 0.05 }), 'POSITION_LIMIT');
    assert.equal(X.checkManual({ eq: 100, cash: 100, open: [{ sym: 'B', N: 70, risk: 1 }], sym: 'A', N: 20, lossFrac: 0.05 }), 'INVESTED_LIMIT');
    assert.equal(X.checkManual({ eq: 100, cash: 100, open: [], sym: 'A', N: 20, lossFrac: 0.05 }), null);
  });
  t('A06 จำลองพอร์ต: สัญญาณพร้อมกัน 6 ไม้ รับได้แค่ 4 ไม้', () => {
    const tr = Array.from({ length: 6 }, (_, i) => ({ sym: 'S' + i, t: T0, fillT: T0 + i * H, endT: T0 + 5 * DAY, fillPx: 1, ret: { 1: -0.05 }, loss: { 1: 0.05 }, R: { 1: -1 } }));
    const r = X.simulatePortfolio(tr, 1, T0, T0 + 30 * DAY, {});
    assert.equal(r.trades, 4); assert.equal(r.rejects.PORTFOLIO_RISK_LIMIT, 2);
    assert.ok(Math.abs(r.netReturn + 0.04) < 1e-9);
  });
  t('A06 พอร์ตลงเกิน 15% พักเปิดไม้ 7 วัน', () => {
    const st = X.newRiskState(100);
    X.endOfDay(st, 84, T0 + DAY);
    assert.equal(X.pauseReason(st, T0 + 3 * DAY), 'DRAWDOWN_PAUSE');
    assert.equal(X.pauseReason(st, T0 + 9 * DAY), null);
  });

  t('A09 ได้ของสูงกว่าแผน 1%: ขนาดไม้คิดใหม่ เสียไม่เกิน 1% ของพอร์ต', () => {
    const plan = { entry: 1, sl: 0.95 }, fee = 0.001, slipStop = 0.005, fillPx = 1.01;
    const lossPlan = 1 - (plan.sl / plan.entry) * (1 - fee) ** 2, lossFill = 1 - (plan.sl * (1 - slipStop) / fillPx) * (1 - fee) ** 2;
    const N = X.sizePosition({ eq: 100000, cash: 100000, open: [], sym: 'A', lossFrac: lossFill, riskPerTrade: 0.01 }).N;
    assert.ok(Math.abs(N * lossFill - 1000) < 1e-6);
    assert.ok((100000 * 0.01 / lossPlan) * lossFill > 1000); // ถ้าคิดจากแผนจะเสียเกิน 1%
  });

  const rows = [[1.01, 1.01, 0.99, 0.995], [0.995, 1.012, 0.995, 1.01], [1.01, 1.06, 1.0, 1.05], [1.05, 1.11, 1.04, 1.1]];
  const bars = rows.map(([o, h, l, c], i) => ({ t: T0 + i * H, ct: T0 + (i + 1) * H - 1, o, h, l, c, v: 1e6 }));
  const rec = { entry: 1, sl: 0.95, tp1: 1.05, tp2: 1.1, zLo: 0.98, zHi: 1.0, fee: 0.001, vol: 3e6, confirm: true, be: false };
  t('A08 Paper ตามแผนใช้ simulate ตัวเดียวกับงานวิจัย (แท่งเดียวกัน = ผลเดียวกัน)', () => {
    const [slipIn, slipStop] = X.slipTier(rec.vol);
    const ref = X.simulate({ entry: 1, sl: 0.95, tp1: 1.05, tp2: 1.1 }, { lo: 0.98, hi: 1.0 }, bars, 0, { fee: 0.001, confirmEntry: true, beAfterTp1: false, slipIn, slipStop, tpThrough: true });
    assert.deepEqual(X.planResult(rec, bars), ref);
  });
  t('A08 ไม้ที่ยังถืออยู่บอกราคาที่ได้ของ (ใช้คิดขนาดไม้ตอนได้ของ)', () => {
    const r = X.planResult(rec, bars.slice(0, 2));
    assert.equal(r.state, 'open'); assert.ok(r.fillPx > 1.01 && r.lossAct > 0);
  });
  t('A08 แตะโซนแล้วไม่มีแท่งยืนยันใน 48 ชม. = หมดอายุ', () => {
    const flat = Array.from({ length: 60 }, (_, i) => ({ t: T0 + i * H, ct: T0 + (i + 1) * H - 1, o: 0.999, h: 1.0, l: 0.99, c: 0.995, v: 1e6 }));
    assert.equal(X.planResult(rec, flat).state, 'expired');
  });

  const tested = JSON.parse(fs.readFileSync(root + 'research/validation.json', 'utf8')).testedConfig;
  const fieldsSrc = html.match(/const fields = (\{[^}]+\});/)[1], flagsSrc = html.match(/const flags = (\{[^}]+\});/)[1];
  const F = new Function('return ' + fieldsSrc)(), G = new Function('return ' + flagsSrc)();
  const uni = html.match(/<select id="sUni"><option value="(\w+)"/)[1];
  const defaults = { mode: 'top', universe: uni, fee: F.sFee / 100, risk: F.sRisk / 100, minRR: F.sRR, minVolTop: F.sVolTop * 1e6, minRvol: F.sRvol, max7d: F.s7d / 100, maxRsi: F.sRsi,
    slAtr: F.sSlAtr, minTp1R: F.sTp1R, confirmEntry: G.oConfirm, regime: G.oRegime, hardWeekly: G.oWeekly, rsFilter: G.oRs, beAfterTp1: G.oBe };
  t('A05 ค่าเริ่มต้นของแอปตรงกับชุดที่ทดสอบใน validation.json', () => assert.deepEqual(X.configMismatch(defaults, tested), []));
  t('A05 เปลี่ยนค่าตั้งให้ต่างจากชุดที่ทดสอบ = ระบุข้อที่ไม่ตรง', () => {
    assert.deepEqual(X.configMismatch({ ...defaults, slAtr: 1 }, tested), ['slAtr']);
    assert.deepEqual(X.configMismatch({ ...defaults, universe: 'live', regime: false }, tested), ['universe', 'regime']);
    assert.deepEqual(X.configMismatch(defaults, null), ['NO_TESTED_CONFIG']);
  });

  t('A01 วนสัญญาณย้อนหลังเฉพาะเดือนที่อยู่ในรายชื่อ ณ เวลานั้น', () => {
    const m = Date.UTC(2026, 0, 1), next = Date.UTC(2026, 1, 1);
    let expect = 0;
    for (let t = m; t < next; t += 4 * H) if (X.snapshot(B, t)) expect++;
    const r = X.historySignals('TESTUSDT', B, [[m, 3e6]], { minRR: 1.5, confirmEntry: true, fee: 0.001, slAtr: 1.5, minVolTop: 5e6, minRvol: 1.5, max7d: 1, maxRsi: 75, minTp1R: 0 });
    assert.equal(r.evals, expect);
    assert.ok(r.out.every(c => c.t >= m && c.t < next));
  });
  t('A01 รายชื่อ stablecoin ในแอปตรงกับ research/data.mjs', () => {
    const src = fs.readFileSync(root + 'research/data.mjs', 'utf8').match(/const STABLE = new Set\((\[[^\]]+\])\)/)[1];
    assert.deepEqual([...X.PIT.stable].sort(), JSON.parse(src.replace(/'/g, '"')).sort());
  });
  t('A01 จัดอันดับ Top 30 ณ ต้นเดือน: ตัดเหรียญอายุไม่ถึง 60 วัน และวอลุ่มเฉลี่ยต่ำกว่า $2M', () => {
    const m = Date.UTC(2026, 5, 1), d = (n, v) => Array.from({ length: n }, (_, i) => ({ t: m - (n - i) * DAY, v }));
    const r = X.rankPit(m, { OLDUSDT: d(90, 5e6), YOUNGUSDT: d(40, 9e6), THINUSDT: d(90, 1.5e6), BIGUSDT: d(90, 8e6) });
    assert.deepEqual(r.map(x => x.s), ['BIGUSDT', 'OLDUSDT']);
  });
}

// ---------- รายชื่อเหรียญ: ทุกเหรียญ / Top N / PIT (ticker ปลอม ไม่ใช้เครือข่าย) ----------
{
  const real = globalThis.fetch, T = Engine.now(), old = T - 15 * 864e5;
  const tk = (s, v, ct = T, px = 1) => ({ symbol: s, quoteVolume: String(v), lastPrice: String(px), closeTime: ct });
  const ticker = [tk('BTCUSDT', 9e8, T, 9e4), tk('PENGUUSDT', 6.9e6), tk('TINYUSDT', 2e4), tk('FTMUSDT', 1.3e6, old), tk('PNUTUSDT', 6.2e6, old),
    tk('USDCUSDT', 5e8), tk('SOXLBUSDT', 4e8), tk('BTCUPUSDT', 1e6), tk('BTCDOWNUSDT', 1e6), tk('DEADUSDT', 0)];
  globalThis.fetch = async () => ({ ok: true, status: 200, json: async () => ticker, headers: { get: () => null } });
  try {
    const all = (await Engine.universe({ mode: 'top', universe: 'all', topN: 1 })).syms;
    const live = (await Engine.universe({ mode: 'top', universe: 'live', topN: 2 })).syms;
    const pit = (await Engine.universe({ mode: 'top', universe: 'pit', pitSyms: ['BTCUSDT', 'FTMUSDT', 'SOXLBUSDT'] })).syms;
    t('รายชื่อทุกเหรียญ: ไม่ตัดด้วยวอลุ่มหรือ topN แต่ยังตัด stablecoin, leveraged token, หุ้นโทเคน และคู่ที่ถูกถอด', () => assert.deepEqual(all, ['BTCUSDT', 'PENGUUSDT', 'TINYUSDT']));
    t('รายชื่อ Top N: คู่ที่ถูกถอดแต่วอลุ่มค้าง (PNUT, FTM) ไม่ถูกนับ', () => assert.deepEqual(live, ['BTCUSDT', 'PENGUUSDT']));
    t('รายชื่อ PIT: สมาชิกที่ถูกถอดระหว่างเดือนหรือเป็นหุ้นโทเคนถูกข้าม', () => assert.deepEqual(pit, ['BTCUSDT']));
  } finally { globalThis.fetch = real; }
}

// ---------- ถ้าซื้อที่ราคาปัจจุบัน (atPrice) ----------
{
  // การ์ด NEAR 2026-12-30 19:00: โซน 2.167–2.317, SL 2.0913, TP1 2.4551, TP2 2.8813, ราคาตอนนี้ 2.46, วอลุ่ม $61.2M
  const k = 0.999 ** 2, plan = { entry: 2.317, sl: 2.0913, tp1: 2.4551, tp2: 2.8813, loss: 1 - (2.0913 / 2.317) * k };
  const near = (a, b, tol = 1e-4) => assert.ok(Math.abs(a - b) < tol, `${a} vs ${b}`);
  t('atPrice NEAR ที่ 2.46: เลย TP1 แล้ว, SL สุทธิ −15.31%, TP2 สุทธิ +16.82%, R:R 1.10, เสี่ยง 1.54 เท่าของแผน', () => {
    const n = Engine.atPrice(plan, 2.46, 61.2e6, 0.001, 0.01);
    assert.equal(n.w1p, null); assert.equal(n.rr1, null);
    near(n.fill, 2.46 * 1.0006); near(n.loss, 0.15310); near(n.w2p, 0.16822); near(n.rr2, 1.0987); near(n.riskX, 1.5432); near(n.maxPos, 0.06532);
  });
  t('atPrice ราคาในโซน: ยังเหลือ TP1, ความเสี่ยงน้อยกว่าที่ราคาสูง', () => {
    const a = Engine.atPrice(plan, 2.25, 61.2e6, 0.001), b = Engine.atPrice(plan, 2.40, 61.2e6, 0.001);
    assert.ok(a.w1p > 0 && a.rr1 > 0); assert.ok(a.loss < b.loss); assert.ok(a.rr2 > b.rr2);
  });
  t('atPrice ต่ำกว่า SL = ใช้ไม่ได้ · เลย TP2 = ไม่เหลือกำไร · ไม่มีแผน = null', () => {
    assert.deepEqual(Engine.atPrice(plan, 2.05, 61.2e6, 0.001), { px: 2.05, belowSl: true });
    const n = Engine.atPrice(plan, 2.9, 61.2e6, 0.001); assert.equal(n.w2p, null); assert.equal(n.w1p, null);
    assert.equal(Engine.atPrice(null, 2.4, 1e8, 0.001), null); assert.equal(Engine.atPrice(plan, NaN, 1e8, 0.001), null);
  });
  t('atPrice เหรียญวอลุ่มน้อยเสีย slippage มากกว่า', () => assert.ok(Engine.atPrice(plan, 2.46, 3e6, 0.001).loss > Engine.atPrice(plan, 2.46, 3e8, 0.001).loss));
}

// ---------- หุ้น/ETF โทเคน (bStocks) ไม่ใช่คริปโต ----------
{
  const X = Engine._internal, DAY = 864e5, root = new URL('..', import.meta.url).pathname;
  const all = ['SPOT', 'TRD_GRP_015', 'TRD_GRP_172', 'TRD_GRP_174', 'TRD_GRP_188'], stock = ['SPOT', 'TRD_GRP_005', 'TRD_GRP_259'];
  const sym = (b, ps, q = 'USDT') => ({ baseAsset: b, quoteAsset: q, permissionSets: [ps] });
  t('bStocks กฎ exchangeInfo: ชื่อลงท้าย B และไม่มีกลุ่ม 172/174/188 = หุ้นโทเคน', () => assert.deepEqual(
    X.tokenizedFromInfo([sym('SOXLB', stock), sym('NVDAB', stock), sym('BNB', all), sym('ARB', all), sym('SHIB', all), sym('ONT', stock), sym('XB', stock, 'BTC'), sym('EMPTYB', [])]),
    ['SOXLB', 'NVDAB']));
  t('bStocks รายชื่อในเครื่องมีตัวที่เคยติด Top 30 และไม่มีคริปโตชื่อลงท้าย B', () => {
    for (const b of ['SOXLB', 'SOXSB', 'NVDAB', 'SNDKB', 'SPCXB', 'MUB', 'CRCLB', 'MSTRB', 'CYPHB']) assert.ok(Engine.isTokenized(b), b);
    for (const b of ['BNB', 'ARB', 'SHIB', 'CKB', 'TRB', 'DGB', 'BB', 'YB', 'BTC', 'PEPE']) assert.ok(!Engine.isTokenized(b), b);
  });
  t('bStocks จัดอันดับ Top 30 ไม่นับหุ้นโทเคนแม้วอลุ่มสูงสุด', () => {
    const m = Date.UTC(2026, 11, 1), d = v => Array.from({ length: 90 }, (_, i) => ({ t: m - (90 - i) * DAY, v }));
    assert.deepEqual(X.rankPit(m, { NVDABUSDT: d(9e8), SOXLBUSDT: d(5e8), NEARUSDT: d(4e7), BNBUSDT: d(3e8) }).map(x => x.s), ['BNBUSDT', 'NEARUSDT']);
  });
  t('bStocks รายชื่อที่โหลดเพิ่มรับเฉพาะชื่อลงท้าย B', () => {
    Engine.addTokenized(['NEWSTOCKB', 'PEPE', 'bad b', 42]);
    assert.ok(Engine.isTokenized('NEWSTOCKB')); assert.ok(!Engine.isTokenized('PEPE'));
  });
  for (const f of ['research/universe.json', 'forward/universe.json', 'research/rank31_100/universe.json']) {
    if (!fs.existsSync(root + f)) continue;
    t(`bStocks ไม่มีหุ้นโทเคนใน ${f}`, () => {
      const u = JSON.parse(fs.readFileSync(root + f, 'utf8'));
      const bad = Object.values(u).flat().map(x => x.s).filter(s => Engine.isTokenized(s.replace(/USDT$/, '')));
      assert.deepEqual([...new Set(bad)], []);
    });
  }
}

// ---------- protocol v2: BTC/USDT ตามเทรนด์ ----------
{
  const X = Engine._internal, DAY = 864e5, T0 = Date.UTC(2026, 0, 1);
  let sd = 11; const rnd = () => { sd = (sd * 16807) % 2147483647; return sd / 2147483647; };
  const days = (n, f) => Array.from({ length: n }, (_, i) => { const c = f(i); return { t: T0 + i * DAY, ct: T0 + (i + 1) * DAY - 1, o: c, h: c, l: c, c, v: 1 }; });
  let px = 100; const walk = days(300, () => (px *= 1 + (rnd() - 0.48) * 0.06));
  t('v2 สัญญาณหลัก = regime ของ evaluate() (EMA50 จากราคาปิด 120 วันล่าสุด)', () => {
    const sig = X.regimeSignals(walk);
    assert.equal(sig[58], null);
    for (const i of [59, 119, 200, 299]) { const w = walk.slice(Math.max(0, i - 119), i + 1).map(x => x.c); assert.equal(sig[i], w.at(-1) > X.ema(w, 50)); }
  });
  t('v2 สัญญาณของวันนี้มีผลตั้งแต่ราคาเปิดวันพรุ่งนี้ (ไม่แอบดูอนาคต)', () => {
    const b = [{ t: T0, o: 100, c: 100 }, { t: T0 + DAY, o: 110, c: 120 }, { t: T0 + 2 * DAY, o: 120, c: 90 }];
    const f = 0.001, sl = 0.0003;
    const r = X.allocBacktest(b, [true, false, false], { start: T0 + DAY, end: T0 + 3 * DAY, fee: f, slip: sl });
    const units = (1 - f) / (110 * (1 + sl));
    assert.ok(Math.abs(r.eq[0][1] - units * 120) < 1e-12);
    assert.ok(Math.abs(r.eq[1][1] - units * 120 * (1 - sl) * (1 - f)) < 1e-12); // ขายที่ราคาเปิด 120 ไม่ใช่ราคาปิด 90
    assert.equal(r.trades, 2);
  });
  t('v2 ซื้อแล้วขายราคาเดิม เสียต้นทุนไปกลับครบทั้งค่าธรรมเนียมและ slippage', () => {
    const flat = days(5, () => 100), f = 0.0015, sl = 0.00045;
    const r = X.allocBacktest(flat, [true, false, false, false, false], { start: T0 + DAY, end: T0 + 5 * DAY, fee: f, slip: sl });
    assert.ok(Math.abs(r.eq.at(-1)[1] - (1 - f) ** 2 * (1 - sl) / (1 + sl)) < 1e-12);
  });
  t('v2 สัดส่วนคงที่ปรับทุกต้นเดือน คิดต้นทุนเฉพาะส่วนที่ซื้อขาย', () => {
    const flat = days(40, () => 100), f = 0.001, sl = 0.0003;
    const r = X.mixBacktest(flat, 0.5, { start: T0, end: T0 + 40 * DAY, fee: f, slip: sl });
    const afterBuy = 0.5 + 0.5 * (1 - f) / (1 + sl);
    assert.ok(Math.abs(r.eq[0][1] - afterBuy) < 1e-12);
    assert.equal(r.trades, 2); // ม.ค. ซื้อ 50%, ก.พ. ปรับกลับเล็กน้อย
  });
  t('v2 สถิติ: ลงหนักสุดวัดจากจุดสูงสุด และ CAGR ต่อปี', () => {
    const eq = [[T0, 1.2], [T0 + DAY, 0.6], [T0 + 2 * DAY, 0.9]];
    const p = X.perfStats(eq);
    assert.ok(Math.abs(p.maxDD - 0.5) < 1e-12); assert.ok(Math.abs(p.totalReturn + 0.1) < 1e-12);
  });
}
{
  // ต้องตัดสินก่อนเรียกเครือข่าย: ใน CI ไม่มีเน็ตก็ต้องได้ข้อความนี้
  const err = await Engine.one('soxlb', {}).then(() => null, e => e);
  assert.equal(err && err.code, 'NOT_CRYPTO'); assert.match(err.message, /ไม่ใช่คริปโต/); n++; console.log('  ผ่าน bStocks พิมพ์ SOXLB ในช่องวิเคราะห์ = แจ้งว่าไม่ใช่คริปโต ไม่ดึงข้อมูล');
}
console.log(`\nเทสต์ผ่าน ${n} ข้อ`);
