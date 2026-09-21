# v0.10 P3F — Paper Execution Simulator

P3F adds `:engine:execution` to the existing manutSosi V2 project.

It is PAPER ONLY.

## Inputs

- symbol
- position units
- intended entry
- stop
- TP1 price/fraction
- TP2 price/fraction

## Simulation

The simulator applies explicit paper assumptions for:

- entry slippage
- exit slippage
- entry fee
- exit fee
- stop-loss amount
- TP1/TP2 paper P&L
- break-even exit price
- reward/risk

## Hard boundary

Execution contains no API key, authenticated Binance endpoint, order creation, Futures, leverage, or live-trading path.

The simulator does not decide Market state or Portfolio risk permission.
