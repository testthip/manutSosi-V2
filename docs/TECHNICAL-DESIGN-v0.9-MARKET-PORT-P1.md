# manutSosi V2 — v0.9 Market Engine Port P1

Status: CONTRACT / ORACLE HARNESS ONLY — NOT A MARKET ENGINE PARITY PASS.

## Baseline
This branch is copied from `manutSosi-V2-Native-Android-Persistence-v0.8-HF2.zip`.
The v0.8 source-of-truth SHA-256 is `451be30e511e9962f6ea35289b3b2351331338ed665fde6fd8ef9a7de3b726bf`.
The user subsequently supplied real-phone evidence showing Room/Recovery succeeds, and GitHub Actions run #19 was green. This P1 does not modify transport, persistence, UI, Portfolio, or Alert behavior.

## Golden oracle identity
The Kotlin port is required to follow the frozen RC1 Market Engine behavior, not reinterpret it.
Frozen RC1 archive identity: `manutSosi-RC1-FC2-FINAL-FROZEN.zip`, SHA-256 `2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438`.
Locked market calibration: `FC1_EMPIRICAL_REST90D_ATR3_H16_S16`.

Known canonical decision-source hashes from the strictness audit:
- `src/decision/evaluate.js` — `2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d`
- `src/decision/gates.js` — `9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4`
- `src/decision/scoring.js` — `12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89`
- `src/decision/targets.js` — `1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef`

## P1 changes
1. Adds `CanonicalDecisionSnapshot` inside `:engine:market` with internal construction authority.
2. Locks identity/provenance fields needed by downstream Portfolio/Alert/UI consumers.
3. Locks resistance semantics to KNOWN / OPEN / UNKNOWN. UNKNOWN cannot carry a numeric runway.
4. Keeps +3% and +4% target price separate from target feasibility and reason codes.
5. Adds `GoldenParityContract` defining mandatory parity projection fields.
6. Adds contract tests only. No READY/WATCH scoring/evaluation algorithm is implemented in P1.

## Deliberately unchanged
- DISCOVER remains UI fixture only.
- CHART remains presentation-only.
- PORT remains NOT PORTED.
- ALERTS remain NOT WIRED.
- Existing Binance REST/WebSocket and Room/Recovery semantics remain unchanged.

## Gate before P2
Do not connect UI to this snapshot and do not claim parity until exact RC1 oracle vectors exist and the Kotlin evaluator reproduces them deterministically.
P2 must port pure feature-analysis/evaluator logic behind tests, not duplicate logic in UI/Discovery/Alert.
