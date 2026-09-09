# manutSosi V2 — Native Android Technical Design v0.1

Status: ARCHITECTURE BASELINE — READY FOR PROJECT SKELETON.

Locked flow:
Binance → Data Layer → Feature Core → Discovery Engine → Canonical Market Engine → Portfolio Engine → Execution Simulator → Alert Engine → Android Native UI.

Authority locks:
- Discovery: MATCH / SURGE / PATTERN / CANDIDATE only. Never READY.
- Market Engine: sole owner of READY / WATCH / NO_SETUP / BLOCKED.
- Portfolio Engine: capital, positions, Capital Floor, risk permission, TP1/TP2, Structure Trailing.
- Execution: PAPER ONLY.
- Alert: consumes canonical events; does not calculate READY.
- UI: presentation only.

Porting rule: RC1 is a golden regression oracle. Kotlin parity must be established fixture-by-fixture before any semantic equivalence claim.
