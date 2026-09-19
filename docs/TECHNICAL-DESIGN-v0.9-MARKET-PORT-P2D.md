# manutSosi V2 — v0.9 P2D Audit Hardening

## Why this phase exists

Independent audits from multiple models converged on three actionable gaps that do not require frozen RC1 source:

1. persistence/UI source-boundary scripts existed but were not enforced by the main CI workflow;
2. acceptance coverage could be satisfied by a correctly named but semantically empty test;
3. P2A boundary behavior needed stronger adversarial evidence, especially closed-bar input and exact threshold edges.

P2D addresses those gaps without adding Market scoring.

## CI hardening

GitHub Actions now executes:

- acceptance coverage + semantic-smoke gate
- canonical authority boundary
- public Binance transport boundary
- persistence boundary
- UI boundary
- core contracts tests
- Market tests
- Alert tests
- Discovery tests
- Portfolio tests
- Binance transport tests
- data-local debug unit tests
- app debug unit tests
- APK assembly

## Acceptance integrity

For v0.9 P2* tests, the checker now requires:

- exactly one matching test function per acceptance ID;
- at least one executable assertion;
- rejection of trivial constant assertions such as `assertTrue(true)`;
- a domain marker tied to the corresponding P2 family.

This is stronger than name-only coverage, but it is still defense-in-depth rather than a formal proof of semantics. Runtime tests remain the primary evidence.

## P2A hardening

`Rc1TechnicalEvidenceCore.Bar` now enforces a closed-bar invariant at construction.

New adversarial tests lock:

- closed-bar-only input
- 0.1% equality boundary
- strict 0.05% BOS/breakout boundary
- exact 3× ATR capacity at +3%
- exact 3× ATR capacity at +4%

HF1 evaluates ATR capacity with the algebraically equivalent comparison `ATR × 3 >= referencePrice × targetPct` to avoid a false negative caused solely by floating-point evaluation order at the exact +4% boundary.
- resistance exactly at +3% and +4%

## Deliberately unchanged

- no frozen RC1 scoring was invented;
- no canonical READY evaluator was added;
- no Portfolio/Alert contract migration was performed;
- actual RC1 semantic parity remains UNVERIFIED until the frozen oracle material is recovered.
