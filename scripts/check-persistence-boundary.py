from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
local = root / 'data/local'
errors = []

required_files = [
    local / 'build.gradle.kts',
    local / 'src/main/kotlin/com/manutsosi/v2/local/ManutSosiDatabase.kt',
    local / 'src/main/kotlin/com/manutsosi/v2/local/Entities.kt',
    local / 'src/main/kotlin/com/manutsosi/v2/local/LocalDao.kt',
    local / 'src/main/kotlin/com/manutsosi/v2/local/PersistencePolicy.kt',
]
for p in required_files:
    if not p.exists():
        errors.append(f'missing persistence file: {p.relative_to(root)}')

all_prod = '\n'.join(p.read_text(errors='ignore') for p in root.rglob('*.kt') if '/src/main/' in p.as_posix())
local_prod = '\n'.join(p.read_text(errors='ignore') for p in (local/'src/main').rglob('*.kt')) if (local/'src/main').exists() else ''
local_build = (local/'build.gradle.kts').read_text(errors='ignore') if (local/'build.gradle.kts').exists() else ''
root_build = (root/'build.gradle.kts').read_text(errors='ignore')

if 'fallbackToDestructiveMigration' in all_prod:
    errors.append('destructive Room migration fallback is forbidden')
if 'Room.databaseBuilder' not in local_prod:
    errors.append('Room database builder missing from :data:local')
if 'Room.databaseBuilder' in '\n'.join(p.read_text(errors='ignore') for p in (root/'app/src/main').rglob('*.kt')):
    errors.append('app/UI must not own Room database construction')
if 'MarketDecision(' in local_prod or 'MarketDecisionAuthor' in local_prod:
    errors.append(':data:local must not author canonical MarketDecision')
for forbidden in ('apiKey', 'secretKey', 'X-MBX-APIKEY', '/api/v3/order'):
    if forbidden in local_prod:
        errors.append(f'persistence must not store credential/trading field: {forbidden}')
for required in ('id("com.google.devtools.ksp")', 'id("androidx.room")', 'schemaDirectory', 'androidx.room:room-runtime:', 'androidx.room:room-compiler:', 'val roomVersion = "2.8.4"'):
    if required not in local_build and required not in root_build:
        errors.append(f'Room/KSP build configuration missing token: {required}')

controller_path = root / 'app/src/main/java/com/manutsosi/v2/system/PersistenceRecoveryController.kt'
controller = controller_path.read_text(errors='ignore') if controller_path.exists() else ''
if 'main.post { running.set(false); onState(snapshot()' in controller:
    errors.append('Room snapshot/DAO reads must be materialized on the recovery executor before main.post')

if 'const val CURRENT_SCHEMA_VERSION: Int = 1' not in local_prod:
    errors.append('initial Room schema version must be explicitly 1')
if 'ALLOW_DESTRUCTIVE_MIGRATION: Boolean = false' not in local_prod:
    errors.append('fail-closed migration policy marker missing')
for exact_string_field in ('val open: String', 'val high: String', 'val low: String', 'val close: String', 'val volume: String'):
    if exact_string_field not in local_prod:
        errors.append(f'exact decimal persistence field missing: {exact_string_field}')

if errors:
    print('Persistence boundary gate FAIL')
    for e in errors: print(' -', e)
    sys.exit(1)
print('Persistence boundary gate PASS: Room/KSP wired, destructive fallback absent, exact candle strings retained, no Market/trading authority')
