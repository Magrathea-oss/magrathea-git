#!/usr/bin/env python3
"""Validate the immutable REQ-SQLITE-013 exact-permission coverage V3 bundle."""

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
LOG_PATH = "00-clean-dual-bdd-aggregate-coverage.log"
EXPECTED_ENTRIES = [
    LOG_PATH,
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
SOURCE_COMMIT = "98154f55b540ffa26a521b40448879ca9b4820b6"
SOURCE_TREE = "5260c94073855950e78bef859a251718bde99be0"
BASELINE_SHA256 = "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b"
FEATURE_SHA256 = "328546f7dc1349b0c1b30b2b694585fd55e928614ce945e9435649c78a0b2dec"
TECHNICAL_V1_SHA256 = "9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2"
SCHEMA_V2_SHA256 = "a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3"
COVERAGE_V1_SHA256 = "83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff"
COVERAGE_V2_SHA256 = "7a3647df7595e059bad1f68d32c58dc96cb916fddd9b9751342d794a87d97195"
TECHNICAL_V3_SHA256 = "626ce7bded6009a5e9487e6b00d448a6d293181f2097ff02166084cd3d412e3e"
TECHNICAL_V3_VALIDATION_SHA256 = "ca184f5fc5e66c80eb69b11f3841b1ef09ed3a326ebd95dc8018e474aaeec0fa"
EXPECTED_LOG = {
    "inputSha256": "862c953d8ee4a5c50b0a4457300d5ecb14e5dbf7e69c6281ef56721f62cc7560",
    "inputBytes": 224863,
    "inputLfLines": 1707,
    "outputSha256": "d670cbe3a7b218c4ef2464fac94cc8222a85e8ee322beb4ca196713ca4edfc31",
    "outputBytes": 215758,
    "outputLfLines": 1707,
}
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
    "TransactionEffectSpec,TransactionGroupSpec,"
    "ReqSqlite010AcceptanceTest,ReqSqlite013AcceptanceTest,"
    "ReqNs002AcceptanceTest,ReqNs003AcceptanceTest,"
    "ReqWeb027AcceptanceTest,ReqRepo001AcceptanceTest,"
    "ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,"
    "ReqRepo006AcceptanceTest,ReqCqrs001AcceptanceTest,"
    "ReqCqrs002AcceptanceTest,ReqCqrs003AcceptanceTest,"
    "ReqSqlite003AcceptanceTest,ReqSqlite009AcceptanceTest,"
    "ReqWeb001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false "
    "-Dstyle.color=never"
)
EXPECTED_COUNTERS = {
    "branch": {"covered": 1779, "missed": 7555, "percent": 19.06, "total": 9334},
    "class": {"covered": 348, "missed": 556, "percent": 38.5, "total": 904},
    "complexity": {"covered": 1795, "missed": 7495, "percent": 19.32, "total": 9290},
    "instruction": {"covered": 32858, "missed": 88735, "percent": 27.02, "total": 121593},
    "line": {"covered": 6890, "missed": 18658, "percent": 26.97, "total": 25548},
    "method": {"covered": 1264, "missed": 3332, "percent": 27.5, "total": 4596},
}
EXPECTED_EXECUTION_DATA = {
    "identity-access-domain/target/jacoco.exec": (57030, "edce4a99a4980cdd985ec14d0598a008f07e2b268dcc4f101eb483a8d24c34f9"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "995d708bafde913679a1b73370c058fbb526df8cfd51a93a585b0e7766867bd4"),
    "repository-governance-domain/target/jacoco.exec": (80399, "3f42dbf229f305d480a11e11ed2d18397290bc0963fb28ee14444e21de21f40c"),
    "code-review-domain/target/jacoco.exec": (56463, "7969fbb8be7f69387f5c2e349d755e7b88b16ebb15dfd76fe74514d42ebf770a"),
    "acceptance-tests/target/jacoco.exec": (168173, "998a70a8b9d89a3091c02c70a18da54260f2f75fb3e2f4c4eaaec2c6563af887"),
}
EXPECTED_AGGREGATE_REPORTS = {
    "coverage-report/target/site/jacoco-aggregate/index.html": (20259, "84460dfc634e182c0a19701b8bdb1f4e769233c6a31384c59353fddaa20933ab"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3492300, "231ef324d7208e96d9c60780a361b60e967e9bb8d6b7869d87770f54bdc7d911"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (169401, "d98881e3a2a4d7d97d8f4fd5f135049ab976e41ab4080a3a0c7d82916862a7bd"),
}
EXPECTED_EXTERNAL_PATHS = [
    "docs/baseline-stable-group-permission-grant-migration-receipt.md",
    "src/test/resources/features/sqlite-operational-boundaries.feature",
    "docs/reports/req-sqlite-013-stable-group-grants/manifest.json",
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-1.json",
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-2.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-1.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-2.json",
    "docs/reports/req-sqlite-013-stable-group-grants-coverage/manifest.json",
    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest.json",
    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest-validation-1.json",
    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest-validation-2.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest-validation-1.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest-validation-2.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/behavioral-oracle-proof.json",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/exact-ddl-admission-proof.json",
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationHarness.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationSteps.java",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java",
    "pom.xml",
    "coverage-report/pom.xml",
    "acceptance-tests/pom.xml",
    "README.md",
]
EXPECTED_SOURCE_PATHS = [
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java",
]
EXPECTED_RUNNERS = [
    ("ReqCqrs001AcceptanceTest", 11),
    ("ReqCqrs002AcceptanceTest", 11),
    ("ReqCqrs003AcceptanceTest", 11),
    ("ReqNs002AcceptanceTest", 7),
    ("ReqNs003AcceptanceTest", 7),
    ("ReqRepo001AcceptanceTest", 9),
    ("ReqRepo002AcceptanceTest", 15),
    ("ReqRepo003AcceptanceTest", 16),
    ("ReqRepo006AcceptanceTest", 26),
    ("ReqSqlite003AcceptanceTest", 12),
    ("ReqSqlite009AcceptanceTest", 18),
    ("ReqSqlite010AcceptanceTest", 16),
    ("ReqWeb001AcceptanceTest", 9),
    ("ReqWeb027AcceptanceTest", 30),
    ("ReqSqlite013AcceptanceTest", 61),
]
EXPECTED_FIXTURES = [
    "unmapped route", "case mismatch", "normalization mismatch", "ambiguous route",
    "wrong column name", "wrong column type", "wrong column nullability", "wrong column order",
    "missing column", "extra column", "wrong primary key", "legacy principal collation",
    "legacy scope collation", "legacy descending primary key", "stable principal collation",
    "stable GroupId collation", "stable descending primary key", "stable lookup collation",
    "stable descending lookup", "altered permission CHECK", "extra stable permission CHECK",
    "missing foreign key", "unexpected foreign key", "missing lookup index",
    "unique lookup index", "wrong-order lookup index", "residual migration table",
    "source foreign-key failure", "source integrity failure",
]
EXPECTED_SOURCE_COUNTERS = {
    "LocalAuthenticationConfiguration.java": (0, 780, 0, 10, 0, 196, 0, 66, 0, 1),
    "CurrentGroupPermissionGrantMigrationException.java": (15, 15, None, None, 5, 5, 3, 3, 2, 2),
    "CurrentGroupRepositoryCreationAuthorization.java": (53, 53, None, None, 12, 12, 5, 5, 1, 1),
    "RequestRepositorySummaryUseCase.java": (95, 95, None, None, 23, 23, 7, 7, 1, 1),
    "SqliteCurrentGroupPermissionAccess.java": (116, 143, 8, 16, 29, 35, 4, 4, 1, 1),
    "SqliteCurrentGroupPermissionGrantSchema.java": (1245, 1374, 110, 180, 315, 349, 44, 45, 6, 6),
    "SqliteNamespaceCatalogAdapter.java": (1752, 2957, 55, 214, 432, 733, 72, 96, 1, 1),
    "SqliteRepositoryDetailAccess.java": (608, 669, 45, 62, 154, 170, 20, 21, 4, 4),
    "CurrentGroupPermissionGrantRow.java": (43, 43, 6, 6, 9, 9, 1, 1, 1, 1),
}
EXPECTED_METHOD_COUNTERS = [
    ("schema", "requireExactTableDefinition", "instruction", (18, 18)),
    ("schema", "requireExactTableDefinition", "branch", (2, 2)),
    ("schema", "requireExactTableDefinition", "line", (5, 5)),
    ("schema", "requireLegacyShape", "instruction", (48, 53)),
    ("schema", "requireLegacyShape", "branch", (1, 2)),
    ("schema", "requireStableShape", "instruction", (36, 46)),
    ("schema", "requireStableShape", "branch", (2, 4)),
    ("schema", "requireExactIndexes", "instruction", (143, 143)),
    ("schema", "requireExactIndexes", "branch", (19, 28)),
    ("schema", "hasExactBinaryAscendingKeyTerms", "instruction", (86, 89)),
    ("schema", "hasExactBinaryAscendingKeyTerms", "branch", (17, 28)),
    ("schema", "readIndexTerms", "instruction", (44, 44)),
    ("schema", "readIndexTerms", "branch", (2, 2)),
    ("schema", "lambda$migrateLegacyTable$0", "instruction", (32, 32)),
    ("schema", "requireExactMappedCopy", "instruction", (30, 35)),
    ("schema", "transactionally", "instruction", (25, 25)),
    ("schema", "restoreConnectionPolicy", "instruction", (23, 44)),
    ("schema", "rollback", "instruction", (4, 8)),
    ("schema", "combine", "instruction", (0, 9)),
    ("bootstrapWiring", "repositoryReadAuthorizationPort", "instruction", (0, 9)),
    ("bootstrapWiring", "lambda$repositoryReadAuthorizationPort$1", "branch", (0, 4)),
]
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-"
    rb"[89ab][0-9a-f]{3}-[0-9a-f]{12}\b"
)
CREDENTIAL_PATTERNS = [
    re.compile(rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;|]+"),
    re.compile(rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*[^\s,;|]+"),
    re.compile(rb"(?i)://[^\s/:@]+:[^\s/@]+@"),
    re.compile(rb"-----BEGIN\s+[A-Z ]*PRIVATE\s+KEY-----"),
    re.compile(rb"\$argon2(?:id|i|d)\$"),
]


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def safe_relative(value: str) -> bool:
    pure = PurePosixPath(value)
    return not pure.is_absolute() and ".." not in pure.parts


def require(condition: bool, path: str, rule: str, findings: list[dict]) -> None:
    if not condition:
        findings.append({"path": path, "rule": rule})


def scan_text(label: str, data: bytes, log: bool, findings: list[dict]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        findings.append({"path": label, "rule": "UTF8"})
        return
    checks = [
        ("PRIVATE_HOME_PATH", (b"/" + b"home/") in data),
        ("TEMPORARY_PATH", (b"/" + b"tmp/") in data or (b"/var/" + b"tmp/") in data),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
        ("CREDENTIAL_VALUE", any(pattern.search(data) for pattern in CREDENTIAL_PATTERNS)),
    ]
    if log:
        checks.extend([
            ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
            ("RAW_FINGERPRINT", re.search(rb"(?i)sha256:[0-9a-f]{64}\b", data) is not None),
            ("ENCODED_HOSTED_IDENTITY", re.search(rb"\b[A-Za-z0-9_-]{40,}\.git\b", data) is not None),
        ])
    for rule, matched in checks:
        if matched:
            findings.append({"path": label, "rule": rule})


def source_item(receipt: dict, suffix: str) -> dict | None:
    for item in receipt["changedProductionCoverage"]["sourceCoverage"]:
        if item["projectPath"].endswith(suffix):
            return item
    return None


def method_item(receipt: dict, group: str, name: str) -> dict | None:
    matches = [item for item in receipt["changedProductionCoverage"]["selectedMethods"][group]
               if item["name"] == name]
    return matches[0] if len(matches) == 1 else None


def compact_counter(item: dict | None, kind: str) -> tuple[int, int] | None:
    if item is None or kind not in item.get("counters", {}):
        return None
    counter = item["counters"][kind]
    return counter["covered"], counter["total"]


def commit_bound_item(item: dict, findings: list[dict], rule_prefix: str) -> None:
    path_value = item.get("path")
    if not isinstance(path_value, str) or not safe_relative(path_value):
        findings.append({"path": str(path_value), "rule": f"{rule_prefix}_SAFE_PATH"})
        return
    path = PROJECT_ROOT / path_value
    require(path.is_file() and not path.is_symlink(), path_value, f"{rule_prefix}_REGULAR_FILE", findings)
    if not path.is_file():
        return
    require(sha256(path.read_bytes()) == item.get("sha256"), path_value, f"{rule_prefix}_SHA256", findings)
    try:
        committed_blob = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}:{path_value}"], cwd=PROJECT_ROOT, text=True,
        ).strip()
        current_blob = subprocess.check_output(
            ["git", "hash-object", str(path)], cwd=PROJECT_ROOT, text=True,
        ).strip()
        require(item.get("gitBlob") == committed_blob == current_blob,
                path_value, f"{rule_prefix}_GIT_BLOB", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": path_value, "rule": f"{rule_prefix}_COMMIT_PATH"})


def main() -> int:
    findings: list[dict] = []
    scan_findings: list[dict] = []
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError) as failure:
        print(json.dumps({
            "schemaVersion": 1,
            "result": "FAIL",
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }, indent=2, sort_keys=True))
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
    bundle_files = {path.name for path in BASE.iterdir() if path.is_file()}
    required_files = set(EXPECTED_ENTRIES + ["manifest.json"])
    allowed_files = required_files | set(EXPECTED_EXCLUSIONS[1:])
    require(required_files.issubset(bundle_files) and bundle_files.issubset(allowed_files),
            ".", "NO_EXTRA_FILES", findings)

    source = manifest.get("source", {})
    require(source.get("commit") == SOURCE_COMMIT and source.get("tree") == SOURCE_TREE,
            "manifest.json", "SOURCE_REVISION", findings)
    require(source.get("baselineSha256") == BASELINE_SHA256 and
            source.get("featureSha256") == FEATURE_SHA256 and
            source.get("technicalV1ManifestSha256") == TECHNICAL_V1_SHA256 and
            source.get("schemaV2ManifestSha256") == SCHEMA_V2_SHA256 and
            source.get("coverageV1ManifestSha256") == COVERAGE_V1_SHA256 and
            source.get("coverageV2ManifestSha256") == COVERAGE_V2_SHA256 and
            source.get("technicalV3ManifestSha256") == TECHNICAL_V3_SHA256 and
            source.get("requirementStatus") == "not-implemented",
            "manifest.json", "SOURCE_AUTHORITIES", findings)
    try:
        source_tree = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}^{{tree}}"], cwd=PROJECT_ROOT, text=True,
        ).strip()
        require(source_tree == SOURCE_TREE, "manifest.json", "COMMIT_TREE_BINDING", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": "manifest.json", "rule": "SOURCE_COMMIT_PRESENT"})

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("schemaVersion") == 1 and
                receipt.get("requirementId") == "REQ-SQLITE-013" and
                receipt.get("result") == "PASS_WITH_GAPS" and
                receipt.get("status") == "COVERAGE_GENERATED_CLEAN_REPRODUCIBLE_WITH_GAPS" and
                receipt.get("currentRequirementStatus") == "not-implemented" and
                receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "HONEST_RESULT", findings)

        boundary = receipt.get("sourceBoundary", {})
        require(boundary.get("headCommit") == SOURCE_COMMIT and
                boundary.get("headTree") == SOURCE_TREE and
                boundary.get("gitStatusBeforeCommand") == "CLEAN" and
                boundary.get("gitStatusAfterCommandBeforeBundleCreation") == "CLEAN" and
                boundary.get("headAndTreeUnchangedAcrossCommand") is True and
                boundary.get("outputDirectoryAbsentBeforeCommand") is True and
                boundary.get("allChangedProductionSourcesUnchangedAcrossCoverage") is True,
                "coverage-receipt.json", "CLEAN_SOURCE_BOUNDARY", findings)
        require(boundary.get("baseline", {}).get("sha256") == BASELINE_SHA256 and
                boundary.get("refinedCanonicalFeature", {}).get("sha256") == FEATURE_SHA256 and
                boundary.get("refinedCanonicalFeature", {}).get("effectiveStatus") == "not-implemented" and
                boundary.get("refinedCanonicalFeature", {}).get("changedByCoverage") is False,
                "coverage-receipt.json", "BASELINE_FEATURE_BOUNDARY", findings)
        evidence = boundary.get("historicalAndCorrectionEvidence", {})
        require(evidence.get("technicalV1Manifest", {}).get("sha256") == TECHNICAL_V1_SHA256 and
                evidence.get("schemaCorrectionV2Manifest", {}).get("sha256") == SCHEMA_V2_SHA256 and
                evidence.get("coverageV1Manifest", {}).get("sha256") == COVERAGE_V1_SHA256 and
                evidence.get("coverageV2Manifest", {}).get("sha256") == COVERAGE_V2_SHA256 and
                evidence.get("exactPermissionCorrectionV3Manifest", {}).get("sha256") == TECHNICAL_V3_SHA256 and
                evidence.get("exactPermissionCorrectionV3Manifest", {}).get("validationReceiptSha256") == TECHNICAL_V3_VALIDATION_SHA256 and
                evidence.get("exactPermissionCorrectionV3Manifest", {}).get("validationResult") == "PASS_TWICE" and
                evidence.get("exactPermissionCorrectionV3Manifest", {}).get("meaningfulExactConstraintRedCommittedBeforeClean") is True and
                evidence.get("historicalBundlesRewritten") is False,
                "coverage-receipt.json", "EVIDENCE_CONTINUITY", findings)

        external = boundary.get("externalAuthorityHashes", [])
        require([item.get("path") for item in external] == EXPECTED_EXTERNAL_PATHS,
                "coverage-receipt.json", "EXTERNAL_PATH_SET", findings)
        for item in external:
            commit_bound_item(item, findings, "EXTERNAL")
        external_hashes = {item.get("path"): item.get("sha256") for item in external}
        require(external_hashes.get(EXPECTED_EXTERNAL_PATHS[0]) == BASELINE_SHA256 and
                external_hashes.get(EXPECTED_EXTERNAL_PATHS[1]) == FEATURE_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants/manifest.json") == TECHNICAL_V1_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest.json") == SCHEMA_V2_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-coverage/manifest.json") == COVERAGE_V1_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest.json") == COVERAGE_V2_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest.json") == TECHNICAL_V3_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest-validation-1.json") == TECHNICAL_V3_VALIDATION_SHA256 and
                external_hashes.get("docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest-validation-2.json") == TECHNICAL_V3_VALIDATION_SHA256,
                "coverage-receipt.json", "PINNED_EXTERNAL_HASHES", findings)

        production = boundary.get("changedProductionSources", [])
        require([item.get("path") for item in production] == EXPECTED_SOURCE_PATHS,
                "coverage-receipt.json", "SOURCE_PATH_SET", findings)
        for item in production:
            commit_bound_item(item, findings, "SOURCE")
            require(item.get("preCommandCommittedSha256") == item.get("postCommandSha256") == item.get("sha256") and
                    item.get("preBoundaryWasCleanGitSource") is True and
                    item.get("postMatchesCommittedSource") is True and
                    item.get("workingTreeGitBlob") == item.get("gitBlob"),
                    item.get("path", "source"), "SOURCE_CONTINUITY", findings)

        for suffix in ("manifest-validation-1.json", "manifest-validation-2.json"):
            path_value = f"docs/reports/req-sqlite-013-stable-group-grants-schema-v3/{suffix}"
            validation = json.loads((PROJECT_ROOT / path_value).read_text(encoding="utf-8"))
            require(validation.get("result") == "PASS" and
                    validation.get("manifestSha256") == TECHNICAL_V3_SHA256,
                    path_value, "TECHNICAL_V3_VALIDATION_PASS", findings)

        config = receipt.get("coverageConfiguration", {})
        require(config.get("tool") == "JaCoCo" and config.get("version") == "0.8.13" and
                config.get("profile") == "coverage" and
                config.get("result") == "EXISTING_CONFIGURATION_REUSED" and
                config.get("projectFileChangesRequired") is False and
                config.get("rootPomSha256") == external_hashes.get("pom.xml") and
                config.get("aggregatePomSha256") == external_hashes.get("coverage-report/pom.xml") and
                config.get("acceptancePomSha256") == external_hashes.get("acceptance-tests/pom.xml"),
                "coverage-receipt.json", "COVERAGE_CONFIGURATION", findings)

        execution = receipt.get("execution", {})
        require(execution.get("sequence") == 1 and
                execution.get("command") == EXACT_COMMAND and
                execution.get("coverageCommandInvocationCount") == 1 and
                execution.get("directMavenInvocation") is True and
                execution.get("mavenExit") == 0 and
                execution.get("mavenTerminalResult") == "BUILD SUCCESS" and
                execution.get("totalTime") == "33.119 s" and
                execution.get("reactorProjects") == 27 and
                execution.get("reactorFailures") == 0 and
                execution.get("result") == "PASS",
                "coverage-receipt.json", "MAVEN_EXECUTION", findings)
        clean = execution.get("cleanEvidenceBinding", {})
        require(clean.get("singleCleanVerifyProcess") is True and
                clean.get("cleanGoalExecutionLines") == 26 and
                clean.get("gitAloneInput") is True and
                clean.get("meaningfulExactConstraintRedCommittedBeforeClean") is True and
                clean.get("correctionManifestSha256") == TECHNICAL_V3_SHA256 and
                clean.get("targetRestorationPerformed") is False and
                clean.get("copyOrSynthesisIntoTargetBetweenCleanAndVerify") is False and
                clean.get("interposedCommandBetweenCleanAndVerify") is False and
                clean.get("recoveryInputCopiedIntoBundle") is False and
                clean.get("result") == "PASS",
                "coverage-receipt.json", "GIT_ONLY_CLEAN", findings)
        web003 = execution.get("reqWeb003Selection", {})
        require(web003.get("selected") is False and
                web003.get("neededForChangedPathCorrelation") is False and
                web003.get("correctionBundleIndependentRegression") == "PASS_1_SCENARIO_68_STEPS",
                "coverage-receipt.json", "WEB003_BOUNDARY", findings)

        tests = receipt.get("testEvidence", {})
        javaspec = tests.get("javaspec", {})
        require(javaspec.get("result") == "PASS" and
                javaspec.get("specClasses") == 39 and javaspec.get("examples") == 169 and
                javaspec.get("failures") == 0 and javaspec.get("errors") == 0 and
                javaspec.get("skipped") == 0 and
                [(item.get("module"), item.get("specClasses"), item.get("examples"))
                 for item in javaspec.get("modules", [])] == [
                    ("identity-access-domain", 4, 6),
                    ("namespace-catalog-domain", 9, 23),
                    ("repository-governance-domain", 22, 113),
                    ("code-review-domain", 4, 27),
                ] and
                sum(len(item.get("reports", [])) for item in javaspec.get("modules", [])) == 39,
                "coverage-receipt.json", "JAVASPEC_PASS", findings)

        cucumber = tests.get("cucumber", {})
        require(cucumber.get("result") == "PASS" and
                cucumber.get("scenarios") == 15 and cucumber.get("steps") == 259 and
                cucumber.get("failures") == 0 and cucumber.get("errors") == 0 and
                cucumber.get("mavenConsoleSummary") ==
                    {"tests": 2070, "failures": 0, "errors": 0, "skipped": 2055} and
                cucumber.get("surefireRunnerReportTotals") ==
                    {"reports": 15, "tests": 3300, "failures": 0, "errors": 0, "skipped": 3285} and
                cucumber.get("reqSqlite013") ==
                    {"runner": "ReqSqlite013AcceptanceTest", "scenarios": 1, "steps": 61} and
                [(item.get("runner"), item.get("steps")) for item in cucumber.get("byRunner", [])] == EXPECTED_RUNNERS and
                all(item.get("scenarios") == 1 and item.get("failures") == 0 and
                    item.get("errors") == 0 for item in cucumber.get("byRunner", [])),
                "coverage-receipt.json", "CUCUMBER_PASS", findings)
        require(cucumber.get("parentsPlusReqSqlite013") ==
                    {"runners": 9, "scenarios": 9, "steps": 187} and
                cucumber.get("additionalCqrsSqliteRestRegression") ==
                    {"runners": 6, "scenarios": 6, "steps": 72},
                "coverage-receipt.json", "CUCUMBER_SUBSETS", findings)
        fixtures = cucumber.get("rejectionFixtures", {})
        require(fixtures.get("count") == 29 and fixtures.get("names") == EXPECTED_FIXTURES and
                fixtures.get("typedSafeFailures") == 29 and
                fixtures.get("completeSemanticRollbacks") == 29 and
                fixtures.get("behavioralRestrictiveCheckFixture") == "extra stable permission CHECK" and
                fixtures.get("result") == "PASS",
                "coverage-receipt.json", "TWENTY_NINE_FIXTURES", findings)

        correlation = tests.get("correlation", {})
        observed_exec = {item.get("path"): (item.get("bytes"), item.get("sha256"))
                         for item in correlation.get("executionData", [])}
        require(correlation.get("result") == "PASS" and
                correlation.get("bothToolsProducedTestReports") is True and
                correlation.get("bothToolsProducedJaCoCoExecutionData") is True and
                correlation.get("aggregateLoadedAllFiveExecutionDataFiles") is True and
                correlation.get("loadedExecutionData") == list(EXPECTED_EXECUTION_DATA) and
                observed_exec == EXPECTED_EXECUTION_DATA,
                "coverage-receipt.json", "DUAL_BDD_CORRELATION", findings)

        aggregate = receipt.get("aggregateReport", {})
        observed_reports = {item.get("path"): (item.get("bytes"), item.get("sha256"))
                            for item in aggregate.get("reports", [])}
        require(aggregate.get("result") == "PASS" and
                aggregate.get("counters") == EXPECTED_COUNTERS and
                observed_reports == EXPECTED_AGGREGATE_REPORTS and
                "not project-wide" in aggregate.get("focusedSelectionWarning", ""),
                "coverage-receipt.json", "AGGREGATE_REPORT", findings)
        bundles = {item.get("module"): item.get("classes") for item in aggregate.get("bundles", [])}
        require(len(bundles) == 24 and
                bundles.get("namespace-catalog-reactive-application") == 68 and
                bundles.get("namespace-catalog-reactive-infrastructure") == 32 and
                bundles.get("bootstrap-application") == 40,
                "coverage-receipt.json", "DEPENDENT_BUNDLES", findings)

        for name, expected in EXPECTED_SOURCE_COUNTERS.items():
            item = source_item(receipt, name)
            values = None if item is None else (
                *(compact_counter(item, "instruction") or (None, None)),
                *(compact_counter(item, "branch") or (None, None)),
                *(compact_counter(item, "line") or (None, None)),
                *(compact_counter(item, "method") or (None, None)),
                *(compact_counter(item, "class") or (None, None)),
            )
            require(values == expected, "coverage-receipt.json", f"SOURCE_COUNTER_{name}", findings)
        abstract_sources = [
            "CurrentGroupPermissionCommandRepository.java",
            "CurrentGroupPermissionQueryRepository.java",
            "NamespaceCatalogCommandRepository.java",
            "NamespaceCatalogQueryRepository.java",
            "NamespaceGroupCatalogQueryRepository.java",
        ]
        require(all(source_item(receipt, name).get("counterStatus") == "NO_EXECUTABLE_BYTECODE" and
                    source_item(receipt, name).get("counters") == {} for name in abstract_sources),
                "coverage-receipt.json", "ABSTRACT_PORT_COUNTERS", findings)

        for group, name, counter, expected in EXPECTED_METHOD_COUNTERS:
            item = method_item(receipt, group, name)
            require(compact_counter(item, counter) == expected,
                    "coverage-receipt.json", f"METHOD_{group}_{name}_{counter}", findings)
        schema_classes = [item for item in receipt.get("changedProductionCoverage", {}).get("classCoverage", [])
                          if item.get("class", "").startswith(
                              "works.magrathea.git.namespace.catalog.infrastructure.SqliteCurrentGroupPermissionGrantSchema")]
        require(len(schema_classes) == 6 and
                next(item for item in schema_classes if item.get("class", "").endswith("SqliteCurrentGroupPermissionGrantSchema"))["counters"]["instruction"] ==
                    {"covered": 1128, "missed": 129, "percent": 89.74, "total": 1257},
                "coverage-receipt.json", "SCHEMA_CLASS_COVERAGE", findings)

        semantic = receipt.get("changedProductionCoverage", {}).get("semanticMapping", {}).get("schema", {})
        exact = semantic.get("exactWholeDefinitionAdmission", {})
        require(semantic.get("admittedSourceShapes") == ["absent", "exact legacy", "exact stable"] and
                semantic.get("independentRejectionFixtures") == 29 and
                semantic.get("typedSafeFailures") == 29 and
                semantic.get("completeSemanticRollbacks") == 29 and
                exact.get("comparison") == "NORMALIZED_WHOLE_CREATE_TABLE_DEFINITION_EQUALITY" and
                exact.get("canonicalDefinitions") == ["fixed legacy DDL", "fixed stable DDL"] and
                exact.get("method") == "requireExactTableDefinition" and
                exact.get("positiveAdmissionPaths") == ["exact legacy", "exact stable"] and
                exact.get("negativePath") == "otherwise exact stable DDL with an additional restrictive CHECK" and
                exact.get("behavioralOracleReadAdmitted") is True and
                exact.get("behavioralOracleCreateRejected") is True and
                exact.get("permissiveSubstringOrLiteralCountAdmissionRetained") is False and
                semantic.get("indexMetadata", {}).get("api") == "PRAGMA index_xinfo" and
                semantic.get("indexMetadata", {}).get("readIndexTermsExecuted") is True and
                semantic.get("migration", {}).get("legacyMapRebuildProveSwapLambdaExecuted") is True and
                semantic.get("transaction", {}).get("commitAndRejectionRollbackEntryPathsExecuted") is True and
                semantic.get("transaction", {}).get("connectionPolicyRestorationFailuresManufactured") is False,
                "coverage-receipt.json", "SEMANTIC_MAPPING", findings)

        comparison = receipt.get("changedProductionCoverage", {}).get("v2Comparison", {})
        expected_delta = {
            "branch": {"coveredDelta": -7, "missedDelta": -1, "totalDelta": -8},
            "class": {"coveredDelta": 0, "missedDelta": 0, "totalDelta": 0},
            "complexity": {"coveredDelta": -4, "missedDelta": -1, "totalDelta": -5},
            "instruction": {"coveredDelta": -36, "missedDelta": 5, "totalDelta": -31},
            "line": {"coveredDelta": -10, "missedDelta": 1, "totalDelta": -9},
            "method": {"coveredDelta": -1, "missedDelta": 0, "totalDelta": -1},
        }
        require(comparison.get("sameBoundedRunnerSelection") is True and
                comparison.get("cucumberStepDelta") == 1 and comparison.get("fixtureDelta") == 1 and
                comparison.get("aggregate") == expected_delta and
                comparison.get("schemaSource") == expected_delta,
                "coverage-receipt.json", "V2_COMPARISON", findings)

        cross = receipt.get("crossModuleCorrelation", {})
        require(cross.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
                cross.get("aggregateIncludesDependentReactorProductionClasses") is True and
                cross.get("namespaceApplicationModuleExecPresent") is False and
                cross.get("namespaceInfrastructureModuleExecPresent") is False and
                cross.get("bootstrapModuleExecPresent") is False and
                cross.get("separateJvmGap", {}).get("requirement") == "REQ-REPO-009" and
                cross.get("separateJvmGap", {}).get("status") == "RETAINED" and
                cross.get("separateJvmGap", {}).get("selectedInThisRun") is False and
                "without a JaCoCo -javaagent" in cross.get("separateJvmGap", {}).get("detail", ""),
                "coverage-receipt.json", "CROSS_MODULE_AND_CHILD_GAP", findings)
        gaps = receipt.get("coverageGaps", {})
        require(gaps.get("artificialTestsAddedForPercentage") is False and
                len(gaps.get("uncoveredFocusedBranches", [])) == 10 and
                any("restoreConnectionPolicy" in item and "combine" in item
                    for item in gaps.get("uncoveredFocusedBranches", [])) and
                any("LocalAuthenticationConfiguration" in item
                    for item in gaps.get("uncoveredFocusedBranches", [])) and
                any("REQ-REPO-009" in item for item in gaps.get("uncoveredFocusedBranches", [])),
                "coverage-receipt.json", "HONEST_GAPS", findings)

        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v3" and
                writes.get("existingTrackedFilesModified") == 0 and
                writes.get("sourceModified") is False and
                writes.get("acceptanceModified") is False and
                writes.get("gherkinOrStatusModified") is False and
                writes.get("baselineModified") is False and
                writes.get("pomOrCoverageConfigurationModified") is False and
                writes.get("arc42OrC4OrReadmeModified") is False and
                writes.get("historicalEvidenceModified") is False and
                writes.get("targetArtifactsPersisted") is False and
                writes.get("unstableTargetLinksCreated") is False and
                writes.get("plannedCommitMessage") ==
                    "docs(coverage): verify exact group grant check",
                "coverage-receipt.json", "WRITE_BOUNDARY", findings)
    except (OSError, KeyError, StopIteration, TypeError, json.JSONDecodeError) as failure:
        findings.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_data = (BASE / LOG_PATH).read_bytes()
        log_meta = sanitization.get("log", {})
        require(sanitization.get("result") == "PASS" and
                {key: log_meta.get(key) for key in EXPECTED_LOG} == EXPECTED_LOG and
                log_meta.get("outputSha256") == sha256(log_data) and
                log_meta.get("outputBytes") == len(log_data) and
                log_meta.get("outputLfLines") == log_data.count(b"\n") and
                log_meta.get("rawSourceRetained") is False and
                log_meta.get("terminalLfRetained") is True,
                "sanitization-report.json", "LOG_BINDING", findings)
        require(all(value == 0 for value in sanitization.get("scan", {}).values()),
                "sanitization-report.json", "ZERO_SANITIZATION_FINDINGS", findings)
        transforms = log_meta.get("transformations", {})
        require(transforms.get("carriageReturnsRemoved") == 1 and
                transforms.get("projectRootReplacements") == 222 and
                transforms.get("mavenRepositoryReplacements") == 55 and
                transforms.get("mavenDistributionReplacements") == 1 and
                transforms.get("uuidReplacements") == 28 and
                transforms.get("trailingWhitespaceCharactersRemoved") == 292 and
                sum(value for key, value in transforms.items() if key not in {
                    "carriageReturnsRemoved", "projectRootReplacements",
                    "mavenRepositoryReplacements", "mavenDistributionReplacements",
                    "uuidReplacements", "trailingWhitespaceCharactersRemoved",
                }) == 0,
                "sanitization-report.json", "EXPECTED_TRANSFORMS", findings)

        text = log_data.decode("utf-8", errors="strict")
        require(text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26 and
                text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  33.119 s" in text,
                LOG_PATH, "BUILD_SUCCESS", findings)
        require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", text, re.MULTILINE)) == 39 and
                "[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0" in text,
                LOG_PATH, "ALL_DOMAIN_JAVASPEC", findings)
        scenarios = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", text, re.MULTILINE)
        steps = re.findall(r"^(\d+) steps \((\d+) passed\)$", text, re.MULTILINE)
        require(scenarios == [("1", "1")] * 15 and
                steps == [(str(value), str(value)) for _, value in EXPECTED_RUNNERS],
                LOG_PATH, "CUCUMBER_COUNTS", findings)
        require("Tests run: 2070, Failures: 0, Errors: 0, Skipped: 2055" in text and
                "@REQ-SQLITE-013 @functional-requirement @non-functional-requirement @not-implemented" in text and
                "the grant table carries exactly one permission constraint" in text and
                "CHECK(length(permission) = 15)" in text and
                "SQLite metadata reports every primary-key and lookup-index key term" in text,
                LOG_PATH, "REQ013_STATUS_EXACT_CONSTRAINT", findings)
        for fixture in EXPECTED_FIXTURES:
            require(f"| {fixture}" in text, LOG_PATH, "TWENTY_NINE_FIXTURE_ROWS", findings)
        for path_value in EXPECTED_EXECUTION_DATA:
            require(f"Loading execution data file [PROJECT_ROOT]/{path_value}" in text,
                    LOG_PATH, "AGGREGATE_EXECUTION_DATA", findings)
        require("Analyzed bundle 'namespace-catalog-reactive-application' with 68 classes" in text and
                "Analyzed bundle 'namespace-catalog-reactive-infrastructure' with 32 classes" in text and
                "Analyzed bundle 'bootstrap-application' with 40 classes" in text,
                LOG_PATH, "DEPENDENT_REACTOR_BUNDLES", findings)
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append({"path": "sanitization-report.json", "rule": "SANITIZATION", "detail": str(failure)})

    try:
        summary = (BASE / "coverage-summary.md").read_text(encoding="utf-8")
        for required in (
            "**Bounded-selection warning:**",
            "1/1 scenario and 61/61 steps",
            "9/9 scenarios and 187/187 steps",
            "all 29 independent rejection fixtures",
            "`requireExactTableDefinition` | 18/18 (100.00%) | 2/2 (100.00%)",
            "`readIndexTerms` | 44/44 (100.00%) | 2/2 (100.00%)",
            "`hasExactBinaryAscendingKeyTerms` | 86/89 (96.63%) | 17/28 (60.71%)",
            "`restoreConnectionPolicy` | 23/44 (52.27%)",
            "`combine` | 0/9 (0.00%)",
            "REQ-REPO-009 direct child-JVM instrumentation remains unresolved",
            "No artificial tests were added to increase percentages.",
            "Source, acceptance, Gherkin/status, baseline, ARC42, C4, README, POMs, and historical reports remain unchanged.",
        ):
            require(required in summary, "coverage-summary.md", "REQUIRED_SUMMARY_EVIDENCE", findings)
    except (OSError, UnicodeDecodeError) as failure:
        findings.append({"path": "coverage-summary.md", "rule": "SUMMARY", "detail": str(failure)})

    canonical_entries = json.dumps(entries, sort_keys=True, separators=(",", ":")).encode("utf-8")
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-SQLITE-013",
        "result": "PASS" if not findings else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "externalAuthorityCount": len(EXPECTED_EXTERNAL_PATHS),
        "sourceContinuityCount": len(EXPECTED_SOURCE_PATHS),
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
