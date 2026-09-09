# manutSosi V2 Skeleton v0.5 — Fresh Self Re-Audit

Scope: v0.4 findings plus clean-start recovery liveness, alert suppression entry, reflective authority bypass, acceptance traceability, build-version compatibility.

Independence note: this is produced by the same assistant that made the v0.5 changes. It is not the required independent external audit.

## Verdict
- CRITICAL: 0
- MAJOR: 0
- MINOR: 4
- External gate: still pending

## Newly closed paths
- Clean startup can progress NOT_REQUIRED -> RECONCILING -> ACTIVE after successful reconciliation; there is no direct NOT_REQUIRED -> ACTIVE shortcut.
- Alert recovery now has an explicit suppression-entry transition preserving prior status.
- Production reflection targeting canonical MarketDecision outside :engine:market is rejected by both executable architecture test and source gate.
- Acceptance traceability records how original v0.1 architecture intent maps to current enforcement.
- Freshness threshold code and REC-012 now agree at exact interval boundaries.
- V2-ARCH-006 now scans production source only and no longer self-flags its own test literal.

## Existing implementation obligations retained
1. Alert dedupe crash-atomic persistence becomes ACTIVE when Room/Alert persistence is implemented.
2. Budget reset/window input must come from authoritative Binance transport state.
3. Transport must reject malformed/off-grid candle timestamps before gap reconciliation.
4. Retention protection must later extend to range/aggregate references where Portfolio/audit evidence requires them.

## Gate
Step 4 remains blocked until a genuinely independent reviewer returns CRITICAL=0 and MAJOR=0 against the exact v0.5 candidate SHA.
