#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-015 aggregate coverage bundle."""
from __future__ import annotations

import csv
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
SOURCE_COMMIT = "c22584a87c52b445d77a674025adb4d4dd61d522"
SOURCE_TREE = "2cd7fd92b0f2ae86af4f53f707d3f627dcda1e39"
REPORT_PREFIX = "docs/reports/req-repo-015-creator-push-principal-mismatch-coverage/"
TECHNICAL_MANIFEST = "docs/reports/req-repo-015-creator-push-principal-mismatch-v3/manifest.json"
TECHNICAL_MANIFEST_SHA256 = "a44fec539b58fbf6dcc38d0befb1d232cef4013c9c674e952430578625e20c93"
TECHNICAL_VALIDATOR_SHA256 = "71abe9fa6a67874915816cbc9bd2cd4dcf9c0107af332e6603ad760f2af46e6a"
TECHNICAL_VALIDATION_SHA256 = "f84220861394f187f365136d41930fd3d7b4a6563ea63f27f21156d7a59cf962"
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
BLOCK_SHA256 = "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
AGGREGATE_XML_SHA256 = "23729317c1bb05eb8c1789680efe050532e60a85495844162416ac8acb3103b6"
AGGREGATE_CSV_SHA256 = "7f36c84cdb948465f26b5e42a5a3327a5af640f3efdd2a75c2960a72e4684b67"
RAW_LOG_SHA256 = "99f3f96cb2495ebb4eeb21b131ed906e4171abe271f3c45442c44e44c9739dc0"
SANITIZED_LOG_SHA256 = "c496ce39b72acd8249f48fa23239f72e9dbcfb61dfc8465ad3f937bb196b2b4e"
LOG_NAME = "00-clean-dual-bdd-aggregate-coverage-attempt-1-passed.log"
EXACT_COMMAND = './mvnw -B -ntp clean verify -Pcoverage -Dtest=CanonicalExplanationEvidenceSpec,CanonicalExplanationHashSpec,CanonicalExplanationIdentifierSpec,CanonicalExplanationOrdinalSpec,CanonicalExplanationTextSpec,CanonicalExplanationValueSpec,CanonicalExplanationViewSpec,CompiledPolicyPersistenceFieldsSpec,CompiledPolicySpec,DiffSpec,DirectRemoteIpAddressSpec,EvidenceSpec,ExternalSubjectKeySpec,GovernanceLimitSetSpec,GroupSpec,LocalLoginAttemptKeySpec,LocalLoginRollingLimiterSpec,NamespacePathSpec,NextSchemaCapabilityCompletenessSpec,ProfileFamilyContinuitySpec,ProfileSelectionSpec,PublicPrimitiveSpec,PullRequestCommentSpec,PullRequestIdSpec,PullRequestSpec,PullRequestStatusSpec,ReasonSpec,RepositoryIdSpec,RepositoryKindSpec,RepositoryNameSpec,RepositoryReadinessMismatchSpec,RepositoryReadinessVerificationSpec,RepositorySpec,RepositoryStateSpec,SemanticEquivalenceVerifierSpec,SemanticParityResultSpec,SemanticPolicyHashSpec,SemanticResultSpec,StrictPolicyYamlValidatorSpec,TransactionEffectSpec,TransactionGroupSpec,ReqRepo005AcceptanceTest,ReqRepo010AcceptanceTest,ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,ReqRepo014AcceptanceTest,ReqRepo015AcceptanceTest,ReqSqlite010AcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never'
EXPECTED_PAYLOADS = sorted([
    LOG_NAME,
    "chronology.json",
    "class-method-coverage.json",
    "coverage-receipt.json",
    "coverage-summary.md",
    "jacoco-class-proof.csv",
    "jacoco-method-proof.csv",
    "no-change-proof.json",
    "sanitization-report.json",
    "source-manifest-bindings.json",
    "test-report-provenance.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation-1.json", "manifest-validation-2.json"]
EXPECTED_COUNTERS = {'instruction': {'covered': 30809, 'missed': 90845, 'total': 121654, 'percent': 25.33}, 'branch': {'covered': 1713, 'missed': 7625, 'total': 9338, 'percent': 18.34}, 'line': {'covered': 6545, 'missed': 19018, 'total': 25563, 'percent': 25.6}, 'complexity': {'covered': 1678, 'missed': 7622, 'total': 9300, 'percent': 18.04}, 'method': {'covered': 1200, 'missed': 3404, 'total': 4604, 'percent': 26.06}, 'class': {'covered': 342, 'missed': 563, 'total': 905, 'percent': 37.79}}
EXPECTED_STEPS = [24, 56, 50, 60, 65, 65, 16, 26, 61]
PRIVATE_PATH = re.compile(rb"/(?:ho" + b"me|root|tmp|var/tmp)/")
UUID_LITERAL = re.compile(rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b")
RAW_FINGERPRINT = re.compile(rb"(?i)SHA256:[0-9a-f]{64}\b")
ENCODED_HOSTED_IDENTITY = re.compile(rb"\b[A-Za-z0-9_-]{40,}\.git\b")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
AUTHORIZATION = re.compile(rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.I)
CREDENTIAL = re.compile(rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)\s*[=:]\s*[^\s,;]+", re.I)
PHC = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
TRAILING = re.compile(rb"[ \t]+(?=\n|\Z)")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def add(findings: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    item = {"path": path, "rule": rule}
    if detail:
        item["detail"] = detail
    findings.append(item)


def require(condition: bool, findings: list[dict[str, str]], path: str,
            rule: str, detail: str = "") -> None:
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


def safe_relative(value: str) -> bool:
    path = PurePosixPath(value)
    return not path.is_absolute() and ".." not in path.parts


def git_text(*args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=PROJECT_ROOT, text=True).strip()


def scan_text(name: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError as failure:
        add(findings, name, "UTF8", str(failure))
        return
    patterns = {
        "PRIVATE_PATH": PRIVATE_PATH.search(data),
        "RAW_UUID": UUID_LITERAL.search(data),
        "RAW_FINGERPRINT": RAW_FINGERPRINT.search(data),
        "ENCODED_HOSTED_IDENTITY": ENCODED_HOSTED_IDENTITY.search(data),
        "JDBC_URL": JDBC_URL.search(data),
        "AUTHORIZATION": AUTHORIZATION.search(data),
        "CREDENTIAL": CREDENTIAL.search(data),
        "PHC": PHC.search(data),
        "PRIVATE_KEY": (b"-----BE" + b"GIN PRIVATE KEY-----") in data,
        "ANSI": b"\x1b" in data,
        "CARRIAGE_RETURN": b"\r" in data,
        "NUL": b"\0" in data,
        "TAB": b"\t" in data,
        "TRAILING_WHITESPACE": TRAILING.search(data),
    }
    for rule, match in patterns.items():
        if match:
            add(findings, name, rule)


def validate_git(findings: list[dict[str, str]], expected_files: list[str]) -> None:
    try:
        require(git_text("rev-parse", SOURCE_COMMIT + "^{tree}") == SOURCE_TREE,
                findings, "git", "SOURCE_TREE")
        subprocess.check_call(["git", "merge-base", "--is-ancestor", SOURCE_COMMIT, "HEAD"],
                              cwd=PROJECT_ROOT, stdout=subprocess.DEVNULL,
                              stderr=subprocess.DEVNULL)
        head = git_text("rev-parse", "HEAD")
        changed = [path for path in git_text("diff", "--name-only", SOURCE_COMMIT, "HEAD").splitlines() if path]
        require(all(path.startswith(REPORT_PREFIX) for path in changed),
                findings, "git", "COMMIT_SCOPE", ",".join(changed))
        status = subprocess.check_output(
            ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
            cwd=PROJECT_ROOT).decode("utf-8", errors="replace")
        status_paths = [item[3:] for item in status.split("\0") if item]
        require(all(path.startswith(REPORT_PREFIX) for path in status_paths),
                findings, "git", "WORKTREE_SCOPE", ",".join(status_paths))
        if head == SOURCE_COMMIT:
            require(not changed and status_paths, findings, "git", "PRECOMMIT_SCOPE")
        else:
            parents = git_text("rev-list", "--parents", "-n", "1", "HEAD").split()
            require(len(parents) == 2 and parents[1] == SOURCE_COMMIT,
                    findings, "git", "POSTCOMMIT_PARENT")
            require(sorted(changed) == sorted(REPORT_PREFIX + name for name in expected_files),
                    findings, "git", "POSTCOMMIT_FILE_SET")
            require(not status_paths, findings, "git", "POSTCOMMIT_CLEAN")
        diff_check = subprocess.run(["git", "diff", "--check"], cwd=PROJECT_ROOT,
                                    text=True, stdout=subprocess.PIPE,
                                    stderr=subprocess.STDOUT)
        require(diff_check.returncode == 0, findings, "git", "DIFF_CHECK",
                diff_check.stdout.strip())
    except (OSError, subprocess.CalledProcessError) as failure:
        add(findings, "git", "GIT_BOUNDARY", str(failure))


def validate_manifest(findings: list[dict[str, str]]) -> tuple[bytes, list[dict[str, object]]]:
    path = BASE / "manifest.json"
    try:
        data = path.read_bytes()
        manifest = json.loads(data)
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, "manifest.json", "MANIFEST", str(failure))
        return b"", []
    require(manifest.get("schemaVersion") == 1
            and manifest.get("requirementId") == "REQ-REPO-015"
            and manifest.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and manifest.get("result") == "PASS_WITH_GAPS",
            findings, "manifest.json", "HEADER")
    source = manifest.get("source", {})
    require(isinstance(source, dict)
            and source.get("commit") == SOURCE_COMMIT
            and source.get("tree") == SOURCE_TREE
            and source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and source.get("aggregateXmlSha256") == AGGREGATE_XML_SHA256,
            findings, "manifest.json", "SOURCE")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    entries = manifest.get("entries", [])
    require(isinstance(entries, list), findings, "manifest.json", "ENTRIES")
    if not isinstance(entries, list):
        return data, []
    paths = [item.get("path") for item in entries if isinstance(item, dict)]
    require(paths == EXPECTED_PAYLOADS, findings, "manifest.json", "ENTRY_SET")
    for item in entries:
        if not isinstance(item, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = item.get("path")
        require(isinstance(name, str) and safe_relative(name), findings,
                str(name), "SAFE_PATH")
        if not isinstance(name, str) or not safe_relative(name):
            continue
        payload = BASE / name
        require(payload.is_file() and not payload.is_symlink(), findings,
                name, "REGULAR_FILE")
        if payload.is_file():
            content = payload.read_bytes()
            require(item.get("sha256") == sha256(content), findings, name, "SHA256")
            require(item.get("bytes") == len(content), findings, name, "BYTES")
            require(item.get("lfLines") == content.count(b"\n"), findings, name, "LINES")
    allowed = set(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    actual = {item.name for item in BASE.iterdir() if item.is_file()}
    require(set(EXPECTED_PAYLOADS + ["manifest.json"]) <= actual <= allowed,
            findings, ".", "FILE_SET", ",".join(sorted(actual)))
    return data, entries


def counter_matches(value: object, expected: dict[str, tuple[int, int]]) -> bool:
    if not isinstance(value, dict):
        return False
    for name, pair in expected.items():
        item = value.get(name)
        if not isinstance(item, dict) or (item.get("covered"), item.get("total")) != pair:
            return False
    return True


def validate_receipt(findings: list[dict[str, str]]) -> None:
    receipt = load_json("coverage-receipt.json", findings)
    require(receipt.get("result") == "PASS_WITH_GAPS"
            and receipt.get("coverageCommand") == EXACT_COMMAND
            and receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_COVERAGE",
            findings, "coverage-receipt.json", "HEADER")
    attempts = receipt.get("attempts", [])
    require(isinstance(attempts, list) and len(attempts) == 1,
            findings, "coverage-receipt.json", "SINGLE_ATTEMPT")
    if isinstance(attempts, list) and len(attempts) == 1:
        attempt = attempts[0]
        require(attempt.get("ordinal") == 1 and attempt.get("onlyAttempt") is True
                and attempt.get("retryCount") == 0 and attempt.get("mavenExit") == 0
                and attempt.get("cleanInvocation") is True
                and attempt.get("aggregateReportGenerated") is True
                and attempt.get("cleanGoalExecutions") == 26
                and attempt.get("reactor", {}).get("success") == 27,
                findings, "coverage-receipt.json", "ATTEMPT")
        require(attempt.get("rawCapture", {}).get("sha256") == RAW_LOG_SHA256
                and attempt.get("sanitizedLog", {}).get("sha256") == SANITIZED_LOG_SHA256,
                findings, "coverage-receipt.json", "LOG_BINDING")
    tests = receipt.get("successfulTestEvidence", {})
    require(tests.get("javaspec", {}).get("specificationClasses") == 41
            and tests.get("javaspec", {}).get("examples") == 179
            and tests.get("cucumber", {}).get("scenarios") == 9
            and tests.get("cucumber", {}).get("sourceSteps") == 414
            and tests.get("cucumber", {}).get("passingExecutionsIncludingTaggedAfterHooks") == 423,
            findings, "coverage-receipt.json", "TEST_TOTALS")
    aggregate = receipt.get("aggregateReport", {})
    require(aggregate.get("counters") == EXPECTED_COUNTERS
            and aggregate.get("xml", {}).get("sha256") == AGGREGATE_XML_SHA256
            and aggregate.get("csv", {}).get("sha256") == AGGREGATE_CSV_SHA256
            and aggregate.get("productionBundles") == 24
            and aggregate.get("executionDataFilesLoaded") == 7,
            findings, "coverage-receipt.json", "AGGREGATE")
    focus = receipt.get("focusCoverage", {})
    require(counter_matches(focus.get("completionTransaction"),
                            {"instruction": (741, 839), "branch": (49, 88),
                              "line": (197, 230), "method": (24, 25)})
            and counter_matches(focus.get("requireExactCreatorGrants"),
                                {"instruction": (70, 70), "branch": (4, 4),
                                  "line": (17, 17), "method": (1, 1)}),
            findings, "coverage-receipt.json", "FOCUS_COUNTERS")
    authority = receipt.get("authorityBoundary", {})
    require(authority.get("sourceCommit") == SOURCE_COMMIT
            and authority.get("sourceTree") == SOURCE_TREE
            and authority.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and authority.get("technicalValidationSha256") == TECHNICAL_VALIDATION_SHA256
            and authority.get("productionModified") is False
            and authority.get("pomModified") is False
            and authority.get("schemaModified") is False
            and authority.get("configurationModified") is False
            and authority.get("gherkinModified") is False
            and authority.get("technicalV3Modified") is False,
            findings, "coverage-receipt.json", "AUTHORITY")
    toolchain = receipt.get("toolchainDisclosure", {})
    require(toolchain.get("runtimeJavaSpecification") == 25
            and toolchain.get("mavenCompilerRelease") == 21
            and toolchain.get("observedProductionClassMajorVersion") == 65,
            findings, "coverage-receipt.json", "JAVA_DISCLOSURE")
    require(len(receipt.get("honestGaps", [])) >= 7
            and len(receipt.get("scopeExclusions", [])) >= 5,
            findings, "coverage-receipt.json", "HONEST_GAPS")


def find_method(matrix: dict[str, object], class_name: str, method_name: str) -> list[dict[str, object]]:
    classes = matrix.get("classes", [])
    for item in classes if isinstance(classes, list) else []:
        if isinstance(item, dict) and item.get("class") == class_name:
            methods = item.get("methods", [])
            return [method for method in methods if isinstance(method, dict)
                    and method.get("name") == method_name]
    return []


def validate_matrix(findings: list[dict[str, str]]) -> None:
    matrix = load_json("class-method-coverage.json", findings)
    report = matrix.get("aggregateReport", {})
    require(matrix.get("result") == "PASS_WITH_GAPS"
            and report.get("counters") == EXPECTED_COUNTERS
            and report.get("xml", {}).get("sha256") == AGGREGATE_XML_SHA256
            and report.get("csv", {}).get("sha256") == AGGREGATE_CSV_SHA256
            and len(report.get("bundles", [])) == 24
            and len(matrix.get("classes", [])) == 10,
            findings, "class-method-coverage.json", "AGGREGATE")
    completion = "works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction"
    methods = find_method(matrix, completion, "requireExactCreatorGrants")
    require(len(methods) == 1 and counter_matches(methods[0].get("counters"),
            {"instruction": (70, 70), "branch": (4, 4), "line": (17, 17), "method": (1, 1)}),
            findings, "class-method-coverage.json", "CREATOR_GRANTS")
    reconciler = "works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler"
    batch = find_method(matrix, reconciler, "reconcileBatch")
    require(len(batch) == 1 and counter_matches(batch[0].get("counters"),
            {"instruction": (0, 27), "branch": (0, 4), "line": (0, 6), "method": (0, 1)}),
            findings, "class-method-coverage.json", "BATCH_GAP")
    derived = matrix.get("derivedProofs", {})
    for key, name in (("classCsv", "jacoco-class-proof.csv"),
                      ("methodCsv", "jacoco-method-proof.csv")):
        item = derived.get(key, {})
        path = BASE / name
        require(item.get("sha256") == sha256(path.read_bytes()), findings,
                name, "DERIVED_PROOF_BINDING")


def validate_test_provenance(findings: list[dict[str, str]]) -> None:
    evidence = load_json("test-report-provenance.json", findings)
    java = evidence.get("javaspec", {})
    cucumber = evidence.get("cucumber", {})
    correlation = evidence.get("correlation", {})
    require(java.get("specificationClasses") == 41 and java.get("examples") == 179
            and java.get("failures") == 0 and java.get("errors") == 0
            and len(java.get("reports", [])) == 41,
            findings, "test-report-provenance.json", "JAVASPEC")
    require(cucumber.get("scenarios") == 9 and cucumber.get("sourceSteps") == 414
            and cucumber.get("passingExecutionsIncludingTaggedAfterHooks") == 423
            and len(cucumber.get("runners", [])) == 9
            and cucumber.get("surefireAggregateConsole", {}).get("tests") == 1278
            and cucumber.get("xmlDiscoveryReportSum", {}).get("tests") == 2016,
            findings, "test-report-provenance.json", "CUCUMBER")
    require(correlation.get("result") == "PASS"
            and correlation.get("javaspecReportDataCorrelated") is True
            and correlation.get("cucumberReportDataCorrelated") is True
            and correlation.get("loadedExecutionDataFiles") == 7
            and correlation.get("analyzedProductionBundles") == 24,
            findings, "test-report-provenance.json", "CORRELATION")
    require(len(evidence.get("executionData", [])) == 7,
            findings, "test-report-provenance.json", "EXEC_DATA")
    toolchain = evidence.get("toolchain", {})
    require(toolchain.get("javaRuntimeVersion") == "25.0.3+9-LTS-jvmci-b01"
            and toolchain.get("mavenCompilerRelease") == 21
            and toolchain.get("observedProductionClassMajorVersion") == 65
            and toolchain.get("mavenWrapper") == "3.9.11",
            findings, "test-report-provenance.json", "TOOLCHAIN")
    for section in (java.get("reports", []), cucumber.get("runners", []),
                    evidence.get("executionData", []), evidence.get("aggregateReports", [])):
        for item in section if isinstance(section, list) else []:
            if not isinstance(item, dict):
                continue
            relative = item.get("path")
            if isinstance(relative, str) and safe_relative(relative):
                path = PROJECT_ROOT / relative
                if path.is_file():
                    data = path.read_bytes()
                    require(item.get("sha256") == sha256(data)
                            and item.get("bytes") == len(data), findings,
                            relative, "PRESENT_OBSERVATION_ARTIFACT")


def validate_sources(findings: list[dict[str, str]]) -> None:
    bindings = load_json("source-manifest-bindings.json", findings)
    technical = bindings.get("technicalV3", {})
    authority = bindings.get("authority", {})
    require(bindings.get("sourceInventoryCount") == len(bindings.get("sourceInventory", []))
            and bindings.get("sourceInventoryCount") == 69,
            findings, "source-manifest-bindings.json", "INVENTORY_COUNT")
    require(technical.get("manifestSha256") == TECHNICAL_MANIFEST_SHA256
            and technical.get("validatorSha256") == TECHNICAL_VALIDATOR_SHA256
            and technical.get("validationReceiptSha256") == TECHNICAL_VALIDATION_SHA256
            and technical.get("observedPreCoverageValidatorOutputSha256") == TECHNICAL_VALIDATION_SHA256
            and technical.get("immutable") is True,
            findings, "source-manifest-bindings.json", "TECHNICAL_V3")
    require(authority.get("baseline", {}).get("sha256") == BASELINE_SHA256
            and authority.get("feature", {}).get("sha256") == FEATURE_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("sha256") == BLOCK_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("sourceSteps") == 64
            and authority.get("reqRepo015ScenarioBlock", {}).get("declaredStatus") == "not-implemented",
            findings, "source-manifest-bindings.json", "AUTHORITY")
    inventory = bindings.get("sourceInventory", [])
    for item in inventory if isinstance(inventory, list) else []:
        if not isinstance(item, dict):
            add(findings, "source-manifest-bindings.json", "SOURCE_ENTRY")
            continue
        relative = item.get("path")
        require(isinstance(relative, str) and safe_relative(relative), findings,
                str(relative), "SAFE_SOURCE_PATH")
        if not isinstance(relative, str) or not safe_relative(relative):
            continue
        path = PROJECT_ROOT / relative
        require(path.is_file() and not path.is_symlink(), findings, relative, "SOURCE_FILE")
        if path.is_file():
            data = path.read_bytes()
            require(item.get("sha256") == sha256(data)
                    and item.get("bytes") == len(data), findings, relative, "SOURCE_HASH")
    require(sha256((PROJECT_ROOT / TECHNICAL_MANIFEST).read_bytes()) == TECHNICAL_MANIFEST_SHA256,
            findings, TECHNICAL_MANIFEST, "IMMUTABLE_TECHNICAL_MANIFEST")


def validate_no_change(findings: list[dict[str, str]]) -> None:
    proof = load_json("no-change-proof.json", findings)
    require(proof.get("result") == "PASS"
            and proof.get("source", {}).get("commit") == SOURCE_COMMIT
            and proof.get("source", {}).get("tree") == SOURCE_TREE
            and proof.get("preAttempt", {}).get("worktreeClean") is True
            and proof.get("postAttemptBeforeBundle", {}).get("worktreeClean") is True
            and proof.get("postAttemptBeforeBundle", {}).get("mavenExit") == 0
            and all(value == 0 for value in proof.get("prohibitedChangesByCoverageSlice", {}).values())
            and proof.get("modifiedProductionMethodCoverage", {}).get("modifiedProductionMethodCount") == 0,
            findings, "no-change-proof.json", "NO_CHANGE")


def validate_chronology_and_sanitization(findings: list[dict[str, str]]) -> None:
    chronology = load_json("chronology.json", findings)
    events = chronology.get("events", [])
    require(chronology.get("coverageAttemptCount") == 1
            and chronology.get("coverageRetryCount") == 0
            and chronology.get("retryPerformed") is False
            and isinstance(events, list) and len(events) == 7
            and [event.get("sequence") for event in events] == list(range(1, 8)),
            findings, "chronology.json", "CHRONOLOGY")
    report = load_json("sanitization-report.json", findings)
    log = report.get("log", {})
    require(report.get("result") == "PASS"
            and report.get("scan", {}).get("findingCount") == 0
            and report.get("rawCaptureCommitted") is False
            and report.get("privateStagingPathRetained") is False
            and log.get("inputSha256") == RAW_LOG_SHA256
            and log.get("outputSha256") == SANITIZED_LOG_SHA256
            and log.get("inputLfLines") == log.get("outputLfLines") == 2110
            and all(value == 0 for value in log.get("scan", {}).values()),
            findings, "sanitization-report.json", "SANITIZATION")


def validate_log(findings: list[dict[str, str]]) -> None:
    try:
        text = (BASE / LOG_NAME).read_text(encoding="utf-8", errors="strict")
    except (OSError, UnicodeDecodeError) as failure:
        add(findings, LOG_NAME, "READ", str(failure))
        return
    require(text.count("[INFO] BUILD SUCCESS") == 1
            and "[INFO] BUILD FAILURE" not in text
            and text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26
            and len(re.findall(r"^\[INFO\] Running spec\..*Spec$", text, re.MULTILINE)) == 41
            and text.count("1 scenarios (1 passed)") == 9
            and "[WARNING] Tests run: 1278, Failures: 0, Errors: 0, Skipped: 1269" in text
            and "[INFO] Total time:  01:59 min" in text,
            findings, LOG_NAME, "RESULT_TOTALS")
    observed_steps = [int(value) for value in re.findall(
        r"^(\d+) steps \(\d+ passed\)$", text, re.MULTILINE)]
    require(observed_steps == EXPECTED_STEPS, findings, LOG_NAME, "CUCUMBER_STEPS")
    require(text.count("Loading execution data file [PROJECT_ROOT]/") == 7
            and text.count("Analyzed bundle '") == 24
            and "Magrathea Git :: aggregate coverage report ......... SUCCESS" in text,
            findings, LOG_NAME, "CROSS_MODULE")


def validate_summary(findings: list[dict[str, str]]) -> None:
    try:
        text = (BASE / "coverage-summary.md").read_text(encoding="utf-8", errors="strict")
    except (OSError, UnicodeDecodeError) as failure:
        add(findings, "coverage-summary.md", "READ", str(failure))
        return
    required = [
        "`PASS_WITH_GAPS`", SOURCE_COMMIT, SOURCE_TREE, TECHNICAL_MANIFEST_SHA256,
        TECHNICAL_VALIDATION_SHA256, AGGREGATE_XML_SHA256, AGGREGATE_CSV_SHA256,
        "41 specification classes / 179 examples", "**9** | **414** | **423**",
        "30,809", "121,654", "requireExactCreatorGrants", "70/70 instructions",
        "4/4 branches", "reconcileBatch", "Java 25.0.3", "release 21",
        "no public-interface", "end-to-end", "deployed", "Exactly one clean",
    ]
    require(all(value in text for value in required), findings,
            "coverage-summary.md", "SUMMARY_FACTS")


def validate_scans(findings: list[dict[str, str]]) -> int:
    scan_findings: list[dict[str, str]] = []
    for name in EXPECTED_PAYLOADS + ["manifest.json"]:
        path = BASE / name
        if not path.is_file():
            continue
        require(not path.is_symlink(), scan_findings, name, "NO_SYMLINK")
        scan_text(name, path.read_bytes(), scan_findings)
    findings.extend(scan_findings)
    return len(scan_findings)


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest_bytes, entries = validate_manifest(findings)
    expected_files = EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS
    validate_git(findings, expected_files)
    validate_receipt(findings)
    validate_matrix(findings)
    validate_test_provenance(findings)
    validate_sources(findings)
    validate_no_change(findings)
    validate_chronology_and_sanitization(findings)
    validate_log(findings)
    validate_summary(findings)
    scan_count = validate_scans(findings)
    canonical_entries = json.dumps(entries, sort_keys=True, separators=(",", ":")).encode("utf-8")
    entry_map = {item.get("path"): item for item in entries if isinstance(item, dict)}
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-015",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS" if not findings else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes) if manifest_bytes else "UNAVAILABLE",
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "sourceCommit": SOURCE_COMMIT,
        "sourceTree": SOURCE_TREE,
        "technicalManifestSha256": TECHNICAL_MANIFEST_SHA256,
        "aggregateReportSha256": AGGREGATE_XML_SHA256,
        "coverageReceiptSha256": entry_map.get("coverage-receipt.json", {}).get("sha256", "UNAVAILABLE"),
        "classMethodProofSha256": entry_map.get("class-method-coverage.json", {}).get("sha256", "UNAVAILABLE"),
        "sanitizationScan": {
            "filesScanned": len(EXPECTED_PAYLOADS) + 1,
            "findingCount": scan_count,
            "result": "PASS" if scan_count == 0 else "FAIL",
        },
        "violations": findings,
    }
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
