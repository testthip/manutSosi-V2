# manutSosi V2 — v0.2 Acceptance Gate Matrix

## Budget
- BUD-001 NORMAL admits P0-P3.
- BUD-002 PRESSURED defers P3 first.
- BUD-003 CRITICAL admits only P0/P1.
- BUD-004 EXHAUSTED fails closed.
- BUD-005 429 enters backoff and respects server retry guidance when transport exists.
- BUD-006 repeated 429 cannot create retry storm.
- BUD-007 P3 flood cannot starve P0.
- BUD-008 P2 flood cannot prevent canonical recovery.
- BUD-009 concurrent reconnect requests collapse to single flight.
- BUD-010 budget reset requires authoritative window/server state.

## Retention/versioning
- RET-001 pruning obeys policy.
- RET-002 referenced canonical/audit state is protected.
- RET-003 version change => STALE_VERSION.
- RET-004 sufficient source history => full rebuild.
- RET-005 insufficient history => INSUFFICIENT_HISTORY.
- RET-006 partial rebuild cannot activate.
- RET-007 interrupted rebuild resumes/restarts safely.
- RET-008 mixed metric versions rejected.
- RET-009 schema upgrade uses explicit migration.
- RET-010 migration failure never silently destroys production state.

## Android recovery
- REC-001 incomplete monitoring session is detected.
- REC-002 no-gap recovery reconciles cleanly.
- REC-003 missing closed candles are restored before canonical evaluation.
- REC-004 duplicate REST recovery candle is idempotent.
- REC-005 unresolved gap blocks canonical evaluation.
- REC-006 stale restored READY is not current READY.
- REC-007 READY->READY restore does not duplicate alert.
- REC-008 WATCH->READY during downtime can be reconstructed after reconciliation.
- REC-009 invalidation during downtime is surfaced.
- REC-010 recovery network failure remains DEGRADED/RECOVERING.

## Fixture coverage families
Candle boundaries; warm-up; HH/HL/LH/LL; BOS; CHoCH; resistance KNOWN/OPEN/UNKNOWN; breakout/fakeout; RSI/MACD; RVOL/Volume-Z; hard gates; TP3/TP4 boundaries; freshness; recovery; determinism; portfolio; adversarial/version mismatch/future evidence.

All major gate families are fail-closed. There is no PASS WITH WARNING for Step 4 eligibility.
