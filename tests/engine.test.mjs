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
console.log(`\nเทสต์ผ่าน ${n} ข้อ`);
