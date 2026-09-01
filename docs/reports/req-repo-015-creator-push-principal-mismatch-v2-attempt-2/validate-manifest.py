#!/usr/bin/env python3
"""Validate the REQ-REPO-015 technical V2 attempt-2 evidence bundle."""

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
REQUIREMENT = "REQ-REPO-015"
ATTEMPT = "V2_ATTEMPT_2"
BASE_COMMIT = "b2537f81bb025dc036dc5591a3417d4568e3993a"
BASE_TREE = "849d27c6ddf2410d156d6df444ef2d19d6cff4a1"
ATTEMPT1_MANIFEST = (
    "docs/reports/req-repo-015-creator-push-principal-mismatch/manifest.json"
)
CORRECTION_MANIFEST = (
    "docs/reports/req-repo-014-candidate-publication-ordering-correction/manifest.json"
)
ATTEMPT1_MANIFEST_SHA256 = (
    "3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240"
)
CORRECTION_MANIFEST_SHA256 = (
    "1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba"
)
BASELINE_PATH = (
    "docs/baseline-repository-reconciliation-creator-push-principal-mismatch-receipt.md"
)
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
BLOCK_SHA256 = "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
CANONICAL_RAW_SHA256 = "f6300f5836e2e5f115f97ca17740030e29bac7d32ec4a02353503f917dacbdff"
CANONICAL_SANITIZED_SHA256 = (
    "24df7b03b6d5dfab4018230f86cbec44d1407e16f46b5c4e32658f1eedd9652a"
)
FULL_RAW_SHA256 = "858ea34eaa0eb59ea83ae2a857bd21b0234683bdf2896180a8bb4f4e97fb88ae"
FULL_SANITIZED_SHA256 = (
    "ca20120d527cde38e0cb9cc3a46841724b5d5ed05ab3b6299d60870cb659197d"
)
INVENTORY_RAW_SHA256 = "af48105c080245be9d44f3e55e822a29c4b99c49eef5856e4832e202bcd332f2"
REPORT_PREFIX = (
    "docs/reports/req-repo-015-creator-push-principal-mismatch-v2-attempt-2/"
)
AUTHORITATIVE_V2 = (
    PROJECT_ROOT / "docs/reports/req-repo-015-creator-push-principal-mismatch-v2"
)
REQ014_HARNESS = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/"
    "ReservationOwnerMismatchReconciliationHarness.java"
)
REQ012_HARNESS = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/"
    "CurrentGrantRevocationReconciliationHarness.java"
)
EXPECTED_PAYLOADS = sorted([
    "01-canonical-nine-runner.sanitized.log",
    "02-full-reactor.sanitized.log",
    "03-official-gherkin-inventory.raw.json",
    "04-correction-bundle-validator.json",
    "05-exact-manifest-diff-source-checks.json",
    "06-inventory-helper-failure-analysis.json",
    "README.md",
    "chronology.json",
    "sanitization-report.json",
    "story-driven-handoff.md",
    "technical-runtime-receipt.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation.json"]
PRIVATE_PATH = re.compile(rb"/(?:(?:home|root|tmp)/|var/tmp/)")
JDBC_URL = re.compile(rb"jdbc:[^\s]+", re.IGNORECASE)
PHC_VALUE = re.compile(
    rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.IGNORECASE
)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.IGNORECASE
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+",
    re.IGNORECASE,
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")
SCENARIO_SUMMARY = re.compile(r"(?m)^(\d+) scenarios? \((\d+) passed\)$")
STEP_SUMMARY = re.compile(r"(?m)^(\d+) steps? \((\d+) passed\)$")
SPEC_SUMMARY = re.compile(
    r"(?m)^\[INFO\] Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0, "
    r"Time elapsed: [^\n]+ -- in spec\."
)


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


def validate_manifest(findings: list[dict[str, str]]) -> dict[str, Any]:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == REQUIREMENT, findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("technicalAttempt") == ATTEMPT, findings,
            "manifest.json", "ATTEMPT")
    require(manifest.get("result") == "PASS_EVIDENCE_INTEGRITY", findings,
            "manifest.json", "RESULT")
    require(manifest.get("verificationStatus") == "REVIEW_REQUIRED", findings,
            "manifest.json", "VERIFICATION_STATUS")
    require(manifest.get("baseCommit") == BASE_COMMIT
            and manifest.get("baseTree") == BASE_TREE, findings,
            "manifest.json", "BASE_BOUNDARY")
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
    mandatory = set(EXPECTED_PAYLOADS) | {"manifest.json"}
    allowed = mandatory | {"manifest-validation.json"}
    require(mandatory <= actual <= allowed, findings,
            "manifest.json", "BUNDLE_FILE_SET",
            ",".join(sorted(actual ^ mandatory)))
    return manifest


def validate_fresh_logs(findings: list[dict[str, str]]) -> None:
    canonical_data = (BASE / "01-canonical-nine-runner.sanitized.log").read_bytes()
    full_data = (BASE / "02-full-reactor.sanitized.log").read_bytes()
    require(sha256(canonical_data) == CANONICAL_SANITIZED_SHA256, findings,
            "01-canonical-nine-runner.sanitized.log", "SHA256")
    require(sha256(full_data) == FULL_SANITIZED_SHA256, findings,
            "02-full-reactor.sanitized.log", "SHA256")
    canonical = canonical_data.decode("utf-8")
    full = full_data.decode("utf-8")
    canonical_scenarios = [tuple(map(int, value))
                           for value in SCENARIO_SUMMARY.findall(canonical)]
    canonical_steps = [tuple(map(int, value))
                       for value in STEP_SUMMARY.findall(canonical)]
    require(len(canonical_scenarios) == 9
            and sum(item[0] for item in canonical_scenarios) == 9
            and sum(item[1] for item in canonical_scenarios) == 9, findings,
            "01-canonical-nine-runner.sanitized.log", "SCENARIOS")
    require(len(canonical_steps) == 9
            and sum(item[0] for item in canonical_steps) == 423
            and sum(item[1] for item in canonical_steps) == 423, findings,
            "01-canonical-nine-runner.sanitized.log", "STEPS")
    require(canonical.count("1 scenarios (1 passed)\n65 steps (65 passed)") == 2,
            findings, "01-canonical-nine-runner.sanitized.log",
            "REQ014_REQ015_65_EXECUTIONS")
    require("Tests run: 1278, Failures: 0, Errors: 0, Skipped: 1269"
            in canonical and "BUILD SUCCESS" in canonical
            and "BUILD FAILURE" not in canonical, findings,
            "01-canonical-nine-runner.sanitized.log", "MAVEN_TOTALS")

    full_scenarios = [tuple(map(int, value))
                      for value in SCENARIO_SUMMARY.findall(full)]
    full_steps = [tuple(map(int, value))
                  for value in STEP_SUMMARY.findall(full)]
    spec_examples = [int(value) for value in SPEC_SUMMARY.findall(full)]
    require(len(full_scenarios) == 118
            and sum(item[0] for item in full_scenarios) == 178
            and sum(item[1] for item in full_scenarios) == 178, findings,
            "02-full-reactor.sanitized.log", "SCENARIOS")
    require(len(full_steps) == 118
            and sum(item[0] for item in full_steps) == 2555
            and sum(item[1] for item in full_steps) == 2555, findings,
            "02-full-reactor.sanitized.log", "STEPS")
    require(len(spec_examples) == 41 and sum(spec_examples) == 179, findings,
            "02-full-reactor.sanitized.log", "JAVASPEC_EXAMPLES")
    require("Tests run: 16761, Failures: 0, Errors: 0, Skipped: 16583"
            in full and "BUILD SUCCESS" in full and "BUILD FAILURE" not in full,
            findings, "02-full-reactor.sanitized.log", "MAVEN_TOTALS")


def validate_inventory_stop(findings: list[dict[str, str]]) -> None:
    inventory_path = BASE / "03-official-gherkin-inventory.raw.json"
    inventory = load_json(inventory_path, findings)
    require(sha256(inventory_path.read_bytes()) == INVENTORY_RAW_SHA256, findings,
            inventory_path.name, "SHA256")
    require(inventory.get("result") == "FAIL"
            and inventory.get("features") == 21
            and inventory.get("sourceSteps") == 2123
            and inventory.get("concreteCases") == 224
            and inventory.get("parseErrors") == 0
            and inventory.get("uniqueRequirements") == 131
            and inventory.get("inventoryViolations") == 23, findings,
            inventory_path.name, "PRESERVED_ONE_SHOT_RESULT")
    parser = inventory.get("parser")
    messages = inventory.get("messages")
    require(isinstance(parser, dict)
            and parser.get("artifact") == "io.cucumber:gherkin:36.1.0"
            and parser.get("sha256")
            == "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2",
            findings, inventory_path.name, "PARSER_PROVENANCE")
    require(isinstance(messages, dict)
            and messages.get("artifact") == "io.cucumber:messages:30.1.0"
            and messages.get("sha256")
            == "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733",
            findings, inventory_path.name, "MESSAGES_PROVENANCE")
    analysis = load_json(BASE / "06-inventory-helper-failure-analysis.json",
                         findings)
    require(analysis.get("classification")
            == "INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_GHERKIN_PARSE_FAILURE"
            and analysis.get("result") == "ESTABLISHED"
            and analysis.get("officialParserInvocationCount") == 1
            and analysis.get("officialParserRetryCount") == 0
            and analysis.get("officialParserParseErrors") == 0
            and analysis.get("omittedUniqueRequirementCount") == 19
            and analysis.get("omittedFunctionalCount") == 19
            and analysis.get("omittedNonFunctionalCount") == 16
            and analysis.get("gateDisposition")
            == "REVIEW_REQUIRED_NO_PARSER_RETRY_NO_AUTHORITATIVE_INVENTORY_PASS",
            findings, "06-inventory-helper-failure-analysis.json",
            "CLASSIFIER_FAILURE")
    corrected = analysis.get("arithmeticallyCorrectedTotals")
    require(isinstance(corrected, dict)
            and corrected.get("uniqueRequirements") == 150
            and corrected.get("functionalTaggedRequirements") == 137
            and corrected.get("nonFunctionalTaggedRequirements") == 128,
            findings, "06-inventory-helper-failure-analysis.json",
            "ARITHMETIC_ANALYSIS_ONLY")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "technical-runtime-receipt.json", findings)
    require(receipt.get("result") == "REVIEW_REQUIRED"
            and receipt.get("technicalAttempt") == ATTEMPT
            and receipt.get("declaredStatus") == "not-implemented", findings,
            "technical-runtime-receipt.json", "RESULT")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("implementationTraceId")
            == "UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE"
            and provenance.get("rawEventStreamLocation")
            == "UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE"
            and provenance.get("baseCommit") == BASE_COMMIT
            and provenance.get("baseTree") == BASE_TREE
            and provenance.get("finalCommit") == BASE_COMMIT
            and provenance.get("finalTree") == BASE_TREE, findings,
            "technical-runtime-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "technical-runtime-receipt.json", "DATASET_BOUNDARY")
    fresh = receipt.get("freshVerification")
    require(isinstance(fresh, list) and len(fresh) == 5, findings,
            "technical-runtime-receipt.json", "FRESH_VERIFICATION")
    if isinstance(fresh, list) and len(fresh) == 5:
        require(fresh[0].get("result") == "PASS"
                and fresh[0].get("executionCount") == 1
                and fresh[0].get("retryCount") == 0
                and fresh[0].get("rawSha256") == CANONICAL_RAW_SHA256,
                findings, "technical-runtime-receipt.json", "CANONICAL")
        require(fresh[1].get("result") == "PASS"
                and fresh[1].get("executionCount") == 1
                and fresh[1].get("retryCount") == 0
                and fresh[1].get("rawSha256") == FULL_RAW_SHA256,
                findings, "technical-runtime-receipt.json", "FULL")
        require(fresh[2].get("result")
                == "INVENTORY_HELPER_CLASSIFIER_FAILURE"
                and fresh[2].get("executionCount") == 1
                and fresh[2].get("retryCount") == 0
                and fresh[2].get("rawSha256") == INVENTORY_RAW_SHA256,
                findings, "technical-runtime-receipt.json", "INVENTORY")
    totals = receipt.get("exactRuntimeTotals")
    expected_totals = {
        "freshIndexedLookupSubscriptions": 3,
        "exactIntentLoads": 2,
        "freshCurrentAuthorizationQueries": 4,
        "realCompatibleUuidOnlyJgitVerifications": 2,
        "realSqliteCompletionSubscriptions": 2,
        "sqliteCompletionRollbacks": 1,
        "sqliteCompletionCommits": 1,
        "acceptanceOnlyPushPrincipalCorruptions": 1,
        "acceptanceOnlyGuardedPushPrincipalRepairs": 1,
        "productionDirectGrantWrites": 0,
        "committedAndEmittedReadyResults": 1,
        "outerRecurringSubscriptions": 1,
        "maximumReconciliationsInFlight": 1,
    }
    require(isinstance(totals, dict)
            and all(totals.get(key) == value
                    for key, value in expected_totals.items())
            and totals.get("currentAuthorizationSequence")
            == ["ALLOW", "ALLOW", "ALLOW", "ALLOW"]
            and totals.get("scheduledOutcomes")
            == ["FAILED_SAFELY", "READY", "EMPTY"], findings,
            "technical-runtime-receipt.json", "EXACT_RUNTIME_TOTALS")
    single = receipt.get("singleRunEvidence")
    require(isinstance(single, dict)
            and single.get("canonicalSuiteInvocations") == 1
            and single.get("fullReactorInvocations") == 1
            and single.get("officialInventoryInvocations") == 1
            and single.get("semanticRetries") == 0, findings,
            "technical-runtime-receipt.json", "SINGLE_RUN_EVIDENCE")
    coverage = receipt.get("coverage")
    commit = receipt.get("commitStatus")
    require(isinstance(coverage, dict)
            and coverage.get("status") == "PENDING_NOT_RUN"
            and isinstance(commit, dict)
            and commit.get("result") == "NOT_COMMITTED", findings,
            "technical-runtime-receipt.json", "STOP_BOUNDARY")
    risks = receipt.get("residualRisksAndExclusions")
    risk_text = "\n".join(risks) if isinstance(risks, list) else ""
    require("REQ-REPO-014" in risk_text
            and "REQ-REPO-012" in risk_text
            and "causal-independence" in risk_text
            and "stress" in risk_text
            and "flake-exclusion" in risk_text, findings,
            "technical-runtime-receipt.json", "RESIDUAL_RISKS")

    chronology = load_json(BASE / "chronology.json", findings)
    require(chronology.get("result") == "REVIEW_REQUIRED"
            and chronology.get("historicalAttempt1Causality")
            == "UNKNOWN_UNCHANGED"
            and chronology.get("retroactiveRewritePerformed") is False
            and chronology.get("semanticRetryPerformed") is False
            and isinstance(chronology.get("events"), list)
            and len(chronology.get("events")) == 10, findings,
            "chronology.json", "CHRONOLOGY")

    correction = load_json(BASE / "04-correction-bundle-validator.json",
                           findings)
    require(correction.get("result") == "PASS"
            and correction.get("manifestSha256")
            == CORRECTION_MANIFEST_SHA256
            and correction.get("findingCount") == 0
            and correction.get("findings") == [], findings,
            "04-correction-bundle-validator.json", "CORRECTION_VALIDATOR")
    checks = load_json(BASE / "05-exact-manifest-diff-source-checks.json",
                       findings)
    require(checks.get("result") == "PASS", findings,
            "05-exact-manifest-diff-source-checks.json", "EXACT_CHECKS")
    immutable = checks.get("immutableBundles")
    authority = checks.get("authorityHashes")
    diff = checks.get("diffChecks")
    require(isinstance(immutable, dict)
            and immutable.get("attempt1", {}).get("manifestSha256")
            == ATTEMPT1_MANIFEST_SHA256
            and immutable.get("reqRepo014Correction", {}).get("manifestSha256")
            == CORRECTION_MANIFEST_SHA256, findings,
            "05-exact-manifest-diff-source-checks.json", "IMMUTABLE_BUNDLES")
    require(isinstance(authority, dict)
            and authority.get("baseline", {}).get("sha256") == BASELINE_SHA256
            and authority.get("feature", {}).get("sha256") == FEATURE_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("sha256")
            == BLOCK_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("sourceSteps")
            == 64, findings,
            "05-exact-manifest-diff-source-checks.json", "AUTHORITY_HASHES")
    require(isinstance(diff, dict)
            and diff.get("technicalBaseToPreReportChangedPathCount") == 0
            and diff.get("taskProductionPomSchemaConfigurationGherkinChanges")
            == 0, findings,
            "05-exact-manifest-diff-source-checks.json", "ZERO_CHANGE_SCOPE")


def validate_source_and_git_scope(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", "HEAD") == BASE_COMMIT, findings,
            "git", "HEAD")
    require(git_text("rev-parse", "HEAD^{tree}") == BASE_TREE, findings,
            "git", "TREE")
    require(sha256((PROJECT_ROOT / ATTEMPT1_MANIFEST).read_bytes())
            == ATTEMPT1_MANIFEST_SHA256, findings,
            ATTEMPT1_MANIFEST, "IMMUTABLE_MANIFEST")
    require(sha256((PROJECT_ROOT / CORRECTION_MANIFEST).read_bytes())
            == CORRECTION_MANIFEST_SHA256, findings,
            CORRECTION_MANIFEST, "IMMUTABLE_MANIFEST")
    require(sha256((PROJECT_ROOT / BASELINE_PATH).read_bytes())
            == BASELINE_SHA256, findings, BASELINE_PATH, "SHA256")
    feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    marker = (
        b"  @REQ-REPO-015 @functional-requirement "
        b"@non-functional-requirement @not-implemented\n"
    )
    require(sha256(feature) == FEATURE_SHA256 and feature.count(marker) == 1,
            findings, FEATURE_PATH, "FEATURE")
    if feature.count(marker) == 1:
        block = feature[feature.index(marker):]
        source_steps = sum(block.count(prefix) for prefix in (
            b"\n    Given ", b"\n    When ", b"\n    Then ",
            b"\n    And ", b"\n    But "))
        require(sha256(block) == BLOCK_SHA256 and source_steps == 64,
                findings, FEATURE_PATH, "REQ015_BLOCK")

    req014 = (PROJECT_ROOT / REQ014_HARNESS).read_bytes()
    corrected = b"""                        .doOnNext(candidate -> {\n                            cycle.candidateThread = Thread.currentThread().getName();\n                            cycle.candidateKeys.add(captureCandidate(candidate));\n                            pendingCompletionCycles.add(number);\n                            cycle.add(Event.CANDIDATE_EMITTED);\n                            cycle.candidates.incrementAndGet();\n                        });"""
    started = b"cycle.started.countDown();\n                Mono<Object> source;"
    subscribed = (
        b".doOnSubscribe(ignored -> realDiscoverySubscriptions.incrementAndGet())"
    )
    require(req014.count(corrected) == 1
            and req014.count(started) == 1
            and req014.index(started) < req014.index(subscribed), findings,
            REQ014_HARNESS, "CORRECTED_PUBLICATION_WITH_LATENT_START_RISK")
    req012 = (PROJECT_ROOT / REQ012_HARNESS).read_bytes()
    latent = b"""                        .doOnNext(candidate -> {\n                            cycle.candidates.incrementAndGet();\n                            cycle.candidateThread = Thread.currentThread().getName();\n                            cycle.candidateKeys.add(captureCandidate(candidate));\n                            pendingCompletionCycles.add(number);\n                            cycle.add(Event.CANDIDATE_EMITTED);\n                        });"""
    require(req012.count(latent) == 1, findings, REQ012_HARNESS,
            "LATENT_CANDIDATE_PUBLICATION_RISK")

    require(git_text("diff", "--name-only", "HEAD") == "", findings,
            "git", "TRACKED_WORKTREE_SCOPE")
    require(git_text("diff", "--cached", "--name-only") == "", findings,
            "git", "INDEX_SCOPE")
    diff_check = subprocess.run(
        ["git", "diff", "--check"], cwd=PROJECT_ROOT,
        text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT
    )
    require(diff_check.returncode == 0, findings, "git", "DIFF_CHECK",
            diff_check.stdout.strip())
    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
        cwd=PROJECT_ROOT,
    ).decode("utf-8", errors="replace")
    observed = {item[3:] for item in status.split("\0") if item}
    require(observed and all(path.startswith(REPORT_PREFIX) for path in observed),
            findings, "git", "WRITE_SCOPE",
            ",".join(sorted(path for path in observed
                            if not path.startswith(REPORT_PREFIX))))
    require(not AUTHORITATIVE_V2.exists(), findings, "git",
            "NO_AUTHORITATIVE_V2_BUNDLE_ON_REVIEW_REQUIRED")


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json(BASE / "sanitization-report.json", findings)
    require(report.get("result") == "PASS_SANITIZATION"
            and report.get("rawCapturesRetainedInBundle") is False
            and report.get("rawCopyClaimed") is False, findings,
            "sanitization-report.json", "BOUNDARY")
    transformations = report.get("transformations")
    require(isinstance(transformations, list) and len(transformations) == 2,
            findings, "sanitization-report.json", "TRANSFORMATIONS")
    expected_raw = [CANONICAL_RAW_SHA256, FULL_RAW_SHA256]
    expected_sanitized = [CANONICAL_SANITIZED_SHA256, FULL_SANITIZED_SHA256]
    if isinstance(transformations, list) and len(transformations) == 2:
        for index, transformation in enumerate(transformations):
            output = transformation.get("sanitizedOutput")
            if not isinstance(output, str):
                add(findings, "sanitization-report.json", "OUTPUT")
                continue
            data = (BASE / output).read_bytes()
            require(transformation.get("rawSha256") == expected_raw[index]
                    and transformation.get("sanitizedSha256")
                    == expected_sanitized[index]
                    and transformation.get("sanitizedSha256") == sha256(data)
                    and transformation.get("sanitizedBytes") == len(data)
                    and transformation.get("sanitizedLfLines") == lf_lines(data)
                    and all(value == 0 for value in
                            transformation.get("postSanitizationFindings", {}).values()),
                    findings, "sanitization-report.json", "TRANSFORMATION",
                    output)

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
        require(b"\0" not in data, findings, relative, "NUL")
        try:
            text = data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, relative, "UTF8")
            continue
        require(not any(line.endswith((" ", "\t"))
                        for line in text.splitlines()),
                findings, relative, "TRAILING_WHITESPACE")


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest = validate_manifest(findings)
    validate_fresh_logs(findings)
    validate_inventory_stop(findings)
    validate_receipts(findings)
    validate_source_and_git_scope(findings)
    validate_sanitization(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "requirementId": REQUIREMENT,
        "technicalAttempt": ATTEMPT,
        "result": result,
        "verificationStatus": "REVIEW_REQUIRED",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "baseCommit": BASE_COMMIT,
        "baseTree": BASE_TREE,
        "checks": {
            "payloadIntegrity": result,
            "freshCanonicalSingleRun": result,
            "freshFullSingleRun": result,
            "officialInventoryFailurePreservation": result,
            "immutableHistoricalBundles": result,
            "sourceAndDiffBoundary": result,
            "sanitization": result,
            "writeScope": result,
            "datasetBoundary": result,
            "reviewRequiredDisposition": result,
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
