#!/usr/bin/env python3
"""Validate the bounded REQ-REPO-010 post-promotion clean coverage v3 bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
EXPECTED_ENTRIES = [
    "00-clean-dual-bdd-coverage.log",
    "coverage-receipt.json",
    "coverage-summary.md",
    "sanitization-report.json",
    "validate-manifest.py",
]
LOG_PATHS = {"00-clean-dual-bdd-coverage.log"}
HEAD_COMMIT = "aeff6b4846829203c97a23521d5877d4a735ea68"
HEAD_TREE = "b2ee1835cc5b30c85f5c3c20a9f7d773b3445c1a"
FEATURE_SHA256 = "9f8dec2a1906695ebd8196e6b7198dde190f0be60f5e95b39ba0eecf2cde0b2a"
PRODUCTION_COMMIT = "34469f462026482d50455bc308692820f1154885"
V1_MANIFEST_SHA256 = "eea75cc932e6370097804e52d6970231d06d85aefd84bf2441c3162ec61b600e"
V2_MANIFEST_SHA256 = "ac93b561c414774e8c5db1d896e331b718679946f73f4540936011e945b16ff7"
TECHNICAL_MANIFEST_SHA256 = "54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae"
PROMOTION_MANIFEST_SHA256 = "01f065df98c7f513ce56e0f51c6fa83c53097bb4caa4b6e4075ea6896613f657"
EXACT_COMMAND = (
    "./mvnw clean verify -Pcoverage "
    "-Dtest=RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,"
    "RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,"
    "RepositorySpec,RepositoryStateSpec,ReqRepo005AcceptanceTest,"
    "ReqRepo007AcceptanceTest,ReqRepo008AcceptanceTest,ReqRepo009AcceptanceTest,"
    "ReqRepo010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite012AcceptanceTest "
    "-Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never"
)
EXPECTED_AGGREGATE_COUNTERS = {
    "branch": {"covered": 445, "missed": 8690, "percent": 4.87, "total": 9135},
    "class": {"covered": 119, "missed": 774, "percent": 13.33, "total": 893},
    "complexity": {"covered": 516, "missed": 8609, "percent": 5.65, "total": 9125},
    "instruction": {"covered": 8999, "missed": 110904, "percent": 7.51, "total": 119903},
    "line": {"covered": 2133, "missed": 22978, "percent": 8.49, "total": 25111},
    "method": {"covered": 452, "missed": 4081, "percent": 9.97, "total": 4533},
}
EXPECTED_REPORT_HASHES = {
    "coverage-report/target/site/jacoco-aggregate/index.html":
        "ec3e767bf3428d820a4709cb313ad3880985a8f9db59bd1616db045a628c3335",
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml":
        "51e5e5a1676351cfdc5ed9bbd8963aee390dd121955800dc1e5f36a6896f26d5",
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv":
        "3dc06cb537299d75d59b12973707a4878b8b338f62448e3b712ebb2dfd37283c",
}
EXPECTED_EXEC_HASHES = {
    "namespace-catalog-domain/target/jacoco.exec":
        "0eb0e927cde6f36ad7a2ec87f2c17f8eae5eba9f521c9fc1601df0f2817b2a0c",
    "acceptance-tests/target/jacoco.exec":
        "604da273bcfb6bcd9fa60f8b6e9e1618da9ba955986969f6d94a15b5c286e8c3",
}
EXPECTED_POM_HASHES = {
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
}
EXPECTED_PRODUCTION_HASHES = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java":
        "cc7fd7fc40991f862e85f3ada2325b1ee620f6e1dd7f9b9020b7042a5f7fb072",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java":
        "e07907fe19a548d9ba6beeb0ad9386c02614b8d3aae5189c9645b96c04ca1488",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java":
        "3cfb982b6646738bd646fd8b4a4adff05fc7dee0851fca99eb8f2116d95812c3",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java":
        "8a00c19ec015c3be7c5852034de9e647cd56d0b94fb4b4e9aea1681d05d8103c",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.java":
        "2f5baa1818bb43ba308ce1e5710bace8c8fbe196644ef0379f688ee6b26b6f36",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/PendingOnlineVanillaRepositoryReconciliationPort.java":
        "2a4417976167e315d6f65bee9bb6d0e2b009a67887b60202fccc3002ad134382",
}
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


def safe_relative(value: str) -> bool:
    pure = PurePosixPath(value)
    return not pure.is_absolute() and ".." not in pure.parts


def require(
    condition: bool,
    path: str,
    rule: str,
    violations: list[dict[str, str]],
) -> None:
    if not condition:
        violations.append({"path": path, "rule": rule})


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        findings.append({"path": label, "rule": "UTF8"})
        return

    checks = [
        ("PROJECT_ROOT_PATH", str(PROJECT_ROOT).encode("utf-8") in data),
        ("PRIVATE_HOME_PATH", str(Path.home()).encode("utf-8") in data),
        ("GENERIC_HOME_PATH", b"/" + b"home/" in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in (b"/" + b"tmp/", b"/var/" + b"tmp/"))),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
        ("CREDENTIAL_VALUE", any(pattern.search(data) for pattern in CREDENTIAL_PATTERNS)),
    ]
    if label in LOG_PATHS:
        checks.extend([
            ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
            ("RAW_FINGERPRINT", RAW_FINGERPRINT.search(data) is not None),
            ("ENCODED_HOSTED_IDENTITY", ENCODED_HOSTED_IDENTITY.search(data) is not None),
        ])
    for rule, matched in checks:
        if matched:
            findings.append({"path": label, "rule": rule})


def external_hash(
    path_value: str,
    expected: str,
    rule: str,
    violations: list[dict[str, str]],
) -> None:
    if not safe_relative(path_value):
        violations.append({"path": path_value, "rule": "SAFE_EXTERNAL_PATH"})
        return
    path = PROJECT_ROOT / path_value
    if not path.is_file():
        violations.append({"path": path_value, "rule": "EXTERNAL_FILE_PRESENT"})
        return
    require(sha256(path.read_bytes()) == expected, path_value, rule, violations)


def main() -> int:
    violations: list[dict[str, str]] = []
    scan_findings: list[dict[str, str]] = []
    manifest_bytes = MANIFEST_PATH.read_bytes()
    try:
        manifest = json.loads(manifest_bytes)
    except json.JSONDecodeError as failure:
        print(json.dumps({
            "schemaVersion": 1,
            "result": "FAIL",
            "manifestSha256": sha256(manifest_bytes),
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }, indent=2, sort_keys=True))
        return 1

    require(manifest.get("schemaVersion") == 1, "manifest.json", "SCHEMA_VERSION", violations)
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            "manifest.json", "EXCLUSION_SET", violations)
    entries = manifest.get("entries")
    if not isinstance(entries, list):
        entries = []
        violations.append({"path": "manifest.json", "rule": "ENTRIES_ARRAY"})
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_ENTRIES, "manifest.json", "EXACT_SORTED_ENTRY_SET", violations)

    for entry in entries:
        if not isinstance(entry, dict):
            violations.append({"path": "manifest.json", "rule": "ENTRY_OBJECT"})
            continue
        relative = entry.get("path")
        if not isinstance(relative, str) or not safe_relative(relative) or relative in EXPECTED_EXCLUSIONS:
            violations.append({"path": str(relative), "rule": "SAFE_BOUNDED_PATH"})
            continue
        path = BASE / relative
        if not path.is_file():
            violations.append({"path": relative, "rule": "FILE_PRESENT"})
            continue
        data = path.read_bytes()
        actual = {"sha256": sha256(data), "bytes": len(data), "lines": data.count(b"\n")}
        for key, value in actual.items():
            require(entry.get(key) == value, relative, key.upper(), violations)
        scan_text(relative, data, scan_findings)
    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)

    source = manifest.get("source", {})
    require(source.get("commit") == HEAD_COMMIT, "manifest.json", "HEAD_COMMIT", violations)
    require(source.get("tree") == HEAD_TREE, "manifest.json", "HEAD_TREE", violations)
    require(source.get("featureSha256") == FEATURE_SHA256,
            "manifest.json", "FEATURE_SHA256", violations)
    require(source.get("v1HistoricalGapManifestSha256") == V1_MANIFEST_SHA256,
            "manifest.json", "V1_MANIFEST", violations)
    require(source.get("v2PrePromotionCoverageManifestSha256") == V2_MANIFEST_SHA256,
            "manifest.json", "V2_MANIFEST", violations)
    require(source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256,
            "manifest.json", "TECHNICAL_MANIFEST", violations)
    require(source.get("promotionManifestSha256") == PROMOTION_MANIFEST_SHA256,
            "manifest.json", "PROMOTION_MANIFEST", violations)

    external_hash("src/test/resources/features/repository-creation-and-browsing.feature",
                  FEATURE_SHA256, "CURRENT_FEATURE_HASH", violations)
    external_hash("docs/reports/req-repo-010-scheduled-reconciliation-coverage/manifest.json",
                  V1_MANIFEST_SHA256, "V1_IMMUTABLE", violations)
    external_hash("docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/manifest.json",
                  V2_MANIFEST_SHA256, "V2_IMMUTABLE", violations)
    external_hash("docs/reports/req-repo-010-scheduled-reconciliation/manifest.json",
                  TECHNICAL_MANIFEST_SHA256, "TECHNICAL_IMMUTABLE", violations)
    external_hash("docs/reports/req-repo-010-scheduled-reconciliation-promotion/manifest.json",
                  PROMOTION_MANIFEST_SHA256, "PROMOTION_IMMUTABLE", violations)
    for path_value, expected in EXPECTED_POM_HASHES.items():
        external_hash(path_value, expected, "POM_HASH", violations)
    for path_value, expected in EXPECTED_PRODUCTION_HASHES.items():
        external_hash(path_value, expected, "PRODUCTION_HASH", violations)

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("status") == "COVERAGE_GENERATED_POST_PROMOTION_CLEAN_REPRODUCIBLE_WITH_GAPS",
                "coverage-receipt.json", "HONEST_STATUS", violations)
        require(receipt.get("result") == "PASS_WITH_GAPS",
                "coverage-receipt.json", "RESULT", violations)
        require(receipt.get("currentRequirementStatus") == "implemented-and-validated",
                "coverage-receipt.json", "CURRENT_REQUIREMENT_STATUS", violations)
        require(receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "NO_COMPLETION_CLAIM", violations)

        boundary = receipt.get("sourceBoundary", {})
        require(boundary.get("headCommit") == HEAD_COMMIT and boundary.get("headTree") == HEAD_TREE,
                "coverage-receipt.json", "SOURCE_BOUNDARY", violations)
        require(boundary.get("gitStatusBeforeCommand") == "CLEAN" and
                boundary.get("gitStatusAfterCommandBeforeBundleCreation") == "CLEAN" and
                boundary.get("headAndTreeUnchangedAcrossCommand") is True and
                boundary.get("outputDirectoryAbsentBeforeCommand") is True,
                "coverage-receipt.json", "CLEAN_ADMISSION_BINDING", violations)
        feature = boundary.get("canonicalFeature", {})
        require(feature.get("sha256") == FEATURE_SHA256 and
                feature.get("effectiveStatus") == "implemented-and-validated" and
                feature.get("requirementId") == "REQ-REPO-010",
                "coverage-receipt.json", "FEATURE_BINDING", violations)
        require(boundary.get("productionCommit") == PRODUCTION_COMMIT and
                boundary.get("allProductionSourcesUnchangedFromProductionCommit") is True,
                "coverage-receipt.json", "PRODUCTION_CONTINUITY", violations)
        production = boundary.get("productionSources", [])
        require(len(production) == 6 and
                {item.get("path"): item.get("currentSha256") for item in production} ==
                EXPECTED_PRODUCTION_HASHES and
                all(item.get("currentSha256") == item.get("productionCommitSha256") and
                    item.get("unchangedFromProductionCommit") is True for item in production),
                "coverage-receipt.json", "SIX_PRODUCTION_HASHES", violations)
        authorities = boundary.get("historicalAuthorities", {})
        expected_authorities = {
            "v1HistoricalGap": V1_MANIFEST_SHA256,
            "v2PrePromotionCleanCoverage": V2_MANIFEST_SHA256,
            "technicalEvidence": TECHNICAL_MANIFEST_SHA256,
            "promotionTechnicalVerification": PROMOTION_MANIFEST_SHA256,
        }
        require(all(authorities.get(key, {}).get("sha256") == value and
                    authorities.get(key, {}).get("modifiedByThisTask") is False
                    for key, value in expected_authorities.items()),
                "coverage-receipt.json", "IMMUTABLE_AUTHORITIES", violations)

        configuration = receipt.get("coverageConfiguration", {})
        require(configuration.get("tool") == "JaCoCo" and
                configuration.get("version") == "0.8.13" and
                configuration.get("profile") == "coverage" and
                configuration.get("projectFileChangesRequired") is False and
                {item.get("path"): item.get("sha256") for item in configuration.get("files", [])} ==
                EXPECTED_POM_HASHES,
                "coverage-receipt.json", "COVERAGE_CONFIGURATION", violations)

        execution = receipt.get("execution", {})
        require(execution.get("sequence") == 1 and
                execution.get("coverageCommandInvocationCount") == 1 and
                execution.get("command") == EXACT_COMMAND and
                execution.get("invocationMatchedDelegatedCommandExactly") is True and
                execution.get("shellPipelineRedirectionOrWrapperUsed") is False,
                "coverage-receipt.json", "EXACT_SINGLE_COMMAND", violations)
        require(execution.get("mavenExit") == 0 and
                execution.get("mavenTerminalResult") == "BUILD SUCCESS" and
                execution.get("reactorProjects") == 27 and
                execution.get("reactorFailures") == 0 and
                execution.get("result") == "PASS",
                "coverage-receipt.json", "MAVEN_PASS", violations)
        clean = execution.get("cleanEvidenceBinding", {})
        require(clean.get("singleCleanVerifyProcess") is True and
                clean.get("cleanGoalExecutionLines") == 26 and
                clean.get("targetRestorationPerformed") is False and
                clean.get("copyOrSynthesisIntoTargetBetweenCleanAndVerify") is False and
                clean.get("interposedCommandBetweenCleanAndVerify") is False and
                clean.get("gitAloneInput") is True and
                clean.get("statusGateConsumedCommittedEvidence") is True and
                clean.get("result") == "PASS",
                "coverage-receipt.json", "GIT_ONLY_CLEAN_BINDING", violations)
        target_files = clean.get("historicalTargetProducerFilesAfterCommand", [])
        require(len(target_files) == 4 and all(item.get("state") == "ABSENT" for item in target_files),
                "coverage-receipt.json", "TARGET_PRODUCER_ABSENCE", violations)

        tests = receipt.get("testEvidence", {})
        javaspec = tests.get("javaspec", {})
        cucumber = tests.get("cucumber", {})
        require(javaspec.get("result") == "PASS" and
                javaspec.get("examples") == 20 and
                javaspec.get("failures") == 0 and javaspec.get("errors") == 0 and
                sum(item.get("tests", 0) for item in javaspec.get("reports", [])) == 20 and
                javaspec.get("executionData", {}).get("sha256") ==
                EXPECTED_EXEC_HASHES["namespace-catalog-domain/target/jacoco.exec"],
                "coverage-receipt.json", "JAVASPEC_PASS", violations)
        require(cucumber.get("result") == "PASS" and
                cucumber.get("scenarios") == 7 and cucumber.get("steps") == 224 and
                cucumber.get("failures") == 0 and cucumber.get("errors") == 0 and
                cucumber.get("reqRepo010", {}).get("scenarios") == 1 and
                cucumber.get("reqRepo010", {}).get("steps") == 56 and
                sum(item.get("steps", 0) for item in cucumber.get("byRunner", [])) == 224 and
                cucumber.get("executionData", {}).get("sha256") ==
                EXPECTED_EXEC_HASHES["acceptance-tests/target/jacoco.exec"],
                "coverage-receipt.json", "CUCUMBER_PASS", violations)
        require(tests.get("correlation", {}).get("result") == "PASS" and
                tests.get("correlation", {}).get("bothToolsProducedTestReports") is True and
                tests.get("correlation", {}).get("bothToolsProducedJaCoCoExecutionData") is True and
                tests.get("correlation", {}).get("aggregateLoadedBothExecutionDataFiles") is True,
                "coverage-receipt.json", "DUAL_BDD_CORRELATION", violations)

        aggregate = receipt.get("aggregateReport", {})
        require(aggregate.get("result") == "PASS" and
                aggregate.get("loadedExecutionData") == list(EXPECTED_EXEC_HASHES) and
                aggregate.get("counters") == EXPECTED_AGGREGATE_COUNTERS and
                {item.get("path"): item.get("sha256") for item in aggregate.get("reports", [])} ==
                EXPECTED_REPORT_HASHES,
                "coverage-receipt.json", "AGGREGATE_REPORT", violations)
        cross_module = receipt.get("crossModuleCorrelation", {})
        require(cross_module.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
                cross_module.get("bootstrapModuleExecPresent") is False,
                "coverage-receipt.json", "CROSS_MODULE_WITH_GAP", violations)

        v2_receipt = json.loads((PROJECT_ROOT /
            "docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/coverage-receipt.json"
        ).read_text(encoding="utf-8"))
        require(receipt.get("focusCoverage") == v2_receipt.get("focusCoverage") and
                receipt.get("changedMethodCoverage") == v2_receipt.get("changedMethodCoverage") and
                aggregate.get("counters") == v2_receipt.get("aggregateReport", {}).get("counters"),
                "coverage-receipt.json", "NO_COUNTER_DRIFT_FROM_V2", violations)
        drift = receipt.get("driftFromPrePromotionV2", {})
        require(drift.get("v2ManifestSha256") == V2_MANIFEST_SHA256 and
                drift.get("v2PayloadModifiedByThisTask") is False and
                drift.get("aggregateCountersUnchanged") is True and
                drift.get("focusCoverageUnchanged") is True and
                drift.get("changedMethodCoverageUnchanged") is True and
                drift.get("deterministicReports", {}).get("indexHtmlHashUnchanged") is True and
                drift.get("deterministicReports", {}).get("jacocoCsvHashUnchanged") is True,
                "coverage-receipt.json", "V2_DRIFT_RECEIPT", violations)

        pending = receipt.get("pendingGates", [])
        require(pending == [
            {"gate": "FINAL_SAME_REVISION_REQUIREMENTS_QUALITY_REVIEW", "owner": "requirements-quality-reviewer", "status": "PENDING"},
            {"gate": "LATE_DOCUMENTATION_RECONCILIATION", "owner": "arc42", "status": "PENDING"},
        ], "coverage-receipt.json", "PENDING_GATES", violations)
        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                "docs/reports/req-repo-010-scheduled-reconciliation-coverage-v3" and
                writes.get("existingFilesModified") == 0 and
                writes.get("priorBundlesModified") is False and
                writes.get("sourceModified") is False and
                writes.get("gherkinOrStatusModified") is False and
                writes.get("pomModified") is False and
                writes.get("arc42OrC4Modified") is False and
                writes.get("frontendModified") is False and
                writes.get("datasetModified") is False and
                writes.get("commitCreated") is False,
                "coverage-receipt.json", "WRITE_BOUNDARY", violations)
    except (OSError, json.JSONDecodeError) as failure:
        violations.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_meta = sanitization.get("log", {})
        log_data = (BASE / "00-clean-dual-bdd-coverage.log").read_bytes()
        require(log_meta.get("outputSha256") == sha256(log_data) and
                log_meta.get("outputBytes") == len(log_data) and
                log_meta.get("outputLfLines") == log_data.count(b"\n") == 1580 and
                log_meta.get("terminalLfRetained") is True,
                "sanitization-report.json", "SANITIZED_LOG_BINDING", violations)
        log_text = log_data.decode("utf-8", errors="strict")
        require(log_text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26,
                "00-clean-dual-bdd-coverage.log", "CLEAN_GOAL_COUNT", violations)
        require(log_text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  02:10 min" in log_text,
                "00-clean-dual-bdd-coverage.log", "BUILD_SUCCESS", violations)
        require(
            "Loading execution data file [PROJECT_ROOT]/namespace-catalog-domain/target/jacoco.exec" in log_text and
            "Loading execution data file [PROJECT_ROOT]/acceptance-tests/target/jacoco.exec" in log_text and
            "Analyzed bundle 'bootstrap-application' with 40 classes" in log_text,
            "00-clean-dual-bdd-coverage.log", "CROSS_MODULE_LOG", violations)
        scenario_summaries = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", log_text, re.MULTILINE)
        step_summaries = re.findall(r"^(\d+) steps \((\d+) passed\)$", log_text, re.MULTILINE)
        require(scenario_summaries == [("1", "1")] * 7,
                "00-clean-dual-bdd-coverage.log", "SEVEN_SCENARIOS", violations)
        require(step_summaries == [("24", "24"), ("19", "19"), ("37", "37"),
                                   ("40", "40"), ("56", "56"), ("26", "26"), ("22", "22")],
                "00-clean-dual-bdd-coverage.log", "CUCUMBER_STEP_TOTALS", violations)
        require("Tests run: 20, Failures: 0, Errors: 0, Skipped: 0" in log_text and
                "Tests run: 952, Failures: 0, Errors: 0, Skipped: 945" in log_text,
                "00-clean-dual-bdd-coverage.log", "TEST_TOTALS", violations)
        require("@REQ-REPO-010 @functional-requirement @non-functional-requirement @implemented-and-validated" in log_text,
                "00-clean-dual-bdd-coverage.log", "PROMOTED_STATUS_IN_RUN", violations)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError) as failure:
        violations.append({"path": "sanitization-report.json", "rule": "SANITIZATION", "detail": str(failure)})

    pycache = [path for path in BASE.rglob("*") if path.name == "__pycache__" or path.suffix in {".pyc", ".pyo"}]
    require(not pycache, ".", "NO_PYTHON_CACHE", violations)

    canonical_entries = json.dumps(
        entries, ensure_ascii=False, separators=(",", ":"), sort_keys=True
    ).encode("utf-8")
    validation = {
        "schemaVersion": 1,
        "result": "PASS" if not violations else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "sanitizationScan": {
            "filesScanned": len(entries) + 1,
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "violations": violations,
    }
    print(json.dumps(validation, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
