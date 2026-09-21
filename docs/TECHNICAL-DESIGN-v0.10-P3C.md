# v0.10 P3C — Pattern Detector V1

P3C adds the first executable chart-pattern detector to the existing Discovery Engine.

## Scope

The detector is intentionally a versioned heuristic:

`P3C_PATTERN_V1_HEURISTIC`

It is not RC1 Market policy and it cannot create READY / WATCH / NO_SETUP / BLOCKED.

## Closed-bar rule

PatternDetectorV1 accepts only `DiscoveryBar(isClosed=true)`. Open/in-progress bars are rejected at construction time.

## V1 executable patterns

- Double Top
- Double Bottom
- Ascending Triangle
- Descending Triangle
- Rectangle

The broader PatternType vocabulary from P3B remains available for later detectors.

## Detection basis

- pivot radius: 2
- same-level tolerance: 0.6%
- minimum paired-pivot separation: 3 bars
- breakout confirmation buffer: 0.1%
- bounded history: 120 bars

These values are Discovery heuristic parameters, explicitly versioned and testable. They are not Market READY thresholds.

## Output

The detector emits `PatternCandidate` evidence containing:

- pattern/family/bias
- confidence
- support/resistance/breakout/invalidation levels
- touch counts
- breakout confirmation

Volume confirmation remains false in P3C and will be added only after a separate volume policy is defined.

## Deferred

- Flag/Pennant/Wedge/H&S geometry
- volume confirmation policy
- SURGE detector
- ranking
- Binance/local adapters
- UI/alerts
- Market promotion
