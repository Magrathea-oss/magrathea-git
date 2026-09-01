#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-014 aggregate coverage evidence bundle."""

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
REPORT_PREFIX = "docs/reports/req-repo-014-reservation-owner-mismatch-coverage/"
SOURCE_COMMIT = "c9969d60091f5ae88c3ccd55d6b91d522af56eec"
SOURCE_TREE = "50dce4455b93733efaec75d12f718e76e82052e2"
BASELINE_ID = "BL-REPOSITORY-RECONCILIATION-RESERVATION-OWNER-MISMATCH-v1"
BASELINE_SHA256 = "4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2"
FEATURE_SHA256 = "adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de"
BLOCK_SHA256 = "4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb"
TECHNICAL_MANIFEST_SHA256 = "97e1091b6b437aa3a8de0c99ce5c58e67eced131223bb0f68cbf6ed622493a36"
TECHNICAL_VALIDATION_SHA256 = "c986c4f7cae801c863c486cfe162e9823cf6d01b5cc8a97614fdbad0a7d88412"
AGGREGATE_XML_SHA256 = "e6c353b0020a8a2d99fadd98f71f4b63c98119c6ed23eccf093bfa6289a5643a"
LOG_1 = "00-clean-dual-bdd-aggregate-coverage-attempt-1-failed.log"
LOG_2 = "01-clean-dual-bdd-aggregate-coverage-attempt-2-passed.log"
EXPECTED_ENTRIES = sorted([
    LOG_1,
    LOG_2,
    "class-method-coverage.json",
    "coverage-receipt.json",
    "coverage-summary.md",
    "provenance.json",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
EXPECTED_PAYLOADS = {
    LOG_1: (418996, 2184, "397a68c45fbd46e9d98c41aebfee0a222c1b7f16515094505bb38bdbf09154e1"),
    LOG_2: (416323, 2179, "e06476bb221492ea3e33027953cfcd185aa8883031eaaa79ee2b2ca3530b38b7"),
    "class-method-coverage.json": (81370, 2969, "9dd5984ddae9290164fcbcfc9ff61ccd010072fa782d9fa351db222f6c511887"),
    "coverage-receipt.json": (21084, 563, "0363902df225202e925f857ae3ce3ff64a0987ce7d807115bb1e99dce12b0aed"),
    "coverage-summary.md": (13468, 165, "407033959f475a0c6f98ace7ebb753aef8f029ae320c45ff2e4a5ad0e2dfd35e"),
    "provenance.json": (33832, 760, "ad0fecc1fe52b0061bdd6becac7378260ba4439bb701ffa55b6914b2e1e70eb4"),
    "sanitization-report.json": (3927, 106, "7fe31c9c8d0c73cb281c93b3feccdea5faa6a076df1618b3d126093390fd885d"),
}
JAVASPEC = [
    "CanonicalExplanationEvidenceSpec", "CanonicalExplanationHashSpec",
    "CanonicalExplanationIdentifierSpec", "CanonicalExplanationOrdinalSpec",
    "CanonicalExplanationTextSpec", "CanonicalExplanationValueSpec",
    "CanonicalExplanationViewSpec", "CompiledPolicySpec", "DiffSpec",
    "DirectRemoteIpAddressSpec", "EvidenceSpec", "ExternalSubjectKeySpec",
    "GovernanceLimitSetSpec", "GroupSpec", "LocalLoginAttemptKeySpec",
    "LocalLoginRollingLimiterSpec", "NamespacePathSpec",
    "NextSchemaCapabilityCompletenessSpec", "ProfileFamilyContinuitySpec",
    "ProfileSelectionSpec", "PublicPrimitiveSpec", "PullRequestCommentSpec",
    "PullRequestIdSpec", "PullRequestSpec", "PullRequestStatusSpec", "ReasonSpec",
    "RepositoryIdSpec", "RepositoryKindSpec", "RepositoryNameSpec",
    "RepositoryReadinessMismatchSpec", "RepositoryReadinessVerificationSpec",
    "RepositorySpec", "RepositoryStateSpec", "SemanticEquivalenceVerifierSpec",
    "SemanticParityResultSpec", "SemanticPolicyHashSpec", "SemanticResultSpec",
    "TransactionEffectSpec", "TransactionGroupSpec",
]
CUCUMBER = [
    ("ReqRepo005AcceptanceTest", "REQ-REPO-005", 23, 24),
    ("ReqRepo008AcceptanceTest", "REQ-REPO-008", 36, 37),
    ("ReqRepo009AcceptanceTest", "REQ-REPO-009", 39, 40),
    ("ReqRepo010AcceptanceTest", "REQ-REPO-010", 55, 56),
    ("ReqRepo011AcceptanceTest", "REQ-REPO-011", 39, 40),
    ("ReqRepo012AcceptanceTest", "REQ-REPO-012", 49, 50),
    ("ReqRepo013AcceptanceTest", "REQ-REPO-013", 59, 60),
    ("ReqRepo014AcceptanceTest", "REQ-REPO-014", 64, 65),
    ("ReqSqlite011AcceptanceTest", "REQ-SQLITE-011", 25, 26),
    ("ReqSqlite013AcceptanceTest", "REQ-SQLITE-013", 60, 61),
]
EXACT_COMMAND = (
    "./mvnw -B -ntp clean verify -Pcoverage -Dtest="
    + ",".join(JAVASPEC + [row[0] for row in CUCUMBER])
    + " -Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never"
)
EXPECTED_AGGREGATE_COUNTERS = {
    "instruction": {"covered": 26395, "missed": 95259, "percent": 21.7, "total": 121654},
    "branch": {"covered": 1422, "missed": 7916, "percent": 15.23, "total": 9338},
    "line": {"covered": 5705, "missed": 19858, "percent": 22.32, "total": 25563},
    "complexity": {"covered": 1558, "missed": 7742, "percent": 16.75, "total": 9300},
    "method": {"covered": 1126, "missed": 3478, "percent": 24.46, "total": 4604},
    "class": {"covered": 331, "missed": 574, "percent": 36.57, "total": 905},
}
EXPECTED_CLASS_COUNTERS = {
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction":
        {"instruction": (736, 839), "branch": (48, 88), "line": (195, 230), "method": (24, 25)},
    "works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase":
        {"instruction": (153, 153), "branch": (2, 2), "line": (29, 29), "method": (12, 12)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqlitePendingOnlineVanillaRepositoryReconciliationAdapter":
        {"instruction": (103, 128), "branch": (9, 16), "line": (26, 35), "method": (6, 6)},
    "works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler":
        {"instruction": (76, 81), "branch": (4, 6), "line": (18, 19), "method": (6, 6)},
    "works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle":
        {"instruction": (297, 341), "branch": (26, 40), "line": (83, 93), "method": (17, 19)},
    "works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl":
        {"instruction": (43, 46), "branch": (1, 2), "line": (10, 11), "method": (5, 5)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteCurrentGroupPermissionAccess":
        {"instruction": (128, 143), "branch": (11, 16), "line": (32, 35), "method": (4, 4)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter":
        {"instruction": (557, 2967), "branch": (13, 216), "line": (144, 736), "method": (27, 98)},
    "works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl":
        {"instruction": (44, 49), "branch": (1, 2), "line": (9, 10), "method": (4, 4)},
    "works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter":
        {"instruction": (335, 455), "branch": (30, 54), "line": (84, 111), "method": (15, 19)},
}
EXPECTED_METHOD_COUNTERS = {
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction", "complete"):
        {"instruction": (10, 10), "line": (2, 2), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction", "executeCompletion"):
        {"instruction": (75, 91), "branch": (2, 4), "line": (25, 31), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction", "requireExactRecoveryAggregate"):
        {"instruction": (97, 103), "branch": (9, 16), "line": (26, 28), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction", "requireExactReservation"):
        {"instruction": (83, 83), "branch": (10, 14), "line": (20, 20), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction", "rollbackPreservingOriginalFailure"):
        {"instruction": (4, 8), "line": (3, 5), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase", "execute"):
        {"instruction": (22, 22), "line": (6, 6), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase", "lambda$authorize$2"):
        {"instruction": (12, 12), "branch": (2, 2), "line": (3, 3), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqlitePendingOnlineVanillaRepositoryReconciliationAdapter", "queryNextCandidate"):
        {"instruction": (44, 49), "branch": (6, 10), "line": (9, 10), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler", "reconcileOnce"):
        {"instruction": (11, 11), "line": (2, 2), "method": (1, 1)},
    ("works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle", "classifyCycleOutcome"):
        {"instruction": (25, 25), "branch": (6, 6), "line": (8, 8), "method": (1, 1)},
    ("works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl", "resolveCurrentPrincipalCapabilities"):
        {"instruction": (21, 24), "branch": (1, 2), "line": (6, 7), "method": (1, 1)},
    ("works.magrathea.git.namespace.catalog.infrastructure.SqliteCurrentGroupPermissionAccess", "findExact"):
        {"instruction": (64, 69), "branch": (5, 8), "line": (16, 17), "method": (1, 1)},
}

PRIVATE_PATH = re.compile(rb"/(?:(?:ho" + b"me)|root|tmp|var/tmp)/")
UUID_LITERAL = re.compile(
    rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b"
)
RAW_FINGERPRINT = re.compile(rb"(?i)SHA256:[0-9a-f]{64}\b")
ENCODED_HOSTED_IDENTITY = re.compile(rb"\b[A-Za-z0-9_-]{40,}\.git\b")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
AUTHORIZATION = re.compile(rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.I)
CREDENTIAL = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)\s*[=:]\s*[^\s,;]+",
    re.I,
)
PHC = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def safe_relative(value: str) -> bool:
    path = PurePosixPath(value)
    return not path.is_absolute() and ".." not in path.parts


def git_text(*args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=PROJECT_ROOT, text=True).strip()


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


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError as failure:
        add(findings, label, "UTF8", str(failure))
        return
    scans = {
        "PRIVATE_PATH": PRIVATE_PATH.search(data),
        "RAW_UUID": UUID_LITERAL.search(data),
        "RAW_FINGERPRINT": RAW_FINGERPRINT.search(data),
        "ENCODED_HOSTED_IDENTITY": ENCODED_HOSTED_IDENTITY.search(data),
        "JDBC_URL": JDBC_URL.search(data),
        "AUTHORIZATION": AUTHORIZATION.search(data),
        "CREDENTIAL": CREDENTIAL.search(data),
        "PHC": PHC.search(data),
        "ANSI": b"\x1b" in data,
        "CARRIAGE_RETURN": b"\r" in data,
        "TAB": b"\t" in data,
        "TRAILING_WHITESPACE": TRAILING_WHITESPACE.search(data),
    }
    for rule, match in scans.items():
        if match:
            add(findings, label, rule)


def validate_git_boundary(findings: list[dict[str, str]]) -> None:
    try:
        require(git_text("rev-parse", f"{SOURCE_COMMIT}^{{tree}}") == SOURCE_TREE,
                findings, ".", "SOURCE_TREE")
        subprocess.check_call(
            ["git", "merge-base", "--is-ancestor", SOURCE_COMMIT, "HEAD"],
            cwd=PROJECT_ROOT, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        )
        changed = git_text("diff", "--name-only", SOURCE_COMMIT, "HEAD")
        for path in changed.splitlines():
            require(path.startswith(REPORT_PREFIX), findings, path, "COMMIT_SCOPE")
        status = subprocess.check_output(
            ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
            cwd=PROJECT_ROOT,
        ).decode("utf-8", errors="replace")
        for item in status.split("\0"):
            if not item:
                continue
            path = item[3:] if len(item) > 3 else ""
            require(path.startswith(REPORT_PREFIX), findings,
                    path or ".", "WORKTREE_SCOPE")
    except (OSError, subprocess.CalledProcessError) as failure:
        add(findings, ".", "GIT_BOUNDARY", str(failure))


def validate_manifest(findings: list[dict[str, str]]) -> tuple[bytes, list[dict[str, object]]]:
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, "manifest.json", "MANIFEST_JSON", str(failure))
        return b"", []
    require(isinstance(manifest, dict), findings, "manifest.json", "MANIFEST_OBJECT")
    if not isinstance(manifest, dict):
        return manifest_bytes, []
    require(manifest.get("schemaVersion") == 1
            and manifest.get("requirementId") == "REQ-REPO-014"
            and manifest.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and manifest.get("result") == "PASS_WITH_GAPS",
            findings, "manifest.json", "HEADER")
    source = manifest.get("source", {})
    require(isinstance(source, dict)
            and source.get("commit") == SOURCE_COMMIT
            and source.get("tree") == SOURCE_TREE
            and source.get("baselineSha256") == BASELINE_SHA256
            and source.get("featureSha256") == FEATURE_SHA256
            and source.get("scenarioBlockSha256") == BLOCK_SHA256
            and source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and source.get("aggregateReportSha256") == AGGREGATE_XML_SHA256,
            findings, "manifest.json", "SOURCE")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    entries = manifest.get("entries", [])
    require(isinstance(entries, list), findings, "manifest.json", "ENTRIES")
    if not isinstance(entries, list):
        return manifest_bytes, []
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_ENTRIES, findings, "manifest.json", "ENTRY_SET")
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        value = entry.get("path")
        require(isinstance(value, str) and safe_relative(value), findings,
                str(value), "SAFE_PATH")
        if not isinstance(value, str) or not safe_relative(value):
            continue
        path = BASE / value
        require(path.is_file() and not path.is_symlink(), findings, value, "REGULAR_FILE")
        if path.is_file():
            data = path.read_bytes()
            require(entry.get("sha256") == sha256(data), findings, value, "SHA256")
            require(entry.get("bytes") == len(data), findings, value, "BYTES")
            require(entry.get("lines") == data.count(b"\n"), findings, value, "LINES")
    allowed = set(EXPECTED_ENTRIES + EXPECTED_EXCLUSIONS)
    actual = {path.name for path in BASE.iterdir() if path.is_file()}
    require(actual <= allowed and set(EXPECTED_ENTRIES + ["manifest.json"]) <= actual,
            findings, ".", "FILE_SET")
    return manifest_bytes, entries


def validate_payloads(findings: list[dict[str, str]]) -> None:
    for name, (size, lines, expected_hash) in EXPECTED_PAYLOADS.items():
        path = BASE / name
        require(path.is_file(), findings, name, "MISSING_PAYLOAD")
        if not path.is_file():
            continue
        data = path.read_bytes()
        require(len(data) == size, findings, name, "PINNED_BYTES")
        require(data.count(b"\n") == lines, findings, name, "PINNED_LINES")
        require(sha256(data) == expected_hash, findings, name, "PINNED_SHA256")


def counter_matches(counters: object, expected: dict[str, tuple[int, int]]) -> bool:
    if not isinstance(counters, dict):
        return False
    for name, (covered, total) in expected.items():
        value = counters.get(name)
        if not isinstance(value, dict):
            return False
        if value.get("covered") != covered or value.get("total") != total:
            return False
    return True


def validate_matrix(findings: list[dict[str, str]]) -> None:
    matrix = load_json("class-method-coverage.json", findings)
    require(matrix.get("schemaVersion") == 1
            and matrix.get("requirementId") == "REQ-REPO-014"
            and matrix.get("result") == "PASS_WITH_GAPS",
            findings, "class-method-coverage.json", "HEADER")
    source = matrix.get("source", {})
    report = matrix.get("aggregateReport", {})
    require(isinstance(source, dict) and source.get("commit") == SOURCE_COMMIT
            and source.get("tree") == SOURCE_TREE,
            findings, "class-method-coverage.json", "SOURCE")
    require(isinstance(report, dict)
            and report.get("sha256") == AGGREGATE_XML_SHA256
            and report.get("bytes") == 3496616
            and report.get("counters") == EXPECTED_AGGREGATE_COUNTERS
            and len(report.get("bundles", [])) == 24,
            findings, "class-method-coverage.json", "AGGREGATE")
    classes = matrix.get("classes", [])
    class_map = {item.get("class"): item for item in classes
                 if isinstance(item, dict)} if isinstance(classes, list) else {}
    require(set(class_map) == set(EXPECTED_CLASS_COUNTERS), findings,
            "class-method-coverage.json", "CLASS_SET")
    for class_name, expected in EXPECTED_CLASS_COUNTERS.items():
        item = class_map.get(class_name, {})
        require(counter_matches(item.get("counters"), expected), findings,
                "class-method-coverage.json", "CLASS_COUNTER", class_name)
    for (class_name, method_name), expected in EXPECTED_METHOD_COUNTERS.items():
        methods = class_map.get(class_name, {}).get("methods", [])
        matches = [item for item in methods
                   if isinstance(item, dict) and item.get("name") == method_name]
        require(len(matches) == 1 and counter_matches(matches[0].get("counters"), expected),
                findings, "class-method-coverage.json", "METHOD_COUNTER",
                f"{class_name}#{method_name}")


def validate_receipt(findings: list[dict[str, str]]) -> None:
    receipt = load_json("coverage-receipt.json", findings)
    require(receipt.get("schemaVersion") == 1
            and receipt.get("requirementId") == "REQ-REPO-014"
            and receipt.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and receipt.get("result") == "PASS_WITH_GAPS",
            findings, "coverage-receipt.json", "HEADER")
    require(receipt.get("coverageCommand") == EXACT_COMMAND, findings,
            "coverage-receipt.json", "COMMAND")
    authority = receipt.get("authorityBoundary", {})
    require(isinstance(authority, dict)
            and authority.get("sourceCommit") == SOURCE_COMMIT
            and authority.get("sourceTree") == SOURCE_TREE
            and authority.get("baselineSha256") == BASELINE_SHA256
            and authority.get("featureSha256") == FEATURE_SHA256
            and authority.get("scenarioBlockSha256") == BLOCK_SHA256
            and authority.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and authority.get("technicalValidatorOutputSha256") == TECHNICAL_VALIDATION_SHA256
            and authority.get("technicalValidatorOutputsByteIdentical") is True
            and authority.get("productionModified") is False
            and authority.get("acceptanceTestsOrGherkinModified") is False
            and authority.get("pomOrCoverageConfigurationModified") is False,
            findings, "coverage-receipt.json", "AUTHORITY")
    attempts = receipt.get("attempts", [])
    require(isinstance(attempts, list) and len(attempts) == 2,
            findings, "coverage-receipt.json", "ATTEMPTS")
    if isinstance(attempts, list) and len(attempts) == 2:
        first, second = attempts
        require(first.get("mavenExit") == 1
                and first.get("aggregateReportGenerated") is False
                and first.get("javaspec", {}).get("examplesPassed") == 169
                and first.get("cucumber", {}).get("scenariosFailed") == 2
                and first.get("cucumber", {}).get("reqRepo014", {}).get("executionsPassed") == 65,
                findings, "coverage-receipt.json", "ATTEMPT_1")
        require(second.get("mavenExit") == 0
                and second.get("aggregateReportGenerated") is True
                and second.get("javaspec", {}).get("examplesPassed") == 169
                and second.get("cucumber", {}).get("scenariosPassed") == 10
                and second.get("cucumber", {}).get("executionsPassed") == 459,
                findings, "coverage-receipt.json", "ATTEMPT_2")
    story = receipt.get("boundStoryEvidence", {})
    require(isinstance(story, dict)
            and story.get("firstFullyBoundGreen", {}).get("passingExecutionsIncludingHook") == 65
            and story.get("namedRecoveryMatrix", {}).get("passingExecutionsIncludingHooks") == 459
            and story.get("finalFullReactorPass", {}).get("cucumberScenarios") == 177
            and story.get("finalFullReactorPass", {}).get("cucumberExecutionsIncludingHooks") == 2490
            and story.get("finalFullReactorPass", {}).get("mavenTests") == 16502
            and story.get("causality") == "UNKNOWN"
            and story.get("independenceClaimed") is False,
            findings, "coverage-receipt.json", "STORY_BINDING")
    tests = receipt.get("successfulTestEvidence", {})
    require(isinstance(tests, dict)
            and tests.get("javaspec", {}).get("specificationClasses") == 39
            and tests.get("javaspec", {}).get("examples") == 169
            and tests.get("cucumber", {}).get("scenarios") == 10
            and tests.get("cucumber", {}).get("sourceSteps") == 449
            and tests.get("cucumber", {}).get("passingExecutions") == 459,
            findings, "coverage-receipt.json", "TEST_COUNTS")
    aggregate = receipt.get("aggregateReport", {})
    correlation = aggregate.get("crossModuleCorrelation", {}) if isinstance(aggregate, dict) else {}
    require(isinstance(aggregate, dict)
            and aggregate.get("counters") == EXPECTED_AGGREGATE_COUNTERS
            and aggregate.get("xml", {}).get("sha256") == AGGREGATE_XML_SHA256
            and len(aggregate.get("bundles", [])) == 24
            and correlation.get("javaspecReportDataCorrelated") is True
            and correlation.get("cucumberReportDataCorrelated") is True
            and correlation.get("result") == "PASS_WITH_KNOWN_CHILD_JVM_GAP",
            findings, "coverage-receipt.json", "AGGREGATE")
    matrix = receipt.get("classMethodMatrix", {})
    require(isinstance(matrix, dict)
            and matrix.get("sha256") == EXPECTED_PAYLOADS["class-method-coverage.json"][2]
            and matrix.get("classCount") == 10,
            findings, "coverage-receipt.json", "MATRIX_BINDING")
    modified = receipt.get("modifiedProductionMethodCoverage", {})
    require(isinstance(modified, dict)
            and modified.get("modifiedProductionMethodCount") == 0
            and modified.get("zeroCoveredModifiedProductionMethodCount") == 0
            and modified.get("productionMethodsModifiedByThisCoverageSlice") == []
            and modified.get("modifiedProductionMethodsAtZero") == [],
            findings, "coverage-receipt.json", "NO_MODIFIED_PRODUCTION_METHOD")
    require(len(receipt.get("scopeExclusions", [])) >= 6
            and len(receipt.get("honestGaps", [])) >= 6
            and receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_COVERAGE",
            findings, "coverage-receipt.json", "SCOPE_AND_DATASET")


def validate_provenance(findings: list[dict[str, str]]) -> None:
    provenance = load_json("provenance.json", findings)
    require(provenance.get("schemaVersion") == 1
            and provenance.get("requirementId") == "REQ-REPO-014"
            and provenance.get("result") == "PASS_WITH_GAPS"
            and provenance.get("coverageCommand") == EXACT_COMMAND,
            findings, "provenance.json", "HEADER")
    boundary = provenance.get("sourceBoundary", {})
    bindings = provenance.get("authorityBindings", {})
    require(isinstance(boundary, dict)
            and boundary.get("commit") == SOURCE_COMMIT
            and boundary.get("tree") == SOURCE_TREE
            and boundary.get("productionModifiedByCoverage") is False
            and boundary.get("testsOrGherkinModifiedByCoverage") is False
            and boundary.get("pomOrConfigurationModifiedByCoverage") is False,
            findings, "provenance.json", "SOURCE")
    require(isinstance(bindings, dict)
            and bindings.get("baseline", {}).get("sha256") == BASELINE_SHA256
            and bindings.get("feature", {}).get("sha256") == FEATURE_SHA256
            and bindings.get("scenarioBlock", {}).get("sha256") == BLOCK_SHA256
            and bindings.get("technicalEvidence", {}).get("manifestSha256") == TECHNICAL_MANIFEST_SHA256
            and bindings.get("technicalEvidence", {}).get("validatorOutputSha256") == TECHNICAL_VALIDATION_SHA256
            and bindings.get("technicalEvidence", {}).get("validatorRuns") == 2,
            findings, "provenance.json", "BINDINGS")
    source_hashes = provenance.get("sourceHashes", {})
    require(isinstance(source_hashes, dict) and len(source_hashes) == 23,
            findings, "provenance.json", "SOURCE_HASHES")
    if isinstance(source_hashes, dict):
        for relative, expected in source_hashes.items():
            require(isinstance(relative, str) and safe_relative(relative), findings,
                    str(relative), "SAFE_SOURCE_PATH")
            if not isinstance(relative, str) or not safe_relative(relative):
                continue
            path = PROJECT_ROOT / relative
            require(path.is_file() and not path.is_symlink(), findings,
                    relative, "SOURCE_FILE")
            if path.is_file():
                require(sha256(path.read_bytes()) == expected, findings,
                        relative, "SOURCE_SHA256")
    reports = provenance.get("testReportEvidence", {})
    java = reports.get("javaspec", {}) if isinstance(reports, dict) else {}
    cucumber = reports.get("cucumber", {}) if isinstance(reports, dict) else {}
    require(java.get("reportCount") == 39 and java.get("examples") == 169
            and java.get("failures") == 0 and java.get("errors") == 0,
            findings, "provenance.json", "JAVASPEC_REPORTS")
    require(cucumber.get("reportCount") == 10
            and cucumber.get("scenarios") == 10
            and cucumber.get("passingExecutionsIncludingHooks") == 459,
            findings, "provenance.json", "CUCUMBER_REPORTS")
    for section in (java, cucumber):
        for item in section.get("reports", []) if isinstance(section, dict) else []:
            if not isinstance(item, dict):
                add(findings, "provenance.json", "REPORT_ENTRY")
                continue
            relative = item.get("path")
            if isinstance(relative, str) and safe_relative(relative):
                path = PROJECT_ROOT / relative
                if path.is_file():
                    data = path.read_bytes()
                    require(len(data) == item.get("bytes")
                            and sha256(data) == item.get("sha256"),
                            findings, relative, "PRESENT_REPORT_ARTIFACT")
    artifacts = provenance.get("observationArtifacts", [])
    require(isinstance(artifacts, list) and len(artifacts) == 8,
            findings, "provenance.json", "OBSERVATION_ARTIFACTS")
    if isinstance(artifacts, list):
        for item in artifacts:
            if not isinstance(item, dict):
                add(findings, "provenance.json", "ARTIFACT_ENTRY")
                continue
            relative = item.get("path")
            require(item.get("durable") is False and item.get("observationOnly") is True,
                    findings, "provenance.json", "ARTIFACT_LIFETIME")
            if isinstance(relative, str) and safe_relative(relative):
                path = PROJECT_ROOT / relative
                if path.is_file():
                    data = path.read_bytes()
                    require(len(data) == item.get("bytes")
                            and sha256(data) == item.get("sha256"),
                            findings, relative, "PRESENT_OBSERVATION_ARTIFACT")


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json("sanitization-report.json", findings)
    require(report.get("result") == "PASS"
            and report.get("scan", {}).get("result") == "PASS"
            and report.get("scan", {}).get("findingCount") == 0,
            findings, "sanitization-report.json", "RESULT")
    logs = report.get("logs", [])
    require(isinstance(logs, list) and len(logs) == 2,
            findings, "sanitization-report.json", "LOG_COUNT")
    expected = {
        1: (432342, 2184, "7028e3f92805ea41dd56917f3778a6d1b38b04ccef937b9b6b66f8945ff82d62",
            LOG_1, *EXPECTED_PAYLOADS[LOG_1]),
        2: (429958, 2179, "563a34ff788b555c0280d9f50c2db881b83a623f894b4c66db4bb9bbc732aec4",
            LOG_2, *EXPECTED_PAYLOADS[LOG_2]),
    }
    if isinstance(logs, list):
        for item in logs:
            if not isinstance(item, dict) or item.get("attempt") not in expected:
                add(findings, "sanitization-report.json", "LOG_ENTRY")
                continue
            raw_bytes, raw_lines, raw_hash, output, out_bytes, out_lines, out_hash = expected[item["attempt"]]
            require(item.get("inputBytes") == raw_bytes
                    and item.get("inputLfLines") == raw_lines
                    and item.get("inputSha256") == raw_hash
                    and item.get("outputPath") == output
                    and item.get("outputBytes") == out_bytes
                    and item.get("outputLfLines") == out_lines
                    and item.get("outputSha256") == out_hash
                    and item.get("terminalLfRetained") is True
                    and all(value == 0 for value in item.get("scan", {}).values()),
                    findings, "sanitization-report.json", "LOG_BINDING",
                    f"attempt {item.get('attempt')}")


def validate_logs(findings: list[dict[str, str]]) -> None:
    try:
        first = (BASE / LOG_1).read_text(encoding="utf-8", errors="strict")
        second = (BASE / LOG_2).read_text(encoding="utf-8", errors="strict")
    except (OSError, UnicodeDecodeError) as failure:
        add(findings, ".", "LOG_READ", str(failure))
        return
    require(first.count("[INFO] BUILD FAILURE") == 1
            and first.count("[INFO] BUILD SUCCESS") == 0
            and first.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 25
            and "[INFO] Total time:  01:25 min" in first
            and "Magrathea Git :: aggregate coverage report ......... SKIPPED" in first,
            findings, LOG_1, "FAILED_RESULT")
    require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", first, re.MULTILINE)) == 39
            and first.count("1 scenarios (1 passed)") == 8
            and first.count("1 scenarios (1 failed)") == 2
            and "56 steps (29 passed, 26 skipped, 1 failed)" in first
            and "50 steps (16 passed, 33 skipped, 1 failed)" in first
            and "1 scenarios (1 passed)\n65 steps (65 passed)" in first
            and "Tests run: 1410, Failures: 2, Errors: 0, Skipped: 1400" in first,
            findings, LOG_1, "FAILED_TESTS")
    require("Cycle 4 started before cycle 3 terminal plus the full fixed delay" in first
            and "Cycle 1 did not freshly emit only the canonical key" in first,
            findings, LOG_1, "RETAINED_TIMING_FAILURES")
    require(second.count("[INFO] BUILD SUCCESS") == 1
            and second.count("[INFO] BUILD FAILURE") == 0
            and second.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26
            and "[INFO] Total time:  01:49 min" in second
            and "Magrathea Git :: aggregate coverage report ......... SUCCESS" in second,
            findings, LOG_2, "SUCCESS_RESULT")
    require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", second, re.MULTILINE)) == 39
            and "[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0" in second,
            findings, LOG_2, "JAVASPEC")
    scenarios = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", second, re.MULTILINE)
    steps = re.findall(r"^(\d+) steps \((\d+) passed\)$", second, re.MULTILINE)
    expected_steps = [(str(row[3]), str(row[3])) for row in CUCUMBER]
    require(scenarios == [("1", "1")] * 10
            and steps == expected_steps
            and "Tests run: 1410, Failures: 0, Errors: 0, Skipped: 1400" in second,
            findings, LOG_2, "CUCUMBER")
    for relative in [
        "identity-access-domain/target/jacoco.exec",
        "namespace-catalog-domain/target/jacoco.exec",
        "repository-governance-domain/target/jacoco.exec",
        "code-review-domain/target/jacoco.exec",
        "acceptance-tests/target/jacoco.exec",
    ]:
        require(f"Loading execution data file [PROJECT_ROOT]/{relative}" in second,
                findings, LOG_2, "EXEC_DATA_CORRELATION", relative)
    require(second.count("Analyzed bundle '") == 24
            and "Analyzed bundle 'namespace-catalog-reactive-application' with 68 classes" in second
            and "Analyzed bundle 'namespace-catalog-reactive-infrastructure' with 32 classes" in second
            and "Analyzed bundle 'git-repository-reactive-infrastructure' with 10 classes" in second
            and "Analyzed bundle 'bootstrap-application' with 41 classes" in second,
            findings, LOG_2, "DEPENDENT_BUNDLES")


def validate_summary(findings: list[dict[str, str]]) -> None:
    try:
        summary = (BASE / "coverage-summary.md").read_text(encoding="utf-8", errors="strict")
    except (OSError, UnicodeDecodeError) as failure:
        add(findings, "coverage-summary.md", "READ", str(failure))
        return
    required = [
        "`PASS_WITH_GAPS`", SOURCE_COMMIT, SOURCE_TREE, BASELINE_SHA256,
        FEATURE_SHA256, BLOCK_SHA256, TECHNICAL_MANIFEST_SHA256,
        TECHNICAL_VALIDATION_SHA256, AGGREGATE_XML_SHA256,
        "All 39 current domain javaspec specification classes passed 169/169 examples",
        "**10** | **449** | **459**", "26,395", "121,654",
        "SqliteOnlineVanillaRepositoryCompletionTransaction",
        "requireExactRecoveryAggregate", "requireExactReservation",
        "rollbackPreservingOriginalFailure", "OnlineVanillaRepositoryCompletionUseCase",
        "SqlitePendingOnlineVanillaRepositoryReconciliationAdapter",
        "VanillaRepositoryStartupReconciler",
        "VanillaRepositoryStartupReconciliationLifecycle",
        "CurrentStableGroupRepositoryCreationAuthorizationAcl",
        "REQ-REPO-009", "child JVMs", "@not-implemented",
        "Causality of the first-attempt timing failures is `UNKNOWN`",
        "No production method was modified",
    ]
    require(all(value in summary for value in required), findings,
            "coverage-summary.md", "SUMMARY_FACTS")


def validate_scans(findings: list[dict[str, str]]) -> int:
    scan_findings: list[dict[str, str]] = []
    for name in EXPECTED_ENTRIES + ["manifest.json"]:
        path = BASE / name
        if not path.is_file():
            continue
        require(not path.is_symlink(), scan_findings, name, "NO_SYMLINK")
        scan_text(name, path.read_bytes(), scan_findings)
    findings.extend(scan_findings)
    return len(scan_findings)


def main() -> int:
    findings: list[dict[str, str]] = []
    validate_git_boundary(findings)
    manifest_bytes, entries = validate_manifest(findings)
    validate_payloads(findings)
    validate_matrix(findings)
    validate_receipt(findings)
    validate_provenance(findings)
    validate_sanitization(findings)
    validate_logs(findings)
    validate_summary(findings)
    scan_count = validate_scans(findings)
    canonical_entries = json.dumps(
        entries, sort_keys=True, separators=(",", ":")
    ).encode("utf-8")
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-014",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS" if not findings else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes) if manifest_bytes else "UNAVAILABLE",
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "sourceCommit": SOURCE_COMMIT,
        "sourceTree": SOURCE_TREE,
        "aggregateReportSha256": AGGREGATE_XML_SHA256,
        "receiptSha256": EXPECTED_PAYLOADS["coverage-receipt.json"][2],
        "classMethodMatrixSha256": EXPECTED_PAYLOADS["class-method-coverage.json"][2],
        "provenanceSha256": EXPECTED_PAYLOADS["provenance.json"][2],
        "sanitizationScan": {
            "filesScanned": len(EXPECTED_ENTRIES) + 1,
            "findingCount": scan_count,
            "result": "PASS" if scan_count == 0 else "FAIL",
        },
        "violations": findings,
    }
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
