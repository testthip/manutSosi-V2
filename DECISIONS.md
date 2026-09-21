# DECISIONS.md — manutSosi V2

## D-001 — Preserve existing project and technology
Decision: continue in `testthip/manutSosi-V2` using Kotlin, Android/Jetpack Compose and the existing Gradle module layout.

Reason: matches the repository architecture and avoids unnecessary migration risk.

Impact: new functionality must fit existing modules or add narrowly scoped modules only.

Verification: `settings.gradle.kts`, module build files, Android app build.

## D-002 — Market remains sole setup-state authority
Decision: only `:engine:market` may construct canonical READY/WATCH/NO_SETUP/BLOCKED state.

Alternatives rejected:
- allowing Discovery/Portfolio/UI to infer READY;
- using supporting-engine ratings as setup state.

Reason: prevents split-brain decision representations.

Verification: authority static gate plus module tests.

## D-003 — Do not reinterpret oracle parity
Decision: `OracleParityState.VERIFIED` retains its existing strict meaning. The recovered legacy HTML bundle may be used as behavioral compatibility evidence, but it does not by itself satisfy the existing frozen-source identity gate.

Reason: the original pre-bundle frozen source hashes remain unavailable. Lowering the meaning of VERIFIED would weaken an established safety gate.

Impact: canonical READY remains fail-closed until authoritative parity evidence satisfies the existing gate, unless the project specification is formally versioned to a new policy with a separate gate in a future decision.

Verification: P2B gate tests, frozen identity verifier, golden verifier.

## D-004 — Keep paper execution isolated
Decision: execution remains simulation-only and may consume only an explicit Portfolio ALLOWED result in the completed runtime path.

Reason: project scope excludes real trading.

Verification: execution boundary scanner and integration tests.

## D-005 — No fabricated supporting data
Decision: Fundamental/Valuation/Sentiment/Research outputs must carry availability/source/freshness metadata; absent data results in UNKNOWN/UNAVAILABLE rather than invented numbers.

Reason: traceability and fail-closed requirements.

Verification: missing/stale data tests and UI state tests.

## D-006 — Remote repository status limitation
Decision: because the available private-repo connector exposes repository/branch/commit/PR state but not a local working-tree `git status`, preserve user work by creating a new branch from an explicit `main` SHA and never rewriting existing branches.

Reason: prevents accidental overwrite while being honest about what was inspected.

Verification: delivery branch base SHA recorded in PLAN.md.
