# manutSosi V2 — v0.9 Market Port P2C

## Scope

P2C phase 0 prepares a deterministic verification harness for recovered RC1 FINAL/FROZEN oracle material.

It does **not** implement or invent RC1 scoring.

## Frozen identity

The verifier locks:

- archive: `manutSosi-RC1-FC2-FINAL-FROZEN.zip`
- archive SHA-256: `2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438`
- calibration: `FC1_EMPIRICAL_REST90D_ATR3_H16_S16`
- exact SHA-256 identities for:
  - `src/decision/evaluate.js`
  - `src/decision/gates.js`
  - `src/decision/scoring.js`
  - `src/decision/targets.js`

Recovered source is rejected when any required file is missing or mismatched. If the frozen archive itself is supplied, the archive hash must also match.

## Golden parity

Golden vectors use the existing `GoldenDecision` contract.

Exact equality is required for:

- snapshotId
- setupStatus
- score
- direction
- target3Feasible
- target4Feasible
- ordered reasonCodes

Vector-list ordering is ignored; `snapshotId` is the vector identity. Duplicate IDs fail closed. Empty vectors can never establish parity.

## Promotion rule

`OracleParityEvidence.state` becomes `VERIFIED` only when:

1. recovered frozen source identity verifies, and
2. a non-empty golden-vector set matches exactly.

Until then P2B continues to block canonical snapshot authoring.

## Deliberately pending

- recovery of the real frozen RC1 source/archive
- generation of real JS-oracle golden vectors
- Kotlin implementation of exact RC1 gates/scoring/targets
- parity execution against real vectors
- canonical live Market wiring
