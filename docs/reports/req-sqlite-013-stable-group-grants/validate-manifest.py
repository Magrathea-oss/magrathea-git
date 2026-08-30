#!/usr/bin/env python3
"""Deterministically validate the bounded REQ-SQLITE-013 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
BASE_COMMIT = "e994e704284b079242eed5653100d719b1e202b0"
BASE_TREE = "495b293c26d5bf6f2dadd8744784457221e738fd"
EXPECTED_PAYLOADS = sorted([
    "README.md",
    "focused-green-run-1.log",
    "focused-green-run-2.log",
    "fully-bound-red-receipt.json",
    "fully-bound-red.log",
    "sanitization-report.json",
    "source-hashes.json",
    "validate-manifest.py",
    "verification-receipt.json",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
PRIVATE_PATH = re.compile(rb"/(?:home|root|tmp|var/tmp)/")
JDBC_URL = re.compile(rb"(?i)jdbc:[^\s]+")
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+"
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?i)(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+"
)
PRIVATE_KEY = re.compile(rb"-----BEGIN[^\n]*PRIVATE KEY-----")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def line_count(data: bytes) -> int:
    return data.count(b"\n")


def add(findings: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def load_json(name: str, findings: list[dict[str, str]]) -> dict[str, object]:
    try:
        value = json.loads((BASE / name).read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, name, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, name, "JSON_OBJECT")
        return {}
    return value


def scan_text(name: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        add(findings, name, "UTF8")
        return
    rules = {
        "PRIVATE_PATH": PRIVATE_PATH.search(data),
        "JDBC_URL": JDBC_URL.search(data),
        "PHC_VALUE": PHC_VALUE.search(data),
        "AUTHORIZATION_VALUE": AUTHORIZATION_VALUE.search(data),
        "CREDENTIAL_ASSIGNMENT": CREDENTIAL_ASSIGNMENT.search(data),
        "PRIVATE_KEY": PRIVATE_KEY.search(data),
        "ANSI": b"\x1b" in data,
        "CARRIAGE_RETURN": b"\r" in data,
    }
    for rule, matched in rules.items():
        if matched:
            add(findings, name, rule)


def validate_manifest(findings: list[dict[str, str]]) -> None:
    manifest = load_json("manifest.json", findings)
    if manifest.get("schemaVersion") != 1:
        add(findings, "manifest.json", "SCHEMA_VERSION")
    if manifest.get("requirementId") != "REQ-SQLITE-013":
        add(findings, "manifest.json", "REQUIREMENT")
    source = manifest.get("sourceBoundary", {})
    if not isinstance(source, dict) or source.get("baseCommit") != BASE_COMMIT or (
            source.get("baseTree") != BASE_TREE):
        add(findings, "manifest.json", "SOURCE_BOUNDARY")
    entries = manifest.get("entries", [])
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return
    observed_paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if observed_paths != EXPECTED_PAYLOADS:
        add(findings, "manifest.json", "EXACT_PAYLOADS")
    if manifest.get("excludedFromSelfHash") != EXPECTED_EXCLUSIONS:
        add(findings, "manifest.json", "EXCLUSIONS")
    if manifest.get("datasetRecordingRequested") is not False or (
            manifest.get("datasetWriterStatus") != "NOT_APPLICABLE_STORY_DRIVEN"):
        add(findings, "manifest.json", "DATASET_BOUNDARY")
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = entry.get("path")
        if not isinstance(name, str):
            add(findings, "manifest.json", "ENTRY_PATH")
            continue
        pure = PurePosixPath(name)
        if pure.is_absolute() or ".." in pure.parts or len(pure.parts) != 1:
            add(findings, name, "SAFE_RELATIVE_PATH")
            continue
        path = BASE / name
        if not path.is_file() or path.is_symlink():
            add(findings, name, "REGULAR_FILE")
            continue
        data = path.read_bytes()
        if entry.get("sha256") != sha256(data):
            add(findings, name, "SHA256")
        if entry.get("bytes") != len(data):
            add(findings, name, "BYTES")
        if entry.get("lines") != line_count(data):
            add(findings, name, "LINES")
        if name != "validate-manifest.py":
            scan_text(name, data, findings)
    actual = sorted(path.name for path in BASE.iterdir() if path.is_file())
    allowed = sorted(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    if actual != allowed:
        add(findings, ".", "EXACT_DIRECTORY_INVENTORY", repr(actual))


def validate_red(findings: list[dict[str, str]]) -> None:
    log = (BASE / "fully-bound-red.log").read_text(encoding="utf-8")
    required = [
        "1 scenarios (1 failed)",
        "59 steps (13 passed, 45 skipped, 1 failed)",
        "Meaningful RED: production retained permission_scope, "
        "the namespace_group foreign key, and route-keyed current authorization",
    ]
    if any(value not in log for value in required):
        add(findings, "fully-bound-red.log", "RED_SUMMARY")
    receipt = load_json("fully-bound-red-receipt.json", findings)
    cucumber = receipt.get("cucumber", {})
    evidence = receipt.get("evidence", {})
    if receipt.get("classification") != "MEANINGFUL_PRODUCTION_RED" or (
            receipt.get("result") != "EXPECTED_RED_CONFIRMED"):
        add(findings, "fully-bound-red-receipt.json", "CLASSIFICATION")
    if not isinstance(cucumber, dict) or cucumber.get("undefinedSteps") != 0 or (
            cucumber.get("concreteSteps") != 59) or (
            cucumber.get("passedStepsBeforeFailure") != 13):
        add(findings, "fully-bound-red-receipt.json", "FULL_BINDING")
    if not isinstance(evidence, dict) or evidence.get("sanitizedLogSha256") != sha256(
            (BASE / "fully-bound-red.log").read_bytes()):
        add(findings, "fully-bound-red-receipt.json", "LOG_BINDING")
    if receipt.get("productionEditBoundary") != "BEFORE_PRODUCTION_EDITS":
        add(findings, "fully-bound-red-receipt.json", "CHRONOLOGY")


def validate_green(findings: list[dict[str, str]]) -> None:
    for name in ["focused-green-run-1.log", "focused-green-run-2.log"]:
        log = (BASE / name).read_text(encoding="utf-8")
        if "1 scenarios (1 passed)" not in log or "59 steps (59 passed)" not in log:
            add(findings, name, "GREEN_SUMMARY")
    receipt = load_json("verification-receipt.json", findings)
    if receipt.get("result") != "PASS" or (
            receipt.get("status") != "implemented-and-validated-not-promoted"):
        add(findings, "verification-receipt.json", "RESULT")
    focused = receipt.get("focusedPasses", [])
    if not isinstance(focused, list) or len(focused) != 2:
        add(findings, "verification-receipt.json", "FOCUSED_PASS_COUNT")
    else:
        for index, entry in enumerate(focused, start=1):
            if not isinstance(entry, dict) or entry.get("sequence") != index or (
                    entry.get("result") != "PASS") or entry.get("scenarios") != 1 or (
                    entry.get("steps") != 59):
                add(findings, "verification-receipt.json", "FOCUSED_PASS")
                continue
            log_name = entry.get("sanitizedLog")
            if not isinstance(log_name, str) or entry.get("sanitizedLogSha256") != sha256(
                    (BASE / log_name).read_bytes()):
                add(findings, "verification-receipt.json", "FOCUSED_LOG_BINDING")
    migration = receipt.get("migrationEvidence", {})
    expected_migration = {
        "legacyTupleCount": 5,
        "stableMappedTupleCount": 5,
        "sourceMinusTargetCount": 0,
        "targetMinusSourceCount": 0,
        "generatedOrDerivedGroupIds": 0,
        "temporaryObjectsAfterSuccess": 0,
        "stableReplayTupleChangingDml": 0,
        "foreignKeysAfterMigration": 0,
        "unrelatedAuthorityChanges": 0,
        "externalEffects": 0,
    }
    if not isinstance(migration, dict) or any(
            migration.get(key) != expected for key, expected in expected_migration.items()):
        add(findings, "verification-receipt.json", "MIGRATION_TOTALS")
    rejections = receipt.get("rejectionEvidence", {})
    expected_rejections = {
        "independentFixtures": 20,
        "mappingRejections": 4,
        "shapeRejections": 14,
        "sourceIntegrityRejections": 2,
        "typedFailures": 20,
        "safeMessageMatches": 20,
        "completeRollbacks": 20,
        "retainedPartialStableCopies": 0,
        "retainedMigrationObjects": 0,
        "fallbackMappings": 0,
        "retries": 0,
    }
    if not isinstance(rejections, dict) or any(
            rejections.get(key) != expected for key, expected in expected_rejections.items()):
        add(findings, "verification-receipt.json", "REJECTION_TOTALS")
    verification = receipt.get("verification", [])
    expected_ids = [
        "baseline-26-project-test-compile",
        "baseline-parent-semantics",
        "focused-req-sqlite-013-pass-1",
        "parents-plus-req-sqlite-013",
        "cqrs-sqlite-rest-regressions",
        "req-web-003-browser-regression",
        "final-26-project-test-compile",
        "affected-reactor-verify",
        "full-unfiltered-reactor-verify",
        "focused-req-sqlite-013-pass-2",
    ]
    observed_ids = [entry.get("id") for entry in verification
                    if isinstance(entry, dict)] if isinstance(verification, list) else []
    if observed_ids != expected_ids or any(
            entry.get("result") != "PASS" or entry.get("exitCode") != 0
            for entry in verification if isinstance(entry, dict)):
        add(findings, "verification-receipt.json", "VERIFICATION_SEQUENCE")
    coverage = receipt.get("coverage", {})
    if coverage != {
        "cleanCommandRun": False,
        "coverageRunPerformed": False,
        "coverageClaimMade": False,
        "status": "PENDING_JAVA_COVERAGE_TOOL",
    }:
        add(findings, "verification-receipt.json", "COVERAGE_BOUNDARY")
    provenance = receipt.get("implementationProvenance", {})
    if not isinstance(provenance, dict) or provenance.get(
            "datasetRecordingRequested") is not False or provenance.get(
            "datasetWriterStatus") != "NOT_APPLICABLE_STORY_DRIVEN":
        add(findings, "verification-receipt.json", "DATASET_BOUNDARY")


def validate_source_hashes(findings: list[dict[str, str]]) -> None:
    inventory = load_json("source-hashes.json", findings)
    entries = inventory.get("entries", [])
    if inventory.get("baseCommit") != BASE_COMMIT or inventory.get("baseTree") != BASE_TREE or (
            inventory.get("entryCount") != 29) or not isinstance(entries, list) or (
            len(entries) != 29):
        add(findings, "source-hashes.json", "INVENTORY")
        return
    observed_paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if observed_paths != sorted(observed_paths) or len(set(observed_paths)) != 29:
        add(findings, "source-hashes.json", "PATH_ORDER")
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "source-hashes.json", "ENTRY")
            continue
        relative = entry["path"]
        pure = PurePosixPath(relative)
        if pure.is_absolute() or ".." in pure.parts:
            add(findings, "source-hashes.json", "SAFE_PATH", relative)
            continue
        source = PROJECT_ROOT / relative
        post = entry.get("postEditSha256")
        if post == "DELETED":
            if source.exists():
                add(findings, "source-hashes.json", "EXPECTED_DELETED", relative)
        elif not source.is_file() or sha256(source.read_bytes()) != post:
            add(findings, "source-hashes.json", "POST_HASH", relative)
        pre = entry.get("preEditSha256")
        base = subprocess.run(
            ["git", "show", f"{BASE_COMMIT}:{relative}"],
            cwd=PROJECT_ROOT,
            capture_output=True,
            check=False,
        )
        if pre == "ABSENT":
            if base.returncode == 0:
                add(findings, "source-hashes.json", "EXPECTED_ABSENT", relative)
        elif base.returncode != 0 or sha256(base.stdout) != pre:
            add(findings, "source-hashes.json", "PRE_HASH", relative)


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json("sanitization-report.json", findings)
    if report.get("result") != "PASS":
        add(findings, "sanitization-report.json", "RESULT")
    rules = report.get("rules", {})
    if not isinstance(rules, dict) or not rules or any(value != 0 for value in rules.values()):
        add(findings, "sanitization-report.json", "RULE_TOTALS")


def main() -> int:
    findings: list[dict[str, str]] = []
    validate_manifest(findings)
    validate_red(findings)
    validate_green(findings)
    validate_source_hashes(findings)
    validate_sanitization(findings)
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-SQLITE-013",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": len(EXPECTED_PAYLOADS),
        "findings": findings,
    }
    json.dump(result, sys.stdout, indent=2, sort_keys=True)
    sys.stdout.write("\n")
    return 0 if not findings else 1


if __name__ == "__main__":
    raise SystemExit(main())
