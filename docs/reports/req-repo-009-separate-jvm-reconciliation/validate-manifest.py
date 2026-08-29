#!/usr/bin/env python3
"""Deterministically validate the bounded REQ-REPO-009 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from datetime import datetime
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_SOURCE = {
    "commit": "06685c42c83650ed8f960e62b72b21da88341086",
    "tree": "162e65cafba2435d637a3ba295535960a2d6faf6",
}
EXPECTED_PAYLOADS = sorted([
    "01-focused-req-repo-009.log",
    "02-combined-regression.log",
    "03-test-compile.log",
    "04-full-reactor-verify.log",
    "README.md",
    "acceptance-receipt.json",
    "harness-trajectory-summary.md",
    "process-receipt.json",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)(?<![0-9a-f])[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?![0-9a-f])"
)
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+")
AUTHORIZATION_VALUE = re.compile(
    rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+"
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*[^\s,;]+"
)
JDBC_URL = re.compile(rb"(?i)" + b"jd" + rb"bc:[^\s]+")
PRIVATE_KEY = re.compile(b"-----BE" + rb"GIN[^\n]*PRIVATE " + b"KEY-----")
SSH_KEY = re.compile(
    rb"(?i)\b(?:ssh-(?:rsa|ed25519)|ecdsa-sha2-\S+)\s+[A-Za-z0-9+/=]{16,}"
)
STACK_FRAME = re.compile(
    rb"(?m)^\s*at\s+[A-Za-z_$][\w.$]*(?:\.[A-Za-z_$][\w$]*)+\([^\n]+\)$"
)
SQL_STATEMENT = re.compile(
    rb"(?im)^.*\b(?:"
    + b"SEL" + rb"ECT\s+.+\s+FR" + b"OM|"
    + b"INS" + rb"ERT\s+IN" + b"TO|"
    + b"UPD" + rb"ATE\s+\S+\s+S" + b"ET|"
    + b"DEL" + rb"ETE\s+FR" + b"OM|"
    + b"CRE" + rb"ATE\s+TA" + b"BLE|"
    + b"ALT" + rb"ER\s+TA" + b"BLE|"
    + b"DR" + rb"OP\s+TA" + b"BLE|"
    + b"PRA" + rb"GMA\s+\S+).*$"
)
RAW_CHILD_CLASSPATH = re.compile(
    rb"(?i)(?:surefire\.test\.class\.path|java\.class\.path)\s*[=:]\s*(?!<CHILD_CLASSPATH>)\S+"
)
RAW_PROCESS_INVOCATION = re.compile(
    rb"(?im)^.*(?:REQ-REPO-009|child).*(?:command|argument vector)\s*[=:]\s*(?!<CHILD_COMMAND_ARGUMENT_VECTOR>)[^\n]+$"
)
ENVIRONMENT_DUMP = re.compile(
    rb"(?im)^(?:PATH|HOME|JAVA_HOME|MAVEN_OPTS|JAVA_TOOL_OPTIONS|SPRING_[A-Z0-9_]+)="
)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def add(violations: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    violations.append(finding)


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        add(findings, label, "UTF8")
        return

    private_home = b"/" + b"home/"
    temporary_roots = [b"/" + b"tmp/", b"/" + b"var/" + b"tmp/"]
    raw_capture_directories = [
        b"target/" + b"req-repo-009-evidence",
        b"target/" + b"req-repo-009-reconciliation-rerun",
    ]
    checks = [
        ("PRIVATE_HOME_PATH", private_home in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in temporary_roots)),
        ("RAW_TARGET_CAPTURE_DIRECTORY", any(value in data for value in raw_capture_directories)),
        ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
        ("PHC_VALUE", PHC_VALUE.search(data) is not None),
        ("AUTHORIZATION_VALUE", AUTHORIZATION_VALUE.search(data) is not None),
        ("CREDENTIAL_ASSIGNMENT", CREDENTIAL_ASSIGNMENT.search(data) is not None),
        ("JDBC_URL", JDBC_URL.search(data) is not None),
        ("SQL_STATEMENT", SQL_STATEMENT.search(data) is not None),
        ("PRIVATE_OR_SSH_KEY_MATERIAL", PRIVATE_KEY.search(data) is not None or SSH_KEY.search(data) is not None),
        ("RAW_CHILD_CLASSPATH", RAW_CHILD_CLASSPATH.search(data) is not None),
        ("RAW_CHILD_COMMAND", RAW_PROCESS_INVOCATION.search(data) is not None),
        ("ENVIRONMENT_DUMP", ENVIRONMENT_DUMP.search(data) is not None),
        ("STACK_FRAME", STACK_FRAME.search(data) is not None),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
    ]
    for rule, matched in checks:
        if matched:
            add(findings, label, rule)


def load_json(path: str, violations: list[dict[str, str]]) -> object:
    try:
        return json.loads((BASE / path).read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(violations, path, "JSON", str(failure))
        return {}


def validate_process_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("process-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "process-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "process-receipt.json", "SOURCE_BOUNDARY")
    if value.get("result") != "PASS":
        add(violations, "process-receipt.json", "RESULT")
    children = value.get("children", {})
    phase_a = children.get("phaseA", {})
    phase_b = children.get("phaseB", {})
    try:
        distinct = int(phase_a["pid"]) != int(phase_b["pid"])
        later = datetime.fromisoformat(phase_b["startInstant"].replace("Z", "+00:00")) > datetime.fromisoformat(phase_a["startInstant"].replace("Z", "+00:00"))
    except (KeyError, TypeError, ValueError):
        distinct = later = False
    if not distinct or not later:
        add(violations, "process-receipt.json", "CHILD_PROCESS_IDENTITY")
    assertions = value.get("processAssertions", {})
    if set(assertions.values()) != {True} or len(assertions) != 8:
        add(violations, "process-receipt.json", "PROCESS_ASSERTIONS")
    transport = value.get("transportEvidence", {})
    classpath = transport.get("classpath", {})
    if transport.get("descendantProcessCount") != 0 or transport.get("forcedTermination") is not False:
        add(violations, "process-receipt.json", "PROCESS_CLEANUP")
    if not isinstance(classpath.get("entryCount"), int) or classpath.get("entryCount", 0) <= 0:
        add(violations, "process-receipt.json", "CLASSPATH_ENTRY_COUNT")
    if not re.fullmatch(r"[0-9a-f]{64}", str(classpath.get("sha256", ""))):
        add(violations, "process-receipt.json", "CLASSPATH_SHA256")
    java = value.get("java", {})
    if java.get("projectTargetRelease") != 21 or java.get("runtimeFeatureMayExceedTargetRelease") is not True:
        add(violations, "process-receipt.json", "JAVA_RELEASE_BOUNDARY")
    authority = value.get("authorityBoundary", {})
    if authority.get("derivedEvidenceOnly") is not True or authority.get("productRecoveryAuthority") is not False:
        add(violations, "process-receipt.json", "AUTHORITY_BOUNDARY")


def validate_acceptance_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("acceptance-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "acceptance-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "acceptance-receipt.json", "SOURCE_BOUNDARY")
    expected = {
        "acceptanceEvidenceStatus": "PASS",
        "declaredStatusUnchanged": True,
        "productionRedExists": False,
        "productionRedRequired": False,
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
        "commitCreated": False,
    }
    for key, required in expected.items():
        if value.get(key) != required:
            add(violations, "acceptance-receipt.json", key.upper())
    if value.get("coverageEvidence", {}).get("newProductionCoverageClaim") is not False:
        add(violations, "acceptance-receipt.json", "COVERAGE_CLAIM")
    if value.get("implementationProvenance", {}).get("captureMode") != "UNAVAILABLE":
        add(violations, "acceptance-receipt.json", "CAPTURE_MODE")


def validate_sanitization_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("sanitization-report.json", violations)
    if not isinstance(value, dict):
        add(violations, "sanitization-report.json", "OBJECT")
        return
    totals = value.get("totals", {})
    if totals.get("inputLfLines") != totals.get("outputLfLines"):
        add(violations, "sanitization-report.json", "LINE_PRESERVATION")
    scan = value.get("postSanitizationLogScan", {})
    if scan.get("result") != "PASS" or scan.get("findingCount") != 0:
        add(violations, "sanitization-report.json", "POST_SCAN")


def main() -> int:
    violations: list[dict[str, str]] = []
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError) as failure:
        receipt = {
            "schemaVersion": 1,
            "result": "FAIL",
            "manifestSha256": "UNAVAILABLE" if not MANIFEST_PATH.exists() else sha256(MANIFEST_PATH.read_bytes()),
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }
        print(json.dumps(receipt, indent=2, sort_keys=True))
        return 1

    if manifest.get("schemaVersion") != 1:
        add(violations, "manifest.json", "SCHEMA_VERSION")
    if manifest.get("source") != EXPECTED_SOURCE:
        add(violations, "manifest.json", "SOURCE_BOUNDARY")
    if manifest.get("excludedSelfReferentialFiles") != EXPECTED_EXCLUSIONS:
        add(violations, "manifest.json", "EXCLUSION_SET")

    entries = manifest.get("entries")
    if not isinstance(entries, list):
        entries = []
        add(violations, "manifest.json", "ENTRIES_ARRAY")
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if paths != EXPECTED_PAYLOADS:
        add(violations, "manifest.json", "EXACT_PAYLOAD_SET")
    if paths != sorted(paths) or len(paths) != len(set(paths)):
        add(violations, "manifest.json", "SORTED_UNIQUE_PATHS")

    actual_names = {path.name for path in BASE.iterdir() if path.is_file()}
    permitted_names = set(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    unexpected = sorted(actual_names - permitted_names)
    if unexpected:
        add(violations, "manifest.json", "UNEXPECTED_BUNDLE_FILES", ",".join(unexpected))

    scan_findings: list[dict[str, str]] = []
    for entry in entries:
        if not isinstance(entry, dict):
            add(violations, "manifest.json", "ENTRY_OBJECT")
            continue
        relative = entry.get("path")
        if not isinstance(relative, str):
            add(violations, "manifest.json", "ENTRY_PATH")
            continue
        pure = PurePosixPath(relative)
        if pure.is_absolute() or ".." in pure.parts or relative in EXPECTED_EXCLUSIONS:
            add(violations, relative, "SAFE_BOUNDED_PATH")
            continue
        path = BASE / relative
        if not path.is_file() or path.is_symlink():
            add(violations, relative, "REGULAR_FILE_PRESENT")
            continue
        data = path.read_bytes()
        actual = {"sha256": sha256(data), "bytes": len(data), "lines": data.count(b"\n")}
        for key, observed in actual.items():
            if entry.get(key) != observed:
                add(violations, relative, key.upper())
        scan_text(relative, data, scan_findings)

    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)
    validate_process_receipt(violations)
    validate_acceptance_receipt(violations)
    validate_sanitization_receipt(violations)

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
        "exactPayloadSetMatched": paths == EXPECTED_PAYLOADS,
        "sourceBoundaryMatched": manifest.get("source") == EXPECTED_SOURCE,
        "sanitizationScan": {
            "filesScanned": len(entries) + 1,
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "semanticReceiptChecks": {
            "acceptanceReceipt": "PASS" if not any(v["path"] == "acceptance-receipt.json" for v in violations) else "FAIL",
            "processReceipt": "PASS" if not any(v["path"] == "process-receipt.json" for v in violations) else "FAIL",
            "sanitizationReport": "PASS" if not any(v["path"] == "sanitization-report.json" for v in violations) else "FAIL",
        },
        "violations": violations,
    }
    print(json.dumps(receipt, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
