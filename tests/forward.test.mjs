// Forward test core tests. Run: node tests/forward.test.mjs
import assert from 'assert/strict';
import { boundariesToProcess, busyUntil, summarize, H4, DAY } from '../forward/lib.mjs';
let n = 0;
const t = (name, fn) => { fn(); n++; console.log('  ผ่าน', name); };
const T0 = Date.UTC(2027, 0, 1);

t('รันครั้งแรกประเมินแค่แท่ง 4H ล่าสุด ไม่ย้อนอดีต', () => assert.deepEqual(boundariesToProcess(undefined, T0), [T0]));
t('cron มาช้าหรือข้ามรอบ: ตามเก็บแท่งที่ขาดครบ', () => assert.deepEqual(boundariesToProcess(T0, T0 + 3 * H4), [T0 + H4, T0 + 2 * H4, T0 + 3 * H4]));
t('ประเมินแล้วไม่ประเมินซ้ำ', () => assert.deepEqual(boundariesToProcess(T0, T0), []));
t('ขาดนานเกินไป ตามเก็บไม่เกินเพดาน', () => assert.equal(boundariesToProcess(T0, T0 + 100 * H4, 24).length, 24));

const sig = (sym, t, outcome) => ({ sym, t, outcome });
t('ไม้ก่อนหน้ายังไม่จบ = เหรียญนั้นยังไม่รับสัญญาณใหม่', () => {
  assert.equal(busyUntil([sig('A', T0, { state: 'pending' })], 'A'), Infinity);
  assert.equal(busyUntil([sig('A', T0, { state: 'open' })], 'A'), Infinity);
});
t('ไม้ก่อนหน้าจบแล้ว = รับสัญญาณใหม่ได้หลังเวลาจบ', () => {
  assert.equal(busyUntil([sig('A', T0, { state: 'loss', endT: T0 + DAY })], 'A'), T0 + DAY);
  assert.equal(busyUntil([sig('A', T0, { state: 'expired', endT: T0 + 2 * DAY })], 'A'), T0 + 2 * DAY);
  assert.equal(busyUntil([sig('B', T0, { state: 'open' })], 'A'), -Infinity);
});

const V = { verdict: 'NOT_VALIDATED', oos: { stats: { 1: { meanR: -0.08 } }, bootstrap: { 1: { lo95: -0.19, hi95: 0.02 } } } };
const closed = (i, R) => ({ sym: 'S' + i, t: T0 + i * DAY * 2, cfgId: 'X', outcome: { state: R > 0 ? 'win' : 'loss', c1: { R }, 'c1.5': { R: R - 0.02 } } });
t('ไม้ไม่ถึง 30 หรือไม่ถึง 8 สัปดาห์ = ยังเก็บข้อมูล', () => {
  const s = summarize(Array.from({ length: 10 }, (_, i) => closed(i, -0.1)), V, T0 + 100 * DAY, 'X');
  assert.equal(s.status, 'COLLECTING'); assert.equal(s.closed, 10); assert.equal(s.liveEligible, false);
});
t('ครบเกณฑ์แล้ว: ผลจริงแย่กว่าช่วงที่วิจัยคาด', () => {
  const s = summarize(Array.from({ length: 40 }, (_, i) => closed(i, -0.5)), V, T0 + 100 * DAY, 'X');
  assert.equal(s.status, 'WORSE_THAN_RESEARCH');
});
t('ผลอยู่ในช่วงวิจัย แต่ผลวิจัยยังไม่ผ่าน = ยังใช้เงินจริงไม่ได้', () => {
  const s = summarize(Array.from({ length: 40 }, (_, i) => closed(i, i % 2 ? 0.5 : -0.6)), V, T0 + 100 * DAY, 'X');
  assert.equal(s.status, 'CONSISTENT_WITH_RESEARCH'); assert.equal(s.liveEligible, false);
});
t('นับเฉพาะไม้จากชุดค่าตั้งที่ทดสอบ', () => {
  const s = summarize([closed(1, 1), { ...closed(2, 1), cfgId: 'OTHER' }], V, T0 + 10 * DAY, 'X');
  assert.equal(s.signals, 1);
});
console.log(`\nเทสต์ forward ผ่าน ${n} ข้อ`);
