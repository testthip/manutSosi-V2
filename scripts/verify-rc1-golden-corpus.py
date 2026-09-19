#!/usr/bin/env python3
"""Validate RC1 golden-corpus interchange files without inventing oracle behavior.

This tool validates structure, declared frozen-oracle identity, and deterministic
GoldenDecision-shaped vectors. It does not execute the JS oracle and it does not
prove that declared provenance is truthful; real recovered material must first
pass scripts/verify-rc1-oracle.py.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
import tempfile
from pathlib import Path
from typing import Any, Mapping

SCHEMA_VERSION = 1

EXPECTED_ARCHIVE_NAME = "manutSosi-RC1-FC2-FINAL-FROZEN.zip"
EXPECTED_ARCHIVE_SHA256 = "2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438"
EXPECTED_CALIBRATION = "FC1_EMPIRICAL_REST90D_ATR3_H16_S16"
EXPECTED_SOURCE_SHA256 = {
    "src/decision/evaluate.js": "2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d",
    "src/decision/gates.js": "9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4",
    "src/decision/scoring.js": "12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89",
    "src/decision/targets.js": "1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef",
}

ROOT_FIELDS = {"schemaVersion", "corpusId", "oracle", "vectors"}
ORACLE_FIELDS = {
    "archiveName",
    "archiveSha256",
    "calibrationVersion",
    "sourceSha256",
}
VECTOR_FIELDS = {
    "snapshotId",
    "setupStatus",
    "score",
    "direction",
    "target3Feasible",
    "target4Feasible",
    "reasonCodes",
}
SETUP_STATUSES = {"READY", "WATCH", "NO_SETUP", "BLOCKED"}
DIRECTIONS = {"LONG", "NONE"}


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def canonical_json_bytes(value: Any) -> bytes:
    return json.dumps(
        value,
        sort_keys=True,
        separators=(",", ":"),
        ensure_ascii=False,
    ).encode("utf-8")


def exact_fields(value: Any, expected: set[str], label: str, errors: list[str]) -> bool:
    if not isinstance(value, dict):
        errors.append(f"{label} must be an object")
        return False
    actual = set(value)
    missing = sorted(expected - actual)
    unknown = sorted(actual - expected)
    if missing:
        errors.append(f"{label} missing fields: {', '.join(missing)}")
    if unknown:
        errors.append(f"{label} unknown fields: {', '.join(unknown)}")
    return not missing and not unknown


def validate_oracle(value: Any, errors: list[str]) -> None:
    if not exact_fields(value, ORACLE_FIELDS, "oracle", errors):
        if not isinstance(value, dict):
            return

    if value.get("archiveName") != EXPECTED_ARCHIVE_NAME:
        errors.append("oracle.archiveName does not match frozen RC1 identity")
    if value.get("archiveSha256") != EXPECTED_ARCHIVE_SHA256:
        errors.append("oracle.archiveSha256 does not match frozen RC1 identity")
    if value.get("calibrationVersion") != EXPECTED_CALIBRATION:
        errors.append("oracle.calibrationVersion does not match frozen RC1 identity")

    source_hashes = value.get("sourceSha256")
    if not isinstance(source_hashes, dict):
        errors.append("oracle.sourceSha256 must be an object")
        return

    actual_keys = set(source_hashes)
    expected_keys = set(EXPECTED_SOURCE_SHA256)
    missing = sorted(expected_keys - actual_keys)
    unknown = sorted(actual_keys - expected_keys)
    if missing:
        errors.append("oracle.sourceSha256 missing paths: " + ", ".join(missing))
    if unknown:
        errors.append("oracle.sourceSha256 unknown paths: " + ", ".join(unknown))

    for path, expected_hash in EXPECTED_SOURCE_SHA256.items():
        if source_hashes.get(path) != expected_hash:
            errors.append(f"oracle.sourceSha256 mismatch: {path}")


def validate_vector(value: Any, index: int, errors: list[str]) -> str | None:
    label = f"vectors[{index}]"
    if not exact_fields(value, VECTOR_FIELDS, label, errors):
        if not isinstance(value, dict):
            return None

    snapshot_id = value.get("snapshotId")
    if not isinstance(snapshot_id, str) or not snapshot_id.strip():
        errors.append(f"{label}.snapshotId must be a non-blank string")
        snapshot_id = None

    status = value.get("setupStatus")
    if status not in SETUP_STATUSES:
        errors.append(f"{label}.setupStatus must be one of {sorted(SETUP_STATUSES)}")

    score = value.get("score")
    if type(score) is not int or not (0 <= score <= 100):
        errors.append(f"{label}.score must be an integer in 0..100")

    direction = value.get("direction")
    if direction not in DIRECTIONS:
        errors.append(f"{label}.direction must be one of {sorted(DIRECTIONS)}")

    if type(value.get("target3Feasible")) is not bool:
        errors.append(f"{label}.target3Feasible must be boolean")
    if type(value.get("target4Feasible")) is not bool:
        errors.append(f"{label}.target4Feasible must be boolean")

    reason_codes = value.get("reasonCodes")
    if not isinstance(reason_codes, list):
        errors.append(f"{label}.reasonCodes must be an ordered list")
    else:
        for reason_index, reason in enumerate(reason_codes):
            if not isinstance(reason, str) or not reason.strip():
                errors.append(
                    f"{label}.reasonCodes[{reason_index}] must be a non-blank string"
                )

    return snapshot_id if isinstance(snapshot_id, str) and snapshot_id.strip() else None


def validate_corpus(value: Any) -> dict:
    errors: list[str] = []

    if not exact_fields(value, ROOT_FIELDS, "root", errors):
        if not isinstance(value, dict):
            return {"verified": False, "errors": errors, "vector_count": 0}

    if value.get("schemaVersion") != SCHEMA_VERSION:
        errors.append(f"schemaVersion must equal {SCHEMA_VERSION}")

    corpus_id = value.get("corpusId")
    if not isinstance(corpus_id, str) or not corpus_id.strip():
        errors.append("corpusId must be a non-blank string")

    validate_oracle(value.get("oracle"), errors)

    vectors = value.get("vectors")
    vector_count = len(vectors) if isinstance(vectors, list) else 0
    if not isinstance(vectors, list):
        errors.append("vectors must be a list")
        vectors = []
    elif not vectors:
        errors.append("vectors must be non-empty")

    seen: set[str] = set()
    duplicates: set[str] = set()
    for index, vector in enumerate(vectors):
        snapshot_id = validate_vector(vector, index, errors)
        if snapshot_id is not None:
            if snapshot_id in seen:
                duplicates.add(snapshot_id)
            seen.add(snapshot_id)

    if duplicates:
        errors.append(
            "duplicate snapshotId values: " + ", ".join(sorted(duplicates))
        )

    return {
        "verified": not errors,
        "errors": errors,
        "vector_count": vector_count,
        "snapshot_ids": sorted(seen),
    }


def validate_file(path: Path) -> dict:
    if not path.is_file():
        return {
            "verified": False,
            "errors": ["corpus file not found"],
            "vector_count": 0,
            "path": str(path),
        }

    raw = path.read_bytes()
    try:
        value = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        return {
            "verified": False,
            "errors": [f"invalid UTF-8 JSON: {type(exc).__name__}: {exc}"],
            "vector_count": 0,
            "path": str(path),
            "raw_sha256": sha256_bytes(raw),
        }

    report = validate_corpus(value)
    report.update(
        {
            "path": str(path),
            "raw_sha256": sha256_bytes(raw),
            "canonical_sha256": sha256_bytes(canonical_json_bytes(value)),
            "provenance_note": (
                "Frozen identity declarations match only when verified=true. "
                "Actual source/archive identity must be established independently "
                "with verify-rc1-oracle.py."
            ),
        }
    )
    return report


def synthetic_valid_corpus() -> dict:
    return {
        "schemaVersion": SCHEMA_VERSION,
        "corpusId": "SELF_TEST_SYNTHETIC_ONLY",
        "oracle": {
            "archiveName": EXPECTED_ARCHIVE_NAME,
            "archiveSha256": EXPECTED_ARCHIVE_SHA256,
            "calibrationVersion": EXPECTED_CALIBRATION,
            "sourceSha256": dict(EXPECTED_SOURCE_SHA256),
        },
        "vectors": [
            {
                "snapshotId": "synthetic-001",
                "setupStatus": "WATCH",
                "score": 50,
                "direction": "LONG",
                "target3Feasible": True,
                "target4Feasible": False,
                "reasonCodes": ["SELF_TEST_A", "SELF_TEST_B"],
            }
        ],
    }


def self_test() -> dict:
    checks: dict[str, bool] = {}

    valid = synthetic_valid_corpus()
    checks["valid_synthetic_corpus"] = validate_corpus(valid)["verified"]

    empty = json.loads(json.dumps(valid))
    empty["vectors"] = []
    checks["empty_vectors_fail"] = not validate_corpus(empty)["verified"]

    duplicate = json.loads(json.dumps(valid))
    duplicate["vectors"].append(dict(duplicate["vectors"][0]))
    checks["duplicate_snapshot_id_fails"] = not validate_corpus(duplicate)["verified"]

    unknown = json.loads(json.dumps(valid))
    unknown["vectors"][0]["hiddenPolicy"] = "NOT_ALLOWED"
    checks["unknown_vector_field_fails"] = not validate_corpus(unknown)["verified"]

    wrong_status = json.loads(json.dumps(valid))
    wrong_status["vectors"][0]["setupStatus"] = "SURGE"
    checks["invalid_setup_status_fails"] = not validate_corpus(wrong_status)["verified"]

    bool_score = json.loads(json.dumps(valid))
    bool_score["vectors"][0]["score"] = True
    checks["boolean_score_fails"] = not validate_corpus(bool_score)["verified"]

    wrong_provenance = json.loads(json.dumps(valid))
    wrong_provenance["oracle"]["archiveSha256"] = "0" * 64
    checks["wrong_declared_provenance_fails"] = not validate_corpus(
        wrong_provenance
    )["verified"]

    reordered_reasons = json.loads(json.dumps(valid))
    reordered_reasons["vectors"][0]["reasonCodes"] = ["SELF_TEST_B", "SELF_TEST_A"]
    checks["reason_order_changes_canonical_hash"] = (
        sha256_bytes(canonical_json_bytes(valid))
        != sha256_bytes(canonical_json_bytes(reordered_reasons))
    )

    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / "corpus.json"
        path.write_text(json.dumps(valid), encoding="utf-8")
        checks["file_validation"] = validate_file(path)["verified"]

    return {
        "mode": "self-test",
        "verified": all(checks.values()),
        "checks": checks,
    }


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description=(
            "Validate GoldenDecision-shaped RC1 corpus files. "
            "This does not execute the JS oracle or prove semantic parity."
        )
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--corpus", type=Path, help="Golden corpus JSON file")
    group.add_argument(
        "--self-test",
        action="store_true",
        help="Run validator mechanics using synthetic vectors only",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="Emit machine-readable JSON only",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    report = self_test() if args.self_test else validate_file(args.corpus)

    print(json.dumps(report, indent=2, sort_keys=True))
    if not args.json:
        if report["verified"]:
            print("RC1 GOLDEN CORPUS CONTRACT: VALID")
        else:
            print("RC1 GOLDEN CORPUS CONTRACT: INVALID / FAIL-CLOSED")

    return 0 if report["verified"] else 1


if __name__ == "__main__":
    sys.exit(main())
