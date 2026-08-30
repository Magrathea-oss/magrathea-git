#!/usr/bin/env python3
"""Deterministically validate the bounded REQ-REPO-011 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_PAYLOADS = sorted([
    "README.md",
    "focused-green-run-1.log",
    "focused-green-run-2.log",
    "fully-bound-red-receipt.json",
    "fully-bound-red.log",
    "sanitization-report.json",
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


def lf_count(data: bytes) -> int:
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
    if manifest.get("requirementId") != "REQ-REPO-011":
        add(findings, "manifest.json", "REQUIREMENT")
    source = manifest.get("sourceBoundary", {})
    if not isinstance(source, dict) or source.get("baseCommit") != (
            "16061989e4821c9841d20a1e80bfa991fb5780f1") or source.get("baseTree") != (
            "bec7e26945e20a65718d4e0a5a26510de291310b"):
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
        if entry.get("lines") != lf_count(data):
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
        "40 steps (14 passed, 25 skipped, 1 failed)",
        "Configured maximum 2 cannot perform required cycle-1 A then B progression; "
        "observed lookups=1, candidates=[A], outcome=SINGLE_READY",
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
            cucumber.get("concreteSteps") != 40) or cucumber.get("passedStepsBeforeFailure") != 14:
        add(findings, "fully-bound-red-receipt.json", "FULL_BINDING")
    if not isinstance(evidence, dict) or evidence.get("sanitizedLogSha256") != sha256(
            (BASE / "fully-bound-red.log").read_bytes()):
        add(findings, "fully-bound-red-receipt.json", "LOG_BINDING")
    if receipt.get("productionEditBoundary") != "BEFORE_PRODUCTION_EDITS":
        add(findings, "fully-bound-red-receipt.json", "CHRONOLOGY")


def validate_green(findings: list[dict[str, str]]) -> None:
    for name in ["focused-green-run-1.log", "focused-green-run-2.log"]:
        log = (BASE / name).read_text(encoding="utf-8")
        required = [
            "1 scenarios (1 passed)",
            "40 steps (40 passed)",
            "VANILLA Repository reconciliation cycle failed safely",
            "VANILLA Repository reconciliation batch cycle outcome COMPLETED",
            "VANILLA Repository reconciliation cycle completed empty",
        ]
        if any(value not in log for value in required):
            add(findings, name, "GREEN_SUMMARY")
    receipt = load_json("verification-receipt.json", findings)
    if receipt.get("result") != "PASS" or receipt.get("status") != "implemented-not-promoted":
        add(findings, "verification-receipt.json", "RESULT")
    focused = receipt.get("focusedPasses", [])
    if not isinstance(focused, list) or len(focused) != 2:
        add(findings, "verification-receipt.json", "FOCUSED_PASS_COUNT")
    else:
        for index, entry in enumerate(focused, start=1):
            if not isinstance(entry, dict) or entry.get("sequence") != index or (
                    entry.get("result") != "PASS") or entry.get("scenarios") != 1 or (
                    entry.get("steps") != 40):
                add(findings, "verification-receipt.json", "FOCUSED_PASS")
                continue
            log_name = entry.get("sanitizedLog")
            if not isinstance(log_name, str) or entry.get("sanitizedLogSha256") != sha256(
                    (BASE / log_name).read_bytes()):
                add(findings, "verification-receipt.json", "FOCUSED_LOG_BINDING")
    runtime = receipt.get("runtimeEvidence", {})
    expected_runtime = {
        "matchingReadyEvents": 1,
        "outerRecurringSubscriptions": 1,
        "cyclesStarted": 3,
        "lookupSubscriptions": 5,
        "currentStableParentAuthorizations": 8,
        "realUuidOnlyJgitVerifications": 4,
        "committedAndEmittedReadyResults": 3,
        "maximumCandidateCompletionsInFlight": 1,
        "maximumCyclesInFlight": 1,
        "overlappingCycles": 0,
        "deadlineOutcomes": 0,
        "pendingCycle4ObservedAfterClose": False,
    }
    if not isinstance(runtime, dict) or any(
            runtime.get(key) != expected for key, expected in expected_runtime.items()):
        add(findings, "verification-receipt.json", "RUNTIME_TOTALS")
    if runtime.get("completionAttempts") != {"A": 1, "B": 2, "C": 1} or (
            runtime.get("cycleOutcomes") != ["FAILED_SAFELY", "COMPLETED", "EMPTY"]):
        add(findings, "verification-receipt.json", "RUNTIME_SEQUENCE")
    verification = receipt.get("verification", [])
    expected = [
        [1, "focused-req-repo-011-pass-1", 0, "PASS"],
        [2, "focused-req-repo-010-default-one", 0, "PASS"],
        [3, "combined-recovery-regression", 0, "PASS"],
        [4, "full-26-project-test-compile", 0, "PASS"],
        [5, "affected-reactor-verify", 0, "PASS"],
        [6, "full-unfiltered-reactor-verify", 0, "PASS"],
        [7, "focused-req-repo-011-pass-2", 0, "PASS"],
    ]
    observed = [
        [entry.get("sequence"), entry.get("id"), entry.get("exitCode"), entry.get("result")]
        for entry in verification if isinstance(entry, dict)
    ] if isinstance(verification, list) else []
    if observed != expected:
        add(findings, "verification-receipt.json", "VERIFICATION_SEQUENCE")
    architecture = receipt.get("architectureChecks", {})
    if not isinstance(architecture, dict) or architecture.get("productionSubscribeSites") != 1 or (
            architecture.get("internalApplicationSubscribe") is not False) or (
            architecture.get("resultCollection") is not False) or (
            architecture.get("persistenceMechanismAdded") is not False):
        add(findings, "verification-receipt.json", "ARCHITECTURE")
    coverage = receipt.get("coverage", {})
    if coverage != {
        "cleanCommandRun": False,
        "coverageRunPerformed": False,
        "coverageClaimMade": False,
        "status": "PENDING_JAVA_COVERAGE_TOOL",
    }:
        add(findings, "verification-receipt.json", "COVERAGE_BOUNDARY")
    provenance = receipt.get("implementationProvenance", {})
    if not isinstance(provenance, dict) or provenance.get("datasetRecordingRequested") is not False or (
            provenance.get("datasetWriterStatus") != "NOT_APPLICABLE_STORY_DRIVEN"):
        add(findings, "verification-receipt.json", "DATASET_BOUNDARY")
    hashes = receipt.get("postEditSourceHashes", {})
    if not isinstance(hashes, dict) or len(hashes) != 10:
        add(findings, "verification-receipt.json", "SOURCE_HASH_INVENTORY")
    else:
        for relative, expected_hash in hashes.items():
            source = PROJECT_ROOT / relative
            if not source.is_file() or sha256(source.read_bytes()) != expected_hash:
                add(findings, "verification-receipt.json", "SOURCE_HASH", relative)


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
    validate_sanitization(findings)
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-011",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes()) if MANIFEST_PATH.is_file() else None,
        "validatedPayloadCount": len(EXPECTED_PAYLOADS),
        "findings": findings,
    }
    json.dump(result, sys.stdout, indent=2, sort_keys=True)
    sys.stdout.write("\n")
    return 0 if not findings else 1


if __name__ == "__main__":
    raise SystemExit(main())
