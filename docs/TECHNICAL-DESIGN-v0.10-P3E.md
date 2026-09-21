# v0.10 P3E — Portfolio Risk Engine V1

P3E adds a new risk-policy core inside the existing Portfolio Engine.

## Authority

Portfolio answers whether new risk is allowed and how large the paper position may be.

Portfolio does not alter Market setup state.

## Base entry policy

Default policy:

- max risk per trade: 1% equity
- max total open risk: 4% equity
- capital floor: 20% equity kept as cash
- max symbol exposure: 25% equity
- max theme exposure: 50% equity
- one base position per symbol

Position sizing is risk-distance based:

risk budget / absolute(entry - stop)

## Add-to-winner policy

Adds are allowed only when:

- Market remains READY
- existing position is profitable in R
- confirmation has improved since base entry
- max add count has not been reached
- portfolio/symbol/cash limits remain valid

Default add risk is 50% of the base per-trade risk budget.

This implements the principle of adding to confirmed winners rather than averaging down.

## Deferred

- trailing-stop policy
- TP1/TP2 split logic
- realized P&L accounting
- persistence
- canonical MarketSnapshot wiring
- UI
