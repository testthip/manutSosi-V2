# manutSosi V2 — v0.6 Internal Verification

Status: **STEP 4 IMPLEMENTATION CANDIDATE — GITHUB ANDROID CI + REAL PHONE LIVE SMOKE PENDING**

## Immutable audited baseline

- v0.5 SHA-256: `c76f388638bc4194cc1da17f828c12085ca8f4df1c30047d0da0d12bb2c38a4d`
- Independent external re-audit: `CRITICAL=0`, `MAJOR=0`, `MINOR=3`, `PASS`, `step4_allowed=true`.
- v0.6 was created as a branch/copy; the v0.5 artifact was not edited in place.

## Verification executed in the v0.6 construction environment

1. `python scripts/check-acceptance-coverage.py`
   - PASS: **66 ACTIVE IDs** mapped to executable `@Test` functions.
2. `python scripts/check-authority-boundary.py`
   - PASS: canonical MarketDecision authoring remains module-enforced; reflection-capable non-market production paths absent.
3. `python scripts/check-public-transport-boundary.py`
   - PASS: market-data-only Binance hosts; no authenticated trading/user-data surface.
4. Pure Kotlin transport seam compile using the locally available `kotlinc`:
   - `core:model` + Binance models/endpoints/policy: PASS.
5. Pure Kotlin deterministic transport policy harness:
   - endpoint boundary, 15m/1h mapping, bounded stream batching, capped reconnect delay, duplicate-failure single backoff, stale-generation guard: PASS.
6. Existing canonical boundary compile:
   - `core:model` + `core:contracts` + `engine:market` + `engine:alert`: PASS.

## Audit MINOR closures carried into v0.6

- F-001: source scanners widened beyond the prior literal-only reflection pattern; the scanner remains defense-in-depth, while Kotlin module visibility remains the primary authority control.
- F-002: `RecoveryAlertState` constructor is private and state creation is orchestrator-controlled.
- F-003: intentionally remains **pending until GitHub Actions executes the pinned Android/Gradle toolchain and assembles an APK**.

## Not executed here — do not overclaim

The construction environment does not have the full pinned Android/Gradle dependency graph available, so the following are **not yet verified here**:

- Gradle 9.6.0 full test run under Kotlin 2.3.21 / AGP 9.4.0.
- OkHttp 5.5.0 + kotlinx-serialization-json 1.10.0 dependency compilation inside Gradle.
- `:app:assembleDebug`.
- real Android REST/WebSocket live smoke.

These are mandatory promotion gates in `.github/workflows/android-build.yml` plus the SYSTEM phone smoke. Until they pass, v0.6 is not FINAL/FROZEN.
