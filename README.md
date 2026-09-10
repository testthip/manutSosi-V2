# manutSosi V2 Native Android — v0.7 UI + Brand Candidate

Current layer: **audited native skeleton + real-phone-passed Binance public transport + presentation-only UI/brand integration**.

Theme lock: monochrome 1-bit/hyper-digital shell with **normal colored market candles/volume on CHART only**. Market Engine, Portfolio Engine, Room persistence and native Alert Engine remain explicitly not ported/wired.

See `docs/TECHNICAL-DESIGN-v0.7-UI-BRAND.md`, `docs/PHONE-TRANSPORT-SMOKE-v0.6-PASS.md`, and `docs/PHONE-ACCEPTANCE-v0.7.md`.

---

# manutSosi V2 — Native Android Transport v0.6

Status: **STEP 4 IMPLEMENTATION CANDIDATE — GITHUB ANDROID CI + REAL PHONE LIVE SMOKE PENDING**

Baseline: v0.5 independent external re-audit PASS (`CRITICAL=0`, `MAJOR=0`, Step 4 allowed). The audited v0.5 artifact is preserved unchanged; v0.6 is a branch/copy.

## What v0.6 adds

- New `:data:binance` Kotlin/JVM module usable by Android.
- Binance **public market-data-only** REST host: `data-api.binance.vision`.
- Binance **public market-data-only** WebSocket host: `data-stream.binance.vision:443`.
- Runtime `exchangeInfo` parsing and dynamic `TRADING + SpotAllowed + USDT` extraction.
- 15m / 1h REST klines with exact decimal-string preservation.
- Binance server-time-based REST closed-bar classification.
- Combined WebSocket kline normalization and `k.x` closed-bar gate.
- Bounded combined-stream batching (default 512, never above 1024).
- Generation-guarded managed WebSocket, 10s connect watchdog, capped reconnect backoff, and `serverShutdown` handling.
- HTTP 418/429 + `Retry-After` classification and request-weight metadata.
- Manual **RUN PUBLIC TRANSPORT SMOKE** control in SYSTEM for real Android verification.
- v0.5 audit MINOR F-001 scanner hardening and F-002 `RecoveryAlertState` constructor closure.

## Still intentionally absent

- Market Engine semantic port / READY computation
- Portfolio Engine port
- Discovery/Screener implementation
- Room persistence
- production foreground monitoring service
- native notifications/vibration behavior
- API key, user data, orders, Futures, leverage, live execution

## Modules

- `:app`
- `:core:model`
- `:core:contracts`
- `:data:binance`
- `:engine:market`
- `:engine:discovery`
- `:engine:portfolio`
- `:engine:alert`

## Step 4 promotion gate

Do not call v0.6 FINAL/FROZEN until:

1. acceptance + authority + public-transport source gates pass;
2. all ACTIVE v0.6 Kotlin tests pass in GitHub Actions;
3. `:app:assembleDebug` passes and an APK artifact is produced;
4. a real Android phone SYSTEM smoke shows public REST success, a nonzero dynamic Spot-USDT count, closed 15m/1h history, and a live WS kline;
5. no authenticated/trading surface exists.

See `docs/TECHNICAL-DESIGN-v0.6-STEP4.md` and `docs/ACCEPTANCE-TESTS-v0.6.md`.
