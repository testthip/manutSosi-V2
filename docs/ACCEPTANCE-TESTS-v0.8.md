# manutSosi V2 — Acceptance Tests v0.6 (Step 4 Binance Public Transport)

`ACTIVE` means CI must find a matching executable Kotlin `@Test`. `DEFERRED_PRE_PORT` remains explicitly unclaimed.

## Architecture — ACTIVE
- V2-ARCH-001 ACTIVE — Discovery vocabulary contains no READY.
- V2-ARCH-002 ACTIVE — Canonical `MarketDecision` constructor is internal to `:engine:market`.
- V2-ARCH-003 ACTIVE — App/UI consumes MarketDecision; it does not construct canonical decisions.
- V2-ARCH-004 ACTIVE — Portfolio consumes MarketDecision and cannot construct it.
- V2-ARCH-005 ACTIVE — Alert consumes MarketDecision and cannot construct it.
- V2-ARCH-006 ACTIVE — Source boundary scanner rejects `MarketDecision(` outside `:engine:market`.
- V2-ARCH-007 ACTIVE — No authenticated Binance trading implementation exists.
- V2-ARCH-008 ACTIVE — Research remains absent from production state path.
- V2-ARCH-009 ACTIVE — Non-Market production code cannot use reflection-capable construction paths to author canonical `MarketDecision`.
- V2-ARCH-010 ACTIVE — `RecoveryAlertState` construction is orchestrator-controlled, closing v0.5 audit F-002.

## Budget — ACTIVE
- BUD-001 ACTIVE
- BUD-002 ACTIVE
- BUD-003 ACTIVE
- BUD-004 ACTIVE
- BUD-005 ACTIVE
- BUD-006 ACTIVE
- BUD-007 ACTIVE
- BUD-008 ACTIVE
- BUD-009 ACTIVE
- BUD-010 ACTIVE

## Retention/versioning — ACTIVE
- RET-001 ACTIVE
- RET-002 ACTIVE
- RET-003 ACTIVE
- RET-004 ACTIVE
- RET-005 ACTIVE
- RET-006 ACTIVE
- RET-007 ACTIVE
- RET-008 ACTIVE
- RET-009 ACTIVE
- RET-010 ACTIVE
- RET-011 ACTIVE

## Recovery — ACTIVE
- REC-001 ACTIVE
- REC-002 ACTIVE
- REC-003 ACTIVE
- REC-004 ACTIVE
- REC-005 ACTIVE
- REC-006 ACTIVE
- REC-007 ACTIVE
- REC-008 ACTIVE
- REC-009 ACTIVE
- REC-010 ACTIVE
- REC-011 ACTIVE
- REC-012 ACTIVE
- REC-013 ACTIVE
- REC-014 ACTIVE

## Binance public transport — ACTIVE
- NET-001 ACTIVE — Only Binance market-data-only REST/WS hosts are configured.
- NET-002 ACTIVE — Public transport contract exposes no authenticated order/user-data path.
- NET-003 ACTIVE — `exchangeInfo` dynamically derives `TRADING + SpotAllowed + USDT` symbols; no symbol-count constant.
- NET-004 ACTIVE — `exchangeInfo` rate-limit metadata is parsed rather than hardcoded.
- NET-005 ACTIVE — REST kline parser preserves exact price/volume strings and trade count.
- NET-006 ACTIVE — REST closed-candle classification is based on server time, not list position.
- NET-007 ACTIVE — Malformed/misaligned REST klines fail closed.
- NET-008 ACTIVE — Step 4 maps only canonical 15m and 1h intervals.
- NET-009 ACTIVE — WS stream names are lowercase, deduplicated, and include both canonical timeframes.
- NET-010 ACTIVE — WS planner partitions work into bounded stream batches and never exceeds Binance's per-connection maximum.
- NET-011 ACTIVE — Combined-stream URLs stay on the market-data-only WS host.
- NET-012 ACTIVE — A live/unclosed WS kline cannot enter the canonical closed-candle path.
- NET-013 ACTIVE — A WS kline may enter the closed-candle path only when Binance marks it closed.
- NET-014 ACTIVE — Combined WS kline payloads are normalized deterministically.
- NET-015 ACTIVE — `serverShutdown` is an explicit reconnect signal.
- NET-016 ACTIVE — HTTP 429 `Retry-After` is converted to bounded backoff milliseconds.
- NET-017 ACTIVE — HTTP 418 is treated as rate-limited/backoff, never retried immediately.
- NET-018 ACTIVE — Non-rate-limit HTTP failures do not fabricate `Retry-After`/success.
- NET-019 ACTIVE — WS reconnect delay grows exponentially with bounded jitter and cap.
- NET-020 ACTIVE — Stale WS generations cannot mutate a newer/stopped connection state.
- NET-021 ACTIVE — Duplicate failure callbacks for one generation cannot create a second backoff transition.

## Market semantic parity — DEFERRED_PRE_PORT
- V2-MKT-001 DEFERRED_PRE_PORT — closed candle production evaluation.
- V2-MKT-002 DEFERRED_PRE_PORT — live candle cannot alone create READY.
- V2-MKT-003 DEFERRED_PRE_PORT — canonical deterministic output.
- V2-MKT-004 DEFERRED_PRE_PORT — snapshot engine/config identity.
- V2-MKT-005 DEFERRED_PRE_PORT — reason codes.
- V2-MKT-006 DEFERRED_PRE_PORT — +3 target separation.
- V2-MKT-007 DEFERRED_PRE_PORT — +4 target separation.
- V2-MKT-008 DEFERRED_PRE_PORT — resistance UNKNOWN semantics.
- V2-MKT-009 DEFERRED_PRE_PORT — bearish oracle gates.
- V2-MKT-010 DEFERRED_PRE_PORT — no look-ahead.

## Room migrations — DEFERRED_PRE_PORT
Concrete Room migration tests become ACTIVE when Room is introduced. Destructive fallback remains prohibited by the existing contract.

## Room / SQLite persistence + recovery — ACTIVE
- DB-001 ACTIVE — Initial Room schema version is exactly 1; future version bumps require explicit migration work.
- DB-002 ACTIVE — Destructive migration is forbidden by persistence policy.
- DB-003 ACTIVE — Cold-start/bootstrap recovery is bounded rather than fetching unbounded history.
- DB-004 ACTIVE — Incremental recovery starts exactly one closed interval after the last persisted checkpoint.
- DB-005 ACTIVE — A recovery window larger than the bounded page budget fails closed rather than silently truncating and activating.
- DB-006 ACTIVE — A misaligned persisted checkpoint fails closed.
- DB-007 ACTIVE — Recovery never classifies the currently-open interval as a closed candle.
- DB-008 ACTIVE — Persisted transport smoke evidence is historical evidence only and can never represent current market health.
- DB-009 ACTIVE — Diagnostic candle persistence has an explicit bounded retention ceiling and floor.
- DB-010 ACTIVE — A fully current checkpoint needs no REST recovery fetch and remains complete.
- DB-011 ACTIVE — A persisted checkpoint advances only after gap-free verification reaches the expected last closed interval.

### Room schema/migration note
v0.8 introduces the first Room schema (`version=1`), so there is no prior Room schema to migrate from. The schema is exported by the Room Gradle plugin and CI. `fallbackToDestructiveMigration` is prohibited. On the first future schema version bump, a concrete version-to-version migration and migration test becomes a release-blocking ACTIVE gate before that schema may ship.
