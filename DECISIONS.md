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


## D-007 — Canonical downstream gateways replace raw setup-state inputs for new runtime paths
Decision: new Portfolio and Alert production entry points consume `CanonicalDecisionSnapshot`; raw Portfolio request types and raw Alert market views are internal policy details.

Alternatives considered:
- keep public `SetupStatus` request constructors;
- delete all legacy `MarketDecision` code immediately;
- add canonical gateways while retaining the legacy recovery bridge under the existing allowlist.

Chosen: canonical gateways + contained legacy bridge.

Reason: it removes new split-brain paths without breaking older recovery tests before exact RC1 parity is available.

Verification: `CanonicalDownstreamGateTest`, authority scanner, end-to-end integration tests.

## D-008 — UI production paths contain no market/setup fixtures
Decision: remove hardcoded Discovery READY/WATCH rows and hardcoded chart candles from production UI. All tabs render an explicit `RuntimeUiState` and reason code.

Alternatives considered:
- retain clearly labelled fixtures;
- hide fixtures behind debug flags;
- remove them from production and make runtime state injectable.

Chosen: injectable runtime states with no production fixture data.

Reason: the delivery requirement forbids fabricated current-looking results and requires explicit loading/empty/error/offline/stale/blocked behavior.

Verification: UI boundary scanner, `RuntimeUiStateTest`, `DeliveryUiStateTest`.

## D-009 — Alert freshness is supplied as a centralized contract
Decision: canonical Alert evaluation requires explicit `Freshness`; any value other than `FRESH` is suppressed with `STALE_CANONICAL_SNAPSHOT`.

Alternatives considered:
- invent an Alert-specific age timeout;
- infer freshness from status;
- consume the existing centralized freshness result.

Chosen: consume centralized `Freshness`.

Reason: avoids duplicating or inventing market-data aging policy inside Alert.

Verification: `CanonicalAlertIntegrationTest`, restart-memory tests, local transport tests.

## D-010 — Restart alert memory is fail-closed
Decision: persisted dedupe memory is versioned and age-bounded. Missing/expired/invalid state primes the first fresh canonical snapshot without emitting an alert.

Reason: prevents a process restart from replaying a stale READY alert while retaining deterministic transition behavior after priming.

Verification: `AlertMemoryPersistencePolicyTest` and `CanonicalAlertIntegrationTest`.

## D-011 — Secret scanning covers current files and delivery-branch history
Decision: CI performs a credential-pattern scan across tracked text files and every commit after the merge-base with `origin/main`. Checkout uses full history.

Reason: branch-history verification cannot be truthful with a shallow checkout.

Verification: `scripts/check-secrets.py` CI gate.

## D-012 — RC1 parity can only be computed by a fixed repository-owned chain
Decision: the parity harness has no caller override for VERIFIED. It requires exact frozen identity, executes the verified JS source itself, invokes a fixed repository-owned Kotlin runner, and compares non-empty normalized vectors exactly.

Current limitation: the exact Kotlin RC1 evaluator is intentionally unavailable until frozen-oracle recovery/porting; the fixed Kotlin runner therefore fails closed.

Reason: accepting caller-supplied expected output or behavioral-compatibility output as authoritative could create false parity.

Verification: `scripts/verify-rc1-parity.py --check-harness` in CI; actual FINAL verification remains blocked by B-001.


## D-013 — v0.10 artifact identity explicitly records the RC1 blocker
Decision: set Android `versionName = "0.10.0-rc1-blocked"` and `versionCode = 6`.

Alternatives considered:
- `0.10.0`, which could imply FINAL;
- retain `0.9.0-dev`, which no longer describes the delivered non-RC1 scope;
- a v0.10 identity that explicitly states the unresolved parity gate.

Chosen: `0.10.0-rc1-blocked`.

Reason: the non-RC1 delivery scope is v0.10, while canonical READY is still prohibited until exact RC1 parity is verifier-computed.

Verification: required historical acceptance ID `V09-P2D-009` is retained and now asserts the v0.10 delivery identity; GitHub Actions run #116 passed the updated acceptance check, tests, lint and APK build.
