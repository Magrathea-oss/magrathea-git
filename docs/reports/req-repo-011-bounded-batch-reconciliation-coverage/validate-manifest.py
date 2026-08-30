#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-011 clean aggregate coverage bundle."""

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

EXPECTED_ENTRIES = [
    "00-clean-dual-bdd-aggregate-coverage.log",
    "coverage-receipt.json",
    "coverage-summary.md",
    "sanitization-report.json",
    "validate-manifest.py",
]
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
LOG_PATH = "00-clean-dual-bdd-aggregate-coverage.log"
SOURCE_COMMIT = "1f1856820992bf1d10213fc9a0e799d128c9bc98"
SOURCE_TREE = "40556e2392dfb6bdcad80ba0d3d91d4458f46aa4"
BASELINE_SHA256 = "30f63e454c91eac033f66c4562e0c24e6ee7c7beb4fb056eb5116a54d098665e"
FEATURE_SHA256 = "c292333139f844f2f6fb7a4e8560a2a361ee8697948cc02427cbf254381e9987"
TECHNICAL_MANIFEST_SHA256 = "18553dcc758cdfb52a779769d1dfe6d5f70ca1d44ce8cc568b285e3c0cb6dd27"
TECHNICAL_VALIDATION_SHA256 = "08b6f1a40c2219209b8a4d686bbed7a5d65dd862f9a8628f8efc3a1bf0eb2cbc"
EXACT_COMMAND = (
    "./mvnw clean verify -Pcoverage "
    "-Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,"
    "CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,"
    "CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,"
    "CanonicalExplanationViewSpec,CompiledPolicySpec,DiffSpec,"
    "DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,"
    "GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,"
    "LocalLoginRollingLimiterSpec,NamespacePathSpec,"
    "NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,"
    "ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,"
    "PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,"
    "RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,"
    "RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,"
    "RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,"
    "SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,"
    "TransactionEffectSpec,TransactionGroupSpec,ReqRepo005AcceptanceTest,"
    "ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,"
    "ReqRepo010AcceptanceTest,ReqRepo011AcceptanceTest,"
    "ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest "
    "-Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never"
)
EXPECTED_AGGREGATE_COUNTERS = {
    "branch": {"covered": 1280, "missed": 7874, "percent": 13.98, "total": 9154},
    "class": {"covered": 314, "missed": 581, "percent": 35.08, "total": 895},
    "complexity": {"covered": 1431, "missed": 7713, "percent": 15.65, "total": 9144},
    "instruction": {"covered": 24253, "missed": 95793, "percent": 20.2, "total": 120046},
    "line": {"covered": 5181, "missed": 19968, "percent": 20.6, "total": 25149},
    "method": {"covered": 1033, "missed": 3509, "percent": 22.74, "total": 4542},
}
EXPECTED_EXECUTION_DATA = {
    "identity-access-domain/target/jacoco.exec": (57029, "3cf3ab8a4f6717293d300a11fa201c5785f2f2ba743534bcd7ac4956eb5d7a3f"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "8cfe171382214f430ffa66e77114f3fb3512cdc21b5768520da2664332346651"),
    "repository-governance-domain/target/jacoco.exec": (80399, "854f4fe58cd0cc7fd93b24721e8b7b73708830d3a2093edc8fb43a9816ea5aa1"),
    "code-review-domain/target/jacoco.exec": (56464, "a8109c7900833da0a7d4ec4e527d42e10fe2607a12c05f19e71ec2a6f071ab5e"),
    "acceptance-tests/target/jacoco.exec": (344216, "0beae0e7b5894394d04108b4687fc1afca9fbacdfed3de7ac109b5af7c3396e8"),
}
EXPECTED_AGGREGATE_REPORTS = {
    "coverage-report/target/site/jacoco-aggregate/index.html": (20001, "a5f652172b52bf070c67751ce26326d8cabaaa7d883394d42a654a551bf75100"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3450301, "e9449da179dfb73c18a12f4b500d24f723da7fdd035adb2c4f42ec1bb2e20acd"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (167507, "1f055a63053471be13d343f3a050fc74730388ffdcb920c3b887101ecd2cb1d6"),
}
EXPECTED_EXTERNAL_HASHES = {
    "docs/baseline-repository-bounded-batch-reconciliation-receipt.md": BASELINE_SHA256,
    "src/test/resources/features/repository-creation-and-browsing.feature": FEATURE_SHA256,
    "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest.json": TECHNICAL_MANIFEST_SHA256,
    "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest-validation-1.json": TECHNICAL_VALIDATION_SHA256,
    "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest-validation-2.json": TECHNICAL_VALIDATION_SHA256,
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "8cdde357b3bb3aa06c929ef38ef71236838c81eedffe921b961755f9693d0973",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java": "06297bbd51a348783d0ab9401289a52c0e1afc814c3db82f691f747b6d274aba",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java": "49e4498e61942d9c5676134ffc759ecb8ccc64313cb74280cf242a57ff3cdc41",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java": "5ce42ac9d3ecd0d3004e428bc73069e824b340a67a2d5ba1fb00bea8094fcce5",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java": "ac3cec14c2ad16fb49eb382f35c1646bd67e85f21721eeb0dbf1aba4c391176f",
}
EXPECTED_SOURCE_BLOBS = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "c0da7cee5d55a4f5267131e0c47cac147be7003a",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java": "bc20b5002a9427ab5206fa857515503ebf4103f1",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java": "c954d4447959b8efb6069f91b05d65ab5606d09b",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java": "7fd94fdf3e2e6f4da953efa814b7be583fdc65fe",
}
EXPECTED_SOURCE_COVERAGE_DIGEST = "4b097edd71263d4afc98fe2f52c03ac2a0a44027f333fff69b29f3e5773d78ee"
EXPECTED_CLASS_COVERAGE_DIGEST = "7a330a90b8f5dcbe46e678868d9c1240ea774e06b1f582cc344bf6ca2ad228c2"
EXPECTED_JAVASPEC_REPORT_DIGEST = "f961de7091fbf90d7f8019d533f76b713f49159f22420942bcd6f95dd8ad672e"
EXPECTED_CUCUMBER_REPORT_DIGEST = "49da2100e0f96b44db856827ca30bff520f2576c379fb1c69b1107f29d53ed9c"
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


def canonical_digest(value: object) -> str:
    data = json.dumps(value, sort_keys=True, separators=(",", ":")).encode("utf-8")
    return sha256(data)


def safe_relative(value: str) -> bool:
    pure = PurePosixPath(value)
    return not pure.is_absolute() and ".." not in pure.parts


def require(condition: bool, path: str, rule: str, findings: list[dict[str, str]]) -> None:
    if not condition:
        findings.append({"path": path, "rule": rule})


def external_hash(path_value: str, expected: str, findings: list[dict[str, str]]) -> None:
    path = PROJECT_ROOT / path_value
    require(safe_relative(path_value), path_value, "SAFE_EXTERNAL_PATH", findings)
    require(path.is_file() and not path.is_symlink(), path_value, "EXTERNAL_REGULAR_FILE", findings)
    if path.is_file():
        require(sha256(path.read_bytes()) == expected, path_value, "EXTERNAL_SHA256", findings)


def scan_text(label: str, data: bytes, log: bool, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        findings.append({"path": label, "rule": "UTF8"})
        return
    checks = [
        ("PRIVATE_HOME_PATH", b"/" + b"home/" in data),
        ("TEMPORARY_PATH", any(value in data for value in (b"/" + b"tmp/", b"/var/" + b"tmp/"))),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
        ("CREDENTIAL_VALUE", any(pattern.search(data) for pattern in CREDENTIAL_PATTERNS)),
    ]
    if log:
        checks.extend([
            ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
            ("RAW_FINGERPRINT", RAW_FINGERPRINT.search(data) is not None),
            ("ENCODED_HOSTED_IDENTITY", ENCODED_HOSTED_IDENTITY.search(data) is not None),
        ])
    for rule, matched in checks:
        if matched:
            findings.append({"path": label, "rule": rule})


def method(receipt: dict, class_suffix: str, method_name: str) -> dict | None:
    for item in receipt["changedProductionCoverage"]["classCoverage"]:
        if item["class"].endswith(class_suffix):
            for candidate in item["selectedMethods"]:
                if candidate["name"] == method_name:
                    return candidate
    return None


def main() -> int:
    findings: list[dict[str, str]] = []
    scan_findings: list[dict[str, str]] = []
    manifest_bytes = MANIFEST_PATH.read_bytes()
    try:
        manifest = json.loads(manifest_bytes)
    except json.JSONDecodeError as failure:
        print(json.dumps({"schemaVersion": 1, "result": "FAIL", "violations": [
            {"path": "manifest.json", "rule": "JSON", "detail": str(failure)}
        ]}, indent=2, sort_keys=True))
        return 1

    require(manifest.get("schemaVersion") == 1, "manifest.json", "SCHEMA_VERSION", findings)
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            "manifest.json", "EXCLUSIONS", findings)
    entries = manifest.get("entries", [])
    require(isinstance(entries, list), "manifest.json", "ENTRIES_ARRAY", findings)
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_ENTRIES, "manifest.json", "EXACT_ENTRY_SET", findings)

    for entry in entries:
        relative = entry.get("path")
        if not isinstance(relative, str) or not safe_relative(relative):
            findings.append({"path": str(relative), "rule": "SAFE_BOUNDED_PATH"})
            continue
        path = BASE / relative
        require(path.is_file() and not path.is_symlink(), relative, "REGULAR_FILE", findings)
        if not path.is_file():
            continue
        data = path.read_bytes()
        require(entry.get("sha256") == sha256(data), relative, "SHA256", findings)
        require(entry.get("bytes") == len(data), relative, "BYTES", findings)
        require(entry.get("lines") == data.count(b"\n"), relative, "LINES", findings)
        scan_text(relative, data, relative == LOG_PATH, scan_findings)
    scan_text("manifest.json", manifest_bytes, False, scan_findings)
    findings.extend(scan_findings)

    all_bundle_paths = list(BASE.rglob("*"))
    require(not any(path.is_symlink() for path in all_bundle_paths), ".", "NO_SYMLINKS", findings)
    require(not any(path.name == "__pycache__" or path.suffix in {".pyc", ".pyo"}
                    for path in all_bundle_paths), ".", "NO_PYTHON_CACHE", findings)
    bundle_files = sorted(path.name for path in BASE.iterdir() if path.is_file())
    pre_validation_files = sorted(EXPECTED_ENTRIES + ["manifest.json"])
    final_files = sorted(EXPECTED_ENTRIES + EXPECTED_EXCLUSIONS)
    require(bundle_files in (pre_validation_files, final_files), ".", "NO_EXTRA_FILES", findings)

    source = manifest.get("source", {})
    require(source.get("commit") == SOURCE_COMMIT and source.get("tree") == SOURCE_TREE,
            "manifest.json", "SOURCE_REVISION", findings)
    require(source.get("baselineSha256") == BASELINE_SHA256 and
            source.get("featureSha256") == FEATURE_SHA256 and
            source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256,
            "manifest.json", "SOURCE_AUTHORITIES", findings)
    for path_value, expected in EXPECTED_EXTERNAL_HASHES.items():
        external_hash(path_value, expected, findings)
    for path_value, expected_blob in EXPECTED_SOURCE_BLOBS.items():
        actual_blob = subprocess.check_output(
            ["git", "hash-object", str(PROJECT_ROOT / path_value)], text=True
        ).strip()
        require(actual_blob == expected_blob, path_value, "COMMITTED_BLOB", findings)
    try:
        source_tree = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}^{{tree}}"], cwd=PROJECT_ROOT, text=True
        ).strip()
        require(source_tree == SOURCE_TREE, "manifest.json", "COMMIT_TREE_BINDING", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": "manifest.json", "rule": "SOURCE_COMMIT_PRESENT"})

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("requirementId") == "REQ-REPO-011", "coverage-receipt.json", "REQUIREMENT", findings)
        require(receipt.get("result") == "PASS_WITH_GAPS" and
                receipt.get("status") == "COVERAGE_GENERATED_CLEAN_REPRODUCIBLE_WITH_GAPS" and
                receipt.get("currentRequirementStatus") == "not-implemented" and
                receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "HONEST_RESULT", findings)
        boundary = receipt.get("sourceBoundary", {})
        require(boundary.get("headCommit") == SOURCE_COMMIT and boundary.get("headTree") == SOURCE_TREE and
                boundary.get("headAndTreeUnchangedAcrossCommand") is True and
                boundary.get("gitStatusBeforeCommand") == "CLEAN" and
                boundary.get("gitStatusAfterCommandBeforeBundleCreation") == "CLEAN" and
                boundary.get("outputDirectoryAbsentBeforeCommand") is True and
                boundary.get("allChangedProductionSourcesUnchangedAcrossCoverage") is True,
                "coverage-receipt.json", "CLEAN_SOURCE_BOUNDARY", findings)
        require(boundary.get("baseline", {}).get("sha256") == BASELINE_SHA256 and
                boundary.get("canonicalFeature", {}).get("sha256") == FEATURE_SHA256 and
                boundary.get("canonicalFeature", {}).get("effectiveStatus") == "not-implemented" and
                boundary.get("technicalEvidence", {}).get("sha256") == TECHNICAL_MANIFEST_SHA256 and
                boundary.get("technicalEvidence", {}).get("validationResult") == "PASS_TWICE",
                "coverage-receipt.json", "AUTHORITY_BINDING", findings)
        production = boundary.get("changedProductionSources", [])
        require({item.get("path"): item.get("sha256") for item in production} ==
                {path: EXPECTED_EXTERNAL_HASHES[path] for path in EXPECTED_SOURCE_BLOBS} and
                all(item.get("preCommandSha256") == item.get("postCommandSha256") == item.get("sha256") and
                    item.get("matchesCommittedBlob") is True for item in production),
                "coverage-receipt.json", "PRODUCTION_HASH_CONTINUITY", findings)

        config = receipt.get("coverageConfiguration", {})
        require(config.get("tool") == "JaCoCo" and config.get("version") == "0.8.13" and
                config.get("profile") == "coverage" and
                config.get("projectFileChangesRequired") is False and
                config.get("result") == "EXISTING_CONFIGURATION_REUSED",
                "coverage-receipt.json", "COVERAGE_CONFIGURATION", findings)
        execution = receipt.get("execution", {})
        require(execution.get("sequence") == 1 and
                execution.get("coverageCommandInvocationCount") == 1 and
                execution.get("command") == EXACT_COMMAND and
                execution.get("directInvocationWithoutPipelineRedirectionOrWrapper") is True,
                "coverage-receipt.json", "EXACT_SINGLE_COMMAND", findings)
        require(execution.get("mavenExit") == 0 and
                execution.get("mavenTerminalResult") == "BUILD SUCCESS" and
                execution.get("totalTime") == "01:11 min" and
                execution.get("reactorProjects") == 27 and execution.get("reactorFailures") == 0 and
                execution.get("result") == "PASS",
                "coverage-receipt.json", "MAVEN_PASS", findings)
        clean = execution.get("cleanEvidenceBinding", {})
        require(clean.get("singleCleanVerifyProcess") is True and
                clean.get("cleanGoalExecutionLines") == 26 and clean.get("gitAloneInput") is True and
                clean.get("fullyBoundMeaningfulRedCommittedBeforeClean") is True and
                clean.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256 and
                clean.get("targetRestorationPerformed") is False and
                clean.get("copyOrSynthesisIntoTargetBetweenCleanAndVerify") is False and
                clean.get("interposedCommandBetweenCleanAndVerify") is False and
                clean.get("recoveryInputCopiedIntoBundle") is False and clean.get("result") == "PASS",
                "coverage-receipt.json", "GIT_ONLY_CLEAN_BINDING", findings)

        tests = receipt.get("testEvidence", {})
        javaspec = tests.get("javaspec", {})
        require(javaspec.get("result") == "PASS" and javaspec.get("specClasses") == 39 and
                javaspec.get("examples") == 169 and javaspec.get("failures") == 0 and
                javaspec.get("errors") == 0 and javaspec.get("skipped") == 0 and
                [(item.get("module"), item.get("specClasses"), item.get("examples"))
                 for item in javaspec.get("modules", [])] == [
                    ("identity-access-domain", 4, 6),
                    ("namespace-catalog-domain", 9, 23),
                    ("repository-governance-domain", 22, 113),
                    ("code-review-domain", 4, 27),
                ], "coverage-receipt.json", "JAVASPEC_PASS", findings)
        js_reports = []
        for module in javaspec.get("modules", []):
            for item in module.get("reports", []):
                js_reports.append({key: item[key] for key in
                    ("path", "sha256", "bytes", "class", "examples", "failures", "errors", "skipped")})
        require(canonical_digest(js_reports) == EXPECTED_JAVASPEC_REPORT_DIGEST,
                "coverage-receipt.json", "JAVASPEC_REPORT_SET", findings)

        cucumber = tests.get("cucumber", {})
        require(cucumber.get("result") == "PASS" and cucumber.get("scenarios") == 7 and
                cucumber.get("steps") == 245 and cucumber.get("failures") == 0 and
                cucumber.get("errors") == 0 and
                cucumber.get("mavenConsoleSummary") ==
                    {"tests": 959, "failures": 0, "errors": 0, "skipped": 952} and
                cucumber.get("reqRepo011") ==
                    {"runner": "ReqRepo011AcceptanceTest", "scenarios": 1, "steps": 40} and
                [(item.get("runner"), item.get("steps")) for item in cucumber.get("byRunner", [])] == [
                    ("ReqRepo005AcceptanceTest", 24), ("ReqRepo008AcceptanceTest", 37),
                    ("ReqRepo009AcceptanceTest", 40), ("ReqRepo010AcceptanceTest", 56),
                    ("ReqRepo011AcceptanceTest", 40), ("ReqSqlite011AcceptanceTest", 26),
                    ("ReqSqlite012AcceptanceTest", 22),
                ], "coverage-receipt.json", "CUCUMBER_PASS", findings)
        cucumber_reports = [{key: item[key] for key in
            ("path", "sha256", "bytes", "runner", "scenarios", "steps", "failures", "errors",
             "xmlDiscoveredTests", "xmlSkipped")} for item in cucumber.get("byRunner", [])]
        require(canonical_digest(cucumber_reports) == EXPECTED_CUCUMBER_REPORT_DIGEST,
                "coverage-receipt.json", "CUCUMBER_REPORT_SET", findings)
        correlation = tests.get("correlation", {})
        require(correlation.get("result") == "PASS" and
                correlation.get("bothToolsProducedTestReports") is True and
                correlation.get("bothToolsProducedJaCoCoExecutionData") is True and
                correlation.get("aggregateLoadedAllFiveExecutionDataFiles") is True and
                correlation.get("loadedExecutionData") == list(EXPECTED_EXECUTION_DATA),
                "coverage-receipt.json", "DUAL_BDD_CORRELATION", findings)
        observed_exec = {}
        for module in javaspec.get("modules", []):
            item = module.get("executionData", {})
            observed_exec[item.get("path")] = (item.get("bytes"), item.get("sha256"))
        item = cucumber.get("executionData", {})
        observed_exec[item.get("path")] = (item.get("bytes"), item.get("sha256"))
        require(observed_exec == EXPECTED_EXECUTION_DATA,
                "coverage-receipt.json", "EXECUTION_DATA_OBSERVATIONS", findings)

        aggregate = receipt.get("aggregateReport", {})
        require(aggregate.get("result") == "PASS" and
                aggregate.get("counters") == EXPECTED_AGGREGATE_COUNTERS and
                {item.get("path"): (item.get("bytes"), item.get("sha256"))
                 for item in aggregate.get("reports", [])} == EXPECTED_AGGREGATE_REPORTS,
                "coverage-receipt.json", "AGGREGATE_REPORT", findings)
        changed = receipt.get("changedProductionCoverage", {})
        require(canonical_digest(changed.get("sourceCoverage")) == EXPECTED_SOURCE_COVERAGE_DIGEST,
                "coverage-receipt.json", "SOURCE_COVERAGE", findings)
        require(canonical_digest(changed.get("classCoverage")) == EXPECTED_CLASS_COVERAGE_DIGEST,
                "coverage-receipt.json", "CLASS_COVERAGE", findings)
        reconcile_once = method(receipt, "VanillaRepositoryStartupReconciler", "reconcileOnce")
        reconcile_batch = method(receipt, "VanillaRepositoryStartupReconciler", "reconcileBatch")
        lifecycle_batch = method(receipt, "VanillaRepositoryStartupReconciliationLifecycle", "reconcileBatchToTerminal")
        lifecycle_close = method(receipt, "VanillaRepositoryStartupReconciliationLifecycle", "close")
        effective = method(receipt, "LocalAuthenticationProperties", "effectiveVanillaRepositoryReconciliation")
        schedule_ctor = method(receipt, "LocalAuthenticationProperties$ReconciliationSchedule", "<init>")
        bean = method(receipt, "LocalAuthenticationConfiguration", "vanillaRepositoryStartupReconciliationLifecycle")
        require(reconcile_once is not None and reconcile_once["counters"]["instruction"]["covered"] == 11,
                "coverage-receipt.json", "RECONCILE_ONCE", findings)
        require(reconcile_batch is not None and reconcile_batch["counters"]["instruction"] ==
                {"covered": 22, "missed": 5, "percent": 81.48, "total": 27} and
                reconcile_batch["counters"]["branch"] ==
                {"covered": 2, "missed": 2, "percent": 50.0, "total": 4},
                "coverage-receipt.json", "RECONCILE_BATCH", findings)
        require(lifecycle_batch is not None and lifecycle_batch["counters"]["instruction"]["covered"] == 12,
                "coverage-receipt.json", "LIFECYCLE_BATCH_TERMINAL", findings)
        require(lifecycle_close is not None and lifecycle_close["counters"]["instruction"]["covered"] == 31 and
                lifecycle_close["counters"]["branch"]["covered"] == 2,
                "coverage-receipt.json", "LIFECYCLE_CLOSE", findings)
        require(effective is not None and effective["counters"]["instruction"]["covered"] == 8 and
                effective["counters"]["branch"]["covered"] == 2,
                "coverage-receipt.json", "EFFECTIVE_SCHEDULE", findings)
        require(schedule_ctor is not None and schedule_ctor["counters"]["instruction"]["covered"] == 36 and
                schedule_ctor["counters"]["branch"]["covered"] == 4,
                "coverage-receipt.json", "SCHEDULE_BOUNDS", findings)
        require(bean is not None and bean["counters"]["instruction"] ==
                {"covered": 21, "missed": 0, "percent": 100.0, "total": 21} and
                bean["counters"]["line"]["covered"] == 9,
                "coverage-receipt.json", "LIFECYCLE_BEAN", findings)

        cross = receipt.get("crossModuleCorrelation", {})
        require(cross.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
                cross.get("bootstrapModuleExecPresent") is False and
                cross.get("separateJvmGap", {}).get("requirement") == "REQ-REPO-009" and
                cross.get("separateJvmGap", {}).get("status") == "RETAINED",
                "coverage-receipt.json", "CROSS_MODULE_WITH_CHILD_GAP", findings)
        gaps = receipt.get("coverageGaps", {})
        require(gaps.get("artificialTestsAddedForPercentage") is False and
                len(gaps.get("uncoveredFocusedBranches", [])) == 8,
                "coverage-receipt.json", "HONEST_GAPS", findings)
        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                    "docs/reports/req-repo-011-bounded-batch-reconciliation-coverage" and
                writes.get("existingTrackedFilesModified") == 0 and
                writes.get("sourceModified") is False and writes.get("acceptanceModified") is False and
                writes.get("gherkinOrStatusModified") is False and writes.get("baselineModified") is False and
                writes.get("pomOrCoverageConfigurationModified") is False and
                writes.get("arc42OrC4OrReadmeModified") is False and
                writes.get("recoveryInputsPersisted") is False and
                writes.get("unstableTargetLinksCreated") is False and
                writes.get("plannedCommitMessage") ==
                    "docs(coverage): verify bounded batch reconciliation",
                "coverage-receipt.json", "WRITE_BOUNDARY", findings)
    except (OSError, KeyError, TypeError, json.JSONDecodeError) as failure:
        findings.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_data = (BASE / LOG_PATH).read_bytes()
        log_meta = sanitization.get("log", {})
        require(sanitization.get("result") == "PASS" and
                log_meta.get("outputSha256") == sha256(log_data) and
                log_meta.get("outputBytes") == len(log_data) == 254119 and
                log_meta.get("outputLfLines") == log_data.count(b"\n") == 1734 and
                log_meta.get("terminalLfRetained") is True,
                "sanitization-report.json", "LOG_BINDING", findings)
        require(all(value == 0 for value in sanitization.get("scan", {}).values()),
                "sanitization-report.json", "ZERO_SANITIZATION_FINDINGS", findings)
        text = log_data.decode("utf-8", errors="strict")
        require(text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26,
                LOG_PATH, "CLEAN_GOAL_COUNT", findings)
        require(text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  01:11 min" in text,
                LOG_PATH, "BUILD_SUCCESS", findings)
        require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", text, re.MULTILINE)) == 39 and
                "[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0" in text,
                LOG_PATH, "ALL_DOMAIN_JAVASPEC", findings)
        scenarios = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", text, re.MULTILINE)
        steps = re.findall(r"^(\d+) steps \((\d+) passed\)$", text, re.MULTILINE)
        require(scenarios == [("1", "1")] * 7 and
                steps == [("24", "24"), ("37", "37"), ("40", "40"), ("56", "56"),
                          ("40", "40"), ("26", "26"), ("22", "22")],
                LOG_PATH, "CUCUMBER_TOTALS", findings)
        require("Tests run: 959, Failures: 0, Errors: 0, Skipped: 952" in text and
                "@REQ-REPO-011 @functional-requirement @non-functional-requirement @not-implemented" in text,
                LOG_PATH, "REQ011_STATUS_AND_RESULT", findings)
        for path_value in EXPECTED_EXECUTION_DATA:
            require(f"Loading execution data file [PROJECT_ROOT]/{path_value}" in text,
                    LOG_PATH, "AGGREGATE_EXECUTION_DATA", findings)
        require("Analyzed bundle 'bootstrap-application' with 40 classes" in text,
                LOG_PATH, "BOOTSTRAP_CROSS_MODULE", findings)
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append({"path": "sanitization-report.json", "rule": "SANITIZATION", "detail": str(failure)})

    canonical_entries = json.dumps(entries, sort_keys=True, separators=(",", ":")).encode("utf-8")
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-011",
        "result": "PASS" if not findings else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "externalAuthorityCount": len(EXPECTED_EXTERNAL_HASHES),
        "sanitizationScan": {
            "filesScanned": len(entries) + 1,
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "violations": findings,
    }
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
