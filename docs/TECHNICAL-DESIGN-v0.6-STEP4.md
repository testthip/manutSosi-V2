# manutSosi V2 — Technical Design v0.6 / Step 4 Binance Public Transport

Status: **IMPLEMENTATION CANDIDATE — EXTERNAL LIVE + GITHUB ANDROID CI GATES PENDING**

Baseline: v0.5 independent re-audit PASS, exact candidate SHA-256 `c76f388638bc4194cc1da17f828c12085ca8f4df1c30047d0da0d12bb2c38a4d`, CRITICAL=0, MAJOR=0. The v0.5 artifact is not modified in place.

## 1. Authority and scope

Step 4 adds a new `:data:binance` module. It owns transport only:

- public Binance Spot market-data REST;
- public Binance Spot market-data WebSocket;
- normalization of `exchangeInfo`, server time, REST klines, and WS kline events;
- request-weight / 418 / 429 metadata;
- bounded stream batching and reconnect lifecycle;
- a manual phone transport smoke helper.

It does **not** own READY/WATCH/NO_SETUP/BLOCKED, scoring, BOS/CHoCH, target feasibility, Portfolio permission, alerts, persistence, or trading.

## 2. Public-only endpoint boundary

Step 4 intentionally uses Binance's market-data-only domains:

- REST: `https://data-api.binance.vision`
- WebSocket: `wss://data-stream.binance.vision:443`

No API key, secret, signature, order endpoint, listen key, user stream, Futures, Margin, or authenticated path is introduced. CI runs `scripts/check-public-transport-boundary.py` to reject boundary regressions.

## 3. Dynamic exchange discovery

`exchangeInfo` is parsed at runtime. `tradingSpotUsdtSymbols` is derived only from records where:

- `quoteAsset == USDT`
- `status == TRADING`
- `isSpotTradingAllowed == true`

This is transport-level tradability discovery only. It is **not** the future Meme Registry / Discovery Engine classification, and context assets are not ranked here.

## 4. Timeframes and candle correctness

Step 4 exposes only the two already-locked canonical contexts: 15m and 1h. REST kline values remain exact decimal strings at the transport boundary. The transport does not convert them to `Double` and does not evaluate signals.

REST bars are considered closed only when `closeTimeMs < Binance serverTimeMs`. WS bars carry Binance's `k.x` closed flag. `CanonicalClosedCandleGate` refuses an unclosed WS event. The later Market Engine must still independently enforce its canonical closed-bar/no-look-ahead contract.

## 5. WebSocket resource model

Combined streams are lowercase and deduplicated. The planner defaults to 512 streams per connection, below Binance's 1024-stream ceiling, and partitions larger sets rather than hardcoding a universe count. This is a concurrency bound, not a total-universe bound.

A managed stream has:

- generation-guarded lifecycle;
- a 10s connect watchdog;
- capped exponential reconnect delay;
- stale-generation rejection;
- explicit `serverShutdown` reconnect handling;
- no claim of continuous background operation while Android kills the process.

## 6. REST limit handling

Responses capture `X-MBX-USED-WEIGHT-1M` when present. HTTP 429 and 418 are treated as rate-limit outcomes. `Retry-After` seconds are converted to milliseconds and capped at one day for the local representation; callers must not immediately retry during a returned backoff.

## 7. v0.5 audit minors closed / carried

- F-001: reflection scanner widened from a narrow literal `MarketDecision` check to reject general reflection-capable construction APIs in non-Market production code. It remains defense-in-depth; the primary authority remains Kotlin module/constructor enforcement.
- F-002: `RecoveryAlertState` constructor is now private and lifecycle creation is owned by `RecoveryAlertOrchestrator`.
- F-003: still requires a real GitHub Android/Gradle run; v0.6 CI explicitly includes `:data:binance:test` and `:app:assembleDebug`.

## 8. Step 4 gates before promotion

1. all ACTIVE v0.6 executable tests pass in GitHub Actions;
2. authority, acceptance, and public-transport source gates pass;
3. debug APK assembles;
4. real Android phone manual smoke returns public REST success, nonzero dynamic Spot-USDT count, closed 15m/1h history, and a live WS kline;
5. no authenticated/trading surface exists;
6. failures remain fail-closed and do not promote Market/Portfolio state.

Until these gates pass, v0.6 is not FINAL/FROZEN and Step 5 should not be treated as complete.
