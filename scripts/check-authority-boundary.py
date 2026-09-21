from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
violations = []

LEGACY_MARKET_DECISION_CONSUMERS = {
    'engine/alert/src/main/kotlin/com/manutsosi/v2/alert/AlertInput.kt',
    'engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt',
    'engine/portfolio/src/main/kotlin/com/manutsosi/v2/portfolio/PortfolioView.kt',
}

reflection_tokens = (
    'MarketDecision::class',
    'CanonicalDecisionSnapshot::class',
    'Class.forName(',
    'getDeclaredConstructor(',
    'getDeclaredMethod(',
    'setAccessible(',
    'isAccessible = true',
    'kotlin.reflect',
)

for p in root.rglob('*.kt'):
    rel = p.relative_to(root).as_posix()
    if '/build/' in rel or '/src/test/' in rel or '/src/testFixtures/' in rel:
        continue

    txt = p.read_text(errors='ignore')
    in_market = rel.startswith('engine/market/')

    if not in_market and 'MarketDecision(' in txt:
        violations.append(f'{rel}: constructs legacy MarketDecision')
    if not in_market and 'CanonicalDecisionSnapshot(' in txt:
        violations.append(f'{rel}: constructs CanonicalDecisionSnapshot')

    if not in_market and 'MarketDecisionAuthor' in txt:
        violations.append(f'{rel}: accesses MarketDecisionAuthor outside :engine:market')
    if not in_market and 'CanonicalSnapshotAuthor' in txt:
        violations.append(f'{rel}: accesses CanonicalSnapshotAuthor outside :engine:market')

    if not in_market and any(token in txt for token in reflection_tokens):
        violations.append(f'{rel}: reflection-capable production path outside :engine:market')

    if '/src/main/' in rel and not rel.startswith('engine/portfolio/') and 'PortfolioDecision(' in txt:
        violations.append(f'{rel}: constructs PortfolioDecision outside :engine:portfolio')

    if not in_market and 'MarketDecision' in txt and rel not in LEGACY_MARKET_DECISION_CONSUMERS:
        violations.append(
            f'{rel}: new legacy MarketDecision consumer is forbidden; '
            'migrate future consumers to CanonicalDecisionSnapshot'
        )

    if 'MarketPrototypeFixtures' in txt or 'MarketDecisionTestFixtures' in txt:
        violations.append(f'{rel}: production fixture/factory exposure')

canonical = root / 'engine/market/src/main/kotlin/com/manutsosi/v2/market/CanonicalDecisionSnapshot.kt'
if canonical.exists():
    txt = canonical.read_text(errors='ignore')
    if 'class CanonicalDecisionSnapshot internal constructor' not in txt:
        violations.append('CanonicalDecisionSnapshot constructor must remain internal')
    if 'internal object CanonicalSnapshotAuthor' not in txt:
        violations.append('CanonicalSnapshotAuthor must remain internal')

legacy = root / 'engine/market/src/main/kotlin/com/manutsosi/v2/market/MarketDecision.kt'
if legacy.exists():
    txt = legacy.read_text(errors='ignore')
    if '@Deprecated(' not in txt:
        violations.append('legacy MarketDecision must remain explicitly deprecated during containment')

alert_policy = root / 'engine/alert/src/main/kotlin/com/manutsosi/v2/alert/RecoveryAlertPolicy.kt'
if alert_policy.exists():
    txt = alert_policy.read_text(errors='ignore')
    if 'reconciledDecision: MarketDecision' not in txt:
        violations.append(
            'RecoveryAlertPolicy legacy input changed before canonical migration gate'
        )
    if 'data class RecoveryAlertState private constructor' not in txt:
        violations.append(
            'engine/alert/.../RecoveryAlertPolicy.kt: RecoveryAlertState must not be freely constructible'
        )

if violations:
    print('Canonical authority violations:', *violations, sep='\n - ')
    sys.exit(1)

print(
    'Authority boundary PASS: canonical authoring is Market-only; '
    'legacy MarketDecision consumers are frozen to the explicit containment allowlist'
)
