from pathlib import Path
import re, sys
root=Path(__file__).resolve().parents[1]
doc=(root/'docs/ACCEPTANCE-TESTS-v0.6.md').read_text()
active=re.findall(r'^- ([A-Z0-9-]+) ACTIVE', doc, re.M)
test_files=[p for p in root.rglob('*.kt') if '/src/test/' in p.as_posix()]
test_text='\n'.join(p.read_text(errors='ignore') for p in test_files)
missing=[]
for tid in active:
    token=tid.replace('-','_')
    if not re.search(r'@Test\s+fun\s+'+re.escape(token)+r'(?:_|\s*\()', test_text):
        missing.append(tid)
if missing:
    print('Missing executable ACTIVE acceptance tests:', ', '.join(missing)); sys.exit(1)
print(f'Executable acceptance coverage PASS: {len(active)} ACTIVE IDs mapped to @Test functions')
