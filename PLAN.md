# PLAN.md — manutSosi V2 completion

Baseline branch: `main`
Baseline commit: `60e5de747b141895a11549e698a2cc77894b9228`
Delivery branch: `delivery/v0.10-completion`

Status legend:
- DONE — implementation exists and verification evidence is recorded.
- IN PROGRESS — implementation or verification is incomplete.
- BLOCKED — cannot be completed without missing authoritative material/environment.
- NOT VERIFIED — implementation may exist but required verification has not been run successfully.

## Requirements traceability

| Requirement | Current implementation | Verification required | Status |
|---|---|---|---|
| Discovery finds/ranks candidates without Market authority | lifecycle, PatternDetectorV1, SURGE/volume, MTF, priority, What Changed | unit tests, authority gate, end-to-end integration | PASS — CI #116 @ d74879aa |
| Discovery validates data quality/freshness | `DiscoveryDataQuality` + candidate forwarding gate | stale/missing/insufficient tests + integration | PASS — CI #116 @ d74879aa |
| Market is sole owner READY/WATCH/NO_SETUP/BLOCKED | internal `CanonicalDecisionSnapshot`, P2B promotion gate, `MarketRuntimeAvailability` | authority tests + fail-closed integration | PASS — CI #116 @ d74879aa |
| Oracle parity prerequisite | `OracleParityState`, frozen identity verifier, golden verifier | exact authoritative oracle identity + non-empty golden parity | BLOCKED |
| Canonical Market runtime input → snapshot | runtime gate exists; canonical authoring remains intentionally unavailable while parity is UNVERIFIED | exact frozen parity + evaluator port | BLOCKED (RC1) |
| Portfolio consumes canonical Market decision, cannot mutate state | `PortfolioCanonicalGateway`; raw requests internal; legacy bridge allowlisted only | regression + end-to-end integration | PASS — CI #116 @ d74879aa |
| Supporting Engines are read-only | provenance/freshness/availability contracts + authority boundary | missing/stale tests + module tests | PASS — CI #116 @ d74879aa |
| Backtest prevents future leakage | `ClosedHistoryReplayEngine` exposes only closed historical prefixes | anti-lookahead regression tests | PASS — CI #116 @ d74879aa |
| Execution is simulation only | authorized paper simulator requires Portfolio ALLOWED + matching size/stop | unit/integration + no-live boundary | PASS — CI #116 @ d74879aa |
| Alert follows canonical snapshot | canonical API, freshness suppression, restart memory, local transport; legacy recovery bridge contained | alert/integration/restart tests | PASS — CI #116 @ d74879aa |
| Persistence does not elevate stale snapshot | Room/recovery + `StoredEvidencePolicy` + `RestoredDecisionState` | existing stale/recovery regression + CI | PASS — CI #116 @ d74879aa |
| UI reflects engine state/reasons/limitations | production fixtures removed; injectable `RuntimeUiState` on all tabs | UI unit/static gate + APK build | PASS — CI #116 @ d74879aa |
| Build/static/lint | boundary gates + secret/history scan + module tests + Android lint + APK build configured | GitHub Actions run #116 (35560653769) | PASS |
| Docs/version reflect release | README v0.10 delivery docs; app 0.10.0-rc1-blocked / code 6 | source review + GitHub Actions run #116 (35560653769) | PASS |
| No secrets/live trading | public transport/execution boundaries + full-history secret scanner | GitHub Actions run #116 (35560653769) | PASS |

## Work checklist

### Phase A — baseline and governance
- [x] Inspect README, settings, workflow, app version, architecture contracts, Market/Portfolio/Alert/Execution/Supporting modules.
- [x] Confirm `AGENTS.md`, `PLAN.md`, `DECISIONS.md`, `BLOCKERS.md` were absent at baseline.
- [x] Create delivery branch from verified baseline SHA.
- [x] Run delivery-branch CI after governance files are committed — GitHub Actions run #116 (35560653769) passed on `d74879aa5808fb3391a3961cf5ffea3a673e2015`.

### Phase B — Discovery completion
- [x] Bring pattern detector V1 onto delivery branch after reviewing closed-bar assumptions.
- [x] Bring SURGE/volume/ranking logic only if tests demonstrate no Market authority leakage.
- [x] Add explicit candidate data-quality/freshness fields.
- [x] Add integration contract from Discovery candidate to Market input without setup status.

Acceptance:
- closed/open/stale/missing data behavior tested;
- no Discovery code authors Market status;
- deterministic candidate reasons and timestamps.

### Phase C — Market canonical path
- [x] Preserve P2B fail-closed gate.
- [x] Keep recovered legacy behavioral work non-authoritative; do not use it to set VERIFIED.
- [x] Do not set `OracleParityState.VERIFIED` without authoritative identity + golden verification.
- [x] Build runtime availability path that returns fail-closed outcome when parity is unverified.
- [x] Ensure only `:engine:market` constructs `CanonicalDecisionSnapshot` in production.

Acceptance:
- UNVERIFIED parity cannot yield canonical READY;
- stale/missing/runtime-gap/context failures fail closed;
- canonical snapshot includes provenance and evidence timestamps.

### Phase D — downstream single-contract migration
- [x] Add canonical Portfolio production gateway; legacy bridge remains contained only.
- [x] Add canonical Alert production API; legacy recovery bridge remains contained only.
- [x] Keep legacy adapter only in the existing allowlist; new runtime/execution path cannot consume it.
- [x] Ensure Portfolio decisions remain separate from Market status.

Acceptance:
- one authoritative Market representation for new runtime path;
- no Portfolio/Alert authoring of setup status;
- legacy bridge cannot feed new execution path.

### Phase E — Supporting Engines + Research
- [x] Add source/freshness/availability metadata to Fundamental/Valuation/Sentiment snapshots.
- [x] Fail closed / UNKNOWN on missing or stale supporting data.
- [x] Add replay/backtest engine using closed historical bars only.
- [x] Add anti-lookahead tests; paper execution keeps explicit fee/slippage policy.

Acceptance:
- no future-bar leakage;
- no fabricated metrics;
- reports cite dataset/policy/time range.

### Phase F — Portfolio + Execution + Alert integration
- [x] Wire canonical Market read model → Portfolio decision.
- [x] Wire ALLOWED Portfolio decision → paper execution plan only.
- [x] Add alert persistence/restart dedupe state.
- [x] Add stale snapshot suppression and local/test-only notification transport.

Acceptance:
- Market READY + Portfolio DENIED stays Market READY with no simulated order eligibility;
- no live order code;
- duplicate/restart/stale alerts tested.

### Phase G — UI/runtime states
- [x] Remove production Discovery/chart fixtures and use runtime state.
- [x] Add loading, empty, error, offline, stale, blocked states.
- [x] Show explicit state/reason codes and parity limitations.
- [x] Keep chart as caller-data presentation renderer only; no hardcoded candles.

Acceptance:
- UI does not import Market authoring code;
- no stale result is presented as current;
- fixture data is restricted to previews/tests.

### Phase H — release verification and docs

Verified implementation candidate:
- commit: `d74879aa5808fb3391a3961cf5ffea3a673e2015`
- workflow: GitHub Actions run #116 (35560653769) — SUCCESS
- APK artifact: `manutSosi-V2-debug-apk`
- artifact archive digest: `sha256:3e24b06f1585db4913024636a9a3bda91a0652d17ee21f66461f49b3c3ae1f9f`
- all static gates, full tests, Android lint, APK build and artifact upload passed.

The documentation-status commit made after this evidence must itself receive a green CI run before Level A is declared.
- [x] Run all static boundary gates.
- [x] Run unit/integration/regression tests.
- [x] Run configured Android lint if available; if absent, record explicitly.
- [x] Build debug APK.
- [x] Scan for secrets/live-order endpoints.
- [x] Update README and version only to the level actually verified.
- [x] Update DECISIONS/BLOCKERS with final evidence.

## Completion levels

### Level A — COMPLETE-EXCEPT-BLOCKED

May be declared only when:
- every non-RC1 implementation item above is DONE;
- the latest delivery-branch commit has a fully green CI run covering static gates, tests, lint and APK;
- every remaining BLOCKED item is explicitly tied to the frozen RC1 artifact/evaluator and documented in BLOCKERS.md;
- there is no unexplained CI-pending or unverified item.

Level A does **not** permit canonical READY authoring while oracle parity is UNVERIFIED.

### Level B — FINAL

Requires all Level A conditions plus:
- exact frozen RC1 identity verification;
- non-empty frozen-oracle vectors;
- exact Kotlin evaluator vector parity;
- computed `OracleParityState.VERIFIED` from the verifier chain.

No behavioral substitute, caller flag, fixture, or manual assertion may promote Level B.
