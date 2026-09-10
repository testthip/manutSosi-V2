# manutSosi V2 v0.7 — UI + Brand Integration

## Scope
v0.7 is a presentation-layer integration on top of the v0.6 transport candidate. It must not change Binance transport semantics, canonical Market authority, portfolio authority, or Step 4 safety behavior.

## Brand lock
- Official supplied artwork is packaged as the app icon/header brand source without stylistic alteration.
- Core visual language: 1-bit / hyper-digital / cyber-spiritual / monochrome.
- Typography uses bundled/system monospace only; no external font/network dependency.
- No gradients, blur, decorative shadows, or continuous animation loops.

## Color lock
The interface shell is monochrome. The **CHART market-visualization surface is the explicit exception**:
- bullish candle / volume: `#22D65B`
- bearish candle / volume: `#FF4141`
- neutral/reference market level: `#5EC8FF`

Chart colors communicate market data, not engine confidence. DISCOVER, PORT, ALERTS and SYSTEM remain monochrome in v0.7.

## Authority lock
- UI does not import or author `MarketDecision`.
- Discovery UI fixture labels are presentation fixtures only and cannot enter engine state.
- The chart is presentation geometry only; no READY/WATCH, structure, BOS/CHoCH, target, feasibility, or scoring calculation is allowed in UI.
- PORT deliberately shows `—` for unavailable capital/accounting values rather than fabricating them.
- ALERTS deliberately shows `NOT WIRED`; it does not emit mock canonical READY alerts.
- SYSTEM continues to expose the real public transport smoke controller from v0.6.

## Five-tab shell
1. DISCOVER — dense scanner-style shell and explicit fixture labeling.
2. CHART — normal colored candlestick/volume presentation fixture; future canonical data consumer.
3. PORT — PAPER ONLY capital-protection shell; no fabricated account state.
4. ALERTS — notification/alert shell only; native alert engine remains deferred.
5. SYSTEM — real Binance public REST/WebSocket smoke diagnostics.

## Build/toolchain hardening
The GitHub-proven AGP 9 built-in Kotlin fix is incorporated into the project baseline:
- `org.jetbrains.kotlin.android` removed.
- legacy `kotlinOptions` removed.
- Java target remains 17.

## Exit gate
v0.7 may be called UI-INTEGRATION-PASS only after:
1. all existing 66 ACTIVE Kotlin acceptance tests remain green,
2. all Python source gates pass, including `check-ui-boundary.py`,
3. `:app:assembleDebug` passes in GitHub Actions,
4. real-phone smoke confirms no horizontal clipping at normal portrait width, all five tabs are reachable, supplied logo appears, chart candles are green/red, and SYSTEM transport smoke still passes.

Do not call v0.7 FINAL/FROZEN based on UI integration alone.
