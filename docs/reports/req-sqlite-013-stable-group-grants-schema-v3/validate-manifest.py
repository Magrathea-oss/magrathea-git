#!/usr/bin/env python3
"""Deterministically validate the REQ-SQLITE-013 schema V3 correction bundle."""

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
BASE_COMMIT = "024ce95546b89844616b28aba057f6d676dff7f7"
BASE_TREE = "c606db41acca2abd3e2464cff09cc39a8ce6b9dc"
BASELINE_SHA = "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b"
FEATURE_SHA = "328546f7dc1349b0c1b30b2b694585fd55e928614ce945e9435649c78a0b2dec"
V1_MANIFEST_SHA = "9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2"
V2_MANIFEST_SHA = "a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3"
COVERAGE_V2_MANIFEST_SHA = "7a3647df7595e059bad1f68d32c58dc96cb916fddd9b9751342d794a87d97195"
EXPECTED_PAYLOADS = sorted([
    "README.md",
    "behavioral-oracle-proof.json",
    "exact-ddl-admission-proof.json",
    "focused-green-run-1.log",
    "focused-green-run-2.log",
    "refinement-red-receipt.json",
    "refinement-red.log",
    "sanitization-report.json",
    "source-hashes.json",
    "validate-manifest.py",
    "verification-receipt.json",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
CHANGED_EXISTING = {
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationHarness.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationSteps.java",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java",
}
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


def line_count(data: bytes) -> int:
    return data.count(b"\n")


def add(findings: list[dict[str, str]], path: str, rule: str,
        detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def require(condition: bool, path: str, rule: str,
            findings: list[dict[str, str]], detail: str = "") -> None:
    if not condition:
        add(findings, path, rule, detail)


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
    require(manifest.get("schemaVersion") == 1,
            "manifest.json", "SCHEMA_VERSION", findings)
    require(manifest.get("requirementId") == "REQ-SQLITE-013",
            "manifest.json", "REQUIREMENT", findings)
    require(manifest.get("findingId") == "RQR-REQ-SQLITE-013-SCHEMA-002",
            "manifest.json", "FINDING", findings)
    require(manifest.get("result") == "PASS_CANDIDATE_NO_PROMOTION",
            "manifest.json", "RESULT", findings)
    source = manifest.get("sourceBoundary", {})
    require(isinstance(source, dict)
            and source.get("baseCommit") == BASE_COMMIT
            and source.get("baseTree") == BASE_TREE
            and source.get("baselineSha256") == BASELINE_SHA
            and source.get("featureSha256") == FEATURE_SHA
            and source.get("declaredStatus") == "not-implemented",
            "manifest.json", "SOURCE_BOUNDARY", findings)
    historical = manifest.get("historicalEvidence", {})
    require(isinstance(historical, dict)
            and historical.get("technicalV1ManifestSha256") == V1_MANIFEST_SHA
            and historical.get("schemaV2ManifestSha256") == V2_MANIFEST_SHA
            and historical.get("coverageV2ManifestSha256")
            == COVERAGE_V2_MANIFEST_SHA
            and historical.get("secondIndependentReviewVerdict")
            == "FAIL_BLOCKING_PRE_PROMOTION"
            and historical.get("historicalBundlesRewritten") is False,
            "manifest.json", "HISTORICAL_EVIDENCE", findings)
    entries = manifest.get("entries", [])
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_PAYLOADS,
            "manifest.json", "EXACT_PAYLOADS", findings, repr(paths))
    require(manifest.get("excludedFromSelfHash") == EXPECTED_EXCLUSIONS,
            "manifest.json", "EXCLUSIONS", findings)
    require(manifest.get("datasetRecordingRequested") is False
            and manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            "manifest.json", "DATASET_BOUNDARY", findings)
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "manifest.json", "ENTRY")
            continue
        name = entry["path"]
        pure = PurePosixPath(name)
        if pure.is_absolute() or ".." in pure.parts or len(pure.parts) != 1:
            add(findings, name, "SAFE_RELATIVE_PATH")
            continue
        path = BASE / name
        if not path.is_file() or path.is_symlink():
            add(findings, name, "REGULAR_FILE")
            continue
        data = path.read_bytes()
        require(entry.get("sha256") == sha256(data), name, "SHA256", findings)
        require(entry.get("bytes") == len(data), name, "BYTES", findings)
        require(entry.get("lines") == line_count(data), name, "LINES", findings)
        if name != "validate-manifest.py":
            scan_text(name, data, findings)
    actual = sorted(path.name for path in BASE.iterdir() if path.is_file())
    allowed = sorted(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    require(actual == allowed, ".", "EXACT_DIRECTORY_INVENTORY", findings,
            repr(actual))


def validate_historical_and_source_boundary(
        findings: list[dict[str, str]]) -> None:
    fixed = {
        "docs/baseline-stable-group-permission-grant-migration-receipt.md": BASELINE_SHA,
        "src/test/resources/features/sqlite-operational-boundaries.feature": FEATURE_SHA,
        "docs/reports/req-sqlite-013-stable-group-grants/manifest.json": V1_MANIFEST_SHA,
        "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest.json": V2_MANIFEST_SHA,
        "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest.json": COVERAGE_V2_MANIFEST_SHA,
    }
    for relative, expected in fixed.items():
        path = PROJECT_ROOT / relative
        require(path.is_file() and sha256(path.read_bytes()) == expected,
                relative, "IMMUTABLE_SOURCE_HASH", findings)
    feature = PROJECT_ROOT / "src/test/resources/features/sqlite-operational-boundaries.feature"
    feature_text = feature.read_text(encoding="utf-8") if feature.is_file() else ""
    require("@REQ-SQLITE-013 @functional-requirement "
            "@non-functional-requirement @not-implemented" in feature_text,
            str(feature.relative_to(PROJECT_ROOT)), "DECLARED_STATUS", findings)
    require("the grant table carries exactly one permission constraint" in feature_text
            and "CHECK(length(permission) = 15)" in feature_text,
            str(feature.relative_to(PROJECT_ROOT)), "REFINED_REQUIREMENT", findings)
    historical = subprocess.run(
        ["git", "diff", "--quiet", BASE_COMMIT, "--",
         "docs/reports/req-sqlite-013-stable-group-grants",
         "docs/reports/req-sqlite-013-stable-group-grants-schema-v2",
         "docs/reports/req-sqlite-013-stable-group-grants-coverage",
         "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2"],
        cwd=PROJECT_ROOT,
        check=False,
    )
    require(historical.returncode == 0,
            ".", "HISTORICAL_BUNDLE_REWRITE", findings)
    status = subprocess.run(
        ["git", "status", "--porcelain=v1", "-z"],
        cwd=PROJECT_ROOT,
        capture_output=True,
        check=False,
    )
    require(status.returncode == 0, ".", "GIT_STATUS", findings)
    for item in status.stdout.decode("utf-8", errors="replace").split("\0"):
        if not item:
            continue
        relative = item[3:]
        allowed = relative in CHANGED_EXISTING or relative.startswith(
            "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/")
        require(allowed, relative, "UNEXPECTED_WORKTREE_PATH", findings)


def validate_red(findings: list[dict[str, str]]) -> None:
    log = (BASE / "refinement-red.log").read_text(encoding="utf-8")
    message = (
        "MEANINGFUL_PRODUCTION_EXACT_PERMISSION_CONSTRAINT_RED: production "
        "schema helper admitted an integrity-valid empty stable table whose "
        "additional permission constraint rejects a valid REPOSITORY_CREATE "
        "grant: extra stable permission CHECK"
    )
    required = [
        "1 scenarios (1 failed)",
        "61 steps (50 passed, 10 skipped, 1 failed)",
        message,
    ]
    require(all(value in log for value in required),
            "refinement-red.log", "RED_SUMMARY", findings)
    require("UndefinedStepException" not in log,
            "refinement-red.log", "UNDEFINED_STEP", findings)
    receipt = load_json("refinement-red-receipt.json", findings)
    binding = receipt.get("bindingChronology", {})
    execution = receipt.get("redExecution", {})
    evidence = receipt.get("evidence", {})
    boundary = receipt.get("acceptanceEditBoundary", {})
    require(receipt.get("classification")
            == "MEANINGFUL_PRODUCTION_EXACT_PERMISSION_CONSTRAINT_RED"
            and receipt.get("result") == "EXPECTED_RED_CONFIRMED"
            and receipt.get("productionEditBoundary") == "BEFORE_PRODUCTION_EDITS",
            "refinement-red-receipt.json", "CLASSIFICATION", findings)
    require(isinstance(binding, dict)
            and binding.get("refinedFeatureBeforeAcceptanceGlue", {}).get(
                "undefinedSteps") == 1
            and binding.get("refinedFeatureBeforeAcceptanceGlue", {}).get(
                "concreteSteps") == 61
            and binding.get("fullyBoundBeforeProductionEdit", {}).get(
                "undefinedSteps") == 0
            and binding.get("fullyBoundBeforeProductionEdit", {}).get(
                "steps") == 61,
            "refinement-red-receipt.json", "BINDING_CHRONOLOGY", findings)
    require(isinstance(execution, dict)
            and execution.get("concreteSteps") == 61
            and execution.get("undefinedSteps") == 0
            and execution.get("passedStepsBeforeFailure") == 50
            and execution.get("failureMessage") == message
            and execution.get("unexpectedlyAdmittedFixtures")
            == ["extra stable permission CHECK"]
            and execution.get("setupOrOracleFailure") is False
            and execution.get("unexpectedGreen") is False,
            "refinement-red-receipt.json", "RED_EXECUTION", findings)
    fixture_behavior = (boundary.get("fixtureBehaviorBeforeProductionAttempt", {})
                        if isinstance(boundary, dict) else {})
    require(isinstance(boundary, dict)
            and boundary.get("productionFilesChangedBeforeRed") == 0
            and boundary.get("addedRestrictivePermissionFixtures") == 1
            and boundary.get("totalIndependentRejectionFixtures") == 29
            and fixture_behavior.get("repositoryRead") == "ADMITTED"
            and fixture_behavior.get("repositoryCreate") == "REJECTED"
            and fixture_behavior.get("oracleDerivedFromProductionSqlText") is False
            and fixture_behavior.get("isolatedWorkRolledBack") is True,
            "refinement-red-receipt.json", "RED_BOUNDARY", findings)
    require(isinstance(evidence, dict)
            and evidence.get("sanitizedLogSha256")
            == sha256((BASE / "refinement-red.log").read_bytes()),
            "refinement-red-receipt.json", "LOG_BINDING", findings)


def validate_green(findings: list[dict[str, str]]) -> None:
    for name in ["focused-green-run-1.log", "focused-green-run-2.log"]:
        log = (BASE / name).read_text(encoding="utf-8")
        require("1 scenarios (1 passed)" in log
                and "61 steps (61 passed)" in log
                and "UndefinedStepException" not in log,
                name, "GREEN_SUMMARY", findings)
    receipt = load_json("verification-receipt.json", findings)
    require(receipt.get("result") == "PASS"
            and receipt.get("status") == "implemented-and-validated-not-promoted"
            and receipt.get("promotionPerformed") is False,
            "verification-receipt.json", "RESULT", findings)
    focused = receipt.get("focusedPasses", [])
    require(isinstance(focused, list) and len(focused) == 2,
            "verification-receipt.json", "FOCUSED_COUNT", findings)
    if isinstance(focused, list):
        for sequence, entry in enumerate(focused, start=1):
            if not isinstance(entry, dict):
                add(findings, "verification-receipt.json", "FOCUSED_ENTRY")
                continue
            log_name = entry.get("sanitizedLog")
            valid_log = isinstance(log_name, str) and (BASE / log_name).is_file()
            require(entry.get("sequence") == sequence
                    and entry.get("result") == "PASS"
                    and entry.get("exitCode") == 0
                    and entry.get("scenarios") == 1
                    and entry.get("steps") == 61
                    and valid_log
                    and entry.get("sanitizedLogSha256")
                    == (sha256((BASE / log_name).read_bytes())
                        if valid_log else "UNAVAILABLE"),
                    "verification-receipt.json", "FOCUSED_PASS", findings)
    rejections = receipt.get("rejectionEvidence", {})
    expected_rejections = {
        "independentFixtures": 29,
        "mappingRejections": 4,
        "schemaShapeRejections": 23,
        "sourceIntegrityRejections": 2,
        "addedRestrictivePermissionRejections": 1,
        "typedFailures": 29,
        "safeCategoryMatches": 29,
        "safeMessageMatches": 29,
        "completeRollbacks": 29,
        "retainedPartialStableCopies": 0,
        "retainedNewMigrationObjects": 0,
        "fallbackMappings": 0,
        "retries": 0,
    }
    require(isinstance(rejections, dict) and all(
        rejections.get(key) == value for key, value in expected_rejections.items()),
        "verification-receipt.json", "REJECTION_TOTALS", findings)
    verification = receipt.get("verification", [])
    expected_ids = [
        "baseline-26-project-test-compile",
        "baseline-parent-semantics",
        "fully-bound-dry-run",
        "focused-req-sqlite-013-pass-1",
        "parents-plus-req-sqlite-013",
        "cqrs-sqlite-rest-regressions",
        "browser-regression",
        "final-26-project-test-compile",
        "affected-reactor-verify",
        "full-unfiltered-reactor-verify",
        "focused-req-sqlite-013-pass-2",
    ]
    observed = [entry.get("id") for entry in verification
                if isinstance(entry, dict)] if isinstance(verification, list) else []
    require(observed == expected_ids and all(
        entry.get("result") == "PASS" and entry.get("exitCode") == 0
        for entry in verification if isinstance(entry, dict)),
        "verification-receipt.json", "VERIFICATION_SEQUENCE", findings)
    if isinstance(verification, list) and len(verification) == len(expected_ids):
        require(verification[0].get("reactorProjects") == 26
                and verification[1].get("scenarios") == 8
                and verification[1].get("steps") == 126
                and verification[4].get("scenarios") == 9
                and verification[4].get("steps") == 187
                and verification[5].get("scenarios") == 6
                and verification[5].get("steps") == 72
                and verification[6].get("scenarios") == 1
                and verification[6].get("steps") == 68
                and verification[7].get("reactorProjects") == 26
                and verification[9].get("cucumberScenarios") == 174
                and verification[9].get("cucumberSteps") == 2315,
                "verification-receipt.json", "VERIFICATION_TOTALS", findings)
    coverage = receipt.get("coverage", {})
    require(coverage == {
        "cleanCommandRun": False,
        "coverageRunPerformedForCorrection": False,
        "coverageClaimMadeForCorrection": False,
        "historicalCoverageV2ManifestRetained": True,
        "status": "PENDING_JAVA_COVERAGE_TOOL_RERUN_AFTER_EXACT_PERMISSION_CONSTRAINT_CORRECTION",
    }, "verification-receipt.json", "COVERAGE_BOUNDARY", findings)
    provenance = receipt.get("implementationProvenance", {})
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("datasetRecordingRequested") is False
            and provenance.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            "verification-receipt.json", "PROVENANCE", findings)


def validate_behavioral_oracle(findings: list[dict[str, str]]) -> None:
    proof = load_json("behavioral-oracle-proof.json", findings)
    probe = proof.get("probeFacts", {})
    isolation = proof.get("isolation", {})
    positive = proof.get("positiveStableTableProbe", {})
    restrictive = proof.get("restrictiveFixtureProbe", {})
    require(proof.get("result") == "PASS"
            and proof.get("oracleKind")
            == "INDEPENDENT_SQLITE_BEHAVIORAL_ADMISSION",
            "behavioral-oracle-proof.json", "RESULT", findings)
    require(isinstance(probe, dict)
            and probe.get("allIdentifiersCanonicalLowercaseUuid") is True
            and probe.get("allPrincipalAndGroupIdentifiersDistinct") is True
            and probe.get("permissionsDistinct") is True,
            "behavioral-oracle-proof.json", "DISTINCT_VALID_FACTS", findings)
    require(isinstance(isolation, dict)
            and isolation.get("autoCommitDuringProbe") is False
            and isolation.get("rollbackUnconditional") is True
            and isolation.get("commitCount") == 0
            and isolation.get("prePostGrantSnapshotEqual") is True
            and isolation.get("nonConstraintSqlFailuresTreatedAsOracleFailure")
            is True,
            "behavioral-oracle-proof.json", "ISOLATION", findings)
    require(isinstance(positive, dict)
            and positive.get("repositoryRead") == "ADMITTED"
            and positive.get("repositoryCreate") == "ADMITTED"
            and positive.get("stateAfterRollback") == "EXACTLY_UNCHANGED",
            "behavioral-oracle-proof.json", "POSITIVE_BEHAVIOR", findings)
    require(isinstance(restrictive, dict)
            and restrictive.get("tableInitiallyEmpty") is True
            and restrictive.get("sqliteIntegrityCheck") == "ok"
            and restrictive.get("repositoryRead") == "ADMITTED"
            and restrictive.get("repositoryCreate") == "REJECTED"
            and restrictive.get("reasonDerivedBySqlSubstringInspection") is False,
            "behavioral-oracle-proof.json", "RESTRICTIVE_BEHAVIOR", findings)

    harness = PROJECT_ROOT / (
        "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/"
        "acceptance/SqliteGroupPermissionGrantMigrationHarness.java"
    )
    steps = PROJECT_ROOT / (
        "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/"
        "acceptance/SqliteGroupPermissionGrantMigrationSteps.java"
    )
    harness_text = harness.read_text(encoding="utf-8")
    steps_text = steps.read_text(encoding="utf-8")
    required_harness = [
        "extra stable permission CHECK",
        "CHECK (length(permission) = 15)",
        "behaviorallyProbePermissions",
        "permissionInsertAccepted",
        "REPOSITORY_READ",
        "REPOSITORY_CREATE",
        "connection.rollback()",
        "new PermissionAdmission(true, false)",
        "rejectionFixtures.size() == 29",
    ]
    require(all(value in harness_text for value in required_harness),
            str(harness.relative_to(PROJECT_ROOT)), "BEHAVIORAL_ORACLE_SOURCE",
            findings)
    require("the grant table carries exactly one permission constraint" in steps_text,
            str(steps.relative_to(PROJECT_ROOT)), "STEP_BINDING", findings)


def validate_exact_ddl(findings: list[dict[str, str]]) -> None:
    proof = load_json("exact-ddl-admission-proof.json", findings)
    source = proof.get("sourceEvidence", {})
    normalization = proof.get("normalization", {})
    rejections = proof.get("greenFixtureEvidence", {})
    require(proof.get("result") == "PASS"
            and proof.get("admissionKind")
            == "STATE_SPECIFIC_NORMALIZED_WHOLE_CREATE_TABLE_DEFINITION_ALLOWLIST",
            "exact-ddl-admission-proof.json", "RESULT", findings)
    require(isinstance(source, dict)
            and source.get("permissivePermissionContainsLogicRetained") is False
            and source.get("permissionLiteralCountLogicRetained") is False
            and source.get("generalSqlParserAdded") is False,
            "exact-ddl-admission-proof.json", "SOURCE_RULE", findings)
    require(isinstance(normalization, dict)
            and normalization.get("comparison")
            == "whole normalized definition equality"
            and normalization.get("substringPredicateSearch") is False
            and normalization.get("permissionLiteralCounting") is False
            and normalization.get("extraCheckAccepted") is False
            and normalization.get("extraConstraintAccepted") is False,
            "exact-ddl-admission-proof.json", "NORMALIZATION", findings)
    require(isinstance(rejections, dict)
            and rejections.get("totalIndependentFixtures") == 29
            and rejections.get("typedSafeFailures") == 29
            and rejections.get("completeRollbackProofs") == 29,
            "exact-ddl-admission-proof.json", "FIXTURE_TOTALS", findings)

    production = PROJECT_ROOT / (
        "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/"
        "git/namespace/catalog/infrastructure/"
        "SqliteCurrentGroupPermissionGrantSchema.java"
    )
    text = production.read_text(encoding="utf-8")
    required_source = [
        "private static final String CREATE_LEGACY_TABLE",
        "private static final String CREATE_CURRENT_TABLE",
        "requireExactTableDefinition(connection, TABLE, CREATE_LEGACY_TABLE)",
        "requireExactTableDefinition(connection, TABLE, CREATE_CURRENT_TABLE)",
        "if (!actual.equals(admitted))",
        "PRAGMA table_xinfo",
        "PRAGMA index_xinfo",
        "PRAGMA foreign_key_check",
        "PRAGMA integrity_check",
    ]
    require(all(value in text for value in required_source)
            and "countOccurrences" not in text
            and "normalized.contains(expected)" not in text,
            str(production.relative_to(PROJECT_ROOT)), "PRODUCTION_EXACT_RULE",
            findings)


def validate_source_hashes(findings: list[dict[str, str]]) -> None:
    inventory = load_json("source-hashes.json", findings)
    entries = inventory.get("entries", [])
    require(inventory.get("baseCommit") == BASE_COMMIT
            and inventory.get("baseTree") == BASE_TREE
            and inventory.get("entryCount") == 4
            and inventory.get("changedExistingFileCount") == 3
            and isinstance(entries, list) and len(entries) == 4,
            "source-hashes.json", "INVENTORY", findings)
    if not isinstance(entries, list):
        return
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == sorted(paths) and len(set(paths)) == 4,
            "source-hashes.json", "PATH_ORDER", findings)
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "source-hashes.json", "ENTRY")
            continue
        relative = entry["path"]
        pure = PurePosixPath(relative)
        if pure.is_absolute() or ".." in pure.parts:
            add(findings, "source-hashes.json", "SAFE_PATH", relative)
            continue
        source = PROJECT_ROOT / relative
        require(source.is_file()
                and sha256(source.read_bytes()) == entry.get("postEditSha256"),
                relative, "POST_HASH", findings)
        post_blob = subprocess.run(
            ["git", "hash-object", relative], cwd=PROJECT_ROOT,
            capture_output=True, text=True, check=False)
        require(post_blob.returncode == 0
                and post_blob.stdout.strip() == entry.get("postEditGitBlob"),
                relative, "POST_BLOB", findings)
        base = subprocess.run(
            ["git", "show", f"{BASE_COMMIT}:{relative}"],
            cwd=PROJECT_ROOT, capture_output=True, check=False)
        require(base.returncode == 0
                and sha256(base.stdout) == entry.get("preEditSha256"),
                relative, "PRE_HASH", findings)
        base_blob = subprocess.run(
            ["git", "rev-parse", f"{BASE_COMMIT}:{relative}"],
            cwd=PROJECT_ROOT, capture_output=True, text=True, check=False)
        require(base_blob.returncode == 0
                and base_blob.stdout.strip() == entry.get("baseGitBlob"),
                relative, "BASE_BLOB", findings)
        expected_changed = relative in CHANGED_EXISTING
        require(entry.get("changed") is expected_changed,
                relative, "CHANGED_FLAG", findings)


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json("sanitization-report.json", findings)
    rules = report.get("rules", {})
    require(report.get("result") == "PASS",
            "sanitization-report.json", "RESULT", findings)
    require(isinstance(rules, dict) and len(rules) == 9
            and all(value == 0 for value in rules.values()),
            "sanitization-report.json", "RULE_TOTALS", findings)


def main() -> int:
    findings: list[dict[str, str]] = []
    validate_manifest(findings)
    validate_historical_and_source_boundary(findings)
    validate_red(findings)
    validate_green(findings)
    validate_behavioral_oracle(findings)
    validate_exact_ddl(findings)
    validate_source_hashes(findings)
    validate_sanitization(findings)
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-SQLITE-013",
        "findingId": "RQR-REQ-SQLITE-013-SCHEMA-002",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": len(EXPECTED_PAYLOADS),
        "findings": findings,
    }
    json.dump(result, sys.stdout, indent=2, sort_keys=True)
    sys.stdout.write("\n")
    return 0 if not findings else 1


if __name__ == "__main__":
    raise SystemExit(main())
