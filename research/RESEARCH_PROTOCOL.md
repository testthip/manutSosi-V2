# CoinScout Trading Decision Engine: Research Protocol v1

Status: **PRE-REGISTERED** (committed before any multi-year result was computed)
Date: 2026-12-26

This file fixes the hypothesis, data, costs, parameter grid, validation method and pass/fail rules
*before* the multi-year test is run. Changing any of them after seeing results requires a new protocol
version, and every version tried must be reported.

## 1. Hypothesis

H1: The CoinScout "pullback + confirmation" long-only Spot strategy has positive expectancy after
realistic costs on liquid Binance USDT pairs.

Strategy definition (CoinScout engine, `evaluate` → `finalize` in `index.html`):

- Every 4H close, evaluate symbols in that month's universe with closed bars only.
- Market status READY per MARKET_V1_0_0 (priority ≥ 60, conflict ≤ 20, data quality 100).
  Order-book liquidity cannot be reconstructed historically; the universe volume floor replaces it.
- Entry zone = highest support cluster with ≥ 2 kinds of evidence within 4 ATR(4H) below price.
- Entry = confirmation: price touches the zone, then a green 1H candle closes above the zone top;
  buy at that close. Order expires after 48H; cancelled if a 4H close is below the zone.
- Stop = zone low − `slAtr` × ATR(4H). TP1 / TP2 = first two resistance clusters above price.
- Exits: half at TP1, rest at TP2, stop on the remainder, time exit after 14 days.
- Skip if net R:R to TP2 < 1.5. One open trade per symbol.
- Fixed settings: minVolTop = 5,000,000 USDT, RVOL 1.5, RSI < 75, 7-day gain ≤ 100%, minTp1R 0,
  no breakeven move, no weekly or relative-strength gate.

## 2. Data

- Binance Spot USDT pairs from `exchangeInfo`, **including delisted (status BREAK)** symbols, so dead
  coins are part of the universe when they were liquid. Stablecoins, fiat and leveraged tokens excluded.
- Klines 1W/1D/4H/1H from `data-api.binance.vision`, 2021-01-01 to 2026-12-26.
- Point-in-time universe: at each month start, top 30 symbols by average daily quote volume over the
  prior 30 days, with ≥ 60 days of history and average ≥ 2,000,000 USDT/day.
- Known gap: symbols missing from `exchangeInfo` altogether cannot be included.

## 3. Cost model (per side, Binance Spot, no BNB discount)

- Fee: 0.10% on every fill (maker and taker are equal on standard Spot tier).
- Slippage by the symbol's trailing 30-day average daily quote volume:

| Avg daily volume (USDT) | Entry / time exit | Stop exit |
|---|---|---|
| ≥ 200M | 0.03% | 0.06% |
| 50M – 200M | 0.06% | 0.12% |
| 10M – 50M | 0.12% | 0.24% |
| 2M – 10M | 0.25% | 0.50% |

- Stops fill at min(open, stop) when the bar gaps through.
- Take-profit limits fill only if the high trades **above** the limit (queue-position haircut), no slippage.
- Stress tests: all fees and slippage × 1.5 and × 2.

## 4. Portfolio rules

- Risk 1% of current equity per trade (size = risk / net stop distance), max 5 open positions,
  total cost ≤ 100% of equity, no leverage.
- Pause new entries for the rest of the day after −3% daily equity loss; pause 7 days after a 15%
  drawdown from peak (temporary, not permanent).

## 5. Parameter grid (6 configurations, the only ones tested)

- `slAtr` ∈ {0.75, 1.0, 1.5}
- `regime` ∈ {off, on} (on = no READY while BTC daily close < EMA50)

## 6. Validation

- Anchored walk-forward. Test folds are half-years: 2022H1, 2022H2, 2023H1, 2023H2, 2024H1, 2024H2,
  2025H1, 2025H2. For each fold, the configuration with the best expectancy (net R per trade at 1.5×
  costs, ≥ 30 trades) on all data from 2021-01-01 up to the fold start is applied to the fold.
- The OOS trade stream is the concatenation of the eight fold streams.
- 2026 is **contaminated**: the confirmation entry and the volume floor were chosen after studying
  2026 data. 2026 results are reported but do not count toward the verdict.
- Benchmarks over the same OOS period: BTC buy-and-hold, equal-weight buy-and-hold of the universe,
  and holding USDT.
- Confidence intervals: 10,000 block-bootstrap resamples of trades grouped by calendar month.

## 7. Acceptance criteria (all must hold on the 2022–2025 walk-forward OOS stream)

1. Mean net R per trade at **1.5× costs** > 0, and the 95% bootstrap CI lower bound > 0.
2. At least **200** OOS trades.
3. Mean net R at 1× costs > 0 in at least **5 of 8** folds (≥ 60%).
4. Portfolio at 1× costs: net return > 0 and max drawdown ≤ 25%.

Verdict:

- All pass → `VALIDATED_BACKTEST`. The app may show TRADE decisions, still labelled as unconfirmed,
  and live use requires forward paper trading of ≥ 30 trades over ≥ 8 weeks whose mean R lies inside
  the backtest 95% CI → `LIVE_ELIGIBLE`.
- Any fail → `NOT_VALIDATED`. The app's decision is NO TRADE (hold USDT); signals are research only.

## 8. Reporting

Every configuration, fold, cost level and benchmark is written to `research/validation.json`
together with this protocol version. Nothing is dropped from the report.

## 9. Amendment v1.1 (2026-12-26, before any outcome statistic was computed)

Prompted by an external code audit (`coinscout_gaps.py`, 16 findings). At the time of this amendment
the pipeline had produced candidate *counts* per configuration only; no win rate, R, return or
drawdown of the multi-year test had been computed or looked at.

1. **Data fix.** Leveraged tokens are now detected as sibling pairs (`XUP`/`XDOWN`, `XBULL`/`XBEAR`)
   instead of any name ending in UP/DOWN/BULL/BEAR, which had wrongly excluded real coins (JUP, SYRUP).
2. **Portfolio rules replace section 4** with the limits of MANUSS0SI `PortfolioRiskEngineV1`:
   - risk 1% of current equity per trade, sized from the **actual fill price** including costs;
   - total open risk ≤ 4% of equity (so at most 4 positions at full risk);
   - cash floor 20%: total cost of open positions ≤ 80% of equity;
   - one position per symbol; position value ≤ 25% of equity (the size is capped down, not rejected,
     so the signal set stays the same);
   - unchanged: no leverage, −3% daily-loss pause, 7-day pause after a 15% drawdown.
3. **Two more acceptance criteria**, added to section 7 (all must still hold):
   5. Profit factor of the OOS stream at 1.5× costs ≥ 1.1.
   6. Mean net R at 1× costs > 0 in **each** BTC regime (BULL / BEAR, by BTC daily close vs EMA50)
      that has ≥ 30 OOS trades.
4. **Extra reporting** (no effect on the verdict): results by exit type, by regime, by year, share of
   total R from the five best symbols, and actual-vs-planned risk at fill.
