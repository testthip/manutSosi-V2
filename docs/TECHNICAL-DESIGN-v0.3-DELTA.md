# manutSosi V2 — Technical Design v0.3 Delta

Status: DESIGN-GATE FIX CANDIDATE. Step 4 remains BLOCKED until CI passes and independent re-audit returns no CRITICAL/MAJOR findings.

## Changes from v0.2

1. Canonical market authorship is now module-enforced. `MarketDecision` is publicly readable but has an `internal` constructor inside `:engine:market`; consumers cannot construct canonical decisions.
2. Budget contracts now include reserved critical capacity, 429 backoff state, and explicit reset/resume behavior.
3. Recovery is represented by executable contracts: gap detection, candle idempotency key, canonical evaluation gate, recovery transitions, freshness classification and recovery alert orchestration.
4. Derived metric versioning includes batch compatibility, partial-rebuild visibility guard and single-rebuild-per-identity registry.
5. Migration outcomes explicitly distinguish safe success/failure and destructive-blocked behavior.
6. Acceptance IDs are machine checked. Every ACTIVE ID must appear in Kotlin test source; deferred IDs must be explicitly marked `DEFERRED_PRE_PORT`.

## Authority invariant

Consumers may inspect `SetupStatus`, but a canonical status is only meaningful inside a `MarketDecision`. Only `:engine:market` can construct `MarketDecision`. Discovery, Portfolio, Alert and UI modules may consume it but cannot author it.

## Step 4 gate

Step 4 may begin only if:
- all ACTIVE architecture/budget/retention/recovery tests pass;
- acceptance-ID completeness check passes;
- source-boundary check passes;
- independent re-audit returns CRITICAL=0 and MAJOR=0.
