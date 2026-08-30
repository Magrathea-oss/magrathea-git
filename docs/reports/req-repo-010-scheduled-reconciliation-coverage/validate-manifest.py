#!/usr/bin/env python3
"""Validate the bounded REQ-REPO-010 coverage evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
LOG_PATHS = {
    "00-initial-clean-verify-failure.log",
    "01-final-clean.log",
    "02-final-dual-bdd-coverage.log",
}
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-"
    rb"[89ab][0-9a-f]{3}-[0-9a-f]{12}\b"
)
RAW_FINGERPRINT = re.compile(rb"(?i)sha256:[0-9a-f]{64}\b")
ENCODED_HOSTED_IDENTITY = re.compile(rb"\b[A-Za-z0-9_-]{40,}\.git\b")
CREDENTIAL_PATTERNS = [
    re.compile(rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+"),
    re.compile(rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*[^\s,;]+"),
    re.compile(rb"(?i)://[^\s/:@]+:[^\s/@]+@"),
    re.compile(rb"-----BEGIN\s+[A-Z ]*PRIVATE\s+KEY-----"),
    re.compile(rb"\$" + rb"argon2(?:id|i|d)\$"),
]


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        findings.append({"path": label, "rule": "UTF8"})
        return

    private_home = str(Path.home()).encode("utf-8")
    private_maven = str(Path.home() / ("." + "m2")).encode("utf-8")
    project_root = str(PROJECT_ROOT).encode("utf-8")
    generic_home_root = b"/" + b"home/"
    temporary_roots = [b"/" + b"tmp/", b"/var/" + b"tmp/"]
    checks = [
        ("PROJECT_ROOT_PATH", project_root in data),
        ("PRIVATE_HOME_PATH", private_home in data),
        ("PRIVATE_MAVEN_PATH", private_maven in data),
        ("GENERIC_HOME_PATH", generic_home_root in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in temporary_roots)),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
        ("CREDENTIAL_VALUE", any(pattern.search(data) for pattern in CREDENTIAL_PATTERNS)),
    ]
    if label in LOG_PATHS:
        checks.extend([
            ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
            ("RAW_FINGERPRINT", RAW_FINGERPRINT.search(data) is not None),
            ("ENCODED_HOSTED_IDENTITY", ENCODED_HOSTED_IDENTITY.search(data) is not None),
        ])
    for rule, matched in checks:
        if matched:
            findings.append({"path": label, "rule": rule})


def main() -> int:
    violations: list[dict[str, str]] = []
    manifest_bytes = MANIFEST_PATH.read_bytes()
    try:
        manifest = json.loads(manifest_bytes)
    except json.JSONDecodeError as failure:
        print(json.dumps({
            "schemaVersion": 1,
            "result": "FAIL",
            "manifestSha256": sha256(manifest_bytes),
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }, indent=2, sort_keys=True))
        return 1

    if manifest.get("schemaVersion") != 1:
        violations.append({"path": "manifest.json", "rule": "SCHEMA_VERSION"})
    if manifest.get("excludedSelfReferentialFiles") != EXPECTED_EXCLUSIONS:
        violations.append({"path": "manifest.json", "rule": "EXCLUSION_SET"})

    entries = manifest.get("entries")
    if not isinstance(entries, list):
        entries = []
        violations.append({"path": "manifest.json", "rule": "ENTRIES_ARRAY"})
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if paths != sorted(paths) or len(paths) != len(set(paths)):
        violations.append({"path": "manifest.json", "rule": "SORTED_UNIQUE_PATHS"})

    scan_findings: list[dict[str, str]] = []
    for entry in entries:
        if not isinstance(entry, dict):
            violations.append({"path": "manifest.json", "rule": "ENTRY_OBJECT"})
            continue
        relative = entry.get("path")
        if not isinstance(relative, str):
            violations.append({"path": "manifest.json", "rule": "ENTRY_PATH"})
            continue
        pure = PurePosixPath(relative)
        if pure.is_absolute() or ".." in pure.parts or relative in EXPECTED_EXCLUSIONS:
            violations.append({"path": relative, "rule": "SAFE_BOUNDED_PATH"})
            continue
        path = BASE / relative
        if not path.is_file():
            violations.append({"path": relative, "rule": "FILE_PRESENT"})
            continue
        data = path.read_bytes()
        actual = {
            "sha256": sha256(data),
            "bytes": len(data),
            "lines": data.count(b"\n"),
        }
        for key, value in actual.items():
            if entry.get(key) != value:
                violations.append({"path": relative, "rule": key.upper()})
        scan_text(relative, data, scan_findings)

    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        if receipt.get("status") != "COVERAGE_GENERATED_WITH_GAPS":
            violations.append({"path": "coverage-receipt.json", "rule": "HONEST_STATUS"})
        if receipt.get("finalCompletionClaim") is not False:
            violations.append({"path": "coverage-receipt.json", "rule": "NO_COMPLETION_CLAIM"})
        source = receipt.get("sourceBoundary", {})
        if source.get("headCommit") != "0846822d3f250eb5bcdd363fe3d7e3d64ee6957f":
            violations.append({"path": "coverage-receipt.json", "rule": "HEAD_COMMIT"})
        if source.get("headTree") != "3936d9293156e48b18ae1366edc8ca6dfdb9dcac":
            violations.append({"path": "coverage-receipt.json", "rule": "HEAD_TREE"})
        if receipt.get("crossModuleCorrelation", {}).get("result") != "PASS_WITH_CHILD_JVM_GAP":
            violations.append({"path": "coverage-receipt.json", "rule": "CHILD_JVM_GAP"})
    except (OSError, json.JSONDecodeError) as failure:
        violations.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    canonical_entries = json.dumps(
        entries, ensure_ascii=False, separators=(",", ":"), sort_keys=True
    ).encode("utf-8")
    receipt = {
        "schemaVersion": 1,
        "result": "PASS" if not violations else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "sanitizationScan": {
            "filesScanned": len(entries) + 1,
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "violations": violations,
    }
    print(json.dumps(receipt, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
