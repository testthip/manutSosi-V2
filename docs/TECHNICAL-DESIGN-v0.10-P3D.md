# v0.10 P3D — SURGE, Volume Evidence and Discovery Priority

P3D extends Discovery with three non-authoritative capabilities.

## SURGE detector

`SurgeDetectorV1` detects directional price acceleration only when volume also confirms.

Default heuristic policy:

- price lookback: 4 bars
- volume lookback: 20 bars
- absolute price change: at least 1.5%
- RVOL: at least 1.8
- Volume Z: at least 1.5 when standard deviation is defined

Policy version:
`P3D_SURGE_V1_HEURISTIC`

These are Discovery heuristics, not Market READY thresholds.

## Volume evidence

Discovery exposes RVOL, Volume Z, and volume-confirmed evidence.

## Discovery Priority

`DiscoveryPriorityEngine` ranks which candidate should be inspected by Market first using lifecycle recency, pattern confidence, MTF alignment, breakout confirmation, volume confirmation and SURGE presence.

The score is Discovery priority only. It is not Market score, probability of profit, BUY/SELL, or setup status.
