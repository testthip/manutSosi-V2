# v0.9 P2F Acceptance Tests — Golden Corpus Intake Contract

P2F defines a deterministic interchange contract for real JS-oracle golden vectors once the frozen RC1 source is recovered. It validates corpus structure only; it does not generate vectors or execute the oracle.

- V09-P2F-001: corpus vectors use exactly the current `GoldenDecision` projection fields and declare the locked frozen RC1 identity.
- V09-P2F-002: a corpus must contain at least one vector and every `snapshotId` must be unique and non-blank.
- V09-P2F-003: setup status, direction, score and target-feasibility types are restricted to the executable canonical contracts already present in the repo.
- V09-P2F-004: unknown root/oracle/vector fields are rejected instead of silently carrying hidden policy.
- V09-P2F-005: reason-code list ordering is preserved by deterministic canonical JSON hashing.
- V09-P2F-006: GitHub Actions executes the golden-corpus validator `--self-test` using synthetic vectors only.

## Important provenance rule

A corpus that declares the correct frozen hashes is **not proof** that those source bytes were actually used.

Real recovered material must first pass:

```bash
python scripts/verify-rc1-oracle.py --archive <frozen.zip>
```

or the source-root identity mode.

P2F therefore validates the interchange contract and declared provenance, while P2E validates recovered bytes. Neither alone proves semantic parity.
