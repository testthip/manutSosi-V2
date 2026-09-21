# manutSosi V2 — Native Android v0.10 Delivery Candidate

Native Kotlin / Jetpack Compose Android application for market-data analysis and paper-only scenario simulation.

**Safety boundary:** public Binance market data only. No API key, no authenticated order endpoint, no live order, no Futures, no leverage, and no paid service is required by this repository.

## Delivery status

Branch: `delivery/v0.10-completion`  
Draft PR: #20

The delivery target has two levels:

- **Level A — COMPLETE-EXCEPT-BLOCKED:** all non-RC1 work and CI gates pass; exact RC1 parity remains explicitly blocked.
- **Level B — FINAL:** requires the exact frozen RC1 artifact and computed oracle parity VERIFIED.

Current canonical Market promotion remains fail-closed because:

```text
ORACLE_PARITY_UNVERIFIED
```

No production UI, Portfolio, Execution or Alert path may manufacture READY/WATCH or bypass this gate.

See `PLAN.md`, `DECISIONS.md`, and `BLOCKERS.md` for the current verified status.

## Architecture

```text
Public market data / durable closed candles
                 |
                 v
        DISCOVERY ENGINE
  MATCH / SURGE / PATTERN / ranking
  + freshness/data-quality envelope
                 |
                 v
          MARKET ENGINE
 sole owner of READY / WATCH /
      NO_SETUP / BLOCKED
                 |
     canonical snapshot only
                 v
        PORTFOLIO ENGINE
  capital + risk permission only
                 |
          ALLOWED only
                 v
      EXECUTION SIMULATOR
            PAPER ONLY
                 |
                 v
           ALERT ENGINE
 canonical transitions + freshness
     + dedupe/restart policy
```

Supporting engines — Fundamental, Valuation, Sentiment and Research — are read-only evidence/report modules. They cannot author Market setup state or Portfolio/Execution action state.

## Implemented delivery work

### Discovery

- lifecycle ENTERED / STILL_ACTIVE / LEFT
- pattern candidates and closed-bar pattern detector
- SURGE + RVOL + Volume Z evidence
- multi-timeframe alignment and priority evidence
- explicit data availability/freshness/closed-through metadata
- stale, missing and insufficient data cannot be forwarded to Market

Discovery never authors READY/WATCH/NO_SETUP/BLOCKED.

### Market

- `CanonicalDecisionSnapshot` is constructed only inside `:engine:market`
- technical evidence core and P2B promotion gate remain in place
- runtime/recovery/gap/freshness/tradability/context failures are fail-closed
- `MarketRuntimeAvailability` exposes why canonical output is unavailable without inventing a setup status
- parity remains UNVERIFIED until the frozen identity and exact golden vectors pass

### Portfolio

- risk-distance sizing
- capital floor
- portfolio/symbol/theme concentration limits
- add-to-winner policy
- new production path accepts `CanonicalDecisionSnapshot` through `PortfolioCanonicalGateway`
- Portfolio decisions never rewrite Market setup state

### Execution

- PAPER-only simulator
- explicit fee and slippage assumptions
- stop, TP1/TP2, break-even and reward/risk calculations
- public simulation path requires Portfolio `ALLOWED` and matching size/stop
- no authenticated trading code

### Alert

- canonical snapshot production API
- transition, dedupe and cooldown policy
- stale canonical snapshots are suppressed
- versioned restart dedupe memory
- missing/expired/invalid restart memory primes the first fresh canonical snapshot without emitting
- transport-neutral delivery boundary tested with an in-memory recorder only

### Supporting / Research

- source ID, observation/fetch timestamps, availability, freshness and limitations
- non-current Fundamental/Valuation/Sentiment evidence must become UNKNOWN
- closed-history replay exposes only data through the current historical step
- anti-lookahead regression tests
- Research reports carry dataset range and policy identity

### UI

Production market/setup fixtures were removed.

Every tab uses the shared runtime state vocabulary:

```text
LOADING
EMPTY
ERROR
OFFLINE
STALE
BLOCKED
CONTENT
```

The current fail-closed view exposes exact reasons such as `ORACLE_PARITY_UNVERIFIED` and `CANONICAL_SNAPSHOT_UNAVAILABLE`. Hardcoded READY/WATCH rows and hardcoded chart candles are forbidden by the UI static gate.

### Persistence / recovery

Room/SQLite persistence remains fail-closed:

- closed-candle exact string values
- bounded recovery
- commit checkpoint only after gap verification
- rollback on incomplete recovery
- persisted transport evidence is `STORED / NOT CURRENT`
- stale/restored READY cannot be presented as current READY

## RC1 frozen oracle gate

Expected artifact:

```text
manutSosi-RC1-FC2-FINAL-FROZEN.zip
SHA-256:
2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438
```

Required decision-source hashes are locked in both Kotlin and `scripts/verify-rc1-oracle.py`.

Identity check:

```bash
python scripts/verify-rc1-oracle.py \
  --archive /path/to/manutSosi-RC1-FC2-FINAL-FROZEN.zip
```

Fail-closed parity harness self-check:

```bash
python scripts/verify-rc1-parity.py --check-harness
```

Actual parity attempt after the frozen artifact and parity input corpus are available:

```bash
python scripts/verify-rc1-parity.py \
  --archive /path/to/manutSosi-RC1-FC2-FINAL-FROZEN.zip \
  --inputs /path/to/rc1-parity-inputs.json
```

The harness computes VERIFIED only through exact frozen identity + frozen-JS execution + repository-owned Kotlin runner + exact non-empty vector equality. There is no caller flag that forces VERIFIED.

At present the exact Kotlin RC1 evaluator remains intentionally unavailable until the frozen oracle is recovered and the exact port can be implemented without guessing. This is documented in `BLOCKERS.md`.

## Prerequisites

The CI configuration uses:

- JDK 17
- Android SDK with compile/target SDK 37
- Gradle 9.6.0
- Python 3.13 for static gates
- Node.js is required only when executing the actual frozen-JS parity harness

The repository workflow uses an installed Gradle command rather than relying on a project wrapper.

## Static verification

From the repository root:

```bash
python scripts/check-acceptance-coverage.py
python scripts/verify-rc1-oracle.py --self-test
python scripts/verify-rc1-parity.py --check-harness
python scripts/check-authority-boundary.py
python scripts/check-public-transport-boundary.py
python scripts/check-persistence-boundary.py
python scripts/check-ui-boundary.py
python scripts/check-supporting-engine-boundary.py
python scripts/check-execution-boundary.py
python scripts/check-secrets.py
```

The history-aware secret scan requires a full Git checkout with the `origin/main` history available.

## Unit / integration / regression tests

Use the same command as CI:

```bash
gradle --no-daemon \
  :core:contracts:test \
  :engine:market:test \
  :engine:alert:test \
  :engine:discovery:test \
  :engine:portfolio:test \
  :engine:fundamental:test \
  :engine:valuation:test \
  :engine:sentiment:test \
  :engine:research:test \
  :engine:execution:test \
  :data:binance:test \
  :data:local:testDebugUnitTest \
  :app:testDebugUnitTest
```

## Android lint

```bash
gradle --no-daemon :app:lintDebug
```

## Build APK

```bash
gradle --no-daemon :app:assembleDebug
```

Expected artifact:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Run on an Android device/emulator

With Android SDK platform tools installed and a device/emulator visible to `adb devices`:

```bash
gradle --no-daemon :app:installDebug
```

Then launch **manutSosi V2** from the Android launcher.

The SYSTEM tab contains manual public-transport and persistence/recovery diagnostics. These diagnostics do not start trading, do not create canonical READY, and do not require credentials.

## Verification evidence

Verified implementation candidate:

- commit: `d74879aa5808fb3391a3961cf5ffea3a673e2015`
- GitHub Actions: GitHub Actions run #116 (35560653769) — SUCCESS
- static authority/data/UI/execution gates: PASS
- full unit/integration/regression matrix: PASS
- Android lint: PASS
- debug APK build: PASS
- artifact upload: PASS
- APK artifact name: `manutSosi-V2-debug-apk`
- artifact archive digest: `sha256:3e24b06f1585db4913024636a9a3bda91a0652d17ee21f66461f49b3c3ae1f9f`

The app identity is `0.10.0-rc1-blocked` (versionCode 6). This is a Level-A delivery candidate only; it is not FINAL because RC1 exact parity remains UNVERIFIED.

## Non-goals

- live trading
- account connection
- Futures/leverage
- paid data/service dependency
- deployment/publishing
- bypassing or redefining RC1 parity
