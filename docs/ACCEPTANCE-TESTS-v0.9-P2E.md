# v0.9 P2E Acceptance Tests — Frozen Oracle Intake Gate

P2E makes recovered RC1 material independently verifiable from the command line. It verifies identity only and never executes recovered JavaScript.

- V09-P2E-001: the CLI locks the exact frozen archive name/hash, calibration identity and all four reviewed source hashes.
- V09-P2E-002: source-root verification fails closed when any required source is missing or hash-mismatched.
- V09-P2E-003: when an archive is supplied, its SHA-256 must exactly match the frozen RC1 archive before identity can verify.
- V09-P2E-004: ZIP lookup rejects ambiguous/duplicate matches for any required source path.
- V09-P2E-005: GitHub Actions executes the oracle verifier `--self-test` without requiring real frozen RC1 material.
- V09-P2E-006: ZIP verification reads required members in memory and never extracts archive contents to the filesystem.

## Semantics

`--source-root` verifies the four exact source identities, matching the existing P2C source-only identity semantics. It does not prove archive provenance.

`--archive` requires both:
1. exact frozen archive SHA-256; and
2. exact hashes for all four required source members.

A ZIP may contain a single top-level directory. Required members may therefore be located by a unique suffix such as `<root>/src/decision/evaluate.js`. Multiple matching members are ambiguous and fail closed.

Passing P2E proves identity only. It does **not** prove RC1 semantic parity.
