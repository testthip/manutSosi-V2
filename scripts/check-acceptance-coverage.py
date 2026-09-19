from pathlib import Path
import re, sys

root = Path(__file__).resolve().parents[1]

v08 = (root / 'docs/ACCEPTANCE-TESTS-v0.8.md').read_text()
active_v08 = re.findall(r'^- ([A-Z0-9-]+) ACTIVE', v08, re.M)

v09_ids = []
for path in sorted((root / 'docs').glob('ACCEPTANCE-TESTS-v0.9-P2*.md')):
    text = path.read_text()
    v09_ids.extend(re.findall(r'^- (V09-P2[A-Z]-[0-9]+):', text, re.M))

required = active_v08 + v09_ids

test_files = [p for p in root.rglob('*.kt') if '/src/test/' in p.as_posix()]
test_text = '\n'.join(p.read_text(errors='ignore') for p in test_files)

missing = []
for tid in required:
    token = tid.replace('-', '_')
    if not re.search(r'@Test\s+fun\s+' + re.escape(token) + r'(?:_|\s*\()', test_text):
        missing.append(tid)

if missing:
    print('Missing executable acceptance tests:', ', '.join(missing))
    sys.exit(1)

print(
    f'Executable acceptance coverage PASS: '
    f'{len(active_v08)} ACTIVE v0.8 IDs + {len(v09_ids)} v0.9 P2 IDs mapped to @Test functions'
)
