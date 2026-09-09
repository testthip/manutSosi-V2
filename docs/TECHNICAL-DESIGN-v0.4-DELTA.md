# manutSosi V2 — Technical Design v0.4 Delta

Status: HARDENED DESIGN-GATE CANDIDATE. Step 4 remains BLOCKED until this candidate passes the fresh re-audit.

Changes from v0.3:
1. Removed the production `MarketPrototypeFixtures` escape hatch. UI mock data no longer uses canonical `MarketDecision` objects.
2. Recovery alert reconciliation moved to `:engine:alert` and requires a canonical `MarketDecision`; raw `SetupStatus` cannot be supplied as the reconciled decision input.
3. Test-only market decisions now live in Gradle test fixtures and are excluded from production artifacts.
4. BUD-009 now tests a real single-flight reconnect primitive rather than merely testing backoff state.
5. 429 backoff contract supports bounded jitter.
6. Acceptance-ID completeness now counts only executable `@Test` functions in `src/test`, not arbitrary Kotlin token occurrences.
7. CI runs alert/market unit tests in addition to core contract and app tests.
8. Authority scan explicitly rejects production fixture/factory exposure and verifies the recovery alert canonical input seam.
9. P0 recovery has an exclusive reserve; P1 canonical work cannot consume the P0 reserve.
10. Gap detection requires an expected authoritative tail and detects missing trailing candles, not just internal gaps.
11. Retention reference protection is executable: age expiry alone cannot prune data referenced by active position/audit/recovery/dedupe state.
12. Recovery may transition to ACTIVE only from RECONCILING after network+gap success.
13. Migration contract now returns Success only when an explicit migration is available and blocks destructive fallback when audit-sensitive data exists.
