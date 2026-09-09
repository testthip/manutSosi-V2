# v0.3 Fresh Audit → v0.4 Fix Map

| Finding | v0.4 correction |
|---|---|
| Public `MarketPrototypeFixtures.decision(status)` allowed arbitrary canonical READY authoring | Removed from production; UI mock state is non-canonical text-only prototype state |
| Recovery alert orchestration accepted raw `SetupStatus` | Moved to `:engine:alert`; reconciliation requires `MarketDecision` |
| BUD-009 did not test single-flight | Added `ReconnectSingleFlight` and executable contention test |
| Backoff contract lacked jitter | Added bounded jitter input and test |
| Acceptance completeness could be satisfied by token/comment | Scanner now requires matching `@Test fun` in `src/test` |
| CI did not run alert tests | Added `:engine:alert:test` and `:engine:market:test` |
