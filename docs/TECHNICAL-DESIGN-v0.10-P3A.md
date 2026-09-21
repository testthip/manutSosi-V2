# v0.10 P3A — Supporting Engines Foundation

P3A extends the existing manutSosi V2 project without changing the Core Decision Path.

## Existing Core Decision Path

DISCOVERY → MARKET → PORTFOLIO → EXECUTION → ALERT

Market remains the only owner of READY / WATCH / NO_SETUP / BLOCKED.

## New supporting engines

- `:engine:fundamental` — descriptive fundamental metrics and quality evidence
- `:engine:valuation` — valuation estimates by explicit method
- `:engine:sentiment` — news/social sentiment and event-risk evidence
- `:engine:research` — offline backtest/replay reports and policy experiments

These modules are supporting intelligence only. They cannot create Market state or trading actions.

## P3A acceptance

- P3A-001/002 fundamental snapshot validation
- P3A-003/004 valuation snapshot validation
- P3A-005/006 sentiment snapshot validation
- P3A-007/008 research report validation
- static supporting-engine authority boundary passes
- all four modules compile and test in CI
- existing Market/Portfolio/Alert semantics remain unchanged
