# manutSosi V2 — Technical Design v0.5 Delta

Status: HARDENED DESIGN-GATE CANDIDATE. Step 4 remains BLOCKED pending a genuinely independent re-audit with CRITICAL=0 and MAJOR=0.

Changes from v0.4:
1. Closed a clean-start liveness hole: `NOT_REQUIRED` can now enter `RECONCILING`, and ACTIVE remains reachable only after RECONCILING + network OK + gaps resolved.
2. Added an explicit alert `enterRecovery` transition so recovery suppression preserves the previously reconciled status before one-shot reconciliation.
3. Hardened canonical authority against reflective production bypasses outside `:engine:market`; reflection used by tests remains confined to `src/test` and is never packaged in production.
4. Added V2-ARCH-009, REC-013 and REC-014; the machine-enforced ACTIVE total is now 44.
5. Added acceptance traceability so original v0.1 architecture intent is not silently lost as the hardened matrix evolves.
6. Corrected the v0.4 wording that claimed Gradle test fixtures existed. v0.5 makes no such claim: test-only reflective construction is confined to test source; no production fixture/factory API exists.
7. Fixed two real v0.4 test-integrity defects found by executable harnessing: REC-012 expected AGING at the one-interval boundary while the implementation returned FRESH; the policy now transitions exactly at the named threshold. V2-ARCH-006 previously scanned its own test source and could flag its own `MarketDecision(` literal; it now scans production `src/main` only.

No Binance transport, Market semantic port, Portfolio port, Room persistence, live execution, API key, Futures or leverage is introduced by v0.5.
