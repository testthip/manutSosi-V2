# Independent External Re-Audit Report — manutSosi V2 Native Android Skeleton v0.5

## 0. Candidate identification

| Check Result                                                   |                                                                                          |
| -------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| Candidate hash `manutSosi-V2-Native-Android-Skeleton-v0.5.zip` | `c76f388638bc4194cc1da17f828c12085ca8f4df1c30047d0da0d12bb2c38a4d` — **matches exactly** |
| Companion `.sha256` file inside pack                           | Matches independently-computed hash                                                      |

No SHA mismatch. Audit proceeds against the exact named candidate.

## 1. What I actually executed (not just read)

Gradle and the Android SDK are not available in this sandbox, and network access is restricted to package-manager domains (no `dl.google.com`/Maven Central for AGP). Rather than accepting the producer's self-audit claims, I substituted the strongest verification I could actually run:

- Ran both `scripts/check-acceptance-coverage.py` and `scripts/check-authority-boundary.py` directly against the unmodified candidate tree — both exited 0 (`44 ACTIVE IDs mapped`, `no production canonical-authoring escape hatch detected`).
- Downloaded a real Kotlin 2.1.0 compiler + `kotlin-test` (from GitHub releases, since Gradle/Google Maven were unreachable), compiled the **unmodified** production and test sources (`V03Contracts.kt`, `MarketDecision.kt`, `RecoveryAlertPolicy.kt`, `AlertInput.kt`, plus the three test classes), and invoked all **44 ACTIVE-ID test methods** by reflection. 
  - `V03GateTest` (BUD/RET/REC): **31/31 pass**
  - `RecoveryAlertPolicyTest` (REC-007/008/009/014): **4/4 pass**
  - `ArchitectureGateTest` (V2-ARCH-001..009): **9/9 pass**
- Manually hand-traced the arithmetic/boundary logic for gap detection, freshness thresholds, budget admission, exponential backoff+jitter bounds, and the recovery state machine against the test oracle values, confirming the tests aren't tautological or self-matching.

**Not executed**: `gradle :app:assembleDebug`, the full Android/Compose toolchain, and GitHub Actions itself. I could not independently confirm AGP 9.4.0 / Gradle 9.6.0 / Kotlin 2.3.21 / compileSdk 37 actually produce an APK end-to-end. I found no evidence of incoherence (all four versions are real, contemporaneous Sept‑2026 releases, and the source compiles cleanly under a real, if slightly older, Kotlin compiler), but this remains a **gap in what I could verify**, not a defect I found.

## 2. Findings by scope area

**1. Canonical Market authority** — `MarketDecision` has an `internal constructor`; the only authoring path (`MarketDecisionAuthor`) is `internal object` inside `:engine:market`. Consuming modules (`app`, `engine/alert`, `engine/discovery`, `engine/portfolio`) declare their own Gradle dependencies and get compile-classpath access to the public class only, not the constructor — real JVM/Kotlin module-boundary enforcement, not just a scanner convention. `V2_ARCH_006` greps all of `src/main` (correctly excluding `src/test`, fixed from a prior v0.4 self-scan bug per the delta doc, which I confirmed in the current source). No direct constructor, factory, alias, or class-loading bypass found anywhere in production code.

**2. Acceptance gate integrity** — `check-acceptance-coverage.py` requires an actual `@Test\s+fun\s+<ID>` match, not a comment or string. I independently confirmed (by reading, not just running the scanner) that every one of the 44 ACTIVE test bodies contains real, non-trivial assertions tied to the ID's stated behavior (verified with concrete arithmetic above). `ACCEPTANCE-TRACEABILITY-v0.5.md` correctly maps the original v0.1 invariants onto the current IDs.

**3. Recovery state machine** — `RecoveryTransitionPolicy` correctly gates `NOT_REQUIRED/RECOVERY_REQUIRED/DEGRADED → RECONCILING → ACTIVE` only when `networkOk && gapsResolved`; any other combination fails to `DEGRADED`. `CanonicalEvaluationGate.mayEvaluate` requires `ACTIVE + 0 gaps + FRESH`. Future timestamps classify as `UNKNOWN`, not `FRESH` (fail-closed, confirmed by REC-012 execution).

**4. Recovery alert orchestration** — `enterRecovery`/`reconcile` correctly implement no-duplicate READY→READY, single-emit WATCH→READY, and surfaced invalidation (confirmed by execution, not just reading). One caveat below (F-002).

**5. Budget/rate-limit/reconnect** — P0 always admitted (except globally fail-closed EXHAUSTED/BACKING\_OFF); P1/P2/P3 capped at `nonRecoveryCapacity`, so the reserve can't be starved. Backoff is capped at 60s with jitter clamped to `0..1000ms` (enforced by a `require`), so no unbounded retry storm. `ReconnectSingleFlight.finish()` checks the generation before releasing, so a stale finish from an older generation cannot release a newer one (confirmed by execution).

**6. Retention/versioning/rebuild/migration** — `RebuildRegistry` rejects a second `begin()` for the same identity (mutex, confirmed). `RebuildVisibilityPolicy` hides partially-rebuilt values unless the checkpoint has completed through its target end. `MigrationPolicy` never returns `Success` without an explicit migration path, and blocks (rather than silently proceeding) when audit-sensitive data is present without one.

**7. Freshness/gap semantics** — `CandleGapPolicy.detect` correctly identifies both internal and trailing gaps at exact interval boundaries (hand-traced and executed against REC-003's expected `[3,2]` counts).

**8. CI/build gate** — The single workflow (`android-build.yml`) runs the two Python gates, then the Gradle test tasks, then `assembleDebug`, then upload — with no `continue-on-error`, so any failing step halts the job before an APK can be produced. This is correctly fail-closed *by construction*, though I could not execute it myself (see §1).

## 3. Findings

**F-001 (MINOR) — Reflection-bypass detection is a narrow literal-string match.**

Both `V2_ARCH_009` (`core/contracts/src/test/kotlin/.../ArchitectureGateTest.kt:44-50`) and `check-authority-boundary.py:12` only flag the exact substrings `"MarketDecision::class"` or the exact `Class.forName("com.manutsosi.v2.market.MarketDecision")` string. Trivial evasion (string concatenation, a differently-built class name, alternate reflection entry points) would pass both checks undetected.

*Failure scenario*: a future contributor adds a legitimate-looking utility that reflectively constructs `MarketDecision` via a built string, and both gates silently pass.

*Required fix*: not required for Step 4 (the real protection is Kotlin's `internal` constructor, enforced at the module/bytecode level, which I confirmed is sound). Recommend either widening the scanner (e.g., flag any `getDeclaredConstructor`/`setAccessible` in non-market, non-test production code) or documenting in the traceability doc that this check is defense-in-depth only, not the primary control.

**F-002 (MINOR) —** **`RecoveryAlertState`** **is a freely-constructible public data class.**

`engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt:8-11`. Its `lastAlertedStatusBeforeRecovery` and `mode` fields can be set to any value by any caller in `:engine:alert` (or a module depending on it), independent of `enterRecovery`/`reconcile`. This doesn't let anyone forge a canonical `MarketDecision` or a fake `READY` (the emitted status is always derived from a real `MarketDecision.setupStatus`), but it does let a caller manipulate the *prior* bookkeeping value used for duplicate-suppression, which could suppress a legitimate READY alert or trigger a spurious one.

*Failure scenario*: buggy or malicious call site does `RecoveryAlertOrchestrator.reconcile(RecoveryAlertState(SetupStatus.READY, RECOVERY_SUPPRESSED), realDecision)` without ever having gone through a genuine prior recovery cycle, silently swallowing a real READY notification.

*Required fix*: make the `RecoveryAlertState` constructor `internal`/private with construction only via `enterRecovery`/an initializer function scoped to the orchestrator, so `prior` can only ever originate from a previously-reconciled canonical status.

**F-003 (MINOR/INFORMATIONAL) — Full Android/Gradle CI pipeline not independently executed.**

I could not run `gradle :app:assembleDebug` or the GitHub Actions workflow itself in this sandbox (no Android SDK, no access to Google/Maven repositories). I substituted direct execution of the two Python gate scripts and all 44 ACTIVE Kotlin test methods against the unmodified candidate using a real (if not identical-version) Kotlin toolchain, which all passed, plus a static read of the workflow's step ordering, which is correctly fail-closed. AGP 9.4.0 / Gradle 9.6.0 / Kotlin 2.3.21 are all real, contemporaneous releases as of Sept 2026 and I found no documented incompatibility among them, but end-to-end APK assembly remains unverified by me.

*Required fix*: none for this audit's gate rule (CRITICAL/MAJOR=0), but the next environment with real Gradle/Android SDK access should still run the actual `./gradlew` pipeline once before relying on this as a substitute forever.

No other CRITICAL or MAJOR issues found. Documentation (`README.md`, `TECHNICAL-DESIGN-v0.5-DELTA.md`, `INTERNAL-VERIFICATION-v0.5.md`) is consistent with the actual code and does not overclaim — it explicitly states Step 4 remains blocked pending this audit and does not claim Market/Portfolio Engine parity.

## 4. Verdict

```json
{
  "candidate_sha256": "c76f388638bc4194cc1da17f828c12085ca8f4df1c30047d0da0d12bb2c38a4d",
  "critical": 0,
  "major": 0,
  "minor": 3,
  "verdict": "PASS",
  "step4_allowed": true,
  "findings": [
    {
      "id": "F-001",
      "severity": "MINOR",
      "title": "Reflection-bypass detection uses a narrow literal-string match, trivially evadable",
      "evidence": [
        "core/contracts/src/test/kotlin/com/manutsosi/v2/contracts/ArchitectureGateTest.kt:44-50",
        "scripts/check-authority-boundary.py:12"
      ],
      "failure_scenario": "A future contributor adds a reflective MarketDecision-authoring path built via string concatenation or an alternate reflection API; both the ArchitectureGateTest regex and the Python scanner miss it while the real protection (Kotlin `internal constructor`) remains intact only as long as no such code is written.",
      "required_fix": "Widen the scanner to flag any use of getDeclaredConstructor/setAccessible/reflective APIs on MarketDecision in non-market production code, or explicitly document this check as defense-in-depth secondary to the internal-constructor module boundary."
    },
    {
      "id": "F-002",
      "severity": "MINOR",
      "title": "RecoveryAlertState's prior-status/mode fields are freely constructible, not restricted to enterRecovery/reconcile",
      "evidence": [
        "engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt:8-11"
      ],
      "failure_scenario": "A caller constructs RecoveryAlertState directly with an arbitrary lastAlertedStatusBeforeRecovery/mode not derived from any real prior reconciliation, causing a legitimate READY alert to be suppressed or a spurious one to fire. The emitted status content itself still always derives from a genuine MarketDecision, so canonical authority is not forged, but the alert-emission decision can be manipulated.",
      "required_fix": "Make the RecoveryAlertState constructor internal/private, exposing construction only through enterRecovery and an explicit initializer scoped to the orchestrator, so `prior` can only ever originate from a previously-reconciled canonical status."
    },
    {
      "id": "F-003",
      "severity": "MINOR",
      "title": "Full Android/Gradle CI pipeline (assembleDebug) not independently executed in this audit environment",
      "evidence": [
        ".github/workflows/android-build.yml:1-46"
      ],
      "failure_scenario": "Not a defect found in the code; a documented limitation of this audit. End-to-end APK assembly under the pinned AGP 9.4.0 / Gradle 9.6.0 / Kotlin 2.3.21 toolchain was not directly exercised due to sandbox network/tooling restrictions (no Android SDK, no Google Maven access).",
      "required_fix": "Not required to satisfy this gate; recommend running the real ./gradlew pipeline once in an environment with Android SDK + network access before treating this substitute verification as permanent."
    }
  ]
}

```

**Step 4 gate: PASS.** CRITICAL = 0, MAJOR = 0. Fresh execution of all 44 ACTIVE tests against the unmodified candidate, plus adversarial manual review of the authority boundary, recovery state machine, alert orchestration, budget/backoff/reconnect contracts, and retention/versioning logic, found no safety, authority, or liveness defect that would make Binance transport implementation unsafe to begin.