# CoinScout Research Protocol v3: the same strategy on ranks 31–100

Status: **PRE-REGISTERED** (committed and pushed before any result on ranks 31–100 was computed)
Date: 2026-12-30

Question from the user: is the Top 30 too narrow, so that the app misses opportunities? Protocol v1 tested the
strategy on the monthly Top 30 only (verdict NOT_VALIDATED). Ranks 31–100 were never used in any test, tuning
or selection, so running the **unchanged** strategy on them is a clean out-of-sample test of whether a wider
universe helps.

## 1. Hypothesis

H3: The CoinScout pullback + confirmation strategy, with the configuration protocol v1 selected
(`research/validation.json` → `testedConfig` = `slAtr1.5_regime-on`), has positive expectancy after realistic
costs on Binance Spot crypto pairs ranked 31–100 by trailing volume.

Nothing about the strategy changes: the engine in `index.html`, the v1 fixed settings (section 1 of
`RESEARCH_PROTOCOL.md`), `slAtr` = 1.5 and the BTC regime filter on (no READY while BTC daily close < EMA50).

## 2. Data and universe

- As v1 section 2: Binance Spot USDT pairs from `exchangeInfo` including delisted (BREAK) pairs; klines
  1W/1D/4H/1H from `data-api.binance.vision`, 2021-01-01 to 2026-12-26.
- Excluded, as in the Top 30 universe since 2026-12-30: stablecoins and fiat, leveraged tokens (sibling-pair
  rule), and tokenized stocks/ETFs (Binance bStocks: the engine's list plus its `exchangeInfo` rule).
- Point-in-time universe: at each month start, rank every remaining pair by average daily quote volume over the
  prior 30 days, keeping only pairs with ≥ 60 days of history, ≥ 25 daily bars in the window and an average
  ≥ 2,000,000 USDT/day. The universe is **ranks 31 to 100** of that ranking. A month with fewer qualifying
  pairs has fewer members (none if 30 or fewer qualify).
- Produced by `RANKS=31-100 node research/data.mjs /tmp/tde31`; the monthly list is committed with the results.

## 3. Costs and portfolio

- Costs exactly as v1 section 3 (fee 0.10% per side; slippage tier by the pair's own trailing 30-day average
  volume, so most of these pairs pay 0.25% in / 0.50% at the stop; TP fills only when traded through).
  Stress tests at 1.5× and 2×.
- Portfolio rules exactly as amendment v1.1 section 9.2.

## 4. Validation

- Verdict period: 2022-01-01 to 2025-12-31, split into the eight v1 half-year folds. The fixed configuration is
  used in every fold; there is **no** parameter grid and **no** walk-forward selection in the primary test.
- 2021 and 2026 are reported only (2026 is contaminated for the reasons in v1 section 6).
- Benchmarks over the same period: BTC buy-and-hold, equal-weight buy-and-hold of this universe, USDT.
- Confidence intervals: 10,000 block-bootstrap resamples by calendar month, seed as v1.

## 5. Acceptance criteria (all must hold on the 2022–2025 trade stream, unchanged from v1 + v1.1)

1. Mean net R per trade at 1.5× costs > 0, and the 95% bootstrap CI lower bound > 0.
2. At least 200 trades.
3. Mean net R at 1× costs > 0 in at least 5 of the 8 folds.
4. Portfolio at 1× costs: net return > 0 and max drawdown ≤ 25%.
5. Profit factor at 1.5× costs ≥ 1.1.
6. Mean net R at 1× costs > 0 in each BTC regime that has ≥ 30 trades.

Verdict for H3: all pass → `VALIDATED_BACKTEST`; any fail → `NOT_VALIDATED`.

Effect on the app:

- `NOT_VALIDATED`: nothing changes. The app keeps the Top 30 universe and the v1 decision (NO TRADE).
- `VALIDATED_BACKTEST`: still nothing changes by itself. Using ranks 31–100 in the app would need a new protocol
  that defines the combined universe and a forward test, because the Top 30 part of the strategy is not
  validated.

## 6. Reported only (no effect on the verdict)

1. The v1 walk-forward selection over the six-configuration grid on ranks 31–100.
2. Results by volume tier of the pair (average daily volume < 5M, 5–10M, ≥ 10M USDT).
3. Portfolio of ranks 1–100 combined vs ranks 1–30 alone, fixed configuration, 1× and 1.5× costs,
   2022–2025, against BTC buy-and-hold.

## 7. Known limits

- Order books cannot be reconstructed historically. For pairs trading 2–10M USDT/day the 0.25% / 0.50%
  slippage tier may be optimistic, so a positive result needs the 1.5× and 2× stress tests to hold.
- Pairs that never appear in today's `exchangeInfo` cannot be included (same gap as v1).

## 8. What had been seen before this commit

- A live scan of every USDT pair on 2026-12-30 (status counts only, no outcomes).
- Results of the Top 30 test, including the split by rank inside the Top 30.
- An earlier spike study that used a different entry rule (buying after spikes), not this strategy.
- No outcome of this strategy on ranks above 30 had been computed.
