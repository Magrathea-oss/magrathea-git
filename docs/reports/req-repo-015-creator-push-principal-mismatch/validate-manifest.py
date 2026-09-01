#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-015 REVIEW_REQUIRED evidence bundle."""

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
BASE_COMMIT = "bb5d31ccc5ae52a971e5b1c6d2b41c39195fa6b9"
BASE_TREE = "f159382ba3a21d14eed7c2cf920ef76dba0b027a"
ACCEPTANCE_COMMIT = "5c1a9b1714da0fb7281b17039fe194c3480e06af"
ACCEPTANCE_TREE = "afbbd4210758b82be059966df4582a06065c7236"
BASELINE_PATH = (
    "docs/baseline-repository-reconciliation-creator-push-principal-mismatch-receipt.md"
)
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
REQUIREMENT_TAG = "@REQ-REPO-015"
REQUIREMENT_LINE = (
    "  @REQ-REPO-015 @functional-requirement @non-functional-requirement "
    "@not-implemented\n"
)
SCENARIO_BLOCK_SHA256 = "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
SCENARIO_BLOCK_BYTES = 22604
TEST_PATHS = [
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo015AcceptanceTest.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationSteps.java",
]
TEST_SHA256 = {
    TEST_PATHS[0]: "24239f2e2810174146cb084a18a81df196e926f2030d3d3bdde16cff0ffcbbdd",
    TEST_PATHS[1]: "6fb08018fdf71e587cd8d8df4d003104b6c77453d73a7c1e66bd8aa8fd7e3955",
    TEST_PATHS[2]: "bb7f010f63807fcb39dd0b7bff8267bfd3068aef248bb2a63e01977f598461f8",
}
RAW_TARGET_HASHES = {
    "acceptance-authoring.diff": "1bd04b251f8475e890c78f2e3b7ff2ef7aefa03d2fd4696b6f0125afb815c054",
    "final-acceptance.diff": "6e750d82f1af5f95066430d253cf929691f763a939cec8bdcab94656172f1340",
    "focused-attempt-01-receipt.md": "b3b184fb2d8310bfa7e227144a7c9aa04489f80fd418805373f4bbd492e27f3b",
    "glue-authoring.diff": "3e8d4135fa95308f4498d8af3df8310ad3d0deeb1d4ae1eab52959396025a57f",
    "harness-after-authoring-failure.diff": "fe482ce083da095311b2580e7cb27352be39e65809bc53dd151ec8de78e60d40",
    "harness-authoring.diff": "e3d8a11023ceb2242e0bc271d38e24ec9e8f349eab4c6e301c5b8c45cd00d6e6",
    "refactorkit-diagnostics.txt": "ab89adbc917d21b42d37b6e1c4367f9042fb81077ddd0a4abb3cd7be0a11694e",
    "req-repo-014-nearest-regression.log": "4ea766bfbe470f4d2e7e3c072112d1930f0d25f4989012c4ff93545ef4f1eac8",
    "req-repo-015-corrected-attempt-02.log": "6e7851f12df7b12f951236cc652b82f58bcbd2b9c64a0f541968f574236ac10d",
    "req-repo-015-first-fully-bound.log": "9d985e71eb65ac30413a5d2430554d1113fa3b9a4dd1cffe1e222f8fee5f1cee",
    "story-driven-handoff.md": "287a08b302cf85695fb2f0f26dd84dd5e417e0cd56f94a9771af0fa5f9165bfe",
    "test-compile-attempt-01.log": "920c5dd6283ae1dab2ffda928a857772796da830ad103950f5ed1fa317330d63",
}
COMBINED_RAW_SHA256 = "ef779d793333f702a68c087e30e58dfa64edbf3bbd08ac1245493e1af315f9ab"
CANONICAL_DIFF_RAW_SHA256 = "6e750d82f1af5f95066430d253cf929691f763a939cec8bdcab94656172f1340"
LOG_NAMES = [
    "05-test-compile-pass.log",
    "06-focused-authoring-failure.log",
    "09-corrected-first-semantic-green.log",
    "10-req-repo-014-nearest-regression.log",
    "13-canonical-named-combined-failure.log",
]
EXPECTED_PAYLOADS = sorted([
    "01-harness-authoring.diff",
    "02-glue-authoring.diff",
    "03-acceptance-authoring.diff",
    "04-refactorkit-diagnostics.txt",
    "05-test-compile-pass.log",
    "06-focused-authoring-failure.log",
    "07-focused-authoring-failure-receipt.md",
    "08-harness-after-authoring-failure.diff",
    "09-corrected-first-semantic-green.log",
    "10-req-repo-014-nearest-regression.log",
    "11-final-acceptance.diff",
    "12-story-driven-handoff.md",
    "13-canonical-named-combined-failure.log",
    "README.md",
    "chronology.json",
    "diff-checks.json",
    "sanitization-report.json",
    "source-hashes.json",
    "technical-runtime-receipt.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
REPORT_PREFIX = "docs/reports/req-repo-015-creator-push-principal-mismatch/"
PRIVATE_PATH = re.compile(rb"/(?:" + b"home" + b"|" + b"root" + b"|" + b"tmp" + b"|var/" + b"tmp" + rb")/")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
PHC_VALUE = re.compile((b"$" + b"argon") + rb"(?:2)?(?:id|i|d)\$[^\s]+", re.I)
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


def cucumber_totals(text: str) -> dict[str, int]:
    totals = {
        "scenarios": 0,
        "scenarioPassed": 0,
        "scenarioFailed": 0,
        "steps": 0,
        "stepPassed": 0,
        "stepFailed": 0,
        "stepSkipped": 0,
    }
    for match in re.finditer(r"(?m)^(\d+) scenarios? \(([^\n]+)\)$", text):
        totals["scenarios"] += int(match.group(1))
        for key, label in (("scenarioPassed", "passed"), ("scenarioFailed", "failed")):
            count = re.search(rf"(\d+) {label}", match.group(2))
            totals[key] += int(count.group(1)) if count else 0
    for match in re.finditer(r"(?m)^(\d+) steps? \(([^\n]+)\)$", text):
        totals["steps"] += int(match.group(1))
        for key, label in (
            ("stepPassed", "passed"),
            ("stepFailed", "failed"),
            ("stepSkipped", "skipped"),
        ):
            count = re.search(rf"(\d+) {label}", match.group(2))
            totals[key] += int(count.group(1)) if count else 0
    return totals


def added_source_lines(diff_text: str) -> list[str]:
    return [
        line[1:]
        for line in diff_text.splitlines()
        if line.startswith("+") and not line.startswith("+++")
    ]


def validate_manifest(findings: list[dict[str, str]]) -> int:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1,
            findings, "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == "REQ-REPO-015",
            findings, "manifest.json", "REQUIREMENT")
    require(manifest.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
            findings, "manifest.json", "CLASSIFICATION")
    require(manifest.get("verificationStatus") == "REVIEW_REQUIRED",
            findings, "manifest.json", "VERIFICATION_STATUS")
    require(manifest.get("result") == "PASS_EVIDENCE_INTEGRITY",
            findings, "manifest.json", "RESULT")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    require(
        manifest.get("datasetRecordingRequested") is False
        and manifest.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
        findings,
        "manifest.json",
        "DATASET_BOUNDARY",
    )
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
    actual = sorted(
        path.name for path in BASE.iterdir()
        if path.is_file() and path.name not in EXPECTED_EXCLUSIONS
    )
    require(actual == EXPECTED_PAYLOADS,
            findings, ".", "FILE_SET")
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
    require(sha256(git_bytes(BASE_COMMIT, BASELINE_PATH)) == BASELINE_SHA256,
            findings, BASELINE_PATH, "BASELINE_UNCHANGED")
    require(sha256(feature_bytes) == FEATURE_SHA256,
            findings, FEATURE_PATH, "FEATURE_SHA256")
    require(sha256(git_bytes(BASE_COMMIT, FEATURE_PATH)) == FEATURE_SHA256,
            findings, FEATURE_PATH, "FEATURE_UNCHANGED")
    require(
        occurrences == 1
        and block.startswith(REQUIREMENT_LINE)
        and source_step_count(block) == 64
        and len(block.encode()) == SCENARIO_BLOCK_BYTES
        and sha256(block.encode()) == SCENARIO_BLOCK_SHA256,
        findings,
        FEATURE_PATH,
        "CANONICAL_SCOPED_BLOCK",
    )
    changed = git_text("diff", "--name-only", BASE_COMMIT, ACCEPTANCE_COMMIT)
    changed_paths = [] if not changed else changed.splitlines()
    require(changed_paths == TEST_PATHS,
            findings, ACCEPTANCE_COMMIT, "ACCEPTANCE_CHANGE_SCOPE")
    for path, expected in TEST_SHA256.items():
        require(sha256(git_bytes(ACCEPTANCE_COMMIT, path)) == expected,
                findings, path, "ACCEPTANCE_SOURCE_SHA256")
        missing_at_base = subprocess.run(
            ["git", "cat-file", "-e", f"{BASE_COMMIT}:{path}"],
            cwd=PROJECT_ROOT,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            check=False,
        ).returncode != 0
        require(missing_at_base, findings, path, "EXPECTED_ABSENT_AT_BASE")
    forbidden = [path for path in changed_paths if (
        "/src/main/" in path
        or path == "pom.xml"
        or path.endswith("/pom.xml")
        or path.endswith((".sql", ".properties", ".yml", ".yaml", ".feature"))
        or path.startswith("docs/")
    )]
    require(not forbidden, findings, ACCEPTANCE_COMMIT,
            "ZERO_PRODUCTION_POM_SCHEMA_CONFIG_GHERKIN_DOC_DIFF", ",".join(forbidden))
    canonical_diff = subprocess.check_output(
        ["git", "diff", BASE_COMMIT, ACCEPTANCE_COMMIT], cwd=PROJECT_ROOT
    )
    require(sha256(canonical_diff) == CANONICAL_DIFF_RAW_SHA256
            and len(canonical_diff) == 229118,
            findings, ACCEPTANCE_COMMIT, "CANONICAL_RAW_DIFF")
    require(subprocess.run(
        ["git", "diff", "--check", BASE_COMMIT, ACCEPTANCE_COMMIT],
        cwd=PROJECT_ROOT,
        check=False,
    ).returncode == 0, findings, ACCEPTANCE_COMMIT, "BASE_DIFF_CHECK")

    runner = git_bytes(ACCEPTANCE_COMMIT, TEST_PATHS[0]).decode()
    harness = git_bytes(ACCEPTANCE_COMMIT, TEST_PATHS[1]).decode()
    steps = git_bytes(ACCEPTANCE_COMMIT, TEST_PATHS[2]).decode()
    require(steps.count("@Given(") + steps.count("@When(") + steps.count("@Then(") == 64
            and steps.count("@After(") == 1,
            findings, TEST_PATHS[2], "GLUE_BINDING_COUNT")
    require("@REQ-REPO-015" in runner and "ReqRepo015AcceptanceTest" in runner,
            findings, TEST_PATHS[0], "RUNNER_BINDING")
    required_harness_markers = [
        "MagratheaGitApplication.class",
        "SqliteOnlineVanillaRepositoryCompletionTransaction",
        "LocalBareHostedRepositoryProvisioningAdapter",
        "CurrentGroupPermissionQueryRepository",
        "COMPLETION_EVIDENCE_MISMATCH",
        "guardedGrantPrincipalUpdate(PRINCIPAL_ID, REPLACEMENT_PRINCIPAL_ID)",
        "guardedGrantPrincipalUpdate(REPLACEMENT_PRINCIPAL_ID, PRINCIPAL_ID)",
        "FAILED_SAFELY",
        "Duration.ofSeconds(3)",
        "noRecordedDirectGrantDml()",
    ]
    require(all(marker in harness for marker in required_harness_markers),
            findings, TEST_PATHS[1], "EXACT_RUNTIME_BINDING")


def validate_correction_and_raw_hash_receipts(findings: list[dict[str, str]]) -> None:
    composite = (BASE / "03-acceptance-authoring.diff").read_text()
    harness_header = (
        "diff --git a/acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/"
        "acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java "
    )
    section_start = composite.find(harness_header)
    section_end = composite.find("\ndiff --git ", section_start + 1)
    before_section = composite[
        section_start:len(composite) if section_end < 0 else section_end + 1
    ] if section_start >= 0 else ""
    before = added_source_lines(before_section)
    after = added_source_lines((BASE / "08-harness-after-authoring-failure.diff").read_text())
    differences = [
        (old, new) for old, new in zip(before, after, strict=True) if old != new
    ] if len(before) == len(after) else []
    require(
        len(before) == len(after)
        and differences == [(
            '                        "creator direct Repository grants",',
            '                        "direct Repository grants",',
        )],
        findings,
        "08-harness-after-authoring-failure.diff",
        "ONE_LABEL_CORRECTION",
        repr(differences),
    )
    source = load_json(BASE / "source-hashes.json", findings)
    preserved = source.get("preservedOriginalSources", {})
    require(isinstance(preserved, dict), findings, "source-hashes.json", "RAW_SOURCES")
    if isinstance(preserved, dict):
        actual = {
            key: value.get("sha256")
            for key, value in preserved.items()
            if isinstance(value, dict) and key != "final-verification-01"
        }
        require(actual == RAW_TARGET_HASHES,
                findings, "source-hashes.json", "RAW_TARGET_HASHES", repr(actual))
        combined = preserved.get("final-verification-01", {})
        require(isinstance(combined, dict)
                and combined.get("sha256") == COMBINED_RAW_SHA256,
                findings, "source-hashes.json", "COMBINED_RAW_HASH")
    allowed = source.get("allowedDiffProof", {})
    require(
        source.get("result") == "PASS_ALLOWED_SOURCE_BOUNDARY"
        and isinstance(allowed, dict)
        and allowed.get("productionPathsChanged") == 0
        and allowed.get("pomPathsChanged") == 0
        and allowed.get("schemaPathsChanged") == 0
        and allowed.get("configurationPathsChanged") == 0
        and allowed.get("gherkinPathsChanged") == 0
        and allowed.get("documentationPathsChanged") == 0,
        findings,
        "source-hashes.json",
        "ALLOWED_DIFF_PROOF",
    )


def validate_logs(findings: list[dict[str, str]]) -> None:
    logs = {name: (BASE / name).read_text() for name in LOG_NAMES}
    require("BUILD SUCCESS" in logs["05-test-compile-pass.log"],
            findings, "05-test-compile-pass.log", "TEST_COMPILE_BUILD")
    summary = logs["05-test-compile-pass.log"].split("Reactor Summary", 1)
    reactor_successes = len(re.findall(
        r"(?m)^\[INFO\] .+ SUCCESS \[", summary[1] if len(summary) == 2 else ""
    ))
    require(reactor_successes == 26,
            findings, "05-test-compile-pass.log", "REACTOR_PROJECTS", str(reactor_successes))

    authoring = logs["06-focused-authoring-failure.log"]
    require(cucumber_totals(authoring) == {
        "scenarios": 1,
        "scenarioPassed": 0,
        "scenarioFailed": 1,
        "steps": 65,
        "stepPassed": 30,
        "stepFailed": 1,
        "stepSkipped": 34,
    }, findings, "06-focused-authoring-failure.log", "AUTHORING_TOTALS",
        repr(cucumber_totals(authoring)))
    require("The declared F1 preservation matrix changed" in authoring
            and "COMPLETION_EVIDENCE_MISMATCH" in authoring
            and "BUILD FAILURE" in authoring,
            findings, "06-focused-authoring-failure.log", "AUTHORING_FAILURE")
    receipt_text = (BASE / "07-focused-authoring-failure-receipt.md").read_text()
    require("HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED" in receipt_text
            and "85726855d099139b75f407509eb6ff4053cff5c60cf2ea141cd4c600547a855f"
            in receipt_text,
            findings, "07-focused-authoring-failure-receipt.md", "AUTHORING_RECEIPT")

    for name in (
        "09-corrected-first-semantic-green.log",
        "10-req-repo-014-nearest-regression.log",
    ):
        totals = cucumber_totals(logs[name])
        require(totals == {
            "scenarios": 1,
            "scenarioPassed": 1,
            "scenarioFailed": 0,
            "steps": 65,
            "stepPassed": 65,
            "stepFailed": 0,
            "stepSkipped": 0,
        }, findings, name, "FOCUSED_GREEN_TOTALS", repr(totals))
        require("BUILD SUCCESS" in logs[name], findings, name, "FOCUSED_GREEN_BUILD")

    green = logs["09-corrected-first-semantic-green.log"]
    required_green = [
        "OnlineVanillaRepositoryCompletionIntegrityException reason COMPLETION_EVIDENCE_MISMATCH",
        "first completion transaction rolls back",
        "VANILLA Repository reconciliation cycle failed safely",
        "VANILLA Repository reconciliation cycle completed with one READY result",
        "VANILLA Repository reconciliation cycle completed empty",
        "real compatible UUID-only JGit verifications",
        "production direct-grant writes",
        "FAILED_SAFELY, READY, EMPTY",
        "2026-09-01T16:41:34.868+02:00",
        "2026-09-01T16:41:37.881+02:00",
        "2026-09-01T16:41:40.883+02:00",
    ]
    require(all(marker in green for marker in required_green),
            findings, "09-corrected-first-semantic-green.log", "RUNTIME_EVIDENCE")

    combined = logs["13-canonical-named-combined-failure.log"]
    totals = cucumber_totals(combined)
    expected = {
        "scenarios": 9,
        "scenarioPassed": 8,
        "scenarioFailed": 1,
        "steps": 423,
        "stepPassed": 378,
        "stepFailed": 1,
        "stepSkipped": 44,
    }
    require(totals == expected,
            findings, "13-canonical-named-combined-failure.log",
            "COMBINED_TOTALS", repr(totals))
    require(
        "BUILD FAILURE" in combined
        and "Tests run: 1278, Failures: 1, Errors: 0, Skipped: 1269" in combined
        and "ReqRepo014AcceptanceTest" in combined
        and "Cycle 1 did not freshly emit only the canonical key" in combined,
        findings,
        "13-canonical-named-combined-failure.log",
        "COMBINED_FAILURE",
    )
    req015_start = combined.find(
        "Running works.magrathea.git.acceptance.ReqRepo015AcceptanceTest"
    )
    sqlite010_start = combined.find(
        "Running works.magrathea.git.acceptance.ReqSqlite010AcceptanceTest"
    )
    req015_section = combined[req015_start:sqlite010_start]
    require(
        req015_start >= 0
        and sqlite010_start > req015_start
        and cucumber_totals(req015_section) == {
            "scenarios": 1,
            "scenarioPassed": 1,
            "scenarioFailed": 0,
            "steps": 65,
            "stepPassed": 65,
            "stepFailed": 0,
            "stepSkipped": 0,
        },
        findings,
        "13-canonical-named-combined-failure.log",
        "REQ_REPO_015_PASSED_INSIDE_COMBINED",
    )


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "technical-runtime-receipt.json", findings)
    chronology = load_json(BASE / "chronology.json", findings)
    sanitation = load_json(BASE / "sanitization-report.json", findings)
    diff_checks = load_json(BASE / "diff-checks.json", findings)
    require(
        receipt.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
        and receipt.get("declaredStatus") == "not-implemented"
        and receipt.get("result") == "REVIEW_REQUIRED",
        findings,
        "technical-runtime-receipt.json",
        "RESULT",
    )
    verification = receipt.get("verification", [])
    require(
        isinstance(verification, list)
        and [item.get("result") for item in verification if isinstance(item, dict)] == [
            "PASS",
            "HARNESS_AUTHORING_FAILURE_NOT_SEMANTIC_RED",
            "PASS",
            "PASS",
            "FAIL_REQ_REPO_014",
            "NOT_RUN_DUE_TO_CANONICAL_NAMED_SUITE_FAILURE",
            "NOT_RUN_DUE_TO_CANONICAL_NAMED_SUITE_FAILURE",
        ],
        findings,
        "technical-runtime-receipt.json",
        "VERIFICATION_STOP_SEQUENCE",
    )
    exact = receipt.get("exactTotals", {})
    require(
        isinstance(exact, dict)
        and exact.get("freshIndexedLookupSubscriptions") == 3
        and exact.get("exactIntentLoads") == 2
        and exact.get("currentAuthorizationSequence") == ["ALLOW"] * 4
        and exact.get("realCompatibleUuidOnlyJgitVerifications") == 2
        and exact.get("realSqliteCompletionSubscriptions") == 2
        and exact.get("acceptanceOnlyPushPrincipalCorruptions") == 1
        and exact.get("acceptanceOnlyGuardedPushPrincipalRepairs") == 1
        and exact.get("productionDirectGrantWrites") == 0
        and exact.get("scheduledOutcomes") == ["FAILED_SAFELY", "READY", "EMPTY"]
        and exact.get("maximumReconciliationsInFlight") == 1,
        findings,
        "technical-runtime-receipt.json",
        "EXACT_TOTALS",
    )
    require(
        receipt.get("datasetRecordingRequested") is False
        and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
        findings,
        "technical-runtime-receipt.json",
        "DATASET_BOUNDARY",
    )
    events = chronology.get("events", [])
    require(
        chronology.get("result") == "REVIEW_REQUIRED"
        and chronology.get("causality") == "UNKNOWN"
        and chronology.get("independenceClaimed") is False
        and chronology.get("retryPerformed") is False
        and isinstance(events, list)
        and [event.get("order") for event in events if isinstance(event, dict)]
            == list(range(1, 15))
        and events[12].get("result") == "FAIL_REQ_REPO_014"
        and events[13].get("result") == "REVIEW_REQUIRED",
        findings,
        "chronology.json",
        "IMMUTABLE_STOP_CHRONOLOGY",
    )
    transforms = sanitation.get("transforms", [])
    scan = sanitation.get("scan", {})
    require(
        sanitation.get("result") == "PASS"
        and isinstance(transforms, list)
        and len(transforms) == 13
        and isinstance(scan, dict)
        and not any(scan.values()),
        findings,
        "sanitization-report.json",
        "SANITIZATION_RECEIPT",
    )
    for transform in transforms if isinstance(transforms, list) else []:
        if not isinstance(transform, dict):
            add(findings, "sanitization-report.json", "TRANSFORM_OBJECT")
            continue
        output = transform.get("output")
        if not isinstance(output, str) or not (BASE / output).is_file():
            add(findings, str(output), "TRANSFORM_OUTPUT")
            continue
        derived = (BASE / output).read_bytes()
        require(transform.get("derivedSha256") == sha256(derived)
                and transform.get("derivedBytes") == len(derived)
                and transform.get("derivedLfBytes") == derived.count(b"\n"),
                findings, output, "TRANSFORM_DERIVATIVE")
    require(
        diff_checks.get("result") == "PASS_EVIDENCE_SCOPE_WITH_SEMANTIC_GATE_RED"
        and diff_checks.get("conditionalStops", {}).get("canonicalNamedCombined")
            == "FAIL_REQ_REPO_014"
        and diff_checks.get("conditionalStops", {}).get("fullReactorTest") == "NOT_RUN"
        and diff_checks.get("conditionalStops", {}).get("officialGherkinInventory")
            == "NOT_RUN"
        and diff_checks.get("conditionalStops", {}).get("commit") == "NOT_CREATED",
        findings,
        "diff-checks.json",
        "CONDITIONAL_STOP",
    )
    summary = (BASE / "README.md").read_text()
    required_summary = [
        "REVIEW_REQUIRED",
        "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "9 scenarios (8 passed, 1 failed)",
        "423 executions",
        "REQ-REPO-015 passed 65/65",
        "Causality is unknown",
        "was not retried",
        "official Gherkin inventory",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    require(all(value in summary for value in required_summary),
            findings, "README.md", "SUMMARY_BOUNDARY")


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
    require(subprocess.run(
        ["git", "diff", "--check"], cwd=PROJECT_ROOT, check=False
    ).returncode == 0, findings, ".", "TRACKED_DIFF_CHECK")


def main() -> int:
    findings: list[dict[str, str]] = []
    payload_count = validate_manifest(findings)
    validate_authorities_and_source(findings)
    validate_correction_and_raw_hash_receipts(findings)
    validate_logs(findings)
    validate_receipts(findings)
    validate_sanitization_and_scope(findings)
    output = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-015",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS_EVIDENCE_INTEGRITY" if not findings else "FAIL",
        "verificationStatus": "REVIEW_REQUIRED",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
            if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": payload_count,
        "acceptanceCommit": ACCEPTANCE_COMMIT,
        "acceptanceTree": ACCEPTANCE_TREE,
        "productionPathsChanged": 0 if not any(
            finding["rule"] == "ZERO_PRODUCTION_POM_SCHEMA_CONFIG_GHERKIN_DOC_DIFF"
            for finding in findings
        ) else "UNKNOWN",
        "canonicalNamedCombined": {
            "attempts": 1,
            "retryPerformed": False,
            "result": "FAIL_REQ_REPO_014",
            "scenarios": 9,
            "passedScenarios": 8,
            "failedScenarios": 1,
            "executions": 423,
            "rawSha256": COMBINED_RAW_SHA256,
        },
        "fullReactorTest": "NOT_RUN_DUE_TO_CANONICAL_NAMED_SUITE_FAILURE",
        "officialGherkinInventory": "NOT_RUN_DUE_TO_CANONICAL_NAMED_SUITE_FAILURE",
        "coverage": "PENDING_NOT_RUN",
        "evidenceCommit": "NOT_CREATED_BY_COMPLETE_PASS_ONLY_POLICY",
        "sanitizationScan": {"result": "PASS" if not any(
            finding["rule"] in {
                "PRIVATE_PATH", "JDBC_URL", "PHC_VALUE", "AUTHORIZATION_VALUE",
                "CREDENTIAL_ASSIGNMENT", "PRIVATE_KEY", "ANSI",
                "CARRIAGE_RETURN", "TAB", "TRAILING_WHITESPACE", "UTF8",
            } for finding in findings
        ) else "FAIL"},
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
        "findings": findings,
    }
    print(json.dumps(output, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
