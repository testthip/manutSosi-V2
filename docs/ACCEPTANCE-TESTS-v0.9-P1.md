# v0.9 P1 Acceptance Tests — Market Port Contract

- V09-P1-001: only `:engine:market` has a construction seam for `CanonicalDecisionSnapshot`.
- V09-P1-002: snapshot carries identity: snapshot, engine, policy, registry, calibration, correction epoch, source sequence.
- V09-P1-003: setup status remains exactly READY/WATCH/NO_SETUP/BLOCKED.
- V09-P1-004: +3% and +4% target price and feasibility are distinct fields.
- V09-P1-005: resistance UNKNOWN never implies clear runway and cannot carry a numeric resistance level.
- V09-P1-006: evidence timestamp cannot be later than evaluation timestamp.
- V09-P1-007: Golden parity projection includes snapshot_id, status, score, direction, +3/+4 feasibility, reason codes.
- V09-P1-008: no Market evaluator is introduced outside `:engine:market`.
- V09-P1-009: DISCOVER fixture is not promoted to canonical data.
- V09-P1-010: transport, persistence/recovery, Portfolio and Alert semantics are unchanged from v0.8 HF2.
