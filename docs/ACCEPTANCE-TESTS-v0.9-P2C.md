# v0.9 P2C Acceptance Tests — Oracle Verification Scaffold

- V09-P2C-001: frozen archive name/hash, source hashes and calibration identity remain locked.
- V09-P2C-002: SHA-256 implementation is checked against a known standard vector.
- V09-P2C-003: missing or mismatched recovered source fails closed.
- V09-P2C-004: an empty golden-vector set can never establish parity.
- V09-P2C-005: any GoldenDecision field mismatch fails exact parity.
- V09-P2C-006: exact vectors pass independent of vector-list ordering; snapshot identity is snapshotId.
- V09-P2C-007: duplicate or missing golden snapshot identity fails closed.
- V09-P2C-008: Market oracle state is VERIFIED only when exact source identity and non-empty exact golden parity both pass.
- V09-P2C-009: if the frozen archive is supplied, an archive hash mismatch invalidates oracle identity.
- V09-P2C-010: reason-code ordering is part of exact GoldenDecision parity.
