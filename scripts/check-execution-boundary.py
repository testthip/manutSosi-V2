from pathlib import Path
import sys

root=Path(__file__).resolve().parents[1]
prod=root/"engine/execution/src/main"
violations=[]

for path in prod.rglob("*.kt"):
    text=path.read_text(errors="ignore")
    for token in (
        "apiKey",
        "secretKey",
        "X-MBX-APIKEY",
        "/api/v3/order",
        "createOrder",
        "FUTURES",
        "listenKey",
        "MarketDecisionAuthor",
        "CanonicalSnapshotAuthor",
    ):
        if token.lower() in text.lower():
            violations.append(f"{path.relative_to(root)}: forbidden execution token {token}")

if violations:
    print("Execution boundary FAIL")
    for v in violations:
        print(" -",v)
    sys.exit(1)

print("Execution boundary PASS: simulator is PAPER ONLY and has no authenticated/order path")
