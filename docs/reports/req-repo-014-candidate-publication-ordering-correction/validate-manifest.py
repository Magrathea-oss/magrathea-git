#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-014 candidate-publication correction bundle."""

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
REQUIREMENT = "REQ-REPO-014"
SLICE = "candidate-publication-ordering-correction-1"
CLASSIFICATION = "TEST_ORACLE_PUBLICATION_ORDERING_CORRECTION_NOT_PRODUCTION_RED"
BASE_COMMIT = "1c5380605b28d736d81dd3247a440208b3600337"
BASE_TREE = "88489c544aa6b710186161f52e4b8534599241f8"
HARNESS_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/"
    "ReservationOwnerMismatchReconciliationHarness.java"
)
REQ012_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/"
    "CurrentGrantRevocationReconciliationHarness.java"
)
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
REQ015_REPORT = "docs/reports/req-repo-015-creator-push-principal-mismatch"
REQ015_MANIFEST_PATH = f"{REQ015_REPORT}/manifest.json"
REQ015_CHRONOLOGY_PATH = f"{REQ015_REPORT}/chronology.json"
REQ015_RED_PATH = f"{REQ015_REPORT}/13-canonical-named-combined-failure.log"
PRE_HARNESS_SHA256 = "c8b9ce6f297319d36c8af4540576cf40dd44006d1452856e473c6a5b22fb06fc"
POST_HARNESS_SHA256 = "34f87accf4093f07343ed25db3f20c6eea423c29f5a44c9831e93ab8dd7ece62"
PRE_HARNESS_BLOB = "26f97bf4f38fafa25a5a958cf296ef5471aa152d"
POST_HARNESS_BLOB = "73615504406504edc6c26c370d409704cec2653c"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
REQ012_SHA256 = "746c6b6e146b0e707704b241859aec59214009dd6b40c11d75a03c9a986bc12c"
REQ012_BLOB = "1a8b74dc1522327abb17fd1b3f5fbd37aceac9af"
REQ015_MANIFEST_SHA256 = "3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240"
REQ015_CHRONOLOGY_SHA256 = "fe4c522c9c4a59b0e689be23ac2411b33f49f0c55bf60f190c0ef99e9d4f3ce0"
BOUND_RED_RAW_SHA256 = "ef779d793333f702a68c087e30e58dfa64edbf3bbd08ac1245493e1af315f9ab"
BOUND_RED_SANITIZED_SHA256 = "19613e55bd1f4773595dc5b964dd19dde23c4d5ed1725f3eed0e4dc87993d9fe"
RED_RECEIPT_SHA256 = "b2e8d4bde875c47393af26df6f8965f5c93f553955cf7969316e94176d294cbd"
SOURCE_DIFF_PROOF_SHA256 = "738ecb291ed0f3f12077d20c51d6ae3f51141bcfff5d4b980ec17d600f848b09"
PATCH_SHA256 = "77bf5642f863bf5bbdc80760847b0e6614ed528ccac00a810c636bdb18f52b3c"
FOCUSED_RAW_SHA256 = "bc1c824fd8e99e70d24617bf2bd6a062459ec922b10201addbef9979aebf9f3f"
FOCUSED_SANITIZED_SHA256 = "039f783b6828579261eb2352e4bc5796556cb566bfca8c2080bdb5becd4fed9c"
COMPILE_RAW_SHA256 = "3ecfc7d01c6ce59dd6097bdad8308a5af9f6e453f5e1796c97cb8c6e7db39ac7"
COMPILE_SANITIZED_SHA256 = "f99649fff44d5d390fc124d00d9247b8fa1166048ff486deab8230857510b759"
REPORT_PREFIX = "docs/reports/req-repo-014-candidate-publication-ordering-correction/"
EXPECTED_PAYLOADS = sorted([
    "00-bound-canonical-nine-runner-red.sanitized.log",
    "01-focused-req-repo-014-green.sanitized.log",
    "02-acceptance-reactor-test-compile.sanitized.log",
    "03-harness-candidate-publication-order.patch",
    "acceptance-receipt.json",
    "red-evidence-receipt.json",
    "sanitization-report.json",
    "source-diff-proof.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation.json"]
PRIVATE_PATH = re.compile(
    rb"/(?:(?:" + b"home|root|tmp" + rb")/|var/" + b"tmp" + rb"/)"
)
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
    require(manifest.get("classification") == CLASSIFICATION, findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings,
            "manifest.json", "RESULT")
    require(manifest.get("baseCommit") == BASE_COMMIT
            and manifest.get("baseTree") == BASE_TREE, findings,
            "manifest.json", "BASE_BOUNDARY")
    require(manifest.get("postEditHarnessSha256") == POST_HARNESS_SHA256,
            findings, "manifest.json", "POST_HARNESS")
    require(manifest.get("boundRedRawSha256") == BOUND_RED_RAW_SHA256
            and manifest.get("boundRedSanitizedSha256")
            == BOUND_RED_SANITIZED_SHA256, findings,
            "manifest.json", "BOUND_RED")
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

    old_block = b"""                        .doOnNext(candidate -> {\n                            cycle.candidates.incrementAndGet();\n                            cycle.candidateThread = Thread.currentThread().getName();\n                            cycle.candidateKeys.add(captureCandidate(candidate));\n                            pendingCompletionCycles.add(number);\n                            cycle.add(Event.CANDIDATE_EMITTED);\n                        });"""
    new_block = b"""                        .doOnNext(candidate -> {\n                            cycle.candidateThread = Thread.currentThread().getName();\n                            cycle.candidateKeys.add(captureCandidate(candidate));\n                            pendingCompletionCycles.add(number);\n                            cycle.add(Event.CANDIDATE_EMITTED);\n                            cycle.candidates.incrementAndGet();\n                        });"""
    require(base_harness.count(old_block) == 1, findings,
            HARNESS_PATH, "PRE_BLOCK")
    require(current_harness.count(new_block) == 1, findings,
            HARNESS_PATH, "POST_BLOCK")
    require(current_harness == base_harness.replace(old_block, new_block, 1),
            findings, HARNESS_PATH, "ONLY_PUBLICATION_REORDER")
    require(current_harness.count(b"Thread.sleep")
            == base_harness.count(b"Thread.sleep"), findings,
            HARNESS_PATH, "NO_SLEEP_ADDED")
    latent_started = (
        b"cycle.started.countDown();\n                Mono<Object> source;"
    )
    real_subscription = (
        b".doOnSubscribe(ignored -> realDiscoverySubscriptions.incrementAndGet())"
    )
    require(base_harness.count(latent_started) == 1
            and current_harness.count(latent_started) == 1
            and base_harness.index(latent_started) < base_harness.index(real_subscription)
            and current_harness.index(latent_started) < current_harness.index(real_subscription),
            findings, HARNESS_PATH, "REQ014_LATENT_START_RISK_UNCHANGED")

    numstat = git_text("diff", "--numstat", BASE_COMMIT, "--", HARNESS_PATH)
    require(numstat == f"1\t1\t{HARNESS_PATH}", findings,
            HARNESS_PATH, "NUMSTAT")
    expected_patch = git_bytes(
        "diff", "--no-ext-diff", "--full-index", "--no-color",
        "--src-prefix=a/", "--dst-prefix=b/", BASE_COMMIT, "--", HARNESS_PATH
    )
    captured_patch = (BASE / "03-harness-candidate-publication-order.patch").read_bytes()
    require(captured_patch == expected_patch and sha256(captured_patch) == PATCH_SHA256,
            findings, "03-harness-candidate-publication-order.patch", "PATCH")

    base_feature = git_bytes("show", f"{BASE_COMMIT}:{FEATURE_PATH}")
    current_feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    require(base_feature == current_feature
            and sha256(current_feature) == FEATURE_SHA256, findings,
            FEATURE_PATH, "FEATURE_UNCHANGED")

    base_req012 = git_bytes("show", f"{BASE_COMMIT}:{REQ012_PATH}")
    current_req012 = (PROJECT_ROOT / REQ012_PATH).read_bytes()
    req012_old_order = b"""                        .doOnNext(candidate -> {\n                            cycle.candidates.incrementAndGet();\n                            cycle.candidateThread = Thread.currentThread().getName();\n                            cycle.candidateKeys.add(captureCandidate(candidate));\n                            pendingCompletionCycles.add(number);\n                            cycle.add(Event.CANDIDATE_EMITTED);\n                        });"""
    require(base_req012 == current_req012
            and sha256(current_req012) == REQ012_SHA256
            and git_text("rev-parse", f"{BASE_COMMIT}:{REQ012_PATH}") == REQ012_BLOB
            and current_req012.count(req012_old_order) == 1, findings,
            REQ012_PATH, "REQ012_LATENT_CANDIDATE_RISK_UNCHANGED")


def validate_historical_red(findings: list[dict[str, str]]) -> None:
    req015_manifest_bytes = (PROJECT_ROOT / REQ015_MANIFEST_PATH).read_bytes()
    req015_chronology_bytes = (PROJECT_ROOT / REQ015_CHRONOLOGY_PATH).read_bytes()
    req015_red = (PROJECT_ROOT / REQ015_RED_PATH).read_bytes()
    bundled_red = (BASE / "00-bound-canonical-nine-runner-red.sanitized.log").read_bytes()
    require(sha256(req015_manifest_bytes) == REQ015_MANIFEST_SHA256, findings,
            REQ015_MANIFEST_PATH, "IMMUTABLE_MANIFEST")
    require(sha256(req015_chronology_bytes) == REQ015_CHRONOLOGY_SHA256, findings,
            REQ015_CHRONOLOGY_PATH, "IMMUTABLE_CHRONOLOGY")
    chronology = json.loads(req015_chronology_bytes)
    require(chronology.get("causality") == "UNKNOWN"
            and chronology.get("retryPerformed") is False, findings,
            REQ015_CHRONOLOGY_PATH, "UNKNOWN_CHRONOLOGY_PRESERVED")
    historical_manifest = json.loads(req015_manifest_bytes)
    raw = historical_manifest.get("rawEvidence", {})
    require(raw.get("canonicalNamedCombinedRawSha256") == BOUND_RED_RAW_SHA256
            and raw.get("canonicalNamedCombinedDerivedSha256")
            == BOUND_RED_SANITIZED_SHA256, findings,
            REQ015_MANIFEST_PATH, "RAW_DERIVATIVE_PROVENANCE")
    require(sha256(req015_red) == BOUND_RED_SANITIZED_SHA256
            and bundled_red == req015_red, findings,
            "00-bound-canonical-nine-runner-red.sanitized.log", "BOUND_RED_COPY")
    red_text = bundled_red.decode("utf-8")
    require("ReqRepo014AcceptanceTest" in red_text
            and "Cycle 1 did not freshly emit only the canonical key" in red_text
            and red_text.count("1 scenarios (1 passed)") == 8
            and red_text.count("1 scenarios (1 failed)") == 1
            and "BUILD FAILURE" in red_text, findings,
            "00-bound-canonical-nine-runner-red.sanitized.log", "RED_CAPTURE")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    red = load_json(BASE / "red-evidence-receipt.json", findings)
    require(sha256((BASE / "red-evidence-receipt.json").read_bytes())
            == RED_RECEIPT_SHA256, findings,
            "red-evidence-receipt.json", "SHA256")
    require(red.get("result") == "PRESERVED"
            and red.get("classification") == CLASSIFICATION
            and red.get("productBehaviorRed") is False, findings,
            "red-evidence-receipt.json", "CLASSIFICATION")
    history = red.get("historicalAttemptChronology")
    require(isinstance(history, dict)
            and history.get("causality") == "UNKNOWN"
            and history.get("bundleModifiedByThisSlice") is False
            and history.get("retroactiveRewritePerformed") is False, findings,
            "red-evidence-receipt.json", "HISTORICAL_CHRONOLOGY")
    cause = red.get("sourceCauseConclusion")
    require(isinstance(cause, dict)
            and cause.get("status") == "ESTABLISHED_AT_CORRECTION_BOUNDARY"
            and cause.get("scope") == "TEST_ORACLE_SOURCE_RACE"
            and cause.get("historicalExecutionChronologyStatus")
            == "UNKNOWN_UNCHANGED", findings,
            "red-evidence-receipt.json", "SOURCE_CAUSE")
    require(red.get("datasetRecordingRequested") is False
            and red.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "red-evidence-receipt.json", "DATASET_BOUNDARY")

    receipt = load_json(BASE / "acceptance-receipt.json", findings)
    require(receipt.get("result") == "PASS"
            and receipt.get("classification") == CLASSIFICATION
            and receipt.get("requirementStatusBeforeAndAfter")
            == "implemented-and-validated"
            and receipt.get("productBehaviorChanged") is False
            and receipt.get("productRedClaimed") is False, findings,
            "acceptance-receipt.json", "RESULT")
    correction = receipt.get("correction")
    require(isinstance(correction, dict)
            and correction.get("preEditSha256") == PRE_HARNESS_SHA256
            and correction.get("postEditSha256") == POST_HARNESS_SHA256
            and correction.get("insertions") == 1
            and correction.get("deletions") == 1
            and correction.get("canonicalPatchSha256") == PATCH_SHA256
            and correction.get("sourceDiffProofSha256")
            == SOURCE_DIFF_PROOF_SHA256, findings,
            "acceptance-receipt.json", "CORRECTION")
    green = receipt.get("greenEvidence")
    require(isinstance(green, list) and len(green) == 2, findings,
            "acceptance-receipt.json", "GREEN_EVIDENCE")
    if isinstance(green, list) and len(green) == 2:
        require(green[0].get("result") == "PASS"
                and green[0].get("executionCountAfterEdit") == 1
                and green[0].get("retryCount") == 0
                and green[0].get("cucumberScenariosPassed") == 1
                and green[0].get("cucumberExecutedStepsPassed") == 65
                and green[0].get("rawEphemeralCaptureSha256")
                == FOCUSED_RAW_SHA256
                and green[0].get("sanitizedLogSha256")
                == FOCUSED_SANITIZED_SHA256, findings,
                "acceptance-receipt.json", "FOCUSED_GREEN")
        require(green[1].get("result") == "PASS"
                and green[1].get("executionCountAfterEdit") == 1
                and green[1].get("retryCount") == 0
                and green[1].get("reactorProjects") == 26
                and green[1].get("rawEphemeralCaptureSha256")
                == COMPILE_RAW_SHA256
                and green[1].get("sanitizedLogSha256")
                == COMPILE_SANITIZED_SHA256, findings,
                "acceptance-receipt.json", "TEST_COMPILE")
    scope = receipt.get("scopeBoundary")
    false_keys = (
        "canonicalNineRunnerRunAfterEdit", "fullReactorRun", "coverageRun",
        "otherRunnerRun", "focusedRetryPerformed", "testCompileRetryPerformed",
        "cycleStartedMoved", "sleepsAdded", "timeoutsChanged",
        "freshnessOrCardinalityAssertionsChanged", "gherkinChanged",
        "productionChanged", "pomChanged", "schemaOrConfigurationChanged",
        "statusChanged", "reqRepo015Changed", "otherHarnessChanged",
    )
    require(isinstance(scope, dict)
            and all(scope.get(key) is False for key in false_keys), findings,
            "acceptance-receipt.json", "SCOPE")
    residual = receipt.get("residualRisks")
    require(isinstance(residual, list) and len(residual) == 2
            and residual[0].get("requirementId") == "REQ-REPO-014"
            and residual[0].get("classification")
            == "LATENT_START_BEFORE_REAL_SUBSCRIPTION_PUBLICATION_RISK"
            and residual[1].get("requirementId") == "REQ-REPO-012"
            and residual[1].get("classification")
            == "LATENT_CANDIDATE_PUBLICATION_ORDERING_RISK"
            and all(item.get("changedByThisSlice") is False for item in residual),
            findings, "acceptance-receipt.json", "RESIDUAL_RISKS")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("implementationTraceId")
            == "UNAVAILABLE_STORY_DRIVEN_NO_RAW_EVENT_STREAM"
            and provenance.get("rawEventStreamLocation")
            == "UNAVAILABLE_STORY_DRIVEN_NO_RAW_EVENT_STREAM"
            and provenance.get("baseCommit") == BASE_COMMIT
            and provenance.get("baseTree") == BASE_TREE, findings,
            "acceptance-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "acceptance-receipt.json", "DATASET_BOUNDARY")

    proof = load_json(BASE / "source-diff-proof.json", findings)
    require(sha256((BASE / "source-diff-proof.json").read_bytes())
            == SOURCE_DIFF_PROOF_SHA256, findings,
            "source-diff-proof.json", "SHA256")
    require(proof.get("result") == "PASS"
            and proof.get("classification") == CLASSIFICATION
            and proof.get("changedTrackedImplementationPaths") == [HARNESS_PATH]
            and proof.get("preEditSha256") == PRE_HARNESS_SHA256
            and proof.get("postEditSha256") == POST_HARNESS_SHA256, findings,
            "source-diff-proof.json", "DIFF_PROOF")
    forbidden = proof.get("forbiddenChanges")
    require(isinstance(forbidden, dict)
            and all(value is False for value in forbidden.values()), findings,
            "source-diff-proof.json", "FORBIDDEN_CHANGES")


def validate_green_and_sanitization(findings: list[dict[str, str]]) -> None:
    focused_data = (BASE / "01-focused-req-repo-014-green.sanitized.log").read_bytes()
    compile_data = (BASE / "02-acceptance-reactor-test-compile.sanitized.log").read_bytes()
    require(sha256(focused_data) == FOCUSED_SANITIZED_SHA256, findings,
            "01-focused-req-repo-014-green.sanitized.log", "SHA256")
    require(sha256(compile_data) == COMPILE_SANITIZED_SHA256, findings,
            "02-acceptance-reactor-test-compile.sanitized.log", "SHA256")
    focused = focused_data.decode("utf-8")
    compile_log = compile_data.decode("utf-8")
    require("1 scenarios (1 passed)" in focused
            and "65 steps (65 passed)" in focused
            and "BUILD SUCCESS" in focused
            and "BUILD FAILURE" not in focused, findings,
            "01-focused-req-repo-014-green.sanitized.log", "FOCUSED_GREEN")
    require("Reactor Summary for Magrathea Git" in compile_log
            and "Magrathea Git :: acceptance-tests" in compile_log
            and "BUILD SUCCESS" in compile_log
            and "BUILD FAILURE" not in compile_log, findings,
            "02-acceptance-reactor-test-compile.sanitized.log", "TEST_COMPILE")

    report = load_json(BASE / "sanitization-report.json", findings)
    require(report.get("result") == "PASS"
            and report.get("rawCapturesRetainedInBundle") is False
            and report.get("rawCopyClaimed") is False, findings,
            "sanitization-report.json", "BOUNDARY")
    transformations = report.get("transformations")
    require(isinstance(transformations, list) and len(transformations) == 3,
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
    validate_historical_red(findings)
    validate_receipts(findings)
    validate_green_and_sanitization(findings)
    validate_sensitive_content_and_scope(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "requirementId": REQUIREMENT,
        "slice": SLICE,
        "classification": CLASSIFICATION,
        "result": result,
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "baseCommit": BASE_COMMIT,
        "baseTree": BASE_TREE,
        "postEditHarnessSha256": POST_HARNESS_SHA256,
        "boundRedRawSha256": BOUND_RED_RAW_SHA256,
        "boundRedSanitizedSha256": BOUND_RED_SANITIZED_SHA256,
        "checks": {
            "payloadIntegrity": result,
            "sourceAndExactDiffBoundary": result,
            "historicalUnknownChronologyPreserved": result,
            "sourceRaceCauseProof": result,
            "redAndGreenEvidence": result,
            "sanitization": result,
            "writeScope": result,
            "datasetBoundary": result,
            "residualRiskDisclosure": result
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
