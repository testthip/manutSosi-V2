# v0.10 Delivery Traceability Audit

Branch: `delivery/v0.10-completion`  
Base: `main@60e5de747b141895a11549e698a2cc77894b9228`

Status in this document is conservative: implementation without a successful latest-head CI run is not PASS.

| Requirement | Implementation evidence | Verification evidence | Current status |
|---|---|---|---|
| Discovery cannot author Market state | `:engine:discovery`, authority scanner, no SetupStatus output contract | Discovery authority tests + `check-authority-boundary.py` | IMPLEMENTED / CI PENDING |
| Pattern/SURGE/ranking | `PatternDetectorV1.kt`, `SurgeDetectorV1.kt`, `DiscoveryPriorityEngine.kt` | Pattern + SURGE/ranking tests | IMPLEMENTED / CI PENDING |
| Discovery stale/missing data fail closed | `DiscoveryDataQuality.kt` | `DiscoveryDataQualityTest`, E2E integration | IMPLEMENTED / CI PENDING |
| Market sole canonical authority | internal `CanonicalDecisionSnapshot`, `CanonicalSnapshotAuthor` | authority scanner + contract tests | IMPLEMENTED / CI PENDING |
| Runtime gaps/stale/context fail closed | `MarketPromotionGate.kt`, `MarketRuntimeAvailability.kt` | `MarketRuntimeAvailabilityTest` | IMPLEMENTED / CI PENDING |
| UNVERIFIED parity blocks canonical output | `MarketRuntimeAvailability` fixes runtime parity to UNVERIFIED until verified evidence exists | `MRT_001`, `E2E_001` | IMPLEMENTED / CI PENDING |
| Exact RC1 parity | P2C/P2E identity + golden scaffolding; parity harness | exact frozen artifact and exact Kotlin evaluator | BLOCKED |
| Portfolio reads canonical Market state | `PortfolioCanonicalGateway.kt`; raw requests internal | `CanonicalDownstreamGateTest`, E2E tests | IMPLEMENTED / CI PENDING |
| Portfolio cannot alter Market status | separate `PortfolioDecision` / `RiskPermission` | E2E market READY + Portfolio DENIED test | IMPLEMENTED / CI PENDING |
| Execution is PAPER ONLY | `PaperExecutionSimulatorV1`, authorized simulation path | execution boundary + unit/E2E tests | IMPLEMENTED / CI PENDING |
| Alert reads canonical snapshot | `evaluateCanonical` / `evaluateAfterRestore` | canonical alert tests | IMPLEMENTED / CI PENDING |
| Alert stale suppression | explicit `Freshness` input | `ALT_CAN_001`, `E2E_004` | IMPLEMENTED / CI PENDING |
| Alert restart dedupe | `AlertMemoryPersistencePolicy` | `ALT_RST_001..005`, canonical restart tests | IMPLEMENTED / CI PENDING |
| Alert local/test transport | `AlertTransport` + transport-neutral coordinator | `AlertTransportTest` in-memory recorder | IMPLEMENTED / CI PENDING |
| Stored recovery cannot restore current READY | `StoredEvidencePolicy`, `RestoredDecisionState` | existing DB/REC regression tests | IMPLEMENTED / CI PENDING |
| Supporting engines read-only | supporting module contracts + boundary scanner | module tests + supporting boundary gate | IMPLEMENTED / CI PENDING |
| Supporting stale/missing data does not claim current result | `EvidenceSourceMetadata` and snapshot invariants | Fundamental/Valuation/Sentiment stale tests | IMPLEMENTED / CI PENDING |
| Research no look-ahead | `ClosedHistoryReplayEngine` closed-prefix API | `ClosedHistoryReplayEngineTest` | IMPLEMENTED / CI PENDING |
| UI contains no setup/chart fixtures | production fixture rows/candles removed | `check-ui-boundary.py`, `DeliveryUiStateTest` | IMPLEMENTED / CI PENDING |
| UI loading/empty/error/offline/stale/blocked states | `RuntimeUiState.kt`, injectable state map on all tabs | `RuntimeUiStateTest`, UI static gate | IMPLEMENTED / CI PENDING |
| Secret scan current tree + branch history | `scripts/check-secrets.py`, full checkout | CI secret gate | IMPLEMENTED / CI PENDING |
| Static authority boundaries | authority/public transport/persistence/UI/supporting/execution scanners | CI | IMPLEMENTED / CI PENDING |
| Android lint | `:app:lintDebug` in workflow | latest-head CI | NOT VERIFIED |
| APK build | `:app:assembleDebug` in workflow | latest-head CI artifact | NOT VERIFIED |
| RC1 verifier cannot be caller-forced | fixed identity/oracle/Kotlin runner chain | `verify-rc1-parity.py --check-harness` | IMPLEMENTED / CI PENDING |

## Known legacy representation

`MarketDecision` remains only as a deprecated compatibility bridge for the pre-existing allowlisted Alert recovery and Portfolio compatibility files. New production Portfolio/Alert/Execution paths use `CanonicalDecisionSnapshot` and cannot consume the legacy bridge.

Removal remains post-parity work because deleting the bridge before the exact RC1 evaluator is available would break established recovery compatibility without improving canonical authority.

## Final gate

Level A requires replacing every non-RC1 `CI PENDING` / `NOT VERIFIED` entry above with PASS using one successful workflow run on the latest delivery-branch commit.

Level B remains blocked until exact frozen RC1 identity and semantic parity are computed VERIFIED.
