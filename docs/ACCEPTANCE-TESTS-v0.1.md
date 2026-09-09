# Acceptance Tests v0.1

## Architecture
- V2-ARCH-001 Discovery cannot emit READY.
- V2-ARCH-002 Alert Engine cannot evaluate Market status.
- V2-ARCH-003 UI cannot directly invoke Market decision logic.
- V2-ARCH-004 Portfolio cannot change Market setup status.
- V2-ARCH-005 Execution Simulator is PAPER ONLY.
- V2-ARCH-006 No authenticated Binance trading endpoint exists.
- V2-ARCH-007 No API key is required for core workflow.
- V2-ARCH-008 Research cannot mutate production state.

## Market
- V2-MKT-001 Closed candles only for canonical production evaluation.
- V2-MKT-002 Live candle alone cannot create READY.
- V2-MKT-003 Deterministic result for same canonical input/config/version.
- V2-MKT-004 Snapshot carries engine/config identity.
- V2-MKT-005 Snapshot carries reason codes.
- V2-MKT-006/+007 +3/+4 target price remains separate from feasibility.
- V2-MKT-008 Resistance UNKNOWN is not OPEN.
- V2-MKT-009 Bearish hard gates retain oracle semantics.
- V2-MKT-010 No look-ahead.

## Golden parity
Exact parity: setup status, direction, score, +3 feasibility, +4 feasibility, reason codes. Any mismatch is a hard failure.

## Android lifecycle
Tab/activity recreation must not duplicate transport; restored snapshots are stale until reconciliation; monitoring state must be explicit; no 24/7 claim when stopped/killed.
