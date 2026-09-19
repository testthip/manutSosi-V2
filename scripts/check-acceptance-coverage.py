from pathlib import Path
import re, sys

root = Path(__file__).resolve().parents[1]

v08 = (root / 'docs/ACCEPTANCE-TESTS-v0.8.md').read_text()
active = re.findall(r'^- ([A-Z0-9-]+) ACTIVE', v08, re.M)

p2b_path = root / 'docs/ACCEPTANCE-TESTS-v0.9-P2B.md'
p2b = p2b_path.read_text() if p2b_path.exists() else ''
p2b_ids = re.findall(r'^- (V09-P2B-[0-9]+):', p2b, re.M)

required = active + p2b_ids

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
    f'{len(active)} ACTIVE v0.8 IDs + {len(p2b_ids)} P2B IDs mapped to @Test functions'
)
