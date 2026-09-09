# v0.2 Audit → v0.3 Fix Map

| Audit finding | v0.3 response |
|---|---|
| CRITICAL: only Market may author READY was comment-only | Real Gradle modules; canonical `MarketDecision` constructor is internal to `:engine:market`; CI source-boundary scan |
| CRITICAL: OEM-kill recovery prose-only | Executable gap detection, candle idempotency, recovery transitions, canonical evaluation gate, freshness policy |
| CRITICAL: acceptance matrix mostly unenforced | ACTIVE/DEFERRED status plus CI acceptance-ID completeness gate; 41 ACTIVE IDs represented |
| MAJOR: no P0/P1 reservation | `BudgetWindow.reservedForCritical` and executable BUD-007/008 |
| MAJOR: exhausted/backoff no resume | `BackoffState`, `BackoffPolicy`, budget reset → recovery reconcile contract |
| MAJOR: mixed metric versions | batch compatibility guard RET-008 |
| MAJOR: partial rebuild visibility seam | `RebuildVisibilityPolicy` and RET-006 |
| MAJOR: no freshness derivation | centralized `FreshnessPolicy` and REC-012 |
| MAJOR: recovery alert sequencing | persistent `RecoveryAlertState` + one-shot reconciliation REC-007..009 |
| MAJOR: migration outcome undefined | explicit `MigrationResult` states; actual Room migration tests remain DEFERRED until Room exists |
| MAJOR: concurrent rebuild race | `RebuildRegistry` enforces one active rebuild per identity |

Step 4 remains BLOCKED pending fresh independent re-audit of this v0.3 candidate.
