# v0.10 P4A — Recovered RC1 Behavioral Compatibility Policy

The user supplied a legacy packaged HTML project containing an executable generated RC1 browser bundle.

Forensic provenance:

- uploaded package SHA-256: `3b3be432745588c7250afc6f0184efb1e037cdfbcb8c953892e7fcb4cc1db9c5`
- embedded HTML SHA-256: `b848511a14e0094bbb19296275190aaed81163ba6680eac6b55b30d8cbe32dca`
- engine: `RC1_FC1_ENGINE`
- decision policy: `RC1_V0_6_BASELINE`
- calibration: `FC1_EMPIRICAL_REST90D_ATR3_H16_S16`
- mode: `CALIBRATED_BASELINE`

The original pre-bundle source hashes remain unavailable. Therefore this is behavioral compatibility evidence, not frozen-source identity verification.

Twenty synthetic forensic vectors were executed directly through the recovered JS evaluator and ported into Kotlin regression tests.

This phase does not yet author CanonicalDecisionSnapshot at runtime.
