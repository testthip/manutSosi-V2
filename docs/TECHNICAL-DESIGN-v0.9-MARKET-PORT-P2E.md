# manutSosi V2 — v0.9 P2E Frozen Oracle Intake Gate

## Purpose

P2E prepares the repository for the moment the missing RC1 FINAL/FROZEN material is recovered.

The new offline command:

```bash
python scripts/verify-rc1-oracle.py --archive /path/to/manutSosi-RC1-FC2-FINAL-FROZEN.zip
```

or:

```bash
python scripts/verify-rc1-oracle.py --source-root /path/to/recovered/source
```

verifies recovered identity against the immutable P2C manifest.

It does not execute JavaScript, calculate Market status, generate golden vectors, or claim semantic parity.

## Frozen identity

Archive:
- `manutSosi-RC1-FC2-FINAL-FROZEN.zip`
- SHA-256 `2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438`

Calibration:
- `FC1_EMPIRICAL_REST90D_ATR3_H16_S16`

Required source identities:
- `src/decision/evaluate.js` — `2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d`
- `src/decision/gates.js` — `9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4`
- `src/decision/scoring.js` — `12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89`
- `src/decision/targets.js` — `1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef`

## Archive safety and path semantics

Archive members are read directly with `ZipFile.read`. The verifier never calls extraction APIs.

A recovered archive may have one top-level directory, so a required source can match either its exact path or a unique suffix ending in the exact required path.

The verifier fails closed when:
- the archive hash differs;
- a required member is missing;
- more than one member can satisfy the same required path;
- a member path contains parent traversal;
- any required source hash differs.

## Source-root semantics

`--source-root` requires the exact relative paths under the supplied directory.

Source-only verification intentionally matches P2C semantics: exact source identity may verify without archive bytes, but archive provenance remains unproven.

## CI

CI runs:

```bash
python scripts/verify-rc1-oracle.py --self-test
```

The self-test uses synthetic bytes only. It verifies fail-closed mechanics without fabricating or substituting RC1 material.

## Promotion status

P2E does not change `OracleParityState` in the app and does not enable canonical authoring.

Actual RC1 semantic parity remains:

```text
UNVERIFIED
```

until real frozen material is recovered, identity passes, real JS-oracle golden vectors are produced, and the Kotlin evaluator reproduces them exactly.
