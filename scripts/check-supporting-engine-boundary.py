from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
support_modules = [
    root / "engine/fundamental/src/main",
    root / "engine/valuation/src/main",
    root / "engine/sentiment/src/main",
    root / "engine/research/src/main",
]

forbidden = (
    "SetupStatus",
    "CanonicalDecisionSnapshot",
    "MarketDecision",
    "MarketDecisionAuthor",
    "CanonicalSnapshotAuthor",
    "READY",
    "WATCH",
    "NO_SETUP",
    "BLOCKED",
    "BUY",
    "SELL",
)

violations = []
for module in support_modules:
    if not module.exists():
        violations.append(f"missing supporting engine module: {module.relative_to(root)}")
        continue
    for path in module.rglob("*.kt"):
        text = path.read_text(errors="ignore")
        for token in forbidden:
            if token in text:
                violations.append(
                    f"{path.relative_to(root)}: supporting engine must not own action/Market authority token {token}"
                )

if violations:
    print("Supporting engine boundary FAIL")
    for violation in violations:
        print(" -", violation)
    sys.exit(1)

print("Supporting engine boundary PASS: evidence/report engines remain non-authoritative")
