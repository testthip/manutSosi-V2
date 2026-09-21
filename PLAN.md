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
| Discovery finds/ranks candidates without Market authority | `:engine:discovery` lifecycle, PatternCandidate, MTF alignment, What Changed | unit tests, authority gate, integration feed to Market | IN PROGRESS |
| Discovery validates data quality/freshness | closed-bar transport/recovery exists; Discovery freshness contract not yet wired | integration tests with missing/stale data | IN PROGRESS |
| Market is sole owner READY/WATCH/NO_SETUP/BLOCKED | internal `CanonicalDecisionSnapshot`, authority gate, P2B fail-closed promotion | authority tests + canonical runtime integration | IN PROGRESS |
| Oracle parity prerequisite | `OracleParityState`, frozen identity verifier, golden verifier | exact authoritative oracle identity + non-empty golden parity | BLOCKED |
| Canonical Market runtime input → snapshot | technical core exists; no runtime evaluator wiring in main | integration tests and canonical snapshot tests | IN PROGRESS |
| Portfolio consumes canonical Market decision, cannot mutate state | Portfolio V1 risk engine exists; legacy `PortfolioView(MarketDecision)` remains | canonical adapter migration + regression tests | IN PROGRESS |
| Supporting Engines are read-only | Fundamental, Valuation, Sentiment, Research modules + boundary gate | source/freshness metadata + missing-data tests + runtime integration | IN PROGRESS |
| Backtest prevents future leakage | Research currently stores report metrics only | executable replay/backtest engine with closed-bar/no-lookahead tests | IN PROGRESS |
| Execution is simulation only | `:engine:execution` paper simulator + no-live boundary gate | unit/integration tests from Portfolio output | IN PROGRESS |
| Alert follows canonical snapshot | Alert V2 transition/dedupe/cooldown exists; legacy `AlertInput(MarketDecision)` remains | canonical migration, restart recovery, stale suppression tests | IN PROGRESS |
| Persistence does not elevate stale snapshot | Room/recovery journal + STORED/NOT CURRENT behavior | stale-recovery regression/integration tests | IN PROGRESS |
| UI reflects engine state/reasons/limitations | current DISCOVER/PORT/ALERTS are fixtures/placeholders | runtime view model, loading/empty/error/offline/stale UI tests | IN PROGRESS |
| Build/static/lint | GitHub Actions runs design gates, module tests, APK build | successful delivery-branch CI plus lint/static task if configured | NOT VERIFIED |
| Docs/version reflect release | README still opens as v0.8 candidate; app version 0.9.0-dev | update after verified scope is final | IN PROGRESS |
| No secrets/live trading | public Binance-only transport and execution boundary gates exist | repository scan/static gates | NOT VERIFIED |

## Work checklist

### Phase A — baseline and governance
- [x] Inspect README, settings, workflow, app version, architecture contracts, Market/Portfolio/Alert/Execution/Supporting modules.
- [x] Confirm `AGENTS.md`, `PLAN.md`, `DECISIONS.md`, `BLOCKERS.md` were absent at baseline.
- [x] Create delivery branch from verified baseline SHA.
- [ ] Run delivery-branch CI after governance files are committed.

### Phase B — Discovery completion
- [ ] Bring pattern detector V1 onto delivery branch after reviewing closed-bar assumptions.
- [ ] Bring SURGE/volume/ranking logic only if tests demonstrate no Market authority leakage.
- [ ] Add explicit candidate data-quality/freshness fields.
- [ ] Add integration contract from Discovery candidate to Market input without setup status.

Acceptance:
- closed/open/stale/missing data behavior tested;
- no Discovery code authors Market status;
- deterministic candidate reasons and timestamps.

### Phase C — Market canonical path
- [ ] Preserve P2B fail-closed gate.
- [ ] Integrate recovered legacy HTML behavioral evidence as non-authoritative compatibility evidence only.
- [ ] Do not set `OracleParityState.VERIFIED` without authoritative identity + golden verification.
- [ ] Build runtime evaluator path that returns fail-closed outcome when parity is unverified.
- [ ] Ensure only `:engine:market` constructs `CanonicalDecisionSnapshot`.

Acceptance:
- UNVERIFIED parity cannot yield canonical READY;
- stale/missing/runtime-gap/context failures fail closed;
- canonical snapshot includes provenance and evidence timestamps.

### Phase D — downstream single-contract migration
- [ ] Replace legacy Portfolio read path with canonical Market read contract.
- [ ] Replace legacy Alert read path with canonical Market read contract.
- [ ] Keep legacy adapter only if needed by existing recovery tests; mark exact scope and removal gate.
- [ ] Ensure Portfolio decisions remain separate from Market status.

Acceptance:
- one authoritative Market representation for new runtime path;
- no Portfolio/Alert authoring of setup status;
- legacy bridge cannot feed new execution path.

### Phase E — Supporting Engines + Research
- [ ] Add source/freshness/availability metadata to Fundamental/Valuation/Sentiment snapshots.
- [ ] Fail closed / UNKNOWN on missing or stale supporting data.
- [ ] Add replay/backtest engine using closed historical bars only.
- [ ] Add anti-lookahead tests and explicit fee/slippage assumptions.

Acceptance:
- no future-bar leakage;
- no fabricated metrics;
- reports cite dataset/policy/time range.

### Phase F — Portfolio + Execution + Alert integration
- [ ] Wire canonical Market read model → Portfolio decision.
- [ ] Wire ALLOWED Portfolio decision → paper execution plan only.
- [ ] Add alert persistence/restart dedupe state.
- [ ] Add stale snapshot suppression and local/test-only notification transport.

Acceptance:
- Market READY + Portfolio DENIED stays Market READY with no simulated order eligibility;
- no live order code;
- duplicate/restart/stale alerts tested.

### Phase G — UI/runtime states
- [ ] Replace production fixture READY/WATCH rows with runtime view state.
- [ ] Add loading, empty, error, offline, stale, blocked states.
- [ ] Show evidence/reason codes/provenance limitations.
- [ ] Keep presentation-only chart behavior.

Acceptance:
- UI does not import Market authoring code;
- no stale result is presented as current;
- fixture data is restricted to previews/tests.

### Phase H — release verification and docs
- [ ] Run all static boundary gates.
- [ ] Run unit/integration/regression tests.
- [ ] Run configured Android lint if available; if absent, record explicitly.
- [ ] Build debug APK.
- [ ] Scan for secrets/live-order endpoints.
- [ ] Update README and version only to the level actually verified.
- [ ] Update DECISIONS/BLOCKERS with final evidence.

## Completion rule

The project is not declared complete while any mandatory item above is BLOCKED or NOT VERIFIED. A proven missing authoritative oracle may remain a blocker; in that case the delivery must explicitly remain fail-closed and must not claim canonical READY capability.
