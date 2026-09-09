# manutSosi V2 Skeleton v0.4 — Fresh Self Re-Audit

Scope: architecture contracts, authority boundary, budget admission/backoff/single-flight, retention/versioning, recovery/gap/freshness, alert recovery input, acceptance-ID enforcement, CI ordering.

Important independence note: this audit was performed by the same assistant that produced the v0.4 fixes. It is a fresh adversarial self-audit, not a genuinely independent external audit.

## Verdict

- CRITICAL: 0
- MAJOR: 0
- MINOR: 4
- Design readiness: technically ready for external re-audit; the previously locked independent-audit gate is not self-satisfied by this report.

## Closed major-risk paths

1. Production UI/Discovery/Portfolio/Alert cannot directly construct `MarketDecision`; the v0.3 public prototype factory was removed.
2. Alert recovery reconciliation requires a canonical `MarketDecision`, not a raw reconciled `SetupStatus`.
3. P0 recovery has exclusive rate-budget reserve that P1/P2/P3 cannot consume.
4. 429 contract has exponential delay plus bounded jitter, and reconnect has a single-flight primitive.
5. Gap detection covers internal and trailing missing closed candles using an explicit expected authoritative tail.
6. Canonical evaluation is blocked unless recovery is ACTIVE, unresolved gap count is zero, and freshness is FRESH.
7. Retention age cannot prune a candle protected by an active reference.
8. Mixed metric versions and partial rebuild activation are rejected.
9. Migration contract never returns success without an explicit migration and blocks destructive fallback for audit-sensitive data.
10. ACTIVE acceptance IDs must map to executable `@Test` functions in `src/test`; arbitrary source tokens/comments no longer satisfy the gate.
11. CI runs the authority/coverage scripts before contract tests and APK assembly.

## MINOR findings / implementation obligations

### MINOR-01 — Runtime persistence of alert dedupe is not implemented yet
The recovery alert state machine is correct in-memory, but crash-atomic persistence of its fingerprint/state belongs to the future Room/Alert implementation. Activate a persistence acceptance test when Room is introduced.

### MINOR-02 — Budget `resetAtMs` is data-only in the skeleton
The future resource governor must consume authoritative server-window reset state; admission currently receives the already-derived pressure/window. Add integration tests during Binance transport implementation.

### MINOR-03 — Candle alignment validation belongs to transport/data-quality layer
`CandleGapPolicy` assumes timeframe-aligned authoritative open times. Step 4 must reject malformed/off-grid Binance candle timestamps before recovery reconciliation.

### MINOR-04 — Retention reference model will need range/aggregate references
The skeleton proves age-only pruning is forbidden for exact referenced candle keys. Portfolio/audit implementation may require range-level or aggregate evidence references; extend without weakening fail-closed behavior.

## Gate statement

Under the locked v0.3/v0.4 governance, Step 4 still requires a genuinely independent re-audit with CRITICAL=0 and MAJOR=0. This self-audit cannot honestly satisfy that independence condition.
