# v0.10 P3B — Discovery Upgrade

P3B upgrades the existing `:engine:discovery` without changing its authority.

## Authority

Discovery finds and ranks candidates. It does not decide READY / WATCH / NO_SETUP / BLOCKED and does not create trading actions.

## Added contracts

### Event lifecycle

Every discovery match can transition through:

- ENTERED — condition has just become active
- STILL_ACTIVE — condition remains active and age is preserved
- LEFT — condition is no longer active

This enables alerts such as "entered SURGE 3m ago" instead of a static screener row.

### Pattern candidate

P3B adds typed V1 pattern candidates for:

- Double Top / Bottom
- Head & Shoulders / Inverse H&S
- Rising / Falling Wedge
- Flag
- Pennant
- Rectangle
- Symmetrical Triangle
- Ascending Triangle
- Descending Triangle

PatternCandidate carries bias, confidence, levels, touch counts and confirmation evidence. It never carries Market setup status.

### Multi-timeframe alignment

M15/H1 evidence can be summarized as a bounded -1..+1 alignment score with explicit bullish/bearish conflict.

The score is Discovery evidence only. It is not a READY threshold.

### What Changed

Discovery compares two evidence snapshots and emits only deltas:

- signals added/removed
- patterns added/removed
- MTF bias change
- breakout confirmation change
- volume confirmation change

## Deliberately deferred

- actual geometric pattern detectors
- SURGE detector calibration
- ranking/prioritization policy
- live Binance wiring
- UI wiring
- alerts
- Market-state promotion
