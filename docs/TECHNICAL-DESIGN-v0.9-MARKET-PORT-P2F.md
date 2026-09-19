# manutSosi V2 — v0.9 P2F Golden Corpus Intake Contract

## Purpose

Once the real frozen RC1 JavaScript is recovered and verified, the next artifact needed for deterministic Kotlin parity is a non-empty set of oracle outputs.

P2F defines how those outputs are represented and validated.

It deliberately does not generate oracle outputs.

## Corpus shape

A corpus JSON contains:

```text
schemaVersion
corpusId
oracle
vectors[]
```

Each vector contains exactly the current `GoldenDecision` fields:

```text
snapshotId
setupStatus
score
direction
target3Feasible
target4Feasible
reasonCodes
```

Allowed setup statuses are the current canonical enum:

```text
READY
WATCH
NO_SETUP
BLOCKED
```

Allowed Market directions are:

```text
LONG
NONE
```

Score is constrained to the existing canonical snapshot invariant `0..100`.

No reason-code vocabulary is invented in P2F. Reason codes only need to be non-blank strings, and their order is preserved.

## Fail-closed rules

The validator rejects:

- empty vector sets;
- blank or duplicate snapshot IDs;
- unknown fields;
- invalid status or direction;
- non-integer/out-of-range score;
- non-boolean target feasibility;
- blank reason codes;
- frozen identity declarations that differ from the P2C manifest.

## Deterministic hashes

The validator reports:

- SHA-256 of the raw JSON file;
- SHA-256 of canonical JSON using sorted object keys and compact separators.

JSON arrays are not reordered. Therefore vector order and reason-code order remain represented in the canonical hash.

The Kotlin `GoldenParityVerifier` still treats vector-list ordering as irrelevant by `snapshotId`; reason-code ordering remains exact.

## Provenance boundary

P2F validates **declared** frozen identity. It cannot prove that a producer really ran those bytes.

Recovered source/archive bytes must independently pass P2E first.

The future oracle execution step must then produce the corpus directly from that verified material.

## CI

CI runs:

```bash
python scripts/verify-rc1-golden-corpus.py --self-test
```

Self-test vectors are explicitly synthetic and are never stored as RC1 golden fixtures.

## Promotion status

P2F does not change canonical authoring eligibility.

RC1 semantic parity remains UNVERIFIED until real verified source produces real vectors and the Kotlin evaluator matches them exactly.
