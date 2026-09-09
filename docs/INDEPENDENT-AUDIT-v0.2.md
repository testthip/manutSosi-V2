# manutSosi V2 — Native Android Skeleton v0.2
## Independent Architecture & Contract Audit (Step-4 Design Gate)

Audit basis: `manutSosi-V2-Native-Android-Skeleton-v0.2.zip`, actual repository contents (not summaries). Files inspected: `docs/TECHNICAL-DESIGN-v0.1.md`, `docs/TECHNICAL-DESIGN-v0.2-DELTA.md`, `docs/ACCEPTANCE-TESTS-v0.1.md`, `docs/ACCEPTANCE-TESTS-v0.2.md`, `app/src/main/java/com/manutsosi/v2/contract/V02Contracts.kt`, `app/src/main/java/com/manutsosi/v2/model/Contracts.kt`, `app/src/test/java/com/manutsosi/v2/contract/V02DesignGateTest.kt`, `app/src/test/java/com/manutsosi/v2/ArchitectureContractTest.kt`, `.github/workflows/android-build.yml`, `app/src/main/java/com/manutsosi/v2/ui/ManutSosiApp.kt`, `app/src/main/java/com/manutsosi/v2/system/MockSystemState.kt`, `settings.gradle.kts`, `app/build.gradle.kts`.

---

## 0. Headline finding

The v0.2 delta document makes ten "locked" architectural claims. The acceptance matrix (`ACCEPTANCE-TESTS-v0.2.md`) enumerates 30 discrete test IDs (`BUD-001..010`, `RET-001..010`, `REC-001..010`) plus a v0.1 matrix of 8 architecture rules and 10 market rules. Only a small minority of these IDs have an actual Kotlin assertion behind them:

| Matrix | IDs documented | IDs with a real test | Coverage |
|---|---|---|---|
| v0.2 Budget (BUD) | 10 | 4 (001–004) | 40% |
| v0.2 Retention (RET) | 10 | 2 (003, 006) + 1 untagged invariant | ~20–30% |
| v0.2 Recovery (REC) | 10 | 2 (006, 007) | 20% |
| v0.1 Architecture | 8 | 1 (001) | 12.5% |
| v0.1 Market | 10 | 0 (one unlabeled vocabulary test exists but maps to no ID) | 0% |

CI (`android-build.yml`) runs `gradle :app:testDebugUnitTest` and will correctly stop the pipeline (no artifact, no APK) if any *existing* test fails — that half of the fail-closed claim is real. But the gate is only as strong as what it tests, and roughly three-quarters of the documented contract surface has no test to fail. A green CI run currently proves that 8–9 narrow assertions hold; it does not prove the ten "locked deltas" in the design doc, several of which (gap-detection, rebuild/version composition, migration safety, budget backoff timing) have **no corresponding code at all**, not even an un-tested stub type.

This is the controlling issue behind most of the findings below.

---

## 1. Findings by audit question

### Q1 — Budget priority sufficiency (P2/P3 vs P0/P1 starvation)

**MAJOR.** `BudgetAdmissionPolicy.allowed()` (`V02Contracts.kt:57-64`) is a pure, stateless per-call admission check keyed only on the *current* `BudgetPressure` value. It says nothing about:
- what causes `NORMAL → PRESSURED → CRITICAL` transitions (no consumption/quota model exists in the contract at all),
- whether P0/P1 have a reserved quota carved out of the budget independent of P2/P3 consumption, or
- ordering/preemption when a P0 request arrives while a P3 flood is already in flight and has already pushed pressure toward `EXHAUSTED`.

A P3 flood that consumes budget quickly enough to reach `EXHAUSTED` before a P0 recovery request is even issued will legally block that P0 request under the current contract (see Q2) — `allowed()` alone cannot prevent this because it has no concept of reservation, only a coarse global gate. `BUD-007` ("P3 flood cannot starve P0") and `BUD-008` ("P2 flood cannot prevent canonical recovery") are documented acceptance criteria with **zero implementing code or test**.

- **Affected file/contract:** `V02Contracts.kt` — `BudgetAdmissionPolicy`.
- **Failure scenario:** Discovery (P2) or a non-critical background task (P3) issues a burst of requests immediately before an OEM process-kill; by the time recovery starts and requests P0 access, pressure is already `CRITICAL`/`EXHAUSTED` purely from P2/P3 consumption, and P0 is denied or delayed with no reserved capacity to fall back on.
- **Why current tests wouldn't catch it:** `V02DesignGateTest` only asserts the static truth table (`BUD-001..004`); there is no test that models consumption over time or reservation, so a starvation regression cannot fail any existing test.
- **Minimal correction:** Add a reservation concept to the budget contract — e.g., a `reservedForP0P1: Int` quota that P2/P3 admission checks against, independent of the coarse pressure enum, or a documented invariant that pressure-state transitions are computed *after* P0/P1 consumption is deducted first.
- **Acceptance test to add:** `BUD-007`/`BUD-008` as executable tests: simulate N P2/P3 admissions consuming budget, then assert a subsequent P0 request is still admitted under a defined reservation rule.

### Q2 — EXHAUSTED/BACKING_OFF semantics vs required recovery behavior

**MAJOR.** `BudgetAdmissionPolicy.allowed()` denies **every** priority, including `P0_RECOVERY`, when pressure is `EXHAUSTED` or `BACKING_OFF` (line 62). Read literally against Binance's rate-limit model this is arguably the *correct* fail-closed choice — sending anything while already exhausted risks an IP ban, which would be far worse for recovery than a delay. But the contract stops there: there is no modeled transition back out of `EXHAUSTED`/`BACKING_OFF` (no timer, no window-reset event type, no function consuming "authoritative window/server state" as `BUD-010` requires), and no explicit link from budget-reset back into the recovery state machine (`RecoveryState`) to resume `RECONCILING`. As written, a system that enters `EXHAUSTED` during an active recovery has a *safe* halt but an **unbounded, contractually unverified halt** — nothing in the repository proves recovery ever resumes.

- **Affected file/contract:** `V02Contracts.kt` — `BudgetAdmissionPolicy`, `BudgetPressure`, `RecoveryState` (no linking type exists).
- **Failure scenario:** Recovery begins after an OEM kill, immediately needs REST calls to reconcile missing candles, but the budget was already `EXHAUSTED` from prior activity. Recovery is correctly blocked from making unsafe calls (good), but nothing in the codebase specifies when/how it is un-blocked, so the app can remain `RECOVERY_REQUIRED`/`DEGRADED` indefinitely with no code path proven to resume it.
- **Why current tests wouldn't catch it:** `BUD-004` only proves the block is total; there is no test (and no code) for the resume path, so an implementation that never resumes still passes CI.
- **Minimal correction:** Add an explicit `BudgetWindowReset` (or similar) event/contract that (a) is driven only by authoritative server-provided window state (per `BUD-010`), (b) has a defined function transitioning `BudgetPressure` back toward `NORMAL`/`PRESSURED`, and (c) is wired to re-trigger `RecoveryState.RECONCILING` if recovery was pending when exhaustion hit.
- **Acceptance test to add:** `BUD-010` and a new `REC` test: "recovery resumes automatically once budget window resets," asserting the state machine re-enters `RECONCILING` without manual intervention.

### Q3 — Retention/version contracts preventing mixed old/new rolling windows

**MAJOR.** `MetricVersionPolicy.classify()` correctly flags a full-identity mismatch as `STALE_VERSION` (tested in `RET-003`), and `DerivedMetricIdentity` correctly bundles `algorithmVersion`/`windowVersion`/`sourceDataVersion`. This is sound for a *single* metric read in isolation. But the contract has no type or rule governing **composition** — e.g., what happens when a consumer reads two related metrics (say, an RVOL percentile and its underlying candle window) whose identities were computed under different `RetentionPolicy.policyVersion`s. `RET-008` ("mixed metric versions rejected") is documented but has no corresponding contract function or test; nothing currently prevents a caller from combining a `VALID` metric computed under policy v1 with another `VALID` metric computed under policy v2 for the same symbol/timeframe.

- **Affected file/contract:** `V02Contracts.kt` — `MetricVersionPolicy`, `RetentionPolicy` (no cross-metric consistency check exists).
- **Failure scenario:** A retention-policy upgrade changes window length; some symbols' cached metrics are recomputed and marked with the new `windowVersion`, others (rarely-touched symbols) are not yet rebuilt. A consumer reading "the metric for symbol X" and "the correlated metric for symbol Y" for a cross-sectional calculation (e.g. RVOL ranking across a watchlist) silently mixes pre- and post-migration windows because each individual read reports `VALID` — the mismatch is only visible across reads, which nothing checks.
- **Why current tests wouldn't catch it:** All existing tests operate on a single `DerivedMetricIdentity` comparison; no test constructs two `VALID` values with divergent identities and asserts a composition-level rejection, because no such rejection function exists to test.
- **Minimal correction:** Add a `MetricVersionPolicy.classifyBatch(values: List<DerivedMetricValue>): DerivedMetricState` (or similar) that requires all `windowVersion`/`sourceDataVersion` fields to agree across a batch before any cross-metric computation proceeds, else returns `STALE_VERSION` for the batch.
- **Acceptance test to add:** `RET-008` as an executable test: two `VALID` metrics with differing `windowVersion` for the same symbol → batch classification must reject, not silently combine.

### Q4 — Can partial derived-data rebuilds become visible as valid?

**MAJOR** (contract-level gap, not yet a proven bug because no persistence layer exists yet). `RebuildCheckpoint.mayActivate()` is a correct, well-tested gate (`RET-006`) for the checkpoint type itself. The problem is that `DerivedMetricValue.state` and `RebuildCheckpoint` are two **independent** data types with no contract tying them together. Nothing in the code prevents a `DerivedMetricValue` with `state = VALID` from being read by a consumer while a `RebuildCheckpoint` for the same `DerivedMetricIdentity` is simultaneously incomplete (`complete = false`). The "atomicity" claim in the design doc (`item 4`) is currently enforced only *within* the checkpoint type's own boolean logic, not across the read path that actually matters.

- **Affected file/contract:** `V02Contracts.kt` — `DerivedMetricValue`, `RebuildCheckpoint` (no unifying invariant).
- **Failure scenario:** A rebuild is triggered for symbol X; the old `DerivedMetricValue(state = VALID)` row is still present and readable by Discovery/Alert consumers throughout the rebuild, because nothing marks it `REBUILDING` at the moment work starts, or nothing prevents a race where the writer flips `state` to `VALID` optimistically before `mayActivate()` is actually checked against the checkpoint. Since there's no Room/DB layer yet, this is a *forward-looking* contract gap: it must be closed at the contract level before Step 4 writes the actual persistence code, or the persistence implementation will have no invariant to honor.
- **Why current tests wouldn't catch it:** `RET-006` only tests `RebuildCheckpoint.mayActivate()` in isolation; there is no test asserting that a `DerivedMetricValue` cannot report `VALID` while its corresponding checkpoint is incomplete, because no code links the two types.
- **Minimal correction:** Either (a) fold rebuild status into `DerivedMetricValue` itself (single source of truth: `state = REBUILDING` *is* the only legal state while a checkpoint exists incomplete, and the transition to `VALID` is only permitted by the same code path that checks `mayActivate()`), or (b) add an explicit invariant function `RebuildInvariant.isVisibleAsValid(value, checkpoint): Boolean` that all read paths must call.
- **Acceptance test to add:** `RET-006` extended / new `RET-011`: given a `DerivedMetricValue(state=VALID)` and an associated incomplete `RebuildCheckpoint` for the same identity, the unified visibility check must return false.

### Q5 — Can restored STALE READY masquerade as current READY?

**MINOR-MAJOR (mixed).** The core guard is sound and tested: `RestoredDecisionState.mayPresentAsCurrentReady()` (`REC-006`) requires `FRESH` **and** `ACTIVE` simultaneously, so a stale or recovery-pending READY is correctly blocked. Two secondary issues remain:

1. `setupStatus: String` is stringly typed even though the codebase already has a proper `com.manutsosi.v2.model.SetupStatus` enum. A typo ("Ready", "READY " with trailing space) fails closed today (any non-exact match returns false), so this is not unsafe, but it is a latent correctness/maintainability defect — MINOR.
2. There is no function anywhere in the repository that actually *computes* `Freshness` from timestamps (`computedThroughMs` exists on `DerivedMetricValue`, not on `RestoredDecisionState`). The enum (`FRESH/AGING/STALE/UNKNOWN`) is declared but its thresholds and derivation rule are entirely unspecified — this is a real gap, not cosmetic, because "restored READY is not current READY until freshness gates pass" (design doc item 7) is unverifiable until freshness itself has a testable definition — MAJOR.

- **Affected file/contract:** `V02Contracts.kt` — `RestoredDecisionState`; missing `FreshnessPolicy`/`FreshnessCalculator` type entirely.
- **Failure scenario:** Once a real implementation is written, the freshness threshold (e.g., "STALE if computed more than 2 candle-intervals ago") will be invented ad hoc inside transport/UI code rather than governed by a contract, and could differ between the recovery path and the live path, allowing the two to disagree about what counts as "fresh" — one of the exact classes of bug this design gate exists to prevent.
- **Why current tests wouldn't catch it:** `REC-006` only supplies `Freshness.STALE` as a literal test input; nothing tests how that value is derived from real timestamps, because no derivation function exists.
- **Minimal correction:** Use `SetupStatus` enum instead of `String` in `RestoredDecisionState`. Add a `FreshnessPolicy.classify(nowMs, computedThroughMs, timeframe): Freshness` function with explicit, testable thresholds.
- **Acceptance test to add:** New `REC` test asserting `FreshnessPolicy.classify` boundary behavior (e.g., exactly at threshold vs. one unit past it), plus a compile-time type test that `RestoredDecisionState.setupStatus` is `SetupStatus`, not `String`.

### Q6 — Recovery alert suppression: duplicate READY or missed WATCH→READY?

**MAJOR.** `RecoveryAlertPolicy.shouldEmitReady()` is individually correct and covers exactly two literal cases (`REC-007`, and the untagged "reconciled WATCH→READY after normal mode resumes" test). The real risk is not in this function's internal logic — it's that the function is a pure, stateless policy with no accompanying **orchestration contract** describing:
- what supplies `previousStatus` after a recovery episode (is it the true last-known pre-outage status, or can it be reset/lost during the outage?),
- exactly when `AlertRecoveryMode` flips from `RECOVERY_SUPPRESSED` back to `NORMAL` relative to reconciliation completing, and
- what happens to a legitimate `WATCH → READY` transition that occurred *during* the outage and was correctly reconstructed (`REC-008`) if the mode flip and the "diff against previous status" don't happen in the right order.

Nothing in the repository specifies this sequencing as a contract type, so `REC-008` ("WATCH→READY during downtime can be reconstructed after reconciliation") and `REC-009` ("invalidation during downtime is surfaced") are **untested and, more importantly, unimplemented as contracts** — the only artifact is one line of prose in the design doc.

- **Affected file/contract:** `V02Contracts.kt` — `RecoveryAlertPolicy`; missing orchestration type (e.g., `RecoveryAlertOrchestrator`) entirely.
- **Failure scenario A (missed alert):** During an outage, price moves WATCH→READY. Recovery reconciles this correctly, but if the code that flips `AlertRecoveryMode` back to `NORMAL` does so *before* re-evaluating `previousStatus` against the reconciled status (e.g., it naively sets `previousStatus = reconciledStatus` as part of "clearing" recovery state), `shouldEmitReady(NORMAL, "READY", "READY")` returns `false` — the legitimate transition alert is silently lost.
- **Failure scenario B (duplicate alert):** If `previousStatus` is instead reset to `null`/`WATCH` incorrectly for a symbol that was already READY before the outage, the same reconciled READY could re-fire even though nothing changed.
- **Why current tests wouldn't catch it:** All existing tests hand-supply both `previousStatus` and `reconciledStatus` as literals; there is no test exercising the state transition that produces those two values from an actual recovery episode, because that transition has no implementing code yet.
- **Minimal correction:** Introduce an explicit `RecoveryAlertState` type that stores the last-alerted status *before* recovery began, persists it through the outage (unaffected by any mode changes), and only feeds it to `shouldEmitReady` once, at the exact moment reconciliation completes and mode flips to `NORMAL`.
- **Acceptance test to add:** `REC-008` and `REC-009` as executable tests simulating a full outage→reconcile cycle and asserting exactly one alert fires for a genuine transition and zero for a no-op restore.

### Q7 — Is Android/OEM process-kill recovery architecturally sufficient?

**CRITICAL.** The entire recovery pipeline described in design-doc item 6 (`restore → mark stale/recovery-required → REST reconcile missing closed candles → recompute → reconnect WS → ACTIVE`) exists **only as prose**. The only code artifacts are the `RecoveryState` enum (five labels, no transition function) and the two narrow policy functions covered above. Of the ten `REC-*` acceptance criteria, eight (`REC-001..005`, `REC-008..010`) — including gap detection, idempotent duplicate-candle handling, unresolved-gap blocking of canonical evaluation, and recovery-network-failure handling — have **no corresponding contract type, function, or test** anywhere in the repository.

- **Affected file/contract:** `V02Contracts.kt` — `RecoveryState` (bare enum only); no gap-detection, no idempotency-key, no reconciliation-sequencing type exists.
- **Failure scenario:** After an OEM kill of arbitrary duration, the app restarts, correctly marks state as not-`ACTIVE` (enum exists for that), but there is no defined algorithm for identifying *which* closed candles were missed, no idempotency contract for re-fetching a candle that was already partially reconciled before a second kill, and no rule blocking canonical (Market Engine) evaluation while a gap is unresolved. All of these are exactly the conditions under which a wrong or duplicated READY could reach the user — the single failure mode this whole design gate exists to prevent — yet none of it is represented in code.
- **Why current tests wouldn't catch it:** There is no code to fail; a reviewer relying on "tests are green" would have no signal that this is missing, because the acceptance doc lists the IDs as if they were covered by the same gate that covers `REC-006`/`REC-007`.
- **Minimal correction:** Before Step 4, add explicit contract types for: (a) a gap-detection function (`CandleGapPolicy.detect(lastKnownCloseMs, nowMs, timeframe): List<MissingCandleWindow>`), (b) an idempotency key for REST-fetched candles (e.g., `candleId` or `(symbol, timeframe, openTimeMs)` uniqueness), and (c) a canonical-evaluation gate (`CanonicalEvaluationGate.mayEvaluate(recoveryState, unresolvedGaps): Boolean`) that Market Engine must consult.
- **Acceptance test to add:** `REC-001` through `REC-005`, `REC-010` as executable tests against the new types above — at minimum, one test per ID before this can be called "covered."

### Q8 — Are the acceptance tests machine-enforceable or merely documentary?

**CRITICAL** (this is the umbrella finding — see §0). Concretely: 8 of 30 v0.2 IDs and 1 of 18 v0.1 IDs have a runnable JUnit assertion. The remainder are markdown bullets with no code behind them. This matters because the design doc's own "machine gate" clause reads: *"`STEP_4_ALLOWED = true` only when architecture and v0.2 contract tests pass."* As written and as implemented, that clause is true only in the narrowest, literal sense — the tests that exist do pass or fail mechanically — but it creates a false impression of completeness, since "all documented tests pass" and "all documented tests exist" are being conflated.

- **Affected file/contract:** `docs/ACCEPTANCE-TESTS-v0.2.md` vs. `V02DesignGateTest.kt` / `ArchitectureContractTest.kt` (coverage delta).
- **Failure scenario:** A future contributor or reviewer sees `:app:testDebugUnitTest` green in CI and reasonably infers the 30 acceptance criteria are enforced, greenlighting Step 4 Binance transport work against contracts that in fact don't yet constrain 20+ of the documented behaviors.
- **Why current tests wouldn't catch it:** By construction — the gap is the absence of tests, not a failing test.
- **Minimal correction:** Either (a) implement the missing IDs as real tests before declaring the gate passed, or (b) if some are genuinely out of scope for v0.2 (e.g., true Room migration tests before Room exists), explicitly mark them `DEFERRED` in the acceptance doc with a stated reason, so "documented but not yet enforced" is visible rather than implied to be covered.
- **Acceptance test to add:** N/A — this finding *is* "add the missing acceptance tests," itemized above per question.

### Q9 — Can Discovery/Alert/Portfolio/UI/transport manufacture canonical Market READY?

**CRITICAL.** `SetupStatus` (`model/Contracts.kt:4`) is a plain public enum in the single `:app` Gradle module (confirmed via `settings.gradle.kts` — only `include(":app")`; the `architecture/engine/*` and `architecture/feature/*` directories are placeholder folders containing only `.gitkeep-note` files, not real modules). There is **no compiler-enforced boundary** — no `internal` visibility scoped to a market-engine module, no sealed factory, no interface segregation — preventing any class anywhere in the codebase from writing `SetupStatus.READY` directly, e.g. into a `ChangeItem`. The only enforcement mechanism that exists is a single unit test (`V2-ARCH-001`) checking that the *unrelated* `DiscoverySignal` enum doesn't itself contain a literal member named `READY` — this does not test, and cannot detect, Discovery (or Alert, Portfolio, UI, or future transport code) constructing `SetupStatus.READY` through any other code path. The authority rule ("Only Canonical Market Engine may author this in production," `model/Contracts.kt:3`) is presently a comment, not a contract.

- **Affected file/contract:** `model/Contracts.kt` — `SetupStatus`; `settings.gradle.kts` (single-module structure).
- **Failure scenario:** An Alert Engine implementation, written under time pressure during Step 4+ and operating in the same module/package space with full visibility, directly sets `marketStatus = SetupStatus.READY` on a `ChangeItem` based on its own heuristic (e.g., "three consecutive SURGE signals implies READY") without ever routing through Market Engine. Nothing compiles-out or test-fails this, because `SetupStatus.READY` is a public constructor call available to any file in the project.
- **Why current tests wouldn't catch it:** `V2-ARCH-001` tests a different enum entirely; there is no test that exercises cross-module authorship of `SetupStatus`, and there is no module boundary for such a test to even meaningfully assert against yet.
- **Minimal correction:** Before Step 4, either (a) split the project into real Gradle modules (`:engine:market`, `:feature:discover`, `:feature:alerts`, etc., matching the placeholder folders already present) and make `SetupStatus` constructors reachable only from `:engine:market` via Kotlin module visibility, or (b) short of a full module split, wrap `SetupStatus` authorship behind a single factory (e.g., `MarketDecision` sealed interface with a `private constructor` and a companion `of(...)` function only callable from a designated package, enforced via a lint rule or an architecture test using a reflection/bytecode scanner (e.g., Konsist/ArchUnit) that fails if any class outside the market-engine package references `SetupStatus.READY`).
- **Acceptance test to add:** `V2-ARCH-004` (Portfolio cannot change Market setup status) and equivalent Discovery/Alert/UI/transport variants, implemented as static-analysis architecture tests (e.g., via Konsist), not just enum-shape checks.

### Q10 — Does GitHub Actions truly act as a fail-closed Step-4 gate?

**MAJOR** (mechanically sound, substantively hollow given Q8). The workflow (`android-build.yml`) runs `testDebugUnitTest` before `assembleDebug` and artifact upload, with no `continue-on-error`, so a failing test genuinely blocks the APK build and artifact — that half of "fail-closed" is real and correctly ordered. Two caveats:
1. Nothing in the repo (nor could anything in the zip) enforces that this workflow is a *required* status check on `main` — that lives in GitHub repository branch-protection settings, outside version control, and cannot be verified from the zip alone. This is a NOTE-level operational action item, not a code defect.
2. More substantively: since the workflow's only gate is "do the existing tests pass," and (per Q8) the existing tests cover a minority of the documented contract surface, a green run is a much weaker signal than the design doc's "machine gate" language implies. The pipeline is fail-closed *for what it checks*; it is not fail-closed *for what the design doc claims is locked*.

- **Affected file/contract:** `.github/workflows/android-build.yml`.
- **Failure scenario:** Step 4 work begins immediately after a green CI run, on the assumption that the ten locked deltas are all verified, when in fact 7 of 10 are only partially or not at all represented in the test suite that CI runs.
- **Why current tests wouldn't catch it:** Not applicable to tests directly — this is a gate-scope issue, not a test-correctness issue.
- **Minimal correction:** Add a CI step that counts/verifies test-ID coverage against `ACCEPTANCE-TESTS-v0.2.md` (even a simple grep-based check that every `BUD-*/RET-*/REC-*` ID string appears somewhere in the test source), so the workflow fails if the acceptance doc grows without matching tests. Separately, confirm (outside the repo) that branch protection requires this workflow.
- **Acceptance test to add:** A CI-level "coverage completeness" check as described above, plus the individual missing tests listed under Q1–Q8.

### Q11 — Missing adversarial cases, races, versioning/migration/lifecycle hazards

**MAJOR (aggregate).** Specific gaps not already covered above:
- No concurrency contract for two rebuilds racing on the same `DerivedMetricIdentity` (no uniqueness constraint on `rebuildId` vs. identity; two independent checkpoints could both claim to target the same identity).
- No idempotency-key type for REST-fetched recovery candles (`REC-004` has no representable contract, see Q7).
- Design-doc item 5 ("Explicit Room migration strategy; destructive migration is forbidden") has **zero corresponding data types** — not even a `MigrationResult` sealed class distinguishing success / failed-safe / failed-destructive-blocked. `RET-009`/`RET-010` are therefore unrepresentable in code today, let alone tested.
- `BudgetPressure` has no modeled transition function in either direction (up under load, down on reset/backoff expiry), so `BUD-006` ("repeated 429 cannot create retry storm") cannot be tested — there's no attempt-counting or backoff-duration concept to test against.
- `Freshness` has no time-derivation function (see Q5) — boundary/off-by-one behavior at the AGING/STALE threshold is entirely unspecified.
- No clock-skew consideration: recovery and freshness logic implicitly assume device clock is trustworthy; nothing in the contracts flags what happens if device time is wrong (common after OEM-level app kills tied to battery/clock issues on some Android OEM skins).
- `RecoveryState.DEGRADED` has no modeled path back to `ACTIVE` other than design-doc prose — as noted in Q2/Q6, this is a plausible "stuck forever, alerts permanently suppressed" terminal state.

- **Minimal correction:** Treat each bullet above as a required contract addition before Step 4: a rebuild-uniqueness invariant, an idempotency key type, a `MigrationResult` sealed type, a `BudgetPressure` transition function (up and down), a `FreshnessPolicy` derivation function, and an explicit `DEGRADED → ACTIVE` recovery-resumption contract.
- **Acceptance test to add:** One test per bullet, mapped to the already-documented but currently-unimplemented IDs (`RET-009`, `RET-010`, `BUD-006`, plus new IDs for concurrent-rebuild and clock-skew cases which aren't in the current matrix at all and should be added to it).

### Q12 — Decisions that would make the future Binance transport unsafe or hard to correct

- Because budget-pressure transitions and reset timing are unspecified now, the transport implementer will have to invent exactly the rate-limit-safety logic that matters most for avoiding an IP ban, with no governing contract to hold it to — and retrofitting a reservation/quota model after transport code exists is a larger, riskier change than specifying it now.
- Because `SetupStatus` authorship is unenforced (Q9) and the project is a single flat module, once Discovery/Alert/transport code lands in the same module it becomes easy — and, under deadline pressure, likely — for a shortcut to construct `READY` outside Market Engine. Splitting into real modules after the fact is a much bigger refactor than doing it now, while the codebase is still a skeleton.
- Because `Freshness` and backoff-timer thresholds have no central definition (Q5, Q11), the transport implementer will pick numbers ad hoc inside transport/network code; centralizing them later means touching transport code again instead of a single policy object, which is precisely the kind of churn the design-gate process is meant to avoid.
- Because idempotency-key and gap-detection contracts don't exist yet (Q7, Q11), transport code will need to invent its own de-duplication and gap-detection strategy from scratch, with no acceptance criteria to validate against — meaning correctness here rests entirely on the transport author's judgment rather than a reviewable contract.

---

## 2. Summary table

| # | Area | Severity |
|---|---|---|
| 1 | Budget priority admission has no reservation/consumption model; starvation (BUD-007/008) unverified | MAJOR |
| 2 | EXHAUSTED/BACKING_OFF blocks P0 with no modeled resume path | MAJOR |
| 3 | No cross-metric version-consistency check (RET-008 unimplemented) | MAJOR |
| 4 | `DerivedMetricValue.state` and `RebuildCheckpoint` are unlinked — partial-visibility seam | MAJOR |
| 5 | `RestoredDecisionState.setupStatus` stringly typed; `Freshness` has no derivation function | MINOR / MAJOR |
| 6 | Recovery-alert orchestration (mode flip + previousStatus sourcing) unspecified — REC-008/009 unimplemented | MAJOR |
| 7 | Entire gap-detection/idempotent-reconciliation pipeline (REC-001..005, 010) is prose only, no contract | CRITICAL |
| 8 | ~73% of documented acceptance-test IDs have no implementing test | CRITICAL |
| 9 | No compiler/module enforcement of "only Market Engine authors READY" | CRITICAL |
| 10 | CI is mechanically fail-closed but scope-hollow given (8) | MAJOR |
| 11 | Missing concurrency, migration-type, backoff-transition, clock-skew contracts | MAJOR |
| 12 | Multiple foundational gaps will be materially harder to fix once transport code lands | NOTE (forward-looking) |

---

## 3. Verdict

**FAIL — FIX BEFORE STEP 4**

The individual contract functions that do exist (`BudgetAdmissionPolicy`, `MetricVersionPolicy`, `RebuildCheckpoint.mayActivate`, `RestoredDecisionState.mayPresentAsCurrentReady`, `RecoveryAlertPolicy.shouldEmitReady`) are each internally sound and correctly fail-closed for the narrow cases they cover. The failure is at the level the design doc itself sets the bar: roughly three-quarters of the acceptance matrix — including the entire Android recovery/gap-reconciliation pipeline and the single most important authority invariant in the system (only Market Engine may author READY) — has no enforcing code, and the CI gate that is supposed to certify "contracts pass" cannot certify what was never written. Beginning Binance transport work now would mean building against a contract surface that is real in a few places and aspirational prose everywhere else, which is precisely the outcome the design-gate process exists to prevent.

Closing this gate does not require redesigning the product — the ten locked deltas in `TECHNICAL-DESIGN-v0.2-DELTA.md` are the right ten ideas. It requires writing the missing contract types and tests enumerated above (Q1–Q11) so that "tests pass" and "contracts are locked" mean the same thing again.
