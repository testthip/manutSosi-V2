# manutSosi V2 — Acceptance Traceability v0.5

Purpose: preserve the intent of the original v0.1 architecture invariants while the v0.3+ machine gate uses a hardened current matrix. IDs must not be interpreted solely by historical prose; this file records where each original invariant is enforced now.

| Original v0.1 invariant | Current enforcement |
|---|---|
| V2-ARCH-001 Discovery cannot emit READY | Current V2-ARCH-001 + module authority boundary |
| V2-ARCH-002 Alert cannot calculate Market status | MarketDecision construction is Market-only; alert recovery accepts canonical MarketDecision and cannot author it (current V2-ARCH-002/005/006/009) |
| V2-ARCH-003 UI cannot directly invoke Market decision logic | Current V2-ARCH-003/006/009 |
| V2-ARCH-004 Portfolio cannot change Market setup status | Current V2-ARCH-004/006/009 |
| V2-ARCH-005 Execution Simulator is PAPER ONLY | No authenticated/live-order implementation exists in the skeleton; production execution remains unimplemented |
| V2-ARCH-006 No authenticated Binance trading endpoint exists | Current V2-ARCH-007 source scan |
| V2-ARCH-007 No API key required for core workflow | Current V2-ARCH-007 source scan rejects API-key/secret/trading implementation tokens; core skeleton has no credentials path |
| V2-ARCH-008 Research cannot mutate production state | Current V2-ARCH-008 |

The Market semantic IDs V2-MKT-001..010 remain DEFERRED_PRE_PORT and retain their original meanings. They become ACTIVE only during the Kotlin Market Engine port.
