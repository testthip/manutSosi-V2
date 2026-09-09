# manutSosi V2 — Acceptance Tests v0.5

`ACTIVE` means CI must find a matching Kotlin assertion. `DEFERRED_PRE_PORT` means the behavior requires the corresponding engine/Room/transport implementation and is not claimed as enforced yet.

## Architecture — ACTIVE
- V2-ARCH-001 ACTIVE — Discovery vocabulary contains no READY.
- V2-ARCH-002 ACTIVE — Canonical `MarketDecision` constructor is internal to `:engine:market`.
- V2-ARCH-003 ACTIVE — App/UI consumes MarketDecision; it does not construct canonical decisions.
- V2-ARCH-004 ACTIVE — Portfolio consumes MarketDecision and cannot construct it.
- V2-ARCH-005 ACTIVE — Alert consumes MarketDecision and cannot construct it.
- V2-ARCH-006 ACTIVE — Source boundary scanner rejects `MarketDecision(` outside `:engine:market`.
- V2-ARCH-007 ACTIVE — No authenticated Binance trading implementation exists in skeleton.
- V2-ARCH-008 ACTIVE — Research remains absent from production state path.
- V2-ARCH-009 ACTIVE — Non-Market production code cannot use reflection to author canonical `MarketDecision`.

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
- REC-013 ACTIVE — Clean/no-incomplete-session startup can enter RECONCILING before ACTIVE; ACTIVE is still reachable only from RECONCILING.
- REC-014 ACTIVE — Entering alert recovery suppression preserves the prior reconciled status before one-shot recovery reconciliation.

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
Concrete Room migration tests become ACTIVE when Room is introduced. The contract already forbids destructive fallback through `MigrationResult.DestructiveBlocked`; this is not claimed as a real database migration test yet.
