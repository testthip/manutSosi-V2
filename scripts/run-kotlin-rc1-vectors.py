#!/usr/bin/env python3
"""Fixed Kotlin parity-runner boundary.

The exact RC1 Kotlin evaluator is intentionally not implemented while frozen-oracle
identity/parity is unavailable. This fixed command exists so the parity orchestrator
cannot accept a caller-selected executable. Once the exact evaluator is ported, this
script must invoke that repository-owned evaluator and emit GoldenDecision JSON.
"""

import json
import sys

report = {
    "state": "UNVERIFIED",
    "reason": "KOTLIN_RC1_EVALUATOR_NOT_IMPLEMENTED",
    "detail": (
        "Exact Kotlin RC1 evaluator remains blocked by frozen-oracle recovery. "
        "Behavioral compatibility code must not be substituted for exact parity."
    ),
}
print(json.dumps(report, indent=2, sort_keys=True))
sys.exit(2)
