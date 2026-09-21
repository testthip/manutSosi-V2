from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
ui_root = root / 'app/src/main/java/com/manutsosi/v2/ui'
ui_files = list(ui_root.rglob('*.kt'))
text_by_file = {p: p.read_text(errors='ignore') for p in ui_files}
errors = []

for p, text in text_by_file.items():
    rel = p.relative_to(root).as_posix()
    if 'com.manutsosi.v2.market' in text:
        errors.append(f'{rel}: UI must not import Market Engine authoring code')
    if 'DiscoverFixture' in text or 'discoverFixtures' in text:
        errors.append(f'{rel}: production Discovery fixtures are forbidden')
    if 'CandleFixture' in text or 'fixtureCandles' in text or 'PRESENTATION FIXTURE' in text:
        errors.append(f'{rel}: production market/chart fixtures are forbidden')
    for forbidden in ('WebSocket(', 'OkHttpClient(', 'fetch(', 'MarketDecisionAuthor'):
        if forbidden in text:
            errors.append(f'{rel}: forbidden UI authority/network token {forbidden}')
    for forbidden in ('Brush.', '.shadow(', 'graphicsLayer {'):
        if forbidden in text:
            errors.append(f'{rel}: v0.7 visual lock forbids gradients/shadow effects ({forbidden})')

chart = root / 'app/src/main/java/com/manutsosi/v2/ui/chart/MarketChart.kt'
chart_text = chart.read_text(errors='ignore') if chart.exists() else ''
for required in ('ChartUp', 'ChartDown', 'ChartCandle', 'never calculate READY/WATCH'):
    if required not in chart_text:
        errors.append(f'MarketChart.kt missing chart-boundary marker: {required}')

runtime_state = root / 'app/src/main/java/com/manutsosi/v2/ui/RuntimeUiState.kt'
runtime_text = runtime_state.read_text(errors='ignore') if runtime_state.exists() else ''
for required in ('LOADING', 'EMPTY', 'ERROR', 'OFFLINE', 'STALE', 'BLOCKED', 'CONTENT',
                 'ORACLE_PARITY_UNVERIFIED', 'CANONICAL_SNAPSHOT_UNAVAILABLE'):
    if required not in runtime_text:
        errors.append(f'RuntimeUiState.kt missing required state/reason token: {required}')

app_ui = root / 'app/src/main/java/com/manutsosi/v2/ui/ManutSosiApp.kt'
app_ui_text = app_ui.read_text(errors='ignore') if app_ui.exists() else ''
for section in ('DISCOVER', 'CHART', 'PORT', 'ALERTS', 'SYSTEM'):
    if f'RuntimeUiSection.{section}' not in app_ui_text:
        errors.append(f'ManutSosiApp.kt does not wire runtime state for {section}')
if 'RuntimeStatePanel(runtimeState)' not in app_ui_text:
    errors.append('ManutSosiApp.kt must render explicit runtime state panels')

theme = root / 'app/src/main/java/com/manutsosi/v2/ui/theme/Theme.kt'
theme_text = theme.read_text(errors='ignore') if theme.exists() else ''
for required in ('Color.Black', 'ChartUp = Color(0xFF22D65B)', 'ChartDown = Color(0xFFFF4141)'):
    if required not in theme_text:
        errors.append(f'Theme.kt missing locked theme token: {required}')

logo = root / 'app/src/main/res/drawable-nodpi/manutsosi_logo.png'
if not logo.exists() or logo.stat().st_size < 1000:
    errors.append('Official supplied logo resource missing or invalid')

root_build = (root / 'build.gradle.kts').read_text(errors='ignore')
app_build = (root / 'app/build.gradle.kts').read_text(errors='ignore')
if 'org.jetbrains.kotlin.android' in root_build + app_build:
    errors.append('AGP 9 built-in Kotlin regression: org.jetbrains.kotlin.android must remain removed')
if 'kotlinOptions' in app_build:
    errors.append('AGP 9 built-in Kotlin regression: kotlinOptions block must remain removed')

if errors:
    print('UI boundary gate FAIL')
    for e in errors:
        print(' -', e)
    sys.exit(1)

print(f'UI boundary gate PASS: {len(ui_files)} UI Kotlin files checked; monochrome shell + colored chart exception + authority boundary retained')
