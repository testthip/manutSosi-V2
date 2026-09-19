# manutSosi V2 — v0.9 Market Port P2B

## Scope

P2B introduces the fail-closed promotion boundary that must sit between the P2A technical-evidence core and future canonical Market authoring.

It does **not** claim full RC1 parity and it does **not** invent missing RC1 scoring thresholds.

## Added

- Runtime gate inputs:
  - recovery state must be ACTIVE
  - unresolved gaps must be 0
  - freshness must be FRESH
  - symbol must be tradable
- Context dependency gate:
  - required context missing => fail closed
  - context hard-block => fail closed
- Oracle parity gate:
  - technical evidence may still be evaluated when runtime/context are healthy
  - canonical snapshot authoring is forbidden until exact frozen RC1 oracle parity is VERIFIED
- Stable gate reason codes for audit/debugging.

## Why this is required

The repository currently contains hashes for the frozen RC1 decision sources but not the source files or exact golden vectors:

- `src/decision/evaluate.js`
- `src/decision/gates.js`
- `src/decision/scoring.js`
- `src/decision/targets.js`

Therefore, reproducing READY/WATCH/NO_SETUP/BLOCKED scoring without those vectors would be an unreviewed reinterpretation of RC1.

P2B explicitly prevents that.

## Authority

- Discovery cannot author canonical market state.
- Portfolio cannot alter canonical market state.
- Alert cannot calculate market state.
- UI cannot calculate market state.
- Only `:engine:market` may eventually author `CanonicalDecisionSnapshot`.
- P2B does not authorize READY while oracle parity is UNVERIFIED.

## Next gate

P2C must supply exact frozen RC1 oracle material or golden vectors and then implement deterministic scoring/reason parity behind tests.

Only after exact parity passes may the evaluator call the internal canonical snapshot authoring seam.
