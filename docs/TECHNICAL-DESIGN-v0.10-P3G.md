# v0.10 P3G — Alert Transition Engine V2

P3G adds a read-only transition policy beside the legacy recovery bridge.

Alert does not calculate Market status.

It consumes a Market view containing only symbol, snapshot identity, setup status and evaluation time.

## Behavior

- WATCH/NO_SETUP/BLOCKED → READY can emit READY
- READY → non-READY emits INVALIDATED immediately
- entering BLOCKED can emit BLOCKED
- entering WATCH can emit WATCH_CHANGE
- exact same snapshot/status is deduplicated
- READY and WATCH have separate cooldowns

The policy does not send platform notifications yet; it only decides whether an alert event should be emitted.
