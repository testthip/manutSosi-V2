from pathlib import Path
import sys
root=Path(__file__).resolve().parents[1]
violations=[]
reflection_tokens=('MarketDecision::class','Class.forName(','getDeclaredConstructor(','getDeclaredMethod(','setAccessible(','isAccessible = true','kotlin.reflect')
for p in root.rglob('*.kt'):
    rel=p.relative_to(root).as_posix()
    if '/build/' in rel or '/src/test/' in rel or '/src/testFixtures/' in rel:
        continue
    txt=p.read_text(errors='ignore')
    if not rel.startswith('engine/market/') and 'MarketDecision(' in txt:
        violations.append(f'{rel}: constructs MarketDecision')
    if not rel.startswith('engine/market/') and any(token in txt for token in reflection_tokens):
        violations.append(f'{rel}: reflection-capable production path outside :engine:market')
    if 'MarketPrototypeFixtures' in txt or 'MarketDecisionTestFixtures' in txt:
        violations.append(f'{rel}: production fixture/factory exposure')
alert_policy=root/'engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt'
if alert_policy.exists():
    txt=alert_policy.read_text(errors='ignore')
    if 'reconciledDecision: MarketDecision' not in txt:
        violations.append('engine/alert/.../RecoveryAlertPolicy.kt: reconciliation input is not canonical MarketDecision')
    if 'data class RecoveryAlertState private constructor' not in txt:
        violations.append('engine/alert/.../RecoveryAlertPolicy.kt: RecoveryAlertState must not be freely constructible')
if violations:
    print('Canonical authority violations:', *violations, sep='\n - '); sys.exit(1)
print('Authority boundary PASS: canonical authoring is module-enforced; reflection-capable non-market production paths absent')
