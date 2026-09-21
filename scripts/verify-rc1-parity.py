#!/usr/bin/env python3
"""Fail-closed RC1 identity + semantic parity orchestrator.

VERIFIED is computed only when:
1) the frozen archive and required source hashes match the locked manifest,
2) a non-empty input corpus is executed by the verified frozen JS source,
3) the repository-owned Kotlin parity runner succeeds on the same inputs, and
4) every normalized GoldenDecision field matches exactly.

There is intentionally no command-line flag that can force VERIFIED.
"""

from __future__ import annotations

import argparse
import importlib.util
import json
import os
import stat
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
IDENTITY_SCRIPT = ROOT / "scripts" / "verify-rc1-oracle.py"
ORACLE_RUNNER = ROOT / "scripts" / "run-rc1-oracle-vectors.mjs"
KOTLIN_RUNNER = ROOT / "scripts" / "run-kotlin-rc1-vectors.py"

GOLDEN_FIELDS = (
    "snapshotId",
    "setupStatus",
    "score",
    "direction",
    "target3Feasible",
    "target4Feasible",
    "reasonCodes",
)


def load_identity_module():
    spec = importlib.util.spec_from_file_location("rc1_identity", IDENTITY_SCRIPT)
    if spec is None or spec.loader is None:
        raise RuntimeError("cannot load identity verifier")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


IDENTITY = load_identity_module()


def report(state: str, reason: str, **extra) -> dict:
    return {"state": state, "verified": state == "VERIFIED", "reason": reason, **extra}


def normalize_vectors(path: Path) -> tuple[list[dict], list[str]]:
    try:
        raw = json.loads(path.read_text())
    except (OSError, json.JSONDecodeError) as exc:
        return [], [f"VECTOR_READ_ERROR:{type(exc).__name__}"]
    if not isinstance(raw, list) or not raw:
        return [], ["VECTOR_SET_EMPTY"]

    normalized: list[dict] = []
    errors: list[str] = []
    for index, item in enumerate(raw):
        if not isinstance(item, dict):
            errors.append(f"VECTOR_{index}_NOT_OBJECT")
            continue
        missing = [field for field in GOLDEN_FIELDS if field not in item]
        if missing:
            errors.append(f"VECTOR_{index}_MISSING:{','.join(missing)}")
            continue
        projected = {field: item[field] for field in GOLDEN_FIELDS}
        if not isinstance(projected["snapshotId"], str) or not projected["snapshotId"]:
            errors.append(f"VECTOR_{index}_BAD_SNAPSHOT_ID")
            continue
        if not isinstance(projected["reasonCodes"], list) or any(
            not isinstance(x, str) for x in projected["reasonCodes"]
        ):
            errors.append(f"VECTOR_{index}_BAD_REASON_CODES")
            continue
        normalized.append(projected)
    return normalized, errors


def compare_vectors(expected_path: Path, actual_path: Path) -> dict:
    expected, expected_errors = normalize_vectors(expected_path)
    actual, actual_errors = normalize_vectors(actual_path)
    if expected_errors or actual_errors:
        return {
            "verified": False,
            "expected_errors": expected_errors,
            "actual_errors": actual_errors,
        }

    def duplicates(items: list[dict]) -> list[str]:
        counts: dict[str, int] = {}
        for item in items:
            key = item["snapshotId"]
            counts[key] = counts.get(key, 0) + 1
        return sorted(key for key, count in counts.items() if count > 1)

    duplicate_expected = duplicates(expected)
    duplicate_actual = duplicates(actual)
    expected_by_id = {item["snapshotId"]: item for item in expected}
    actual_by_id = {item["snapshotId"]: item for item in actual}
    missing = sorted(set(expected_by_id) - set(actual_by_id))
    unexpected = sorted(set(actual_by_id) - set(expected_by_id))
    mismatched = sorted(
        key for key in set(expected_by_id) & set(actual_by_id)
        if expected_by_id[key] != actual_by_id[key]
    )
    verified = (
        len(expected) > 0
        and len(expected) == len(actual)
        and not duplicate_expected
        and not duplicate_actual
        and not missing
        and not unexpected
        and not mismatched
    )
    return {
        "verified": verified,
        "expected_count": len(expected),
        "actual_count": len(actual),
        "duplicate_expected": duplicate_expected,
        "duplicate_actual": duplicate_actual,
        "missing": missing,
        "unexpected": unexpected,
        "mismatched": mismatched,
    }


def is_symlink(info: zipfile.ZipInfo) -> bool:
    mode = (info.external_attr >> 16) & 0xFFFF
    return stat.S_ISLNK(mode)


def materialize_verified_archive(archive_path: Path, destination: Path) -> Path:
    data = archive_path.read_bytes()
    sources, resolution = IDENTITY.read_required_sources_from_zip_bytes(
        data, IDENTITY.EXPECTED_SOURCE_SHA256
    )
    if not resolution["verified"] or not IDENTITY.verify_source_map(
        IDENTITY.EXPECTED_SOURCE_SHA256, sources
    )["verified"]:
        raise RuntimeError("source identity changed after archive verification")

    prefixes = []
    for required, member in resolution["resolved"].items():
        normalized = IDENTITY._safe_member_name(member)
        if normalized is None or not normalized.endswith(required):
            raise RuntimeError("invalid resolved member")
        prefixes.append(normalized[: -len(required)].rstrip("/"))
    if len(set(prefixes)) != 1:
        raise RuntimeError("required sources do not share one archive root")
    prefix = prefixes[0]

    with zipfile.ZipFile(archive_path, "r") as zf:
        for info in zf.infolist():
            if info.is_dir() or is_symlink(info):
                continue
            safe = IDENTITY._safe_member_name(info.filename)
            if safe is None:
                continue
            if prefix:
                prefix_slash = prefix + "/"
                if not safe.startswith(prefix_slash):
                    continue
                relative = safe[len(prefix_slash):]
            else:
                relative = safe
            if not relative:
                continue
            target = destination / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(zf.read(info))
    return destination


def run_command(args: list[str]) -> tuple[int, str, str]:
    completed = subprocess.run(
        args,
        cwd=ROOT,
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=False,
    )
    return completed.returncode, completed.stdout, completed.stderr


def verify(archive: Path | None, inputs: Path | None) -> dict:
    if archive is None or not archive.is_file():
        return report(
            "UNVERIFIED",
            "MISSING_FROZEN_ARCHIVE",
            expected_archive=IDENTITY.EXPECTED_ARCHIVE_NAME,
            expected_sha256=IDENTITY.EXPECTED_ARCHIVE_SHA256,
        )

    identity = IDENTITY.verify_archive(archive)
    if not identity["verified"]:
        return report("UNVERIFIED", "FROZEN_IDENTITY_MISMATCH", identity=identity)

    if inputs is None or not inputs.is_file():
        return report(
            "UNVERIFIED",
            "MISSING_PARITY_INPUTS",
            identity=identity,
        )

    try:
        parsed_inputs = json.loads(inputs.read_text())
    except (OSError, json.JSONDecodeError) as exc:
        return report("UNVERIFIED", "PARITY_INPUTS_INVALID", error=str(exc), identity=identity)
    if not isinstance(parsed_inputs, list) or not parsed_inputs:
        return report("UNVERIFIED", "PARITY_INPUTS_EMPTY", identity=identity)

    with tempfile.TemporaryDirectory(prefix="manutsosi-rc1-parity-") as tmp:
        temp = Path(tmp)
        source_root = temp / "source"
        oracle_output = temp / "oracle-vectors.json"
        kotlin_output = temp / "kotlin-vectors.json"
        try:
            materialize_verified_archive(archive, source_root)
        except Exception as exc:
            return report(
                "UNVERIFIED",
                "VERIFIED_ARCHIVE_MATERIALIZATION_FAILED",
                error=f"{type(exc).__name__}: {exc}",
                identity=identity,
            )

        rc, out, err = run_command([
            "node",
            str(ORACLE_RUNNER),
            str(source_root),
            str(inputs),
            str(oracle_output),
        ])
        if rc != 0 or not oracle_output.is_file():
            return report(
                "UNVERIFIED",
                "ORACLE_VECTOR_EXECUTION_FAILED",
                identity=identity,
                stdout=out.strip(),
                stderr=err.strip(),
            )

        rc, out, err = run_command([
            sys.executable,
            str(KOTLIN_RUNNER),
            str(inputs),
            str(kotlin_output),
        ])
        if rc != 0 or not kotlin_output.is_file():
            detail = out.strip() or err.strip()
            return report(
                "UNVERIFIED",
                "KOTLIN_PARITY_RUNNER_UNAVAILABLE",
                identity=identity,
                detail=detail,
            )

        parity = compare_vectors(oracle_output, kotlin_output)
        if not parity["verified"]:
            return report(
                "UNVERIFIED",
                "GOLDEN_PARITY_MISMATCH",
                identity=identity,
                parity=parity,
            )

        return report(
            "VERIFIED",
            "IDENTITY_AND_GOLDEN_PARITY_VERIFIED",
            identity=identity,
            parity=parity,
        )


def check_harness() -> dict:
    checks: dict[str, bool] = {}
    missing = verify(None, None)
    checks["missing_archive_fails_closed"] = (
        missing["state"] == "UNVERIFIED"
        and missing["reason"] == "MISSING_FROZEN_ARCHIVE"
    )

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        exact_a = root / "exact-a.json"
        exact_b = root / "exact-b.json"
        mismatch = root / "mismatch.json"
        vector = [{
            "snapshotId": "v1",
            "setupStatus": "WATCH",
            "score": 0,
            "direction": "LONG",
            "target3Feasible": False,
            "target4Feasible": False,
            "reasonCodes": ["A", "B"],
        }]
        exact_a.write_text(json.dumps(vector))
        exact_b.write_text(json.dumps(vector))
        changed = [dict(vector[0], reasonCodes=["B", "A"])]
        mismatch.write_text(json.dumps(changed))
        checks["exact_vectors_match"] = compare_vectors(exact_a, exact_b)["verified"]
        checks["reason_order_mismatch_fails"] = not compare_vectors(exact_a, mismatch)["verified"]

    rc, out, _ = run_command([sys.executable, str(KOTLIN_RUNNER)])
    checks["kotlin_runner_is_fail_closed_until_exact_port"] = (
        rc != 0 and "KOTLIN_RC1_EVALUATOR_NOT_IMPLEMENTED" in out
    )

    return {
        "state": "HARNESS_OK" if all(checks.values()) else "HARNESS_FAIL",
        "verified": False,
        "checks": checks,
        "note": "Harness self-check never establishes RC1 parity.",
    }


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Verify exact RC1 identity and semantic parity")
    parser.add_argument("--archive", type=Path)
    parser.add_argument("--inputs", type=Path)
    parser.add_argument("--check-harness", action="store_true")
    parser.add_argument("--json", action="store_true")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    result = check_harness() if args.check_harness else verify(args.archive, args.inputs)
    print(json.dumps(result, indent=2, sort_keys=True))
    if args.check_harness:
        return 0 if result["state"] == "HARNESS_OK" else 1
    return 0 if result["state"] == "VERIFIED" else 2


if __name__ == "__main__":
    sys.exit(main())
