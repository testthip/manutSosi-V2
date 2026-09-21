# manutSosi V2 Native Android — v0.8 Persistence + Recovery Candidate

Native Kotlin / Jetpack Compose Android line. PAPER ONLY. Public Binance market data only. No API key, live orders, Futures, leverage, or central server.

## Proven baseline carried forward
- v0.5 independent external re-audit: CRITICAL 0 / MAJOR 0.
- v0.6 GitHub Android build + real-phone Binance REST/WebSocket smoke PASS.
- v0.7 HF1 monochrome brand/UI shell + normal-color market chart phone visual smoke PASS.

## v0.8 adds
- `:data:local` with Room 2.8.4 + SQLite + KSP.
- Initial schema v1 with exact-string closed candles, checkpoints, stored transport evidence, and recovery journal.
- Bounded, idempotent manual BTCUSDT 15m/1h recovery diagnostic.
- Commit-after-verification checkpoint semantics; failed partial recovery rolls back new rows.
- Persisted smoke evidence is historical only (`STORED / NOT CURRENT`) and cannot restore READY/current health.
- No destructive migration fallback. Future schema bumps require explicit migrations and migration tests.

## Current authority boundaries
Market Engine remains NOT PORTED and remains the only future authority for READY/WATCH/NO_SETUP/BLOCKED. Portfolio Engine remains NOT PORTED. Discovery/Chart/UI/persistence do not author canonical decisions.

## Required promotion gates
1. All GitHub Actions gates/tests green.
2. `:app:assembleDebug` green.
3. Room schema-v1 artifact generated.
4. Real-phone v0.8 acceptance in `docs/PHONE-ACCEPTANCE-v0.8.md` passes.

Do not call this FINAL/FROZEN before those gates pass.

## v0.8 HF1 build note
GitHub Actions exposed one missing Gradle module edge in v0.8: `:app` uses recovery contracts directly but did not declare `:core:contracts`. HF1 adds that direct dependency only (plus build identity bump). See `V0.8-HF1.md`.

## v0.9 P1 — Market parity port begins
The v0.9 P1 branch adds the canonical Market DecisionSnapshot contract and golden-parity projection only. It does not yet port or claim parity for RC1 decision logic. UI fixtures remain non-authoritative until later parity gates pass.

## v0.9 P2A — Market technical parity core

P2A adds an evidence-backed internal Kotlin port of reviewed RC1 technical semantics (swings, structure, BOS/CHoCH skeleton, breakout/fakeout, resistance states and +3/+4 ATR-capacity feasibility). It does not yet claim full canonical Market Engine parity and does not replace DISCOVER fixtures.


## v0.9 P2B — fail-closed Market promotion gates

P2B adds runtime/recovery/freshness/tradability, context-dependency and oracle-parity gates between the P2A technical core and future canonical Market authoring. It intentionally does not invent missing RC1 scoring. Canonical snapshot authoring remains blocked until exact frozen RC1 oracle parity is VERIFIED.


## v0.9 P2C — frozen oracle verification scaffold

P2C phase 0 adds immutable RC1 archive/source hashes, SHA-256 verification and exact GoldenDecision parity verification. Oracle parity remains UNVERIFIED until recovered frozen source identity and a non-empty exact golden-vector set both pass. No RC1 scoring thresholds are invented in this phase.


## v0.9 P2D — independent audit hardening

P2D closes confirmed audit gaps that do not depend on the missing frozen RC1 oracle: CI now enforces persistence/UI gates and compiles/tests Market-adjacent modules, v0.9 acceptance coverage rejects trivial name-only tests, and P2A technical evidence accepts closed bars only with adversarial exact-boundary coverage. Android artifacts now identify the v0.9 development line. RC1 semantic parity remains UNVERIFIED and canonical Market output remains blocked.


## v0.9 P2E — frozen oracle intake gate

P2E adds an offline verifier for recovered RC1 FINAL/FROZEN material. It can verify the exact frozen ZIP or the four exact decision-source files and fails closed on hash/path ambiguity. CI runs only a synthetic verifier self-test; the repository still does not contain or fabricate the missing RC1 oracle. Semantic parity remains UNVERIFIED and canonical Market output remains blocked.


## v0.9 P2F — canonical contract containment

P2F freezes the remaining legacy `MarketDecision` operational consumers to the known Alert/Portfolio compatibility paths and expands authority gates to cover `CanonicalDecisionSnapshot` plus both Market author seams. It does not migrate downstream consumers before exact RC1 parity; it only prevents duplicated Market authority from spreading further.


## v0.10 P3A — supporting engines foundation

P3A extends the same manutSosi V2 project with four non-authoritative intelligence modules: `:engine:fundamental`, `:engine:valuation`, `:engine:sentiment`, and `:engine:research`. These modules produce evidence/reports only and are prevented by CI from owning Market setup states or trading actions. The Core Decision Path remains Discovery → Market → Portfolio → Execution → Alert.


## v0.10 P3B — Discovery upgrade

P3B upgrades `:engine:discovery` with event lifecycle (ENTERED/STILL_ACTIVE/LEFT), typed chart-pattern candidates, multi-timeframe alignment evidence, and a What Changed delta engine. Discovery remains non-authoritative: it finds/ranks candidates but cannot create Market setup state or trading actions.
