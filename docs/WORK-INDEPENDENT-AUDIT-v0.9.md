# manutSosi V2 — Independent Audit Handoff for Work

## Audit mode

Act as an **independent reviewer**, not as the original implementer.

Do not assume the current design is correct because tests are green. Try to falsify the design, find authority leaks, identify fail-open paths, and distinguish proven behavior from documentation claims.

Repository: `testthip/manutSosi-V2`

Audit target: current `main` after v0.9 P2B and P2C.

## Source-of-truth architecture

The system has **3 Core Engines**:

1. Discovery / Screener
2. Canonical Market
3. Portfolio

Operational layers:

4. Execution Simulator
5. Alert

Required flow:

```text
Discovery
    ↓
Canonical Market
    ↓
Portfolio
    ↓
Execution Simulator
    ↓
Alert
```

Ownership rules:

- Discovery may find candidates but must never author `READY`.
- Canonical Market is the sole owner of `READY / WATCH / NO_SETUP / BLOCKED`.
- Portfolio decides only risk permission/capital/position sizing and must never rewrite Market state.
- Execution is PAPER ONLY.
- Alert consumes transitions and must never calculate Market state.
- UI is presentation only and must never calculate or author canonical Market state.

A valid executable condition is conceptually:

```text
MARKET = READY
AND
PORTFOLIO = RISK_ALLOWED
```

A Market READY with Portfolio DENIED must remain Market READY.

## Current expected implementation state

### P2A
Technical evidence subset exists in `:engine:market`, including reviewed semantics such as:

- swing L/R = 2/2
- equality tolerance = 0.1%
- BOS buffer = 0.05%
- bounded history = 320 bars
- structure / BOS / CHoCH subset
- breakout / fakeout
- resistance KNOWN / OPEN / UNKNOWN
- +3% / +4% target feasibility
- ATR movement capacity = 3 × normalized 15m ATR

P2A does **not** claim full RC1 decision parity.

### P2B
Fail-closed promotion gates exist.

Canonical authoring must be denied when any relevant gate is invalid, including:

- runtime not ACTIVE
- unresolved candle gaps
- freshness not FRESH
- symbol not tradable
- required context unavailable
- context hard-block
- oracle parity not VERIFIED

P2B must not contain invented READY/WATCH/NO_SETUP/BLOCKED scoring.

### P2C
Frozen RC1 oracle verification scaffold exists.

Expected frozen identity:

- archive: `manutSosi-RC1-FC2-FINAL-FROZEN.zip`
- archive SHA-256: `2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438`
- calibration: `FC1_EMPIRICAL_REST90D_ATR3_H16_S16`

Expected source SHA-256:

- `src/decision/evaluate.js` → `2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d`
- `src/decision/gates.js` → `9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4`
- `src/decision/scoring.js` → `12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89`
- `src/decision/targets.js` → `1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef`

Oracle parity must stay `UNVERIFIED` until:

1. frozen source identity passes, and
2. a non-empty exact golden-vector set passes.

Golden parity must fail on any field mismatch, duplicate snapshot identity, missing/unexpected snapshot identity, or ordered reason-code mismatch.

## Known intentional blocker

The frozen RC1 source/golden vectors are currently not recovered in the repo.

The audit must **not** invent missing RC1 scoring thresholds, reason taxonomy, or decision policy.

Missing source is a legitimate blocker, not permission to reinterpret behavior.

## Audit objectives

### A. Canonical authority boundary

Inspect production code, Gradle modules, scripts and tests.

Try to prove or disprove all of the following:

- only `:engine:market` can construct canonical Market output
- Discovery cannot author READY
- Portfolio cannot change Market setup status
- Alert cannot calculate Market status
- UI cannot calculate Market status
- persistence/transport cannot restore stale data as current READY
- reflection/factory/helper/test-fixture escape hatches do not exist in production

Look for direct and indirect bypasses, not only literal constructor calls.

### B. Fail-closed behavior

Attempt adversarial cases:

- stale data
- AGING data
- UNKNOWN freshness
- recovery states other than ACTIVE
- unresolved gaps
- non-tradable symbol
- required BTC/context missing
- context hard-block
- empty golden vectors
- duplicate vectors
- reordered vectors
- reordered reason codes
- partially matching frozen source
- correct individual sources with wrong supplied archive
- unverified oracle parity

Any ambiguous condition that could produce canonical READY should be treated as a CRITICAL finding.

### C. No-look-ahead / technical correctness

Audit P2A for:

- right-confirmed pivots only
- no future-bar leakage
- swing index correctness after `takeLast(HISTORY_BARS)`
- equality semantics
- one-shot BOS/CHoCH behavior
- both-sides-break precedence
- fakeout semantics
- resistance UNKNOWN/OPEN/KNOWN correctness
- target3/target4 dependency
- ATR normalization and boundary behavior
- exact threshold behavior at 0.1%, 0.05%, +3%, +4%, and 3× ATR

Create adversarial tests where current tests are insufficient.

### D. Oracle identity / parity verifier

Review cryptographic and equality assumptions:

- SHA-256 byte handling
- required source-path matching
- unknown extra files
- path normalization/case sensitivity
- archive-presence semantics
- archive mismatch behavior
- empty vectors
- duplicate expected IDs
- duplicate actual IDs
- missing/unexpected IDs
- exact enum/score/target/reason-code equality
- whether `snapshotId` is a safe golden-vector identity
- whether reason-code ordering truly belongs to frozen parity or needs documented evidence

Flag anything that can accidentally mark parity VERIFIED.

### E. CI integrity

Inspect GitHub Actions and scripts.

Verify:

- acceptance documents cannot claim coverage without executable tests
- all P2B/P2C IDs are machine-enforced
- source-boundary scanners cover all production source roots
- CI checks the actual PR merge commit
- tests cannot pass by comments/string tokens
- Android SDK workflow is stable
- APK build is not mistaken for semantic parity
- no required test task/module is omitted
- green CI cannot set oracle parity VERIFIED by itself

Try to bypass every Python scanner.

### F. Legacy contract debt

There is legacy `MarketDecision` code while v0.9 introduces `CanonicalDecisionSnapshot`.

Audit:

- whether two canonical-looking contracts can diverge
- whether Alert/Portfolio still consume legacy state
- whether legacy state can represent READY independently
- whether migration issue should be blocking before future Portfolio/Alert work
- whether naming creates accidental authority confusion

Do not migrate it in this audit unless a minimal security/correctness fix is necessary.

### G. Portfolio / Execution / Alert readiness

These layers are not the current Market parity target.

Audit only whether existing skeleton code violates ownership boundaries.

Do not implement live trading.

Execution must remain PAPER ONLY.

## Severity rules

Use exactly:

- **CRITICAL** — can incorrectly author/promote canonical Market state, bypass parity/gates, enable non-paper execution, or corrupt authority ownership.
- **MAJOR** — substantial correctness, recovery, parity, data-integrity, or CI-enforcement defect.
- **MINOR** — bounded defect with no current canonical-state escape.
- **NOTE** — maintainability/documentation concern only.

Do not downgrade a real authority bypass because it is “unlikely”.

## Required audit method

1. Read actual production source and tests, not only README/design docs.
2. Run or inspect all CI gates.
3. Add adversarial tests locally/temporarily when needed to prove findings.
4. Compare claims against executable behavior.
5. Search for duplicate implementations and forbidden ownership.
6. Treat comments/docs as non-evidence unless enforced in code/tests.
7. Do not modify `main` during the audit.
8. If proposing a fix, state the smallest safe correction first.

## Required final report

Return a report with these sections:

### 1. Verdict

One of:

- PASS
- PASS WITH MINORS
- BLOCKED
- FAIL

Do not call Market parity PASS while the frozen RC1 oracle is unavailable/unverified.

### 2. Finding summary

```text
CRITICAL: N
MAJOR: N
MINOR: N
NOTE: N
```

### 3. Findings

For every finding include:

- ID
- Severity
- File(s)
- Exact behavior
- Failure scenario
- Why existing tests/CI do or do not catch it
- Minimal correction
- Acceptance test to add

### 4. Architecture verdict

Explicitly state PASS/FAIL for:

- Discovery ownership
- Market ownership
- Portfolio ownership
- Execution PAPER ONLY
- Alert ownership
- UI authority boundary

### 5. P2A verdict

State which technical semantics are executable/proven and which remain uncertain.

### 6. P2B verdict

State whether promotion is truly fail-closed.

### 7. P2C verdict

State separately:

- oracle identity verifier correctness
- golden parity verifier correctness
- actual RC1 parity status

The expected actual RC1 parity status is **UNVERIFIED** until real frozen material is recovered and tested.

### 8. CI verdict

List every workflow/gate checked and whether it can be bypassed.

### 9. Next promotion gate

Give the minimum required work before the project may move from Market-port scaffolding to canonical live Market output.

## Non-negotiable audit principle

A green build is not proof of semantic parity.

A documented rule is not proof of enforcement.

A plausible reimplementation is not frozen RC1 parity.

When evidence is missing, report **UNVERIFIED / BLOCKED**, not an invented PASS.
