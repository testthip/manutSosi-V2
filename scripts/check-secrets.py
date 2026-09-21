from pathlib import Path
import re
import subprocess
import sys

root = Path(__file__).resolve().parents[1]

PATTERNS = [
    ("PRIVATE_KEY", re.compile("-----BEGIN " + "(?:RSA |EC |OPENSSH )?" + "PRIVATE KEY-----")),
    ("GITHUB_TOKEN", re.compile("gh" + r"[pousr]_[A-Za-z0-9]{20,}")),
    ("AWS_ACCESS_KEY", re.compile("AK" + r"IA[0-9A-Z]{16}")),
    ("SLACK_TOKEN", re.compile("xo" + r"x[baprs]-[A-Za-z0-9-]{20,}")),
    ("STRIPE_LIVE_SECRET", re.compile("sk_" + r"live_[A-Za-z0-9]{16,}")),
    (
        "ASSIGNED_SECRET",
        re.compile(
            r"(?i)\b(api[_-]?key|secret[_-]?key|password)\b\s*[=:]\s*"
            r"[\"'][^\"'\n]{8,}[\"']"
        ),
    ),
    (
        "BASIC_AUTH_URL",
        re.compile(r"https?://[^\s/:]+:[^\s/@]+@[^\s]+"),
    ),
]

TEXT_SUFFIXES = {
    ".kt", ".kts", ".java", ".xml", ".json", ".md", ".txt", ".yml", ".yaml",
    ".py", ".properties", ".toml", ".gradle", ".sh", ".js", ".ts"
}

def run(*args: str) -> str:
    return subprocess.check_output(args, cwd=root, text=True, errors="replace")

def findings(label: str, text: str):
    out = []
    for name, pattern in PATTERNS:
        for match in pattern.finditer(text):
            line = text.count("\n", 0, match.start()) + 1
            out.append(f"{label}:{line}: {name}")
    return out

violations = []

# Current repository state: every tracked text-like file, including config/docs/scripts.
tracked = run("git", "ls-files").splitlines()
for rel in tracked:
    path = root / rel
    if not path.is_file():
        continue
    if path.suffix.lower() not in TEXT_SUFFIXES and path.name not in {".env", "gradlew"}:
        continue
    text = path.read_text(errors="replace")
    violations.extend(findings(rel, text))

# Branch history: inspect only additions and commit messages after the main merge-base.
# PR checkouts may not create a local "main" ref, so prefer origin/main.
base_ref = None
merge_base = None
for candidate in ("origin/main", "main"):
    try:
        merge_base = run("git", "merge-base", "HEAD", candidate).strip()
        if merge_base:
            base_ref = candidate
            break
    except subprocess.CalledProcessError:
        pass

if merge_base is None:
    print("Secret scan FAIL: main merge-base unavailable; full-history checkout is required")
    sys.exit(1)

commits = run("git", "rev-list", "--reverse", merge_base + "..HEAD").splitlines()

for commit in commits:
    message = run("git", "show", "-s", "--format=%B", commit)
    violations.extend(findings(f"commit:{commit}:message", message))

    patch = run("git", "show", "--format=", "--unified=0", "--no-ext-diff", commit)
    added = "\n".join(
        line[1:]
        for line in patch.splitlines()
        if line.startswith("+") and not line.startswith("+++")
    )
    violations.extend(findings(f"commit:{commit}:added", added))

if violations:
    print("Secret scan FAIL")
    for item in sorted(set(violations)):
        print(" -", item)
    sys.exit(1)

print(
    f"Secret scan PASS: {len(tracked)} tracked files + {len(commits)} commits "
    f"after merge-base with {base_ref} checked"
)
