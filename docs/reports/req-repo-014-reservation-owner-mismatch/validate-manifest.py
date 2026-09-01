#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-014 validation-only evidence bundle."""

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
BASE_COMMIT = "8514c36e341821ea2de27e5af358a3fe4da0369d"
BASE_TREE = "84450ca883a19d985dd67b77dbdf42e2ce503265"
ACCEPTANCE_COMMIT = "2e40cb7303ad9c9271e217a007d6cff8b520e7f6"
ACCEPTANCE_TREE = "f5f089a80500c293ca4dd61b4f1dfd65191a2a2e"
BASELINE_PATH = "docs/baseline-repository-reconciliation-reservation-owner-mismatch-receipt.md"
BASELINE_SHA256 = "4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2"
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_SHA256 = "adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de"
REQUIREMENT_TAG = "@REQ-REPO-014"
REQUIREMENT_LINE = (
    "  @REQ-REPO-014 @functional-requirement @non-functional-requirement "
    "@not-implemented\n"
)
SCENARIO_BLOCK_SHA256 = "4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb"
TEST_PATHS = [
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo014AcceptanceTest.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/ReservationOwnerMismatchReconciliationHarness.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/ReservationOwnerMismatchReconciliationSteps.java",
]
TEST_SHA256 = {
    TEST_PATHS[0]: "a6d4c832d1e4789a8579cc036ff1cd24a54d117f846817f60e74661c3e5ac5bf",
    TEST_PATHS[1]: "a3a3a54f9b760528ee3cc662ab7ca55fa2dc737cacc1d4aaf497e42ae84e720b",
    TEST_PATHS[2]: "e924237d9e62fb7b9035446ac0fa180153a3d45d93cd4a55995acefe83b2b3b1",
}
LOG_NAMES = [f"{number:02d}-{name}.log" for number, name in [
    (0, "pre-edit-test-compile"),
    (1, "initial-named-baseline-failure"),
    (2, "focused-req-repo-013-diagnostic-pass"),
    (3, "combined-baseline-pass-1"),
    (4, "combined-baseline-pass-2"),
    (5, "interrupted-worker-structural-failure"),
    (6, "pre-semantic-harness-compatibility-failure"),
    (7, "initial-fully-bound-green"),
    (8, "postcommit-focused"),
    (9, "named-recovery-regressions"),
    (10, "reactor-test-compile"),
    (11, "affected-reactor-verify"),
    (12, "full-reactor-failure-1"),
    (13, "full-reactor-failure-2"),
    (14, "full-reactor-pass"),
]]
EXPECTED_PAYLOADS = sorted(LOG_NAMES + [
    "acceptance-receipt.json",
    "evidence-summary.md",
    "sanitization-report.json",
    "source-hashes.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
REPORT_PREFIX = "docs/reports/req-repo-014-reservation-owner-mismatch/"
PRIVATE_PATH = re.compile(rb"/(?:" + b"home" + b"|" + b"root" + b"|" + b"tmp" + b"|var/tmp)/")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
PHC_VALUE = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.I)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+", re.I
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def git_text(*args: str) -> str:
    return subprocess.check_output(
        ["git", *args], cwd=PROJECT_ROOT, text=True
    ).strip()


def git_bytes(revision: str, path: str) -> bytes:
    return subprocess.check_output(
        ["git", "show", f"{revision}:{path}"], cwd=PROJECT_ROOT
    )


def add(findings: list[dict[str, str]], path: str, rule: str,
        detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def require(condition: bool, findings: list[dict[str, str]], path: str,
            rule: str, detail: str = "") -> None:
    if not condition:
        add(findings, path, rule, detail)


def load_json(path: Path, findings: list[dict[str, str]]) -> dict[str, object]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, path.name, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, path.name, "JSON_OBJECT")
        return {}
    return value


def extract_requirement_block(feature: str) -> tuple[str, int]:
    start = -1
    end = len(feature)
    occurrences = 0
    cursor = 0
    while cursor < len(feature):
        newline = feature.find("\n", cursor)
        line_end = len(feature) if newline < 0 else newline
        next_line = len(feature) if newline < 0 else newline + 1
        tags = feature[cursor:line_end].strip().split()
        requirement_line = (
            bool(tags)
            and all(tag.startswith("@") for tag in tags)
            and any(tag.startswith("@REQ-") for tag in tags)
        )
        if requirement_line:
            if REQUIREMENT_TAG in tags:
                occurrences += 1
                if start < 0:
                    start = cursor
            elif start >= 0 and end == len(feature):
                end = cursor
        cursor = next_line
    return (feature[start:end] if start >= 0 else "", occurrences)


def source_step_count(block: str) -> int:
    prefixes = ("Given ", "When ", "Then ", "And ", "But ")
    return sum(line.lstrip().startswith(prefixes) for line in block.splitlines())


def cucumber_totals(text: str) -> dict[str, int]:
    totals = {"scenarios": 0, "scenarioPassed": 0, "scenarioFailed": 0,
              "steps": 0, "stepPassed": 0, "stepFailed": 0, "stepSkipped": 0}
    for match in re.finditer(r"(?m)^(\d+) scenarios \(([^\n]+)\)$", text):
        totals["scenarios"] += int(match.group(1))
        for key, label in [("scenarioPassed", "passed"), ("scenarioFailed", "failed")]:
            count = re.search(rf"(\d+) {label}", match.group(2))
            totals[key] += int(count.group(1)) if count else 0
    for match in re.finditer(r"(?m)^(\d+) steps \(([^\n]+)\)$", text):
        totals["steps"] += int(match.group(1))
        for key, label in [("stepPassed", "passed"), ("stepFailed", "failed"),
                           ("stepSkipped", "skipped")]:
            count = re.search(rf"(\d+) {label}", match.group(2))
            totals[key] += int(count.group(1)) if count else 0
    return totals


def validate_manifest(findings: list[dict[str, str]]) -> int:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings, "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == "REQ-REPO-014", findings, "manifest.json", "REQUIREMENT")
    require(manifest.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
            findings, "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings, "manifest.json", "RESULT")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    require(manifest.get("datasetRecordingRequested") is False
            and manifest.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
            findings, "manifest.json", "DATASET_BOUNDARY")
    entries = manifest.get("entries")
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return 0
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == sorted(paths) and paths == EXPECTED_PAYLOADS,
            findings, "manifest.json", "ENTRY_PATHS")
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = entry["path"]
        pure = PurePosixPath(name)
        require(not pure.is_absolute() and ".." not in pure.parts,
                findings, name, "SAFE_RELATIVE_PATH")
        path = BASE / name
        require(path.is_file() and not path.is_symlink(), findings, name, "REGULAR_FILE")
        if path.is_file():
            data = path.read_bytes()
            require(entry.get("sha256") == sha256(data), findings, name, "SHA256")
            require(entry.get("bytes") == len(data), findings, name, "BYTES")
            require(entry.get("lines") == data.count(b"\n"), findings, name, "LINES")
    return len(entries)

def validate_authorities_and_source(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", f"{BASE_COMMIT}^{{tree}}") == BASE_TREE,
            findings, BASE_COMMIT, "BASE_TREE")
    require(git_text("rev-parse", f"{ACCEPTANCE_COMMIT}^{{tree}}") == ACCEPTANCE_TREE,
            findings, ACCEPTANCE_COMMIT, "ACCEPTANCE_TREE")
    baseline = git_bytes(ACCEPTANCE_COMMIT, BASELINE_PATH)
    feature_bytes = git_bytes(ACCEPTANCE_COMMIT, FEATURE_PATH)
    block, occurrences = extract_requirement_block(feature_bytes.decode("utf-8"))
    require(sha256(baseline) == BASELINE_SHA256,
            findings, BASELINE_PATH, "BASELINE_SHA256")
    require(sha256(feature_bytes) == FEATURE_SHA256,
            findings, FEATURE_PATH, "FEATURE_SHA256")
    require(occurrences == 1 and block.startswith(REQUIREMENT_LINE)
            and source_step_count(block) == 64
            and sha256(block.encode()) == SCENARIO_BLOCK_SHA256,
            findings, FEATURE_PATH, "CANONICAL_SCOPED_BLOCK")
    changed = git_text("diff", "--name-only", BASE_COMMIT, ACCEPTANCE_COMMIT)
    changed_paths = [] if not changed else changed.splitlines()
    require(changed_paths == TEST_PATHS,
            findings, ACCEPTANCE_COMMIT, "ACCEPTANCE_CHANGE_SCOPE")
    for path, expected in TEST_SHA256.items():
        require(sha256(git_bytes(ACCEPTANCE_COMMIT, path)) == expected,
                findings, path, "ACCEPTANCE_SOURCE_SHA256")
    forbidden = [path for path in changed_paths if (
        "/src/main/" in path
        or path == "pom.xml"
        or path.endswith("/pom.xml")
        or path.endswith((".properties", ".yml", ".yaml", ".feature"))
        or path.startswith("docs/baseline-")
    )]
    require(not forbidden, findings, ACCEPTANCE_COMMIT,
            "ZERO_PRODUCTION_POM_CONFIG_FEATURE_BASELINE_DIFF", ",".join(forbidden))


def validate_logs(findings: list[dict[str, str]]) -> None:
    logs = {path.name: path.read_text() for path in sorted(BASE.glob("*.log"))}
    require(set(logs) == set(LOG_NAMES), findings, ".", "LOG_SET")
    expected_builds = {
        "00-pre-edit-test-compile.log": "BUILD SUCCESS",
        "01-initial-named-baseline-failure.log": "BUILD FAILURE",
        "02-focused-req-repo-013-diagnostic-pass.log": "BUILD SUCCESS",
        "03-combined-baseline-pass-1.log": "BUILD SUCCESS",
        "04-combined-baseline-pass-2.log": "BUILD SUCCESS",
        "05-interrupted-worker-structural-failure.log": "BUILD FAILURE",
        "06-pre-semantic-harness-compatibility-failure.log": "BUILD FAILURE",
        "07-initial-fully-bound-green.log": "BUILD SUCCESS",
        "08-postcommit-focused.log": "BUILD SUCCESS",
        "09-named-recovery-regressions.log": "BUILD SUCCESS",
        "10-reactor-test-compile.log": "BUILD SUCCESS",
        "11-affected-reactor-verify.log": "BUILD SUCCESS",
        "12-full-reactor-failure-1.log": "BUILD FAILURE",
        "13-full-reactor-failure-2.log": "BUILD FAILURE",
        "14-full-reactor-pass.log": "BUILD SUCCESS",
    }
    for name, marker in expected_builds.items():
        require(marker in logs.get(name, ""), findings, name, "BUILD_RESULT")

    expected_totals = {
        "01-initial-named-baseline-failure.log": (6, 5, 1, 277, 230, 1, 46),
        "02-focused-req-repo-013-diagnostic-pass.log": (1, 1, 0, 60, 60, 0, 0),
        "03-combined-baseline-pass-1.log": (6, 6, 0, 277, 277, 0, 0),
        "04-combined-baseline-pass-2.log": (6, 6, 0, 277, 277, 0, 0),
        "06-pre-semantic-harness-compatibility-failure.log": (1, 0, 1, 65, 1, 1, 63),
        "07-initial-fully-bound-green.log": (1, 1, 0, 65, 65, 0, 0),
        "08-postcommit-focused.log": (1, 1, 0, 65, 65, 0, 0),
        "09-named-recovery-regressions.log": (10, 10, 0, 459, 459, 0, 0),
        "11-affected-reactor-verify.log": (10, 10, 0, 459, 459, 0, 0),
        "12-full-reactor-failure-1.log": (177, 175, 2, 2490, 2409, 2, 79),
        "13-full-reactor-failure-2.log": (177, 176, 1, 2490, 2463, 1, 26),
        "14-full-reactor-pass.log": (177, 177, 0, 2490, 2490, 0, 0),
    }
    keys = ("scenarios", "scenarioPassed", "scenarioFailed", "steps",
            "stepPassed", "stepFailed", "stepSkipped")
    for name, expected in expected_totals.items():
        actual = cucumber_totals(logs.get(name, ""))
        require(tuple(actual[key] for key in keys) == expected,
                findings, name, "CUCUMBER_TOTALS", str(actual))

    initial = logs.get("07-initial-fully-bound-green.log", "")
    require(initial.count("reconciliation cycle failed safely") == 1
            and initial.count("completed with one READY result") == 1
            and initial.count("reconciliation cycle completed empty") == 1
            and "UndefinedStepException" not in initial,
            findings, "07-initial-fully-bound-green.log", "INITIAL_GREEN_OUTCOMES")
    require("cannot find symbol" in logs.get("05-interrupted-worker-structural-failure.log", "")
            and "ReservationOwnerMismatchReconciliationHarness" in
            logs.get("05-interrupted-worker-structural-failure.log", ""),
            findings, "05-interrupted-worker-structural-failure.log", "STRUCTURAL_FAILURE")
    require("You can implement missing steps" in
            logs.get("06-pre-semantic-harness-compatibility-failure.log", ""),
            findings, "06-pre-semantic-harness-compatibility-failure.log",
            "PRE_SEMANTIC_UNDEFINED")
    require("ReqRepo012AcceptanceTest" in logs.get("12-full-reactor-failure-1.log", "")
            and "ReqRepo013AcceptanceTest" in logs.get("12-full-reactor-failure-1.log", ""),
            findings, "12-full-reactor-failure-1.log", "PRESERVED_FULL_FAILURE_1")
    require("ReqRepo010AcceptanceTest" in logs.get("13-full-reactor-failure-2.log", ""),
            findings, "13-full-reactor-failure-2.log", "PRESERVED_FULL_FAILURE_2")
    require("Tests run: 16502, Failures: 0, Errors: 0, Skipped: 16325" in
            logs.get("14-full-reactor-pass.log", ""),
            findings, "14-full-reactor-pass.log", "FULL_MAVEN_TOTALS")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "acceptance-receipt.json", findings)
    source = load_json(BASE / "source-hashes.json", findings)
    sanitation = load_json(BASE / "sanitization-report.json", findings)
    initial = receipt.get("initialSemanticResult", {})
    chronology = receipt.get("baselineChronology", {})
    counts = receipt.get("globalCounts", {})
    provenance = receipt.get("implementationProvenance", {})
    instability = receipt.get("fullSuiteInstability", {})
    require(receipt.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and receipt.get("result") == "PASS_WITH_PRESERVED_UNRELATED_FULL_SUITE_INSTABILITY",
            findings, "acceptance-receipt.json", "RESULT")
    require(isinstance(initial, dict)
            and initial.get("classification") == "INITIAL_GREEN"
            and initial.get("firstFullyBoundSemanticExecution") is True
            and initial.get("semanticRedObserved") is False
            and initial.get("sourceSteps") == 64
            and initial.get("reportedExecutionsIncludingHook") == 65
            and initial.get("undefined") == 0,
            findings, "acceptance-receipt.json", "INITIAL_GREEN")
    require(isinstance(chronology, dict)
            and chronology.get("causality") == "UNKNOWN"
            and chronology.get("independenceClaimed") is False
            and len(chronology.get("events", [])) == 5,
            findings, "acceptance-receipt.json", "BASELINE_CHRONOLOGY")
    require(isinstance(counts, dict)
            and counts.get("lookupSubscriptions") == 3
            and counts.get("currentPointQuerySequence") == ["ALLOW"] * 4
            and counts.get("realJgitVerifications") == 2
            and counts.get("sqliteCompletionSubscriptions") == 2
            and counts.get("acceptanceReservationCorruptions") == 1
            and counts.get("acceptanceReservationRepairs") == 1
            and counts.get("readyResults") == 1
            and counts.get("maximumReconciliationsInFlight") == 1,
            findings, "acceptance-receipt.json", "COUNTS")
    require(isinstance(instability, dict)
            and instability.get("observed") is True
            and instability.get("causality") == "UNKNOWN"
            and instability.get("independenceClaimed") is False,
            findings, "acceptance-receipt.json", "FULL_SUITE_INSTABILITY")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion") == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("baseCommit") == BASE_COMMIT
            and provenance.get("acceptanceCommit") == ACCEPTANCE_COMMIT,
            findings, "acceptance-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
            findings, "acceptance-receipt.json", "DATASET_BOUNDARY")
    diff_scope = source.get("diffScope", {})
    require(source.get("result") == "PASS"
            and isinstance(diff_scope, dict)
            and diff_scope.get("changedPaths") == TEST_PATHS
            and diff_scope.get("productionPathsChanged") == 0
            and diff_scope.get("pomPathsChanged") == 0
            and diff_scope.get("gherkinPathsChanged") == 0
            and diff_scope.get("nonAcceptancePathsChanged") == 0,
            findings, "source-hashes.json", "ZERO_PRODUCTION_DIFF")
    scan = sanitation.get("scan", {})
    require(sanitation.get("result") == "PASS"
            and len(sanitation.get("transforms", [])) == 15
            and isinstance(scan, dict)
            and not any(scan.values()),
            findings, "sanitization-report.json", "SANITIZATION_RECEIPT")
    summary = (BASE / "evidence-summary.md").read_text()
    required_summary = [
        "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "INITIAL GREEN",
        "64 source steps",
        "3,015 ms",
        "3,002 ms",
        "177 Cucumber scenarios",
        "Causality remains unknown",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    require(all(value in summary for value in required_summary),
            findings, "evidence-summary.md", "SUMMARY_BOUNDARY")


def validate_sanitization_and_scope(findings: list[dict[str, str]]) -> None:
    excluded = set(EXPECTED_EXCLUSIONS + ["manifest.json"])
    for path in sorted(BASE.iterdir()):
        if not path.is_file() or path.name in excluded:
            continue
        data = path.read_bytes()
        try:
            text = data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, path.name, "UTF8")
            continue
        scans = {
            "PRIVATE_PATH": PRIVATE_PATH.search(data),
            "JDBC_URL": JDBC_URL.search(data),
            "PHC_VALUE": PHC_VALUE.search(data),
            "AUTHORIZATION_VALUE": AUTHORIZATION_VALUE.search(data),
            "CREDENTIAL_ASSIGNMENT": CREDENTIAL_ASSIGNMENT.search(data),
            "PRIVATE_KEY": PRIVATE_KEY.search(data),
            "ANSI": b"\x1b" in data,
            "CARRIAGE_RETURN": b"\r" in data,
            "TAB": b"\t" in data,
            "TRAILING_WHITESPACE": any(
                line.endswith((" ", "\t")) for line in text.splitlines()
            ),
        }
        for rule, matched in scans.items():
            if matched:
                add(findings, path.name, rule)
        require(not path.is_symlink(), findings, path.name, "NO_SYMLINK")
    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
        cwd=PROJECT_ROOT,
    ).decode("utf-8", errors="replace")
    for item in status.split("\0"):
        if not item:
            continue
        path = item[3:] if len(item) > 3 else ""
        require(path.startswith(REPORT_PREFIX), findings,
                path or ".", "EVIDENCE_WRITE_SCOPE")


def main() -> int:
    findings: list[dict[str, str]] = []
    payload_count = validate_manifest(findings)
    validate_authorities_and_source(findings)
    validate_logs(findings)
    validate_receipts(findings)
    validate_sanitization_and_scope(findings)
    output = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-014",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": payload_count,
        "acceptanceCommit": ACCEPTANCE_COMMIT,
        "acceptanceTree": ACCEPTANCE_TREE,
        "productionPathsChanged": 0 if not any(
            finding["rule"] == "ZERO_PRODUCTION_POM_CONFIG_FEATURE_BASELINE_DIFF"
            for finding in findings
        ) else "UNKNOWN",
        "sanitizationScan": {
            "result": "PASS" if not any(finding["rule"] in {
                "PRIVATE_PATH", "JDBC_URL", "PHC_VALUE",
                "AUTHORIZATION_VALUE", "CREDENTIAL_ASSIGNMENT",
                "PRIVATE_KEY", "ANSI", "CARRIAGE_RETURN", "TAB",
                "TRAILING_WHITESPACE", "UTF8",
            } for finding in findings) else "FAIL",
        },
        "fullSuiteChronology": {
            "attempt1": "PRESERVED_FAILURE_REQ_REPO_012_AND_013",
            "attempt2": "PRESERVED_FAILURE_REQ_REPO_010",
            "attempt3": "PASS",
            "causality": "UNKNOWN",
            "independenceClaimed": False,
        },
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
        "findings": findings,
    }
    print(json.dumps(output, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
