#!/usr/bin/env python3
"""Offline intake verifier for the frozen manutSosi RC1 Market oracle.

This tool verifies identity only. It never executes recovered JavaScript and never
claims semantic parity. ZIP members are read in memory and are never extracted.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import sys
import tempfile
import zipfile
from pathlib import Path
from typing import Mapping

EXPECTED_ARCHIVE_NAME = "manutSosi-RC1-FC2-FINAL-FROZEN.zip"
EXPECTED_ARCHIVE_SHA256 = "2409949900c11bccf7fea2fabf4474f4f846f1303b7c45fcbac7d33befa12438"
EXPECTED_CALIBRATION = "FC1_EMPIRICAL_REST90D_ATR3_H16_S16"
EXPECTED_SOURCE_SHA256 = {
    "src/decision/evaluate.js": "2a4d8fbb2d68b76404bb997f46673e1b9a86d41ed4ab23aade4363b3087be14d",
    "src/decision/gates.js": "9c0e177af5c63ffa6ccc74be15c2fd172e542b5fafdba425802f0330d961b5c4",
    "src/decision/scoring.js": "12aaf62a1c82ddf6cad2443030fa9195113b30b0c8f0ffd0441660eb01f23f89",
    "src/decision/targets.js": "1e88d8a57a1e10137f2b20f5498d928522a5c13ee549bfff306a1e58117197ef",
}


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def verify_source_map(
    expected: Mapping[str, str],
    source_map: Mapping[str, bytes],
) -> dict:
    matched: list[str] = []
    missing: list[str] = []
    mismatched: list[str] = []

    for required_path, expected_hash in expected.items():
        data = source_map.get(required_path)
        if data is None:
            missing.append(required_path)
        elif sha256_bytes(data) == expected_hash.lower():
            matched.append(required_path)
        else:
            mismatched.append(required_path)

    return {
        "verified": not missing and not mismatched and set(matched) == set(expected),
        "matched": matched,
        "missing": missing,
        "mismatched": mismatched,
    }


def _safe_member_name(raw_name: str) -> str | None:
    normalized = raw_name.replace("\\", "/")
    while normalized.startswith("./"):
        normalized = normalized[2:]
    if normalized.startswith("/"):
        return None
    parts = [part for part in normalized.split("/") if part not in ("", ".")]
    if not parts or ".." in parts:
        return None
    return "/".join(parts)


def resolve_required_zip_members(
    member_names: list[str],
    required_paths: Mapping[str, str],
) -> dict:
    safe_names = {
        raw: safe
        for raw in member_names
        if (safe := _safe_member_name(raw)) is not None
    }
    resolved: dict[str, str] = {}
    missing: list[str] = []
    ambiguous: dict[str, list[str]] = {}

    for required in required_paths:
        matches = [
            raw
            for raw, safe in safe_names.items()
            if safe == required or safe.endswith("/" + required)
        ]
        if len(matches) == 1:
            resolved[required] = matches[0]
        elif not matches:
            missing.append(required)
        else:
            ambiguous[required] = sorted(matches)

    return {
        "resolved": resolved,
        "missing": missing,
        "ambiguous": ambiguous,
        "verified": not missing
        and not ambiguous
        and set(resolved) == set(required_paths),
    }


def read_required_sources_from_zip_bytes(
    zip_bytes: bytes,
    expected_sources: Mapping[str, str],
) -> tuple[dict[str, bytes], dict]:
    try:
        with zipfile.ZipFile(io.BytesIO(zip_bytes), "r") as archive:
            file_members = [
                info.filename
                for info in archive.infolist()
                if not info.is_dir()
            ]
            resolution = resolve_required_zip_members(file_members, expected_sources)
            if not resolution["verified"]:
                return {}, resolution

            source_map = {
                required: archive.read(member_name)
                for required, member_name in resolution["resolved"].items()
            }
            return source_map, resolution
    except (zipfile.BadZipFile, OSError, RuntimeError, KeyError) as exc:
        return {}, {
            "resolved": {},
            "missing": list(expected_sources),
            "ambiguous": {},
            "verified": False,
            "error": f"{type(exc).__name__}: {exc}",
        }


def verify_archive(path: Path) -> dict:
    if not path.is_file():
        return {
            "mode": "archive",
            "verified": False,
            "expected_archive_name": EXPECTED_ARCHIVE_NAME,
            "archive_path": str(path),
            "archive_sha256": None,
            "archive_hash_matches": False,
            "source_report": None,
            "member_resolution": None,
            "error": "archive file not found",
        }

    archive_hash = sha256_file(path)
    data = path.read_bytes()
    source_map, resolution = read_required_sources_from_zip_bytes(
        data, EXPECTED_SOURCE_SHA256
    )
    source_report = verify_source_map(EXPECTED_SOURCE_SHA256, source_map)

    verified = (
        archive_hash == EXPECTED_ARCHIVE_SHA256
        and resolution["verified"]
        and source_report["verified"]
    )
    return {
        "mode": "archive",
        "verified": verified,
        "expected_archive_name": EXPECTED_ARCHIVE_NAME,
        "archive_path": str(path),
        "archive_sha256": archive_hash,
        "archive_hash_matches": archive_hash == EXPECTED_ARCHIVE_SHA256,
        "calibration": EXPECTED_CALIBRATION,
        "source_report": source_report,
        "member_resolution": resolution,
    }


def verify_source_root(root: Path) -> dict:
    source_map: dict[str, bytes] = {}
    read_errors: dict[str, str] = {}

    for required in EXPECTED_SOURCE_SHA256:
        path = root / Path(required)
        try:
            if path.is_file():
                source_map[required] = path.read_bytes()
        except OSError as exc:
            read_errors[required] = f"{type(exc).__name__}: {exc}"

    source_report = verify_source_map(EXPECTED_SOURCE_SHA256, source_map)
    verified = source_report["verified"] and not read_errors
    return {
        "mode": "source-root",
        "verified": verified,
        "source_root": str(root),
        "calibration": EXPECTED_CALIBRATION,
        "source_report": source_report,
        "read_errors": read_errors,
        "note": "Source-only identity matches current P2C semantics; archive provenance is not proven unless the archive is also verified.",
    }


def _make_zip_bytes(entries: Mapping[str, bytes]) -> bytes:
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED) as archive:
        for name, data in entries.items():
            archive.writestr(name, data)
    return buffer.getvalue()


def self_test() -> dict:
    checks: dict[str, bool] = {}

    expected = {
        "src/decision/a.js": sha256_bytes(b"A"),
        "src/decision/b.js": sha256_bytes(b"B"),
    }

    exact = verify_source_map(
        expected,
        {
            "src/decision/a.js": b"A",
            "src/decision/b.js": b"B",
        },
    )
    checks["source_exact_match"] = exact["verified"]

    missing = verify_source_map(expected, {"src/decision/a.js": b"A"})
    checks["source_missing_fails"] = (
        not missing["verified"] and missing["missing"] == ["src/decision/b.js"]
    )

    mismatch = verify_source_map(
        expected,
        {
            "src/decision/a.js": b"WRONG",
            "src/decision/b.js": b"B",
        },
    )
    checks["source_mismatch_fails"] = (
        not mismatch["verified"]
        and mismatch["mismatched"] == ["src/decision/a.js"]
    )

    nested_zip = _make_zip_bytes(
        {
            "rc1-root/src/decision/a.js": b"A",
            "rc1-root/src/decision/b.js": b"B",
        }
    )
    nested_sources, nested_resolution = read_required_sources_from_zip_bytes(
        nested_zip, expected
    )
    checks["zip_unique_suffix_resolves"] = (
        nested_resolution["verified"]
        and verify_source_map(expected, nested_sources)["verified"]
    )

    duplicate_zip = _make_zip_bytes(
        {
            "one/src/decision/a.js": b"A",
            "two/src/decision/a.js": b"A",
            "one/src/decision/b.js": b"B",
        }
    )
    _, duplicate_resolution = read_required_sources_from_zip_bytes(
        duplicate_zip, expected
    )
    checks["zip_duplicate_required_path_fails"] = (
        not duplicate_resolution["verified"]
        and "src/decision/a.js" in duplicate_resolution["ambiguous"]
    )

    traversal_zip = _make_zip_bytes(
        {
            "../src/decision/a.js": b"A",
            "src/decision/b.js": b"B",
        }
    )
    _, traversal_resolution = read_required_sources_from_zip_bytes(
        traversal_zip, expected
    )
    checks["zip_traversal_member_ignored"] = (
        not traversal_resolution["verified"]
        and "src/decision/a.js" in traversal_resolution["missing"]
    )

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        (root / "src/decision").mkdir(parents=True)
        (root / "src/decision/a.js").write_bytes(b"A")
        (root / "src/decision/b.js").write_bytes(b"B")
        local_map = {
            rel: (root / rel).read_bytes()
            for rel in expected
        }
        checks["source_root_exact_paths"] = verify_source_map(
            expected, local_map
        )["verified"]

    passed = all(checks.values())
    return {
        "mode": "self-test",
        "verified": passed,
        "checks": checks,
    }


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description=(
            "Verify recovered RC1 frozen-oracle identity. "
            "This tool does not execute JavaScript or prove semantic parity."
        )
    )
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--archive", type=Path, help="Recovered frozen RC1 ZIP")
    group.add_argument(
        "--source-root",
        type=Path,
        help="Directory containing exact src/decision/*.js relative paths",
    )
    group.add_argument(
        "--self-test",
        action="store_true",
        help="Run verifier mechanics tests without real RC1 material",
    )
    parser.add_argument(
        "--json",
        action="store_true",
        help="Emit machine-readable JSON only",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    if args.self_test:
        report = self_test()
    elif args.archive is not None:
        report = verify_archive(args.archive)
    else:
        report = verify_source_root(args.source_root)

    if args.json:
        print(json.dumps(report, indent=2, sort_keys=True))
    else:
        print(json.dumps(report, indent=2, sort_keys=True))
        if report["verified"]:
            print("RC1 ORACLE IDENTITY: VERIFIED")
        else:
            print("RC1 ORACLE IDENTITY: UNVERIFIED / FAIL-CLOSED")

    return 0 if report["verified"] else 1


if __name__ == "__main__":
    sys.exit(main())
