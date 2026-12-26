# Research protocol v2: BTC/USDT trend allocation

Pre-registered 2026-12-27, committed before any allocation result was computed. Nothing in sections 1-8 may
change after results are seen. Spot only, no leverage, no shorting. Not investment advice.

## 1. Hypothesis H2

Holding BTC only while the BTC daily trend is up, and USDT otherwise, reduces drawdown compared with holding BTC,
and does it better than simply holding less BTC (a fixed BTC/USDT mix with the same average exposure), after
realistic costs.

## 2. Primary rule (the only rule that decides the verdict)

- At each daily close (00:00 UTC), using closed daily bars only: **BULL** if the BTCUSDT close is above EMA50,
  where EMA50 is the engine's `ema()` over the latest 120 closed daily closes. This is exactly the `regime` the app
  and protocol v1 already use ("ตัวกรอง BTC"). Otherwise **BEAR**.
- From the next daily open: 100% BTC while BULL, 100% USDT while BEAR. Trade only when the signal changes.
- No stop, no take-profit. USDT earns 0%.
- No parameter is fitted: the rule existed in the app before this test.

## 3. Data and periods

- Binance spot BTCUSDT daily klines (data-api.binance.vision) from the first bar (2017-08-17) to 2026-12-26.
- Test period: **2018-04-01 to 2025-12-31**.
- Sub-periods, each run from a fresh start: **A** 2018-04-01 to 2020-12-31, **B** 2021-01-01 to 2025-12-31.
- 2026 is reported only (it was used to design the app).
- Contamination note: 2021-2025 BTC data was seen in protocol v1 as a filter for altcoin trades, not as an
  allocation; 2018-2020 was never used in CoinScout research.

## 4. Execution and costs

- Market order at the open of the day after the signal.
- Fee 0.10% per side; slippage 0.03% per side (BTCUSDT, the ≥ $200M/day tier of protocol v1).
- The verdict uses **1.5× costs** (fee and slippage); 1× and 2× are reported.
- Equity is marked at every daily close.

## 5. Benchmarks

- **BTC buy and hold**: buy at the first test-day open (with costs) and hold.
- **USDT**: 0%.
- **Exposure-matched fixed mix**: BTC weight w = the primary rule's average fraction of days in BTC over the same
  period, rebalanced to w at the first daily open of every month, costs on the traded amount.

## 6. Metrics

CAGR, total return, max drawdown (daily closes), annualised Sharpe of daily returns (√365, risk-free 0),
MAR = CAGR / max drawdown, number of switches, fraction of days in BTC, worst calendar year.

## 7. Acceptance criteria (all must hold; primary rule; 1.5× costs)

1. Test period: CAGR > 0.
2. Test period: max drawdown ≤ 60% of BTC buy-and-hold max drawdown.
3. Test period: MAR above BTC buy-and-hold MAR **and** above the exposure-matched mix MAR.
4. Sub-periods A and B separately: CAGR > 0, max drawdown ≤ 75% of BTC buy-and-hold max drawdown in that
   sub-period, and Sharpe ≥ the exposure-matched mix Sharpe in that sub-period.
5. Timing value: monthly block bootstrap (10,000 resamples of calendar months of paired daily returns, seed
   20261227) of the Sharpe difference rule − exposure-matched mix over the test period; the 5th percentile > 0.

All hold → `VALIDATED_BACKTEST`; otherwise `NOT_VALIDATED`.
If validated, the next stage is a forward log of the daily decision in `forward/` for at least 8 weeks without
gaps before any use with real money. Eight weeks says little about a trend rule's performance, which is why
criteria 4 and 5 carry the statistical weight.

## 8. Sensitivity (reported, never used for the verdict)

Full-history EMA and SMA with n ∈ {20, 50, 100, 200}, same execution and costs, to show whether the result
depends on the exact choice of 50.

## 9. Output

`research/trend.mjs` → `research/trend_validation.json` and `research/RESULTS_V2.md`. The allocation code lives in
the engine in `index.html`, so the app and the forward log can use the same rule.

## 10. Scope

This test does not change the v1 verdict (pullback strategy `NOT_VALIDATED`). Even if validated, it would give a
BTC-or-USDT allocation decision, not altcoin trades.
