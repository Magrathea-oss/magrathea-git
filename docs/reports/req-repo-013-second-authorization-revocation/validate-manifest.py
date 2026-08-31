#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-013 validation-only evidence bundle."""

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
BASE_COMMIT = "9252648d2f818c15f051aa0e41d388d2e044a590"
BASE_TREE = "a70015a9546bacbc5ea3510fb78cdd2d05325c8d"
ACCEPTANCE_COMMIT = "5b744f39dc9974469fb7da993aa50be18b3a07d0"
ACCEPTANCE_TREE = "9f8d17a693ef5c2183b57bae169d797e85fea864"
BASELINE_PATH = "docs/baseline-repository-reconciliation-second-authorization-revocation-receipt.md"
BASELINE_SHA256 = "f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838"
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_SHA256 = "e1ddbccb5a118460d5be79c382333535b522bb339680759577f1a09bb9ce953e"
REQUIREMENT_TAG = "@REQ-REPO-013"
REQUIREMENT_LINE = (
    "  @REQ-REPO-013 @functional-requirement @non-functional-requirement "
    "@not-implemented\n"
)
SCENARIO_BLOCK_SHA256 = "55cd6c27c9f8be467a30c2cae39e3d5c458e64a09bd2263571a2e9936b781985"
TEST_PATHS = [
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo013AcceptanceTest.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/SecondAuthorizationRevocationReconciliationHarness.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/SecondAuthorizationRevocationReconciliationSteps.java",
]
TEST_SHA256 = {
    TEST_PATHS[0]: "448ad0912249fbc025cda0fff5b8c40440328312d313818f513db4f9f37299aa",
    TEST_PATHS[1]: "6881fe78ee48750242723f4f6ba83b7a790488273184fef6d0d5682f701a6f09",
    TEST_PATHS[2]: "a67d184349e10cf91233d1f41ac0c7d933b6554dd8e709a9989fa1872bf5deaf",
}
EXPECTED_PAYLOADS = sorted([
    "00-pre-edit-test-compile.log",
    "01-pre-edit-named-baseline.log",
    "02-fully-bound-dry-run.log",
    "03-initial-green-focused.log",
    "04-named-regressions.log",
    "05-reactor-test-compile.log",
    "06-affected-reactor-verify.log",
    "07-full-reactor-verify.log",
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
REPORT_PREFIX = "docs/reports/req-repo-013-second-authorization-revocation/"
PRIVATE_PATH = re.compile(
    rb"/(?:" + b"home" + b"|" + b"root" + b"|" + b"tmp" + b"|var/tmp)/"
)
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
PHC_VALUE = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.I
)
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


def cucumber_totals(text: str) -> tuple[int, int, int, int]:
    scenarios = [tuple(map(int, match.groups())) for match in re.finditer(
        r"(?m)^(\d+) scenarios \((\d+) passed\)$", text
    )]
    steps = [tuple(map(int, match.groups())) for match in re.finditer(
        r"(?m)^(\d+) steps \((\d+) passed\)$", text
    )]
    return (
        sum(total for total, _ in scenarios),
        sum(passed for _, passed in scenarios),
        sum(total for total, _ in steps),
        sum(passed for _, passed in steps),
    )


def validate_manifest(findings: list[dict[str, str]]) -> int:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == "REQ-REPO-013", findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY", findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings,
            "manifest.json", "RESULT")
    require(manifest.get("excludedSelfReferentialFiles")
            == EXPECTED_EXCLUSIONS, findings, "manifest.json", "EXCLUSIONS")
    require(manifest.get("datasetRecordingRequested") is False
            and manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "manifest.json", "DATASET_BOUNDARY")
    entries = manifest.get("entries")
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return 0
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == sorted(paths) and paths == EXPECTED_PAYLOADS, findings,
            "manifest.json", "ENTRY_PATHS")
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = entry["path"]
        pure = PurePosixPath(name)
        require(not pure.is_absolute() and ".." not in pure.parts, findings,
                name, "SAFE_RELATIVE_PATH")
        path = BASE / name
        require(path.is_file() and not path.is_symlink(), findings,
                name, "REGULAR_FILE")
        if path.is_file():
            data = path.read_bytes()
            require(entry.get("sha256") == sha256(data), findings,
                    name, "SHA256")
            require(entry.get("bytes") == len(data), findings,
                    name, "BYTES")
            require(entry.get("lines") == data.count(b"\n"), findings,
                    name, "LINES")
    return len(entries)


def validate_authorities_and_source(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", f"{BASE_COMMIT}^{{tree}}") == BASE_TREE,
            findings, BASE_COMMIT, "BASE_TREE")
    require(git_text("rev-parse", f"{ACCEPTANCE_COMMIT}^{{tree}}")
            == ACCEPTANCE_TREE, findings, ACCEPTANCE_COMMIT, "ACCEPTANCE_TREE")
    require(sha256((PROJECT_ROOT / BASELINE_PATH).read_bytes())
            == BASELINE_SHA256, findings, BASELINE_PATH, "BASELINE_SHA256")
    feature_bytes = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    block, occurrences = extract_requirement_block(feature_bytes.decode("utf-8"))
    require(sha256(feature_bytes) == FEATURE_SHA256, findings,
            FEATURE_PATH, "FEATURE_SHA256")
    require(occurrences == 1 and block.startswith(REQUIREMENT_LINE)
            and source_step_count(block) == 59
            and sha256(block.encode()) == SCENARIO_BLOCK_SHA256, findings,
            FEATURE_PATH, "CANONICAL_SCOPED_BLOCK")
    changed = git_text("diff", "--name-only", BASE_COMMIT, ACCEPTANCE_COMMIT)
    changed_paths = [] if not changed else changed.splitlines()
    require(changed_paths == TEST_PATHS, findings,
            ACCEPTANCE_COMMIT, "ACCEPTANCE_CHANGE_SCOPE")
    for path, expected in TEST_SHA256.items():
        require(sha256((PROJECT_ROOT / path).read_bytes()) == expected
                and sha256(git_bytes(ACCEPTANCE_COMMIT, path)) == expected,
                findings, path, "ACCEPTANCE_SOURCE_SHA256")
    forbidden = [path for path in changed_paths if (
        "/src/main/" in path
        or path == "pom.xml"
        or path.endswith("/pom.xml")
        or path.endswith((".properties", ".yml", ".yaml"))
        or path == FEATURE_PATH
    )]
    require(not forbidden, findings, ACCEPTANCE_COMMIT,
            "ZERO_PRODUCTION_POM_CONFIG_FEATURE_DIFF", ",".join(forbidden))


def validate_logs(findings: list[dict[str, str]]) -> None:
    logs = {path.name: path.read_text() for path in sorted(BASE.glob("*.log"))}
    expected = {
        "00-pre-edit-test-compile.log": ("BUILD SUCCESS",),
        "01-pre-edit-named-baseline.log": ("BUILD SUCCESS",),
        "02-fully-bound-dry-run.log": ("1 scenarios (1 passed)", "60 steps (60 passed)"),
        "03-initial-green-focused.log": ("1 scenarios (1 passed)", "60 steps (60 passed)"),
        "04-named-regressions.log": ("BUILD SUCCESS",),
        "05-reactor-test-compile.log": ("BUILD SUCCESS",),
        "06-affected-reactor-verify.log": ("BUILD SUCCESS",),
        "07-full-reactor-verify.log": ("BUILD SUCCESS",),
    }
    require(set(logs) == set(expected), findings, ".", "LOG_SET")
    for name, literals in expected.items():
        text = logs.get(name, "")
        require(all(literal in text for literal in literals)
                and "BUILD FAILURE" not in text, findings,
                name, "LOG_RESULT")
    require(cucumber_totals(logs["01-pre-edit-named-baseline.log"])
            == (5, 5, 200, 200), findings,
            "01-pre-edit-named-baseline.log", "PRE_EDIT_TOTALS")
    require(cucumber_totals(logs["02-fully-bound-dry-run.log"])
            == (1, 1, 60, 60), findings,
            "02-fully-bound-dry-run.log", "DRY_RUN_TOTALS")
    initial = logs["03-initial-green-focused.log"]
    require(cucumber_totals(initial) == (1, 1, 60, 60)
            and initial.count("reconciliation cycle failed safely") == 1
            and initial.count("completed with one READY result") == 1
            and initial.count("reconciliation cycle completed empty") == 1,
            findings, "03-initial-green-focused.log", "INITIAL_GREEN_TOTALS")
    require(cucumber_totals(logs["04-named-regressions.log"])
            == (5, 5, 251, 251), findings,
            "04-named-regressions.log", "NAMED_TOTALS")
    require(cucumber_totals(logs["06-affected-reactor-verify.log"])
            == (5, 5, 251, 251), findings,
            "06-affected-reactor-verify.log", "AFFECTED_TOTALS")
    full = logs["07-full-reactor-verify.log"]
    require(cucumber_totals(full) == (176, 176, 2425, 2425)
            and "Tests run: 16245, Failures: 0, Errors: 0, Skipped: 16069"
            in full, findings, "07-full-reactor-verify.log", "FULL_TOTALS")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "acceptance-receipt.json", findings)
    source = load_json(BASE / "source-hashes.json", findings)
    sanitation = load_json(BASE / "sanitization-report.json", findings)
    initial = receipt.get("initialSemanticResult", {})
    boundary = receipt.get("sourceBoundary", {})
    counts = receipt.get("globalCounts", {})
    provenance = receipt.get("implementationProvenance", {})
    require(receipt.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and receipt.get("result") == "PASS", findings,
            "acceptance-receipt.json", "RESULT")
    require(isinstance(initial, dict)
            and initial.get("classification") == "INITIAL_GREEN"
            and initial.get("firstFullyBoundSemanticExecution") is True
            and initial.get("semanticRedObserved") is False
            and initial.get("sourceSteps") == 59
            and initial.get("undefined") == 0, findings,
            "acceptance-receipt.json", "INITIAL_GREEN")
    require(isinstance(boundary, dict)
            and boundary.get("baseCommit") == BASE_COMMIT
            and boundary.get("acceptanceCommit") == ACCEPTANCE_COMMIT
            and boundary.get("declaredFeatureStatus") == "not-implemented"
            and boundary.get("productionModified") is False
            and boundary.get("pomOrConfigurationModified") is False,
            findings, "acceptance-receipt.json", "SOURCE_BOUNDARY")
    require(isinstance(counts, dict)
            and counts.get("lookupSubscriptions") == 3
            and counts.get("currentPointQuerySequence")
            == ["ALLOW", "DENY", "ALLOW", "ALLOW"]
            and counts.get("realJgitVerifications") == 2
            and counts.get("acceptanceGrantDeletions") == 1
            and counts.get("acceptanceGrantRestorations") == 1
            and counts.get("sqliteCompletionTransactions") == 1
            and counts.get("readyResults") == 1
            and counts.get("maximumReconciliationsInFlight") == 1,
            findings, "acceptance-receipt.json", "COUNTS")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("baseCommit") == BASE_COMMIT,
            findings, "acceptance-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "acceptance-receipt.json", "DATASET_BOUNDARY")
    require(source.get("result") == "PASS"
            and source.get("diffScope", {}).get("productionPathsChanged") == 0
            and source.get("diffScope", {}).get("pomPathsChanged") == 0,
            findings, "source-hashes.json", "ZERO_PRODUCTION_DIFF")
    require(sanitation.get("result") == "PASS"
            and len(sanitation.get("transforms", [])) == 8
            and sanitation.get("scan", {}).get("privateAbsolutePathsFound") is False,
            findings, "sanitization-report.json", "SANITIZATION_RECEIPT")
    summary = (BASE / "evidence-summary.md").read_text()
    required_summary = [
        "ALREADY_IMPLEMENTED", "INITIAL GREEN", "59 source steps",
        "3,013 ms", "3,002 ms", "176 Cucumber scenarios",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    require(all(value in summary for value in required_summary), findings,
            "evidence-summary.md", "SUMMARY_BOUNDARY")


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
            "TRAILING_WHITESPACE": any(
                line.endswith((" ", "\t")) for line in text.splitlines()
            ),
        }
        for rule, matched in scans.items():
            if matched:
                add(findings, path.name, rule)
        require(not path.is_symlink(), findings, path.name, "NO_SYMLINK")
    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z"], cwd=PROJECT_ROOT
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
        "requirementId": "REQ-REPO-013",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": payload_count,
        "productionPathsChanged": 0 if not any(
            finding["rule"] == "ZERO_PRODUCTION_POM_CONFIG_FEATURE_DIFF"
            for finding in findings
        ) else "UNKNOWN",
        "sanitizationScan": {
            "result": "PASS" if not any(finding["rule"] in {
                "PRIVATE_PATH", "JDBC_URL", "PHC_VALUE",
                "AUTHORIZATION_VALUE", "CREDENTIAL_ASSIGNMENT",
                "PRIVATE_KEY", "ANSI", "CARRIAGE_RETURN",
                "TRAILING_WHITESPACE", "UTF8",
            } for finding in findings) else "FAIL",
        },
        "findings": findings,
    }
    print(json.dumps(output, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
