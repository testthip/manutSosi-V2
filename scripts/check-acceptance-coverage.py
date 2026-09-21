from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[1]

ASSERT_RE = re.compile(
    r'\b(?:assert(?:Equals|NotEquals|True|False|Null|NotNull|FailsWith|ContentEquals|Same|NotSame)|fail)'
    r'(?:<[^>]+>)?\s*(?:\(|\{)'
)

SEMANTIC_MARKERS = {
    "V09_P2B": (
        "Rc1MarketPromotionGate",
        "MarketGateReasonCode",
        "OracleParityState",
    ),
    "V09_P2C": (
        "FrozenRc1OracleIdentity",
        "Sha256Hex",
        "SourceSetHashVerifier",
        "GoldenParityVerifier",
        "OracleParityEvidence",
        "OracleIdentityReport",
    ),
    "V09_P2D": (
        "Rc1TechnicalEvidenceCore",
        "android-build.yml",
        "check-acceptance-coverage.py",
        "check-persistence-boundary.py",
        "check-ui-boundary.py",
        "app/build.gradle.kts",
        "0.10.0-rc1-blocked",
    ),
    "V09_P2E": (
        "verify-rc1-oracle.py",
        "EXPECTED_ARCHIVE_SHA256",
        "EXPECTED_SOURCE_SHA256",
        "--self-test",
    ),
    "V09_P2F": (
        "CanonicalDecisionSnapshot",
        "LEGACY_MARKET_DECISION_CONSUMERS",
        "MarketDecisionAuthor",
        "CanonicalSnapshotAuthor",
        "@Deprecated",
        "MarketDecision",
    ),
}

TRIVIAL_BODIES = {
    "assertTrue(true)",
    "assertFalse(false)",
    "assertEquals(true,true)",
    "assertEquals(false,false)",
    "assertEquals(1,1)",
    "assertEquals(0,0)",
}


def strip_comments(text: str) -> str:
    text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
    text = re.sub(r'//.*', '', text)
    return text


def extract_test_functions(text: str):
    pattern = re.compile(
        r'@Test\s*(?:\r?\n\s*)?fun\s+([A-Za-z0-9_]+)\s*\([^)]*\)\s*\{'
    )
    out = []
    for match in pattern.finditer(text):
        name = match.group(1)
        open_brace = match.end() - 1
        depth = 0
        end = None
        for i in range(open_brace, len(text)):
            ch = text[i]
            if ch == '{':
                depth += 1
            elif ch == '}':
                depth -= 1
                if depth == 0:
                    end = i
                    break
        if end is not None:
            out.append((name, text[open_brace + 1:end]))
    return out


def normalized_body(body: str) -> str:
    body = strip_comments(body)
    body = re.sub(r'\s+', '', body)
    body = body.replace(';', '')
    return body


def meaningful_v09_test(test_id: str, body: str) -> bool:
    if not ASSERT_RE.search(body):
        return False
    if normalized_body(body) in TRIVIAL_BODIES:
        return False

    prefix = "_".join(test_id.replace("-", "_").split("_")[:2])
    markers = SEMANTIC_MARKERS.get(prefix)
    if markers and not any(marker in body for marker in markers):
        return False
    return True


def self_test():
    fake = "@Test fun V09_P2C_999_fake() { assertTrue(true) }"
    meaningful = """
        @Test
        fun V09_P2C_999_real() {
            val report = GoldenParityVerifier.verify(emptyList(), emptyList())
            assertFalse(report.verified)
        }
    """
    fake_body = extract_test_functions(fake)[0][1]
    real_body = extract_test_functions(meaningful)[0][1]
    if meaningful_v09_test("V09-P2C-999", fake_body):
        raise AssertionError("semantic smoke gate accepted trivial assertTrue(true)")
    if not meaningful_v09_test("V09-P2C-999", real_body):
        raise AssertionError("semantic smoke gate rejected domain-linked assertion")


def collect_required_ids():
    v08 = (root / 'docs/ACCEPTANCE-TESTS-v0.8.md').read_text()
    active_v08 = re.findall(r'^- ([A-Z0-9-]+) ACTIVE', v08, re.M)

    v09_ids = []
    for path in sorted((root / 'docs').glob('ACCEPTANCE-TESTS-v0.9-P2*.md')):
        text = path.read_text()
        v09_ids.extend(re.findall(r'^- (V09-P2[A-Z]-[0-9]+):', text, re.M))
    return active_v08, v09_ids


def main():
    self_test()

    active_v08, v09_ids = collect_required_ids()
    required = active_v08 + v09_ids

    tests = []
    for path in root.rglob('*.kt'):
        if '/src/test/' not in path.as_posix():
            continue
        for name, body in extract_test_functions(path.read_text(errors='ignore')):
            tests.append((path, name, body))

    missing = []
    duplicate = []
    weak = []

    for test_id in required:
        token = test_id.replace('-', '_')
        matches = [
            (path, name, body)
            for path, name, body in tests
            if name == token or name.startswith(token + '_')
        ]
        if not matches:
            missing.append(test_id)
            continue
        if len(matches) != 1:
            duplicate.append(test_id)
            continue

        if test_id.startswith('V09-') and not meaningful_v09_test(test_id, matches[0][2]):
            weak.append(test_id)

    if missing or duplicate or weak:
        if missing:
            print('Missing executable acceptance tests:', ', '.join(missing))
        if duplicate:
            print('Duplicate acceptance test mappings:', ', '.join(duplicate))
        if weak:
            print('Weak/trivial v0.9 acceptance tests:', ', '.join(weak))
        sys.exit(1)

    print(
        'Executable acceptance coverage PASS: '
        f'{len(active_v08)} ACTIVE v0.8 IDs + {len(v09_ids)} v0.9 P2 IDs; '
        'v0.9 tests also pass assertion + domain semantic-smoke checks'
    )


if __name__ == '__main__':
    main()
