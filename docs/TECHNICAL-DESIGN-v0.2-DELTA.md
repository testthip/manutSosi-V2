# manutSosi V2 Native Android — Technical Design v0.2 Delta

Status: DESIGN GATE BASELINE. Step 4 Binance Transport remains BLOCKED until the v0.2 contract tests pass in CI.

## Locked deltas

1. Central Binance resource governance with priorities P0_RECOVERY, P1_CANONICAL, P2_DISCOVERY, P3_NONCRITICAL. Under pressure, lower priorities are deferred first; exhaustion/backoff fails closed.
2. Single logical WebSocket subscription owner. UI, Discovery and Market Engine cannot open their own market sockets.
3. Version-safe retention. Derived metrics carry algorithm/window/source-data identity. Version mismatch becomes STALE_VERSION; old and new windows must never be mixed silently.
4. Atomic rebuild. Partial derived-metric rebuilds cannot become ACTIVE.
5. Explicit Room migration strategy; destructive migration is forbidden for production portfolio/audit state.
6. Android/OEM recovery path: restore -> mark stale/recovery-required -> REST reconcile missing closed candles -> recompute -> reconnect WS -> ACTIVE.
7. Restored READY is not current READY until freshness and recovery gates pass. Alerts are suppressed during recovery to prevent duplicate READY notifications.
8. Golden fixtures are governed by semantic coverage matrix, pinned oracle/config/registry versions, immutable expected outputs, and explicit diff review on oracle changes.
9. Presentation mapping must preserve reason-code semantics; UNKNOWN must never be rendered as OPEN/clear, and unavailable data must never render as NO_SETUP.

## Machine gate

`STEP_4_ALLOWED = true` only when architecture and v0.2 contract tests pass. Any test failure keeps Step 4 blocked.
