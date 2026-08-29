#!/usr/bin/env python3
"""Deterministically validate the bounded REQ-REPO-009 V2 evidence bundle."""

from __future__ import annotations

import base64
import hashlib
import json
import re
import sys
from datetime import datetime
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_SOURCE = {
    "commit": "d2a944389e5690740afeb25b79234aceb753d16c",
    "tree": "a3004014298f88cd77aa66839f0232434aae34b2",
}
EXPECTED_PAYLOADS = sorted([
    "01-test-oracle-red.log",
    "02-test-oracle-green.log",
    "03-focused-req-repo-009.log",
    "04-combined-regression.log",
    "05-reactor-test-compile.log",
    "06-prior-full-attempt-bounded-failure.log",
    "07-full-unfiltered-verify.log",
    "README.md",
    "acceptance-receipt.json",
    "correction-receipt.json",
    "filesystem-identity-receipt.json",
    "process-receipt.json",
    "sanitization-report.json",
    "trajectory-and-flake-report.md",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
EXPECTED_FIELDS = [
    "dataDirectory",
    "installationLock",
    "catalogDatabase",
    "hostedRoot",
    "hostedRepository",
]
EXPECTED_PAIRS = [
    "post-A-to-post-B",
    "post-A-to-final",
    "post-B-to-final",
]
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)(?<![0-9a-f])[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?![0-9a-f])"
)
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+")
IDENTITY_FINGERPRINT = re.compile(b"sha" + rb"256:[A-Za-z0-9+/=_-]+", re.IGNORECASE)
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
    rb"(?im)^(?:child(?:A|B)?\.(?:command|arguments)|commandLine|argumentVector)\s*[=:]\s*(?!<CHILD_COMMAND_ARGUMENT_VECTOR>)[^\n]+$"
)
ENVIRONMENT_DUMP = re.compile(
    rb"(?im)^(?:PATH|HOME|JAVA_HOME|MAVEN_OPTS|JAVA_TOOL_OPTIONS|SPRING_[A-Z0-9_]+)="
)
ENCODED_GIT_TOKEN = re.compile(rb"(?<![A-Za-z0-9_-])([A-Za-z0-9_-]{20,})\.git")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def add(violations: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    violations.append(finding)


def contains_encoded_uuid_identity(data: bytes) -> bool:
    for match in ENCODED_GIT_TOKEN.finditer(data):
        token = match.group(1)
        try:
            decoded = base64.urlsafe_b64decode(token + b"=" * (-len(token) % 4))
        except Exception:
            continue
        if UUID_LITERAL.fullmatch(decoded):
            return True
    return False


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        add(findings, label, "UTF8")
        return

    private_home = b"/" + b"home/"
    private_user = b"paper" + b"boy"
    temporary_roots = [b"/" + b"tmp/", b"/" + b"var/" + b"tmp/"]
    raw_capture = b"target/" + b"req-repo-009"
    checks = [
        ("PRIVATE_HOME_PATH", private_home in data),
        ("PRIVATE_USER", private_user in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in temporary_roots)),
        ("RAW_TARGET_CAPTURE_DIRECTORY", raw_capture in data),
        ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
        ("PHC_VALUE", PHC_VALUE.search(data) is not None),
        ("IDENTITY_FINGERPRINT", IDENTITY_FINGERPRINT.search(data) is not None),
        ("ENCODED_UUID_IDENTITY", contains_encoded_uuid_identity(data)),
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


def validate_log_semantics(violations: list[dict[str, str]]) -> None:
    red = (BASE / "01-test-oracle-red.log").read_text(encoding="utf-8")
    green = (BASE / "02-test-oracle-green.log").read_text(encoding="utf-8")
    focused = (BASE / "03-focused-req-repo-009.log").read_text(encoding="utf-8")
    combined = (BASE / "04-combined-regression.log").read_text(encoding="utf-8")
    compile_log = (BASE / "05-reactor-test-compile.log").read_text(encoding="utf-8")
    prior = (BASE / "06-prior-full-attempt-bounded-failure.log").read_text(encoding="utf-8")
    full = (BASE / "07-full-unfiltered-verify.log").read_text(encoding="utf-8")

    if "TEST-ORACLE RED: oracle coverage failure" not in red or "missing_equality_accessors=catalogDatabase,hostedRoot,hostedRepository" not in red:
        add(violations, "01-test-oracle-red.log", "ORACLE_RED_SEMANTICS")
    if "TEST-ORACLE GREEN: all previously omitted filesystem identities have explicit equality assertions" not in green:
        add(violations, "02-test-oracle-green.log", "ORACLE_GREEN_SEMANTICS")
    focused_required = [
        "1 scenarios (1 passed)",
        "40 steps (40 passed)",
        "Tests run: 135, Failures: 0, Errors: 0, Skipped: 134",
        "[INFO] BUILD SUCCESS",
        "child B opens the same installation-lock, SQLite-database, and hosted-storage filesystem identities used by child A",
        "the parent opens the released durable authorities independently without using either child receipt as product evidence",
    ]
    if any(value not in focused for value in focused_required) or focused.count("PROCESS_EVIDENCE") != 1:
        add(violations, "03-focused-req-repo-009.log", "FOCUSED_GREEN_SEMANTICS")
    if combined.count("1 scenarios (1 passed)") != 6 or "Tests run: 810, Failures: 0, Errors: 0, Skipped: 804" not in combined or "[INFO] BUILD SUCCESS" not in combined:
        add(violations, "04-combined-regression.log", "COMBINED_GREEN_SEMANTICS")
    if "[INFO] BUILD SUCCESS" not in compile_log or "Reactor Summary" not in compile_log:
        add(violations, "05-reactor-test-compile.log", "TEST_COMPILE_SEMANTICS")
    prior_required = [
        "raw_capture_sha256=ea5f3a7fada9fa03592a6caafb29ac8978f7a25e3ab87147609b3f54f4057f9a",
        "source_green=false",
        "error=CDP Runtime.evaluate timed out",
        "[INFO] BUILD FAILURE",
        "RISK=INTERMITTENT_REQ_WEB_020_CDP_TIMEOUT_REMAINS_UNRESOLVED",
    ]
    if any(value not in prior for value in prior_required):
        add(violations, "06-prior-full-attempt-bounded-failure.log", "PRIOR_FAILURE_SEMANTICS")
    scenario_summaries = [int(value) for value in re.findall(r"(?m)^(\d+) scenarios? \(", full)]
    step_summaries = [int(value) for value in re.findall(r"(?m)^(\d+) steps? \(", full)]
    module_results = [
        tuple(map(int, match))
        for match in re.findall(
            r"(?m)^\[(?:INFO|WARNING)\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)$",
            full,
        )
    ]
    module_totals = [value for value in module_results if value[0] in {6, 23, 113, 7, 3, 27, 14990}]
    req_web_020_passed = (
        "1 scenarios (1 passed)" in "\n".join(full.splitlines()[3960:4001])
        and "27 steps (27 passed)" in "\n".join(full.splitlines()[3960:4001])
    )
    if (
        len(scenario_summaries) != 111
        or sum(scenario_summaries) != 171
        or len(step_summaries) != 111
        or sum(step_summaries) != 2158
        or sum(value[0] for value in module_totals) != 15169
        or sum(value[1] for value in module_totals) != 0
        or sum(value[2] for value in module_totals) != 0
        or sum(value[3] for value in module_totals) != 14819
        or "[INFO] BUILD SUCCESS" not in full
        or "[INFO] BUILD FAILURE" in full
        or not req_web_020_passed
    ):
        add(violations, "07-full-unfiltered-verify.log", "FULL_GREEN_SEMANTICS")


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
    if len(assertions) != 9 or any(item is not True for item in assertions.values()):
        add(violations, "process-receipt.json", "PROCESS_ASSERTIONS")
    transport = value.get("transportEvidence", {})
    classpath = transport.get("classpath", {})
    if transport.get("descendantProcessCount") != 0 or transport.get("forcedTermination") is not False:
        add(violations, "process-receipt.json", "PROCESS_CLEANUP")
    if not isinstance(classpath.get("entryCount"), int) or classpath.get("entryCount", 0) <= 0:
        add(violations, "process-receipt.json", "CLASSPATH_ENTRY_COUNT")
    if not re.fullmatch(r"[0-9a-f]{64}", str(classpath.get("sha256", ""))):
        add(violations, "process-receipt.json", "CLASSPATH_SHA256")
    if transport.get("rawChildClasspathRetained") is not False or transport.get("rawChildCommandRetained") is not False or transport.get("rawEnvironmentRetained") is not False:
        add(violations, "process-receipt.json", "RAW_TRANSPORT_RETAINED")
    focused_lines = (BASE / "03-focused-req-repo-009.log").read_bytes().split(b"\n")
    line_number = source.get("processEvidenceLineNumber")
    try:
        evidence_line = focused_lines[int(line_number) - 1] + b"\n"
    except (TypeError, ValueError, IndexError):
        evidence_line = b""
    if sha256(evidence_line) != source.get("processEvidenceLineSha256"):
        add(violations, "process-receipt.json", "PROCESS_LINE_SHA256")


def validate_correction_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("correction-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "correction-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    blocker = value.get("blocker", {})
    red = value.get("targetOracleRed", {})
    green = value.get("oracleGreen", {})
    comparator = value.get("filesystemComparator", {})
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "correction-receipt.json", "SOURCE_BOUNDARY")
    if value.get("result") != "PASS" or blocker.get("id") != "RQR-REQ-REPO-009-FS-ID-001" or blocker.get("correctionResult") != "PASS":
        add(violations, "correction-receipt.json", "BLOCKER_RESULT")
    if red.get("rawSha256") != "49d5da2643167654acafededd5dd4ca02f69cca146f3d448a66249d7c6941c5d" or red.get("classification") != "TEST_ORACLE_COVERAGE_FAILURE_NOT_PRODUCTION_RED" or red.get("productionBehaviorFailureObserved") is not False:
        add(violations, "correction-receipt.json", "ORACLE_RED_CLASSIFICATION")
    if green.get("rawSha256") != "0e3ab6cb8939849e49ccc644d0a449b1c2f6ddee4d96da7c363797451e93b217" or green.get("currentCommittedRevisionRerun") is not True:
        add(violations, "correction-receipt.json", "ORACLE_GREEN")
    if comparator.get("fields") != EXPECTED_FIELDS or comparator.get("callCountInPassingScenario") != 3:
        add(violations, "correction-receipt.json", "COMPARATOR_CONTRACT")


def validate_filesystem_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("filesystem-identity-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "filesystem-identity-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    contract = value.get("comparisonContract", {})
    pairs = value.get("comparisonPairs", [])
    hosted = value.get("hostedRepositoryComparison", {})
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "filesystem-identity-receipt.json", "SOURCE_BOUNDARY")
    if value.get("result") != "PASS":
        add(violations, "filesystem-identity-receipt.json", "RESULT")
    if contract.get("fields") != EXPECTED_FIELDS or contract.get("fieldCount") != 5 or contract.get("allFiveFieldsComparedPerPair") is not True:
        add(violations, "filesystem-identity-receipt.json", "IDENTITY_FIELDS")
    if contract.get("fileIdentityValuesEmitted") is not False or contract.get("filesystemPathsEmitted") is not False:
        add(violations, "filesystem-identity-receipt.json", "IDENTITY_DISCLOSURE")
    if [pair.get("pair") for pair in pairs] != EXPECTED_PAIRS or any(pair.get("allFiveEqualityOperandsEvaluated") is not True for pair in pairs):
        add(violations, "filesystem-identity-receipt.json", "IDENTITY_PAIRS")
    if hosted.get("comparisonIsSeparateFromFilesystemIdentityEquality") is not True or hosted.get("contentValuesEmitted") is not False or hosted.get("pathValuesEmitted") is not False:
        add(violations, "filesystem-identity-receipt.json", "HOSTED_COMPARISON_BOUNDARY")
    focused_lines = (BASE / "03-focused-req-repo-009.log").read_bytes().split(b"\n")
    proof = value.get("evaluationProof", {})
    steps = [proof.get("postAToPostBStep", {}), proof.get("postAToFinalAndPostBToFinalStep", {})]
    hosted_steps = [hosted.get("postARecordingStep", {}), hosted.get("finalComparisonStep", {})]
    for step in steps + hosted_steps:
        try:
            line = focused_lines[int(step["logLine"]) - 1] + b"\n"
        except (KeyError, TypeError, ValueError, IndexError):
            line = b""
        if step.get("passed") is not True or sha256(line) != step.get("lineSha256") or "✔" not in line.decode("utf-8", errors="ignore"):
            add(violations, "filesystem-identity-receipt.json", "DYNAMIC_STEP_BINDING")
            break


def validate_acceptance_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("acceptance-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "acceptance-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    expected = {
        "acceptanceEvidenceStatus": "PASS",
        "declaredStatusUnchanged": True,
        "productionRedExists": False,
        "productionRedRequired": False,
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
        "cleanCommandRun": False,
        "commitCreated": False,
    }
    for key, required in expected.items():
        if value.get(key) != required:
            add(violations, "acceptance-receipt.json", key.upper())
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "acceptance-receipt.json", "SOURCE_BOUNDARY")
    if value.get("coverageEvidence", {}).get("newProductionCoverageClaim") is not False:
        add(violations, "acceptance-receipt.json", "COVERAGE_CLAIM")
    if value.get("implementationProvenance", {}).get("captureMode") != "UNAVAILABLE":
        add(violations, "acceptance-receipt.json", "CAPTURE_MODE")
    if value.get("firstFullAttempt", {}).get("currentSourceGreen") is not False or value.get("sourceGreen", {}).get("currentExactFullRunPassed") is not True:
        add(violations, "acceptance-receipt.json", "SOURCE_GREEN_CLASSIFICATION")
    verification = {item.get("id"): item for item in value.get("currentVerification", [])}
    expected_totals = {
        "reactor-test-compile": (0, 0),
        "focused-req-repo-009": (1, 40),
        "combined-req-repo-and-sqlite-regression": (6, 168),
        "full-unfiltered-reactor-verify": (171, 2158),
    }
    if set(verification) != set(expected_totals):
        add(violations, "acceptance-receipt.json", "VERIFICATION_SET")
    else:
        for key, totals in expected_totals.items():
            cucumber = verification[key].get("cucumber", {})
            scenarios = cucumber.get("scenarios", 0)
            steps = cucumber.get("steps", 0)
            if isinstance(scenarios, dict):
                scenarios = scenarios.get("passed")
            if isinstance(steps, dict):
                steps = steps.get("passed")
            if (scenarios, steps) != totals or verification[key].get("exitCode") != 0:
                add(violations, "acceptance-receipt.json", "VERIFICATION_TOTALS", key)


def validate_sanitization_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("sanitization-report.json", violations)
    if not isinstance(value, dict):
        add(violations, "sanitization-report.json", "OBJECT")
        return
    totals = value.get("totalsFreshLogs", {})
    if totals.get("inputLfLines") != 6708 or totals.get("outputLfLines") != 6708:
        add(violations, "sanitization-report.json", "LINE_PRESERVATION")
    historical = value.get("historicalBoundedFailure", {})
    if historical.get("rawSha256") != "ea5f3a7fada9fa03592a6caafb29ac8978f7a25e3ab87147609b3f54f4057f9a" or historical.get("causalOrderPreserved") is not True:
        add(violations, "sanitization-report.json", "HISTORICAL_FAILURE")
    scan = value.get("postSanitizationScan", {})
    if scan.get("result") != "PASS" or scan.get("findingCount") != 0:
        add(violations, "sanitization-report.json", "POST_SCAN")


def main() -> int:
    violations: list[dict[str, str]] = []
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError) as failure:
        receipt = {
            "schemaVersion": 2,
            "result": "FAIL",
            "manifestSha256": "UNAVAILABLE" if not MANIFEST_PATH.exists() else sha256(MANIFEST_PATH.read_bytes()),
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }
        print(json.dumps(receipt, indent=2, sort_keys=True))
        return 1

    if manifest.get("schemaVersion") != 2:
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
    for relative in EXPECTED_EXCLUSIONS[1:]:
        path = BASE / relative
        if path.exists():
            scan_text(relative, path.read_bytes(), scan_findings)
    violations.extend(scan_findings)

    validate_log_semantics(violations)
    validate_process_receipt(violations)
    validate_correction_receipt(violations)
    validate_filesystem_receipt(violations)
    validate_acceptance_receipt(violations)
    validate_sanitization_receipt(violations)

    canonical_entries = json.dumps(
        entries, ensure_ascii=False, separators=(",", ":"), sort_keys=True
    ).encode("utf-8")
    receipt = {
        "schemaVersion": 2,
        "result": "PASS" if not violations else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "exactPayloadSetMatched": paths == EXPECTED_PAYLOADS,
        "sourceBoundaryMatched": manifest.get("source") == EXPECTED_SOURCE,
        "sanitizationScan": {
            "emittedFileSetExpected": len(EXPECTED_PAYLOADS) + len(EXPECTED_EXCLUSIONS),
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "semanticReceiptChecks": {
            "acceptanceReceipt": "PASS" if not any(v["path"] == "acceptance-receipt.json" for v in violations) else "FAIL",
            "correctionReceipt": "PASS" if not any(v["path"] == "correction-receipt.json" for v in violations) else "FAIL",
            "filesystemIdentityReceipt": "PASS" if not any(v["path"] == "filesystem-identity-receipt.json" for v in violations) else "FAIL",
            "processReceipt": "PASS" if not any(v["path"] == "process-receipt.json" for v in violations) else "FAIL",
            "sanitizationReport": "PASS" if not any(v["path"] == "sanitization-report.json" for v in violations) else "FAIL",
        },
        "logSemanticChecks": "PASS" if not any(v["rule"].endswith("SEMANTICS") for v in violations) else "FAIL",
        "violations": violations,
    }
    print(json.dumps(receipt, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
