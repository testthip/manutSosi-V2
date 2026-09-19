# v0.9 P2D Acceptance Tests — Independent Audit Hardening

- V09-P2D-001: open/in-progress bars cannot enter the P2A technical evidence core.
- V09-P2D-002: relative equality uses the exact 0.1% inclusive boundary and rejects values just outside it.
- V09-P2D-003: BOS/breakout requires a strict break beyond the exact 0.05% buffer; equality at the boundary is not a breakout.
- V09-P2D-004: 3× normalized 15m ATR capacity passes exactly at +3% and fails immediately below the boundary.
- V09-P2D-005: resistance exactly at +3% or +4% target price blocks that target path.
- V09-P2D-006: GitHub Actions executes both persistence and UI source-boundary gates.
- V09-P2D-007: GitHub Actions compiles/tests Market-adjacent Discovery, Portfolio and data-local modules in addition to existing suites.
- V09-P2D-008: v0.9 acceptance coverage rejects trivial name-only tests and requires an assertion plus domain-linked evidence.
- V09-P2D-009: Android artifact identity reports the v0.9 development line instead of the stale v0.8 label.
- V09-P2D-010: 3× normalized 15m ATR capacity passes exactly at +4% and fails immediately below the boundary.

## Scope note

P2D hardens evidence integrity found by independent audits. It does not implement or reinterpret missing frozen RC1 scoring, reason taxonomy or canonical evaluator policy.
