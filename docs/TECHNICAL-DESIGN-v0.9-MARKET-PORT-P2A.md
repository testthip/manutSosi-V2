# manutSosi V2 — v0.9 Market Port P2A

## Scope
P2A ports only the RC1 technical semantics that are independently recoverable from reviewed FINAL/FROZEN evidence. It does **not** claim full canonical Market Engine parity.

Implemented in `:engine:market`:
- Swing detection L=2/R=2 with earliest-equal tie break
- Relative equality tolerance 0.1%
- Structure BULL/BEAR/TRANSITION/UNKNOWN
- One-shot BOS/CHoCH derivation skeleton using pre-close-known swing levels
- 0.05% break buffer
- Bull/bear/fake breakout semantics
- Bounded 320-bar evidence window
- Resistance UNKNOWN/OPEN/KNOWN semantics
- +3%/+4% target price and ATR movement-capacity feasibility using locked 3.0x ATR capacity
- UNKNOWN resistance never treated as clear runway

## Authority / safety
This code stays internal to `:engine:market`. UI/Discovery/Alert/Portfolio cannot author canonical READY. No UI fixture is promoted to market truth. No Binance runtime/tradability/freshness gate is fabricated.

## Deliberately pending
- Full RC1 canonical scoring implementation
- Full reason-code taxonomy
- Binance/runtime hard gates
- Context-asset dependency gates
- Exact JS-oracle snapshot IDs and byte-for-byte golden vectors
- Promotion of DISCOVER fixtures to live canonical decisions

Until those are closed, SYSTEM must continue to report Market Engine as not fully ported.
