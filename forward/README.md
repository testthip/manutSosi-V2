# Forward test (protocol v1, section 7)

GitHub Actions (`.github/workflows/forward.yml`) runs `forward/run.mjs` a few minutes after every 4H close
(00, 04, 08, 12, 16, 20 UTC). Each run:

1. takes the configuration in `research/validation.json` → `testedConfig` (now `slAtr1.5_regime-on`);
2. evaluates the point-in-time Top 30 of the month (`research/universe.json`, new months ranked once with the
   same rules and kept in `forward/universe.json`) at every closed 4H bar not yet processed, using the engine in
   `index.html` with closed bars only;
3. records READY signals in `signals.json` (one open signal per coin, as in research) and updates their outcomes
   from closed 1H bars at 1×, 1.5× and 2× costs;
4. writes `summary.json` (forward result vs the research expectation), appends `runs.json`, and commits.

The forward record starts at 2026-12-26 00:00 UTC, the first 4H bar after the research data.
`forward/lib.mjs` was checked by replaying it over the 2021-2026 research data: it reproduces all 1,511 signals
and outcomes of `slAtr1.5_regime-on` exactly. Commit times on GitHub are the external timestamps.

Nothing here places orders. The verdict is NOT_VALIDATED, so the forward test is monitoring only;
`LIVE_ELIGIBLE` would need a validated verdict plus ≥ 30 closed forward trades over ≥ 8 weeks with mean R inside
the research 95% CI.

Optional phone alerts: add a repository secret `NTFY_TOPIC` (an ntfy.sh topic name) and subscribe to it in the
ntfy app. Scheduled workflows in public repos stop after 60 days without repository activity; these commits count
as activity.

## Change log

- **2026-12-30 — tokenized stocks excluded.** Binance bStocks (tokenized US/HK stocks and ETFs, listed since
  2026-06-12; some are 3× leveraged ETFs such as SOXLB and SOXSB) are not crypto and conflict with the
  spot-only, no-leverage rule. They are now excluded from every universe: the engine carries a snapshot of
  131 names, and this job re-checks `exchangeInfo` once a day and keeps the list in `tokenized.json`, which the
  app also loads. The December 2026 Top 30 had seven of them (NVDAB, SOXLB, SNDKB, SPCXB, MUB, CRCLB, MSTRB);
  they are replaced by the next crypto pairs by the same November ranking (PUMP, ASTER, MMT, TRUMP, INIT, ARB,
  GRAM) from the first 4H bar processed after this change. No forward signal had been recorded before it
  (0 signals; BTC below EMA50 the whole time), so no record is changed. The 2022–2025 research verdict is
  unchanged because bStocks did not exist then.
