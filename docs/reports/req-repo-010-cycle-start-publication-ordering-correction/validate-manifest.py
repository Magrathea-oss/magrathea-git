#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-010 cycle-start publication correction bundle."""

from __future__ import annotations

import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
REQUIREMENT = "REQ-REPO-010"
SLICE = "cycle-start-publication-ordering-correction-2"
BASE_COMMIT = "0ecbacde5ea446c3d20b941e617888cd55f9a198"
BASE_TREE = "4a450055ba3e1880968f029e1792a6d815de4174"
HARNESS_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo010/acceptance/"
    "ScheduledVanillaRepositoryReconciliationHarness.java"
)
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
PRE_HARNESS_SHA256 = "2a8848904ac308efdcd7cd00ac0eb373ea18ad01251a20e2e14a6f7ba67b3f6e"
POST_HARNESS_SHA256 = "983114873c871c7cd546c0108ead5643b50d455b1f0d2886aff8f38e594e250d"
PRE_HARNESS_BLOB = "aba4cee8f5cd616a1566c6d0e6487967e9253f40"
POST_HARNESS_BLOB = "be30d5f77d96695b48b3686db2728fb1a44c671a"
FEATURE_SHA256 = "47e2028faf978038294bafd2b0e71e77a63f93826900f12fa6fde06c8ad4dea6"
RED_RECEIPT_SHA256 = "e59fdd3111d39a4fc0ec680ef6a29d698b24f5ab8e3cb78d5a0c25887345370c"
PATCH_SHA256 = "3783de171bc6de90e065abcb79316cd90140f787cff6133de4008e4726547037"
REPORT_PREFIX = (
    "docs/reports/req-repo-010-cycle-start-publication-ordering-correction/"
)
EXPECTED_PAYLOADS = sorted([
    "00-combined-baseline-red.sanitized.log",
    "01-cycle-start-publication-race-diagnostic.sanitized.log",
    "02-dual-correction-simulation.diagnostic.sanitized.log",
    "03-focused-req-repo-010-green.sanitized.log",
    "04-acceptance-test-compile.sanitized.log",
    "05-harness-publication-order.patch",
    "acceptance-receipt.json",
    "allowed-diff-proof.json",
    "red-evidence-receipt.json",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation.json"]
PRIVATE_PATH = re.compile(rb"/(?:(?:home|root|tmp)/|var/tmp/)")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.IGNORECASE)
PHC_VALUE = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.IGNORECASE)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.IGNORECASE
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+",
    re.IGNORECASE,
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def lf_lines(data: bytes) -> int:
    return data.count(b"\n")


def add(
        findings: list[dict[str, str]], path: str, rule: str, detail: str = ""
) -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def require(
        condition: bool,
        findings: list[dict[str, str]],
        path: str,
        rule: str,
        detail: str = "",
) -> None:
    if not condition:
        add(findings, path, rule, detail)


def load_json(path: Path, findings: list[dict[str, str]]) -> dict[str, Any]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, path.name, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, path.name, "JSON_OBJECT")
        return {}
    return value


def git_text(*arguments: str) -> str:
    return subprocess.check_output(
        ["git", *arguments], cwd=PROJECT_ROOT, text=True
    ).strip()


def git_bytes(*arguments: str) -> bytes:
    return subprocess.check_output(["git", *arguments], cwd=PROJECT_ROOT)


def validate_manifest(findings: list[dict[str, str]]) -> dict[str, Any]:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == REQUIREMENT, findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("slice") == SLICE, findings,
            "manifest.json", "SLICE")
    require(manifest.get("classification")
            == "TEST_ORACLE_PUBLICATION_ORDERING_CORRECTION", findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings,
            "manifest.json", "RESULT")
    require(manifest.get("baseCommit") == BASE_COMMIT
            and manifest.get("baseTree") == BASE_TREE, findings,
            "manifest.json", "BASE_BOUNDARY")
    require(manifest.get("postEditHarnessSha256") == POST_HARNESS_SHA256,
            findings, "manifest.json", "POST_HARNESS")
    require(manifest.get("redEvidenceReceiptSha256") == RED_RECEIPT_SHA256,
            findings, "manifest.json", "RED_RECEIPT")
    require(manifest.get("combinedBaselineStatus") == "PENDING", findings,
            "manifest.json", "COMBINED_BASELINE")
    require(manifest.get("datasetRecordingRequested") is False, findings,
            "manifest.json", "DATASET_RECORDING")
    require(manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "manifest.json", "DATASET_WRITER")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    entries = manifest.get("entries")
    require(isinstance(entries, list), findings, "manifest.json", "ENTRIES")
    if not isinstance(entries, list):
        return manifest
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_PAYLOADS, findings,
            "manifest.json", "PAYLOAD_PATHS")
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        relative = entry.get("path")
        if not isinstance(relative, str):
            add(findings, "manifest.json", "ENTRY_PATH")
            continue
        path = BASE / relative
        try:
            data = path.read_bytes()
        except OSError as failure:
            add(findings, relative, "READ", str(failure))
            continue
        require(path.is_file() and not path.is_symlink(), findings,
                relative, "REGULAR_FILE")
        require(entry.get("sha256") == sha256(data), findings,
                relative, "SHA256")
        require(entry.get("bytes") == len(data), findings,
                relative, "BYTES")
        require(entry.get("lfLines") == lf_lines(data), findings,
                relative, "LF_LINES")
    actual = {path.name for path in BASE.iterdir() if path.is_file()}
    allowed = set(EXPECTED_PAYLOADS) | set(EXPECTED_EXCLUSIONS)
    require(actual == allowed, findings, "manifest.json", "BUNDLE_FILE_SET",
            ",".join(sorted(actual ^ allowed)))
    return manifest


def validate_source_and_diff(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", f"{BASE_COMMIT}^{{tree}}") == BASE_TREE,
            findings, "git", "BASE_TREE")
    base_harness = git_bytes("show", f"{BASE_COMMIT}:{HARNESS_PATH}")
    current_harness = (PROJECT_ROOT / HARNESS_PATH).read_bytes()
    require(sha256(base_harness) == PRE_HARNESS_SHA256, findings,
            HARNESS_PATH, "PRE_SHA256")
    require(sha256(current_harness) == POST_HARNESS_SHA256, findings,
            HARNESS_PATH, "POST_SHA256")
    require(git_text("rev-parse", f"{BASE_COMMIT}:{HARNESS_PATH}")
            == PRE_HARNESS_BLOB, findings, HARNESS_PATH, "PRE_BLOB")
    require(git_text("hash-object", HARNESS_PATH) == POST_HARNESS_BLOB,
            findings, HARNESS_PATH, "POST_BLOB")

    old_early = b"""                discoverySubscriptions.incrementAndGet();\n                cycle.add(Event.DISCOVERY_STARTED);\n                cycle.started.countDown();\n                Mono<Object> source;\n"""
    new_early = b"""                discoverySubscriptions.incrementAndGet();\n                cycle.add(Event.DISCOVERY_STARTED);\n                Mono<Object> source;\n"""
    old_subscription = b"""                Mono<Object> delegated = source\n                        .doOnSubscribe(ignored -> realDiscoverySubscriptions.incrementAndGet())\n                        .doOnNext(candidate -> {\n"""
    new_subscription = b"""                Mono<Object> delegated = source\n                        .doOnSubscribe(ignored -> {\n                            realDiscoverySubscriptions.incrementAndGet();\n                            cycle.started.countDown();\n                        })\n                        .doOnNext(candidate -> {\n"""
    require(base_harness.count(old_early) == 1, findings,
            HARNESS_PATH, "PRE_EARLY_PUBLICATION")
    require(base_harness.count(old_subscription) == 1, findings,
            HARNESS_PATH, "PRE_SUBSCRIPTION_OBSERVER")
    require(current_harness.count(new_early) == 1, findings,
            HARNESS_PATH, "POST_EARLY_PUBLICATION_REMOVED")
    require(current_harness.count(new_subscription) == 1, findings,
            HARNESS_PATH, "POST_RELEASE_PUBLICATION_ORDER")
    expected = base_harness.replace(old_early, new_early, 1).replace(
        old_subscription, new_subscription, 1
    )
    require(current_harness == expected, findings,
            HARNESS_PATH, "ONLY_PUBLICATION_REORDER")
    require(current_harness.count(b"Thread.sleep")
            == base_harness.count(b"Thread.sleep"), findings,
            HARNESS_PATH, "NO_SLEEP_ADDED")

    numstat = git_text("diff", "--numstat", BASE_COMMIT, "--", HARNESS_PATH)
    require(numstat == f"4\t2\t{HARNESS_PATH}", findings,
            HARNESS_PATH, "NUMSTAT")
    expected_patch = git_bytes(
        "diff", "--no-ext-diff", "--full-index", "--no-color",
        "--src-prefix=a/", "--dst-prefix=b/", BASE_COMMIT, "--", HARNESS_PATH
    )
    captured_patch = (BASE / "05-harness-publication-order.patch").read_bytes()
    require(captured_patch == expected_patch
            and sha256(captured_patch) == PATCH_SHA256,
            findings, "05-harness-publication-order.patch", "PATCH")

    base_feature = git_bytes("show", f"{BASE_COMMIT}:{FEATURE_PATH}")
    current_feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    require(base_feature == current_feature
            and sha256(current_feature) == FEATURE_SHA256, findings,
            FEATURE_PATH, "FEATURE_UNCHANGED")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    red_path = BASE / "red-evidence-receipt.json"
    red = load_json(red_path, findings)
    require(sha256(red_path.read_bytes()) == RED_RECEIPT_SHA256, findings,
            "red-evidence-receipt.json", "SHA256")
    require(red.get("result") == "PRESERVED"
            and red.get("classification")
            == "TEST_ORACLE_CONCURRENCY_PUBLICATION_RACE"
            and red.get("productBehaviorRed") is False,
            findings, "red-evidence-receipt.json", "CLASSIFICATION")
    evidence = red.get("evidence")
    require(isinstance(evidence, list) and len(evidence) == 3,
            findings, "red-evidence-receipt.json", "EVIDENCE")
    if isinstance(evidence, list) and len(evidence) == 3:
        require(evidence[0].get("originalSha256")
                == "fe4abc2035463523c1324b40589f1235a1d3f1910820c270a129e837bf2d62b6"
                and evidence[0].get("outcome") == "FAIL"
                and evidence[0].get("byteIdenticalToOriginal") is False,
                findings, "red-evidence-receipt.json", "COMBINED_RED")
        require(evidence[1].get("originalSha256")
                == "5575251033d1a8c81472c95c6d3530324950e39892e3be7669a64da6885733c3"
                and evidence[1].get("outcome") == "FAIL"
                and evidence[1].get("byteIdenticalToOriginal") is False,
                findings, "red-evidence-receipt.json", "RACE_DIAGNOSTIC")
        require(evidence[2].get("originalSha256")
                == "45360ef8e8c57c1d9218881e6ef747643313366754a21975296a84ad5e93aaa6"
                and evidence[2].get("diagnosticOnly") is True
                and evidence[2].get("repositoryGreen") is False
                and evidence[2].get("byteIdenticalToOriginal") is False,
                findings, "red-evidence-receipt.json", "DUAL_SIMULATION")
    require(red.get("datasetRecordingRequested") is False
            and red.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "red-evidence-receipt.json", "DATASET_BOUNDARY")

    receipt = load_json(BASE / "acceptance-receipt.json", findings)
    require(receipt.get("result") == "PASS"
            and receipt.get("classification")
            == "TEST_ORACLE_PUBLICATION_ORDERING_CORRECTION"
            and receipt.get("behaviorTestClassification")
            == "STORY_BDD_CUCUMBER"
            and receipt.get("requirementStatusBeforeAndAfter")
            == "implemented-and-validated"
            and receipt.get("productBehaviorChanged") is False,
            findings, "acceptance-receipt.json", "RESULT")
    admission = receipt.get("admission")
    require(isinstance(admission, dict)
            and admission.get("redEvidenceReceiptSha256") == RED_RECEIPT_SHA256,
            findings, "acceptance-receipt.json", "ADMISSION")
    correction = receipt.get("correction")
    require(isinstance(correction, dict)
            and correction.get("preEditSha256") == PRE_HARNESS_SHA256
            and correction.get("postEditSha256") == POST_HARNESS_SHA256
            and correction.get("realSourceDoOnSubscribeOrder") == [
                "realDiscoverySubscriptions.incrementAndGet()",
                "cycle.started.countDown()",
            ]
            and correction.get("insertions") == 4
            and correction.get("deletions") == 2,
            findings, "acceptance-receipt.json", "CORRECTION")
    green = receipt.get("greenEvidence")
    require(isinstance(green, list) and len(green) == 2, findings,
            "acceptance-receipt.json", "GREEN_EVIDENCE")
    if isinstance(green, list) and len(green) == 2:
        require(green[0].get("result") == "PASS"
                and green[0].get("executionCountAfterEdit") == 1
                and green[0].get("retryCount") == 0
                and green[0].get("cucumberScenariosPassed") == 1
                and green[0].get("cucumberStepsPassed") == 56,
                findings, "acceptance-receipt.json", "FOCUSED_GREEN")
        require(green[1].get("result") == "PASS"
                and green[1].get("executionCountAfterEdit") == 1
                and green[1].get("retryCount") == 0
                and green[1].get("reactorProjects") == 26,
                findings, "acceptance-receipt.json", "TEST_COMPILE")
    scope = receipt.get("scopeBoundary")
    require(isinstance(scope, dict)
            and scope.get("canonicalEightRunnerBaselineRun") is False
            and all(scope.get(key) is False for key in (
                "sleepsAdded", "timeoutsChanged",
                "freshnessOrCardinalityAssertionsChanged", "gherkinChanged",
                "productionChanged", "pomChanged", "schemaOrConfigurationChanged",
                "otherHarnessChanged",
            )), findings, "acceptance-receipt.json", "SCOPE")
    baseline = receipt.get("combinedBaseline")
    require(isinstance(baseline, dict)
            and baseline.get("status") == "PENDING"
            and baseline.get("canonicalEightRunnerRunByThisSlice") is False
            and baseline.get("repositoryCombinedGreenClaimed") is False,
            findings, "acceptance-receipt.json", "COMBINED_BASELINE")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("baseCommit") == BASE_COMMIT
            and provenance.get("baseTree") == BASE_TREE,
            findings, "acceptance-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "acceptance-receipt.json", "DATASET_BOUNDARY")

    proof = load_json(BASE / "allowed-diff-proof.json", findings)
    require(proof.get("result") == "PASS"
            and proof.get("changedTrackedImplementationPaths") == [HARNESS_PATH]
            and proof.get("preEditSha256") == PRE_HARNESS_SHA256
            and proof.get("postEditSha256") == POST_HARNESS_SHA256,
            findings, "allowed-diff-proof.json", "DIFF_PROOF")
    exact = proof.get("exactCorrection")
    require(isinstance(exact, dict)
            and exact.get("publicationOrder") == [
                "realDiscoverySubscriptions.incrementAndGet()",
                "cycle.started.countDown()",
            ]
            and exact.get("releasePublicationIsLast") is True,
            findings, "allowed-diff-proof.json", "PUBLICATION_ORDER")
    forbidden = proof.get("forbiddenChanges")
    require(isinstance(forbidden, dict)
            and all(value is False for value in forbidden.values()), findings,
            "allowed-diff-proof.json", "FORBIDDEN_CHANGES")


def validate_captures_and_sanitization(findings: list[dict[str, str]]) -> None:
    combined = (BASE / "00-combined-baseline-red.sanitized.log").read_text("utf-8")
    require("Cycle 4 started before cycle 3 terminal plus the full fixed delay" in combined
            and "ReqRepo010AcceptanceTest" in combined
            and "BUILD FAILURE" in combined, findings,
            "00-combined-baseline-red.sanitized.log", "RED_CAPTURE")
    diagnostic = (
        BASE / "01-cycle-start-publication-race-diagnostic.sanitized.log"
    ).read_text("utf-8")
    require("cycle-start-published-before-real-source-subscription" in diagnostic
            and "widening existing race by 100ms" in diagnostic
            and "discovery=4 real-discovery=3" in diagnostic
            and "Cycle 4 started before cycle 3 terminal plus the full fixed delay"
            in diagnostic, findings,
            "01-cycle-start-publication-race-diagnostic.sanitized.log",
            "DIAGNOSTIC")
    simulation = (
        BASE / "02-dual-correction-simulation.diagnostic.sanitized.log"
    ).read_text("utf-8")
    require(simulation.count("DIAG RUNNER ") == 8
            and simulation.count("1 scenarios (1 passed)") == 8
            and "DIAG CORRECTED REQ-REPO-010 delaying complete start publication by 100ms"
            in simulation
            and "DIAG CORRECTED REQ-REPO-013 delaying complete candidate publication by 100ms"
            in simulation
            and "Failed scenarios:" not in simulation, findings,
            "02-dual-correction-simulation.diagnostic.sanitized.log",
            "DIAGNOSTIC_ONLY_SIMULATION")
    focused = (BASE / "03-focused-req-repo-010-green.sanitized.log").read_text("utf-8")
    require("1 scenarios (1 passed)" in focused
            and "56 steps (56 passed)" in focused
            and "BUILD SUCCESS" in focused
            and "BUILD FAILURE" not in focused, findings,
            "03-focused-req-repo-010-green.sanitized.log", "FOCUSED_GREEN")
    compile_log = (BASE / "04-acceptance-test-compile.sanitized.log").read_text("utf-8")
    require("Reactor Summary for Magrathea Git" in compile_log
            and "Magrathea Git :: acceptance-tests" in compile_log
            and "BUILD SUCCESS" in compile_log
            and "BUILD FAILURE" not in compile_log, findings,
            "04-acceptance-test-compile.sanitized.log", "TEST_COMPILE")

    report = load_json(BASE / "sanitization-report.json", findings)
    require(report.get("result") == "PASS"
            and report.get("rawCapturesRetainedInBundle") is False
            and report.get("rawCopyClaimed") is False,
            findings, "sanitization-report.json", "BOUNDARY")
    transformations = report.get("transformations")
    require(isinstance(transformations, list) and len(transformations) == 5,
            findings, "sanitization-report.json", "TRANSFORMATIONS")
    if isinstance(transformations, list):
        for transformation in transformations:
            if not isinstance(transformation, dict):
                add(findings, "sanitization-report.json", "TRANSFORMATION_OBJECT")
                continue
            output = transformation.get("sanitizedOutput")
            if not isinstance(output, str):
                add(findings, "sanitization-report.json", "OUTPUT")
                continue
            data = (BASE / output).read_bytes()
            require(transformation.get("sanitizedSha256") == sha256(data), findings,
                    "sanitization-report.json", "OUTPUT_SHA256", output)
            require(transformation.get("sanitizedBytes") == len(data), findings,
                    "sanitization-report.json", "OUTPUT_BYTES", output)
            require(transformation.get("sanitizedLfLines") == lf_lines(data), findings,
                    "sanitization-report.json", "OUTPUT_LINES", output)
            require(transformation.get("byteIdentical") is False, findings,
                    "sanitization-report.json", "NO_RAW_COPY_CLAIM", output)
    rules = report.get("rules")
    require(isinstance(rules, dict)
            and all(value == 0 for value in rules.values()), findings,
            "sanitization-report.json", "RULES")


def validate_sensitive_content_and_scope(findings: list[dict[str, str]]) -> None:
    scanned = [path for path in EXPECTED_PAYLOADS
               if path != "validate-manifest.py"] + ["manifest.json"]
    patterns = [
        ("PRIVATE_PATH", PRIVATE_PATH),
        ("JDBC_URL", JDBC_URL),
        ("PHC_VALUE", PHC_VALUE),
        ("AUTHORIZATION_VALUE", AUTHORIZATION_VALUE),
        ("CREDENTIAL_ASSIGNMENT", CREDENTIAL_ASSIGNMENT),
        ("PRIVATE_KEY", PRIVATE_KEY),
    ]
    for relative in scanned:
        data = (BASE / relative).read_bytes()
        for rule, pattern in patterns:
            require(pattern.search(data) is None, findings, relative, rule)
        require(b"\x1b" not in data, findings, relative, "ANSI")
        require(b"\r" not in data, findings, relative, "CARRIAGE_RETURN")
        require(b"\t" not in data, findings, relative, "HORIZONTAL_TAB")
        require(b"\0" not in data, findings, relative, "NUL")
        try:
            text = data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, relative, "UTF8")
            continue
        require(not any(line.endswith((" ", "\t")) for line in text.splitlines()),
                findings, relative, "TRAILING_WHITESPACE")

    expected_paths = {HARNESS_PATH} | {
        REPORT_PREFIX + name
        for name in set(EXPECTED_PAYLOADS) | set(EXPECTED_EXCLUSIONS)
    }
    changed_paths = set(git_text(
        "diff", "--name-only", BASE_COMMIT, "--"
    ).splitlines())
    require(changed_paths == expected_paths, findings,
            "git", "BASE_TO_CURRENT_SCOPE",
            ",".join(sorted(changed_paths ^ expected_paths)))

    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
        cwd=PROJECT_ROOT,
    ).decode("utf-8", errors="replace")
    observed_paths = {item[3:] for item in status.split("\0") if item}
    require(observed_paths <= expected_paths, findings,
            "git", "WRITE_SCOPE", ",".join(sorted(observed_paths - expected_paths)))


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest = validate_manifest(findings)
    validate_source_and_diff(findings)
    validate_receipts(findings)
    validate_captures_and_sanitization(findings)
    validate_sensitive_content_and_scope(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "requirementId": REQUIREMENT,
        "slice": SLICE,
        "classification": "TEST_ORACLE_PUBLICATION_ORDERING_CORRECTION",
        "result": result,
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "baseCommit": BASE_COMMIT,
        "baseTree": BASE_TREE,
        "postEditHarnessSha256": POST_HARNESS_SHA256,
        "combinedBaselineStatus": "PENDING",
        "checks": {
            "payloadIntegrity": result,
            "sourceAndDiffBoundary": result,
            "redAndGreenEvidence": result,
            "sanitization": result,
            "writeScope": result,
            "datasetBoundary": result,
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
