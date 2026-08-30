#!/usr/bin/env python3
"""Validate the bounded REQ-REPO-010 clean coverage v2 bundle."""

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
LOG_PATHS = {"00-clean-dual-bdd-coverage.log"}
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


def safe_relative(value: str) -> bool:
    pure = PurePosixPath(value)
    return not pure.is_absolute() and ".." not in pure.parts


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        findings.append({"path": label, "rule": "UTF8"})
        return

    private_home = str(Path.home()).encode("utf-8")
    project_root = str(PROJECT_ROOT).encode("utf-8")
    checks = [
        ("PROJECT_ROOT_PATH", project_root in data),
        ("PRIVATE_HOME_PATH", private_home in data),
        ("GENERIC_HOME_PATH", b"/" + b"home/" in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in (b"/" + b"tmp/", b"/var/" + b"tmp/"))),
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


def require(condition: bool, path: str, rule: str, violations: list[dict[str, str]]) -> None:
    if not condition:
        violations.append({"path": path, "rule": rule})


def external_hash(path_value: str, expected: str, rule: str, violations: list[dict[str, str]]) -> None:
    if not safe_relative(path_value):
        violations.append({"path": path_value, "rule": "SAFE_EXTERNAL_PATH"})
        return
    path = PROJECT_ROOT / path_value
    if not path.is_file():
        violations.append({"path": path_value, "rule": "EXTERNAL_FILE_PRESENT"})
        return
    require(sha256(path.read_bytes()) == expected, path_value, rule, violations)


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

    require(manifest.get("schemaVersion") == 1, "manifest.json", "SCHEMA_VERSION", violations)
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            "manifest.json", "EXCLUSION_SET", violations)

    entries = manifest.get("entries")
    if not isinstance(entries, list):
        entries = []
        violations.append({"path": "manifest.json", "rule": "ENTRIES_ARRAY"})
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == sorted(paths) and len(paths) == len(set(paths)),
            "manifest.json", "SORTED_UNIQUE_PATHS", violations)

    scan_findings: list[dict[str, str]] = []
    for entry in entries:
        if not isinstance(entry, dict):
            violations.append({"path": "manifest.json", "rule": "ENTRY_OBJECT"})
            continue
        relative = entry.get("path")
        if not isinstance(relative, str) or not safe_relative(relative) or relative in EXPECTED_EXCLUSIONS:
            violations.append({"path": str(relative), "rule": "SAFE_BOUNDED_PATH"})
            continue
        path = BASE / relative
        if not path.is_file():
            violations.append({"path": relative, "rule": "FILE_PRESENT"})
            continue
        data = path.read_bytes()
        actual = {"sha256": sha256(data), "bytes": len(data), "lines": data.count(b"\n")}
        for key, value in actual.items():
            require(entry.get(key) == value, relative, key.upper(), violations)
        scan_text(relative, data, scan_findings)

    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("status") == "COVERAGE_GENERATED_CLEAN_REPRODUCIBLE_WITH_GAPS",
                "coverage-receipt.json", "HONEST_STATUS", violations)
        require(receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "NO_COMPLETION_CLAIM", violations)
        require(receipt.get("canonicalRequirementStatus") == "not-implemented",
                "coverage-receipt.json", "CANONICAL_STATUS", violations)

        source = receipt.get("sourceBoundary", {})
        require(source.get("headCommit") == "ee45f2070221430f08d70c4cfe543f76471fd455",
                "coverage-receipt.json", "HEAD_COMMIT", violations)
        require(source.get("headTree") == "7e21a5c5de4f8e0b2cc362e766c6ca8ea388f5b9",
                "coverage-receipt.json", "HEAD_TREE", violations)
        require(source.get("allProductionSourcesUnchangedFromProductionCommit") is True,
                "coverage-receipt.json", "PRODUCTION_UNCHANGED", violations)
        production_sources = source.get("productionSources", [])
        require(len(production_sources) == 6 and all(item.get("unchangedFromProductionCommit") is True
                for item in production_sources), "coverage-receipt.json", "SIX_PRODUCTION_HASHES", violations)
        for item in production_sources:
            external_hash(item.get("path", ""), item.get("currentSha256", ""),
                          "CURRENT_PRODUCTION_HASH", violations)

        technical = source.get("technicalEvidenceBundle", {})
        historical = source.get("historicalCoverageGapBundle", {})
        require(technical.get("manifest", {}).get("sha256") ==
                "54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae",
                "coverage-receipt.json", "TECHNICAL_MANIFEST", violations)
        require(historical.get("manifest", {}).get("sha256") ==
                "eea75cc932e6370097804e52d6970231d06d85aefd84bf2441c3162ec61b600e",
                "coverage-receipt.json", "V1_MANIFEST", violations)
        for item in (
            technical.get("manifest", {}),
            technical.get("validationReceipt", {}),
            technical.get("scheduledRetryRedReceipt", {}),
            technical.get("deadlineDrainingRedReceipt", {}),
            historical.get("manifest", {}),
        ):
            external_hash(item.get("path", ""), item.get("sha256", ""),
                          "EXTERNAL_AUTHORITY_HASH", violations)

        execution = receipt.get("execution", {})
        require(execution.get("mavenExit") == 0 and execution.get("result") == "PASS" and
                execution.get("reactorProjects") == 27,
                "coverage-receipt.json", "MAVEN_PASS", violations)
        clean = receipt.get("cleanReproducibility", {})
        require(clean.get("result") == "PASS" and clean.get("singleCleanVerifySequence") is True and
                clean.get("gitAloneInput") is True and
                clean.get("restorationCopyOrSynthesisIntoTargetBetweenCleanAndVerify") is False and
                clean.get("targetProducerWriteOperationPerformed") is False and
                clean.get("reqRepo010AcceptancePassedFromCommittedEvidenceOnly") is True,
                "coverage-receipt.json", "CLEAN_REPRODUCIBILITY", violations)
        producer_files = clean.get("targetProducerFiles", [])
        require(len(producer_files) == 4 and all(
                item.get("beforeCommand") == "ABSENT" and
                item.get("immediatelyAfterRootClean") == "ABSENT" and
                item.get("duringVerify20msReadOnlyPolling") == "NOT_OBSERVED_PRESENT" and
                item.get("afterVerify") == "ABSENT" for item in producer_files),
                "coverage-receipt.json", "TARGET_PRODUCER_ABSENCE", violations)

        tests = receipt.get("testEvidence", {})
        javaspec = tests.get("javaspec", {})
        cucumber = tests.get("cucumber", {})
        require(javaspec.get("result") == "PASS" and javaspec.get("examples") == 20 and
                javaspec.get("failures") == 0 and javaspec.get("errors") == 0,
                "coverage-receipt.json", "JAVASPEC_PASS", violations)
        require(cucumber.get("result") == "PASS" and cucumber.get("scenarios") == 7 and
                cucumber.get("steps") == 224 and cucumber.get("failures") == 0 and
                cucumber.get("errors") == 0,
                "coverage-receipt.json", "CUCUMBER_PASS", violations)
        req010 = cucumber.get("reqRepo010", {})
        require(req010.get("scenarios") == 1 and req010.get("steps") == 56,
                "coverage-receipt.json", "REQ_REPO_010_TOTALS", violations)

        aggregate = receipt.get("aggregateReport", {})
        require(aggregate.get("result") == "PASS" and aggregate.get("loadedExecutionData") == [
                "namespace-catalog-domain/target/jacoco.exec",
                "acceptance-tests/target/jacoco.exec",
            ], "coverage-receipt.json", "AGGREGATE_PASS", violations)
        require(aggregate.get("counters", {}).get("instruction", {}).get("covered") == 8999 and
                aggregate.get("counters", {}).get("branch", {}).get("covered") == 445 and
                aggregate.get("counters", {}).get("line", {}).get("covered") == 2133 and
                aggregate.get("counters", {}).get("method", {}).get("covered") == 452 and
                aggregate.get("counters", {}).get("class", {}).get("covered") == 119,
                "coverage-receipt.json", "AGGREGATE_COUNTERS", violations)
        require(receipt.get("crossModuleCorrelation", {}).get("result") == "PASS_WITH_CHILD_JVM_GAP",
                "coverage-receipt.json", "CHILD_JVM_GAP", violations)
        drift = receipt.get("driftFromHistoricalV1", {})
        require(drift.get("aggregateCountersUnchanged") is True and
                drift.get("focusCoverageUnchanged") is True and
                drift.get("changedMethodCoverageUnchanged") is True and
                drift.get("v1PayloadUnchangedByThisTask") is True,
                "coverage-receipt.json", "NO_COUNTER_DRIFT", violations)
    except (OSError, json.JSONDecodeError) as failure:
        violations.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    canonical_entries = json.dumps(
        entries, ensure_ascii=False, separators=(",", ":"), sort_keys=True
    ).encode("utf-8")
    validation = {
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
    print(json.dumps(validation, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
