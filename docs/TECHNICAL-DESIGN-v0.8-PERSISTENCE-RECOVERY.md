# manutSosi V2 — Technical Design v0.8 / Room Persistence + Recovery

Status: **IMPLEMENTATION CANDIDATE — GITHUB CI + REAL PHONE RESTART/RECOVERY GATES PENDING**

Baseline: v0.7 HF1 phone UI shell with Step 4 public Binance transport already proven on a real Android phone. v0.8 branches from that candidate and does not modify Market/Portfolio decision semantics.

## 1. Scope and authority

v0.8 introduces `:data:local` using Room 2.8.4 over SQLite with KSP. The module owns only local durable storage, checkpoints, bounded diagnostic retention, and persisted transport/recovery evidence. It does **not** own READY/WATCH/NO_SETUP/BLOCKED, scoring, structure, TP feasibility, risk permission, order execution, or alert decisions.

## 2. First schema

Room database `manutsosi-v2.db` starts at schema version 1 and exports its schema through the Room Gradle plugin. This is the first Room schema; no prior Room schema exists to migrate. Destructive migration fallback is prohibited. The first future version bump must ship an explicit migration plus a version-to-version migration test before release.

Tables:
- `closed_candles`: exact-string OHLCV + trade fields keyed by `(symbol,timeframe,open_time_ms)` for idempotency;
- `candle_checkpoints`: latest closed open-time per symbol/timeframe;
- `transport_smoke_evidence`: one latest historical public-transport diagnostic snapshot;
- `recovery_journal`: latest bounded recovery diagnostic result.

## 3. Fail-closed recovery

The v0.8 recovery diagnostic is deliberately not a background Market Engine. It validates the durable recovery mechanism on BTCUSDT 15m/1h only:
- compute the last expected closed interval from Binance server time;
- bootstrap 64 closed bars when no checkpoint exists;
- otherwise start exactly one interval after the last persisted closed candle;
- page REST recovery with at most 1000 bars/page and at most 8 pages/run;
- if a checkpoint is misaligned, the window exceeds the bound, a page is empty/non-advancing, network fails, or any candle gap remains, recovery ends `DEGRADED`;
- only zero unresolved gaps through the expected last closed interval can end `ACTIVE`;
- checkpoint advancement is commit-after-verification only. A partial/failed recovery rolls back newly fetched rows so a later run cannot skip over an unresolved historical gap.

Persisted candles retain Binance decimal fields as strings. The diagnostic retention ceiling is 2048 bars per symbol/timeframe. This is an infrastructure bound only, not a Market Engine indicator/calibration window.

## 4. Persisted evidence is never current authority

A transport smoke result may be stored and shown after process restart, but the UI must label it historical/stored. `StoredEvidencePolicy` always refuses to present persisted smoke evidence as current market health. A stored PASS can never create or restore READY.

## 5. UI

SYSTEM gains a Room/Recovery panel showing database/schema state, historical smoke evidence, BTC persisted candle counts, recovery state, unresolved gap count, and persistence error. `RUN PERSISTENCE RECOVERY SMOKE` is manual and diagnostic only.

## 6. Build gates

CI must pass:
1. all existing architecture/authority/public-transport/UI gates;
2. `check-persistence-boundary.py`;
3. all ACTIVE v0.8 tests including DB-001..010;
4. `:data:local:test` and app assembly;
5. Room schema-v1 artifact upload;
6. real-phone smoke: first recovery ACTIVE/gaps=0, second recovery remains ACTIVE/idempotent, close/reopen app restores stored evidence/candle counts but does not label stored evidence current.

v0.8 is not FINAL/FROZEN until those gates pass.
