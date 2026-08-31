#!/usr/bin/env python3
"""Validate the immutable REQ-SQLITE-013 schema-exact coverage V2 bundle."""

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
SOURCE_COMMIT = "a89afe269446eadfff4e0177df722c1fa65ce763"
SOURCE_TREE = "9944be2adad8c1dc917f1c9104b07c925e543692"
BASELINE_SHA256 = "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b"
FEATURE_SHA256 = "6d8fa5fe0ecebdc336cb7398c40f0575d5c63d9eb0aedbfe770a2b18ec536813"
TECHNICAL_V1_SHA256 = "9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2"
COVERAGE_V1_SHA256 = "83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff"
CORRECTION_V2_SHA256 = "a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3"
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
    "branch": {"covered": 1786, "missed": 7556, "percent": 19.12, "total": 9342},
    "class": {"covered": 348, "missed": 556, "percent": 38.5, "total": 904},
    "complexity": {"covered": 1799, "missed": 7496, "percent": 19.35, "total": 9295},
    "instruction": {"covered": 32894, "missed": 88730, "percent": 27.05, "total": 121624},
    "line": {"covered": 6900, "missed": 18657, "percent": 27.0, "total": 25557},
    "method": {"covered": 1265, "missed": 3332, "percent": 27.52, "total": 4597},
}
EXPECTED_EXECUTION_DATA = {
    "identity-access-domain/target/jacoco.exec": (57030, "291a2f12cb927de2f6f88797f05bc0f2a7bcb2b67da4169d440a4b251b7d7ede"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "482c672e52bc320467b1174f56456cf7d64cadb50dd8a80fa0e3e6a1e8c20ea0"),
    "repository-governance-domain/target/jacoco.exec": (80399, "f7904babc094ca1938cea4c69309d579bcdebd7f2ca7685720bd3b38a5a2dd88"),
    "code-review-domain/target/jacoco.exec": (56464, "148f8f9e8b26fee5986d58f9dc7e6288ebe31af61113d8a77373103add90ff08"),
    "acceptance-tests/target/jacoco.exec": (168043, "0e8b3b774fdde84606e35fade9f501a9a7d763b44715f081f375027d8dc45cc7"),
}
EXPECTED_AGGREGATE_REPORTS = {
    "coverage-report/target/site/jacoco-aggregate/index.html": (20259, "ff47911807b63b344d8befcca7e03159620a4518258d646369a5c0778a1785f6"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3493013, "05af1ad47a8eafdadabb7032c4f90a6a9334281e2727bc78a044423e57ccf282"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (169401, "31358e3945f3f4613fa1d92dd548ffd8e359aa34234f4936956011a157ad16f1"),
}
EXPECTED_EXTERNAL_HASHES = {
    "docs/baseline-stable-group-permission-grant-migration-receipt.md": BASELINE_SHA256,
    "src/test/resources/features/sqlite-operational-boundaries.feature": FEATURE_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest.json": TECHNICAL_V1_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-1.json": "feb3c3a834fd7c7df514c3664f085cc96e946abfeaf710aa232f0c091cd19c50",
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-2.json": "feb3c3a834fd7c7df514c3664f085cc96e946abfeaf710aa232f0c091cd19c50",
    "docs/reports/req-sqlite-013-stable-group-grants-coverage/manifest.json": COVERAGE_V1_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest.json": CORRECTION_V2_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-1.json": "9fd212101a5190d52745c0d51fd5a1798becad595f1022fe242b77a09f564a1f",
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-2.json": "9fd212101a5190d52745c0d51fd5a1798becad595f1022fe242b77a09f564a1f",
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationHarness.java": "56c1ddd75b39650e1bb0103c06df2a9de6e3171e82c92349a6b4a1e4f07744ff",
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/SqliteGroupPermissionGrantMigrationSteps.java": "bc8533795638ff050e9c5cf01c31e7f259c2bcbb371d7d8bdb3041b50491a053",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java": "ac3cec14c2ad16fb49eb382f35c1646bd67e85f21721eeb0dbf1aba4c391176f",
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
    "README.md": "a3b0afcd04dbdbb2e795abcd23368bb111bc5a98d2ccd0132563bfe7be7b4408",
}
EXPECTED_SOURCE_HASHES = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": ("0e5264755b1ce4b2286f313c25978c7f54c4f38729bae7b2f5e466263e779ed6", "d1ac4e55e04968781e81d71df4fd1a406d30774d"),
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java": ("11f57f5d17b7a84dd14f70a95d63c9a3ed8fdfd6728ff1179a468346f364cea6", "ceaac1301955fb1e76ff9165f74797f64687e86c"),
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java": ("d891ee9075a5f059327c4a465b33a2b7244782470eb3c726ff8a7c931a1d4478", "fed45575fff9afe16ae4f46e555e0ce3744555bd"),
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java": ("eee3fed7215a84ab37bbc0f7659c46ea179b30b532faaf03da62ed85c359bb16", "4248cef5582dda66ab25a7482dc63779be978c8b"),
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java": ("7f63baa673ac783e9fc01c865e60680f2c25197509d501985342a2cb259e8ed9", "73113b6416ff347679b732b4a8f01aa9e0c1a0a2"),
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java": ("b91891d338e3a4208028d202d3923def5e2ac40c447ecc416af28df8419d8380", "424b49f2e10e9228c4109b7a005bdafc346d8380"),
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": ("6dfa68f108eb1ded69d9f3b9f045651fc4a7e261b8e190ace2f938ca9e667543", "543d8b957a642bd39a1e5c2c8798112b2e5a01ae"),
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java": ("61e478683e45c15c516b84db262ac47b5fbfc475cc48f83439be81b9c519308f", "507df3ac07a3d12b72c561df73a2a4880a081625"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java": ("95e4213d3d5702c1ad6bc8e930316baaa01a45893f1ba8f0d9bdb76d0a098ee6", "ce0124ea6b93e241971f3418178f9991d153af55"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java": ("680161f08b64de2f717caeb3d28d9bdd1486f3963a06bbd8127290ec76495062", "9fe3f965776358d6f4453270d26b9e468c5eaa33"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java": ("36a356a349bb747f3edc994e8f968fb5ffd088831c47d6541d7d960ccd837ce6", "540a668fda4e024a5d8d448be16d63dc716c3e98"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java": ("9b50ff588154feced3451d469ed53ee2bc6670bf7f1e8d7e6ae0ded660bcd330", "a3e6f800841db81bedd4af94ff3ef5b430f6a251"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java": ("a714eb7c951db04b23d8a0dd45e13e00bf0b81cda20594249e660e88b7243b24", "68bf9e4aebfeaea998940dfc54065746a6d2fcf4"),
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java": ("a2bae71f0ac91a37e4e7c6a8472f334ff15f3ae139cf7b1a91db979e6ffcf555", "7a21378cecf4853d0878231a21bb15b06ad03e2b"),
}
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
    ("ReqSqlite013AcceptanceTest", 60),
]
EXPECTED_FIXTURES = [
    "unmapped route", "case mismatch", "normalization mismatch", "ambiguous route",
    "wrong column name", "wrong column type", "wrong column nullability", "wrong column order",
    "missing column", "extra column", "wrong primary key", "legacy principal collation",
    "legacy scope collation", "legacy descending primary key", "stable principal collation",
    "stable GroupId collation", "stable descending primary key", "stable lookup collation",
    "stable descending lookup", "altered permission CHECK", "missing foreign key",
    "unexpected foreign key", "missing lookup index", "unique lookup index",
    "wrong-order lookup index", "residual migration table", "source foreign-key failure",
    "source integrity failure",
]
EXPECTED_SOURCE_COUNTERS = {
    "LocalAuthenticationConfiguration.java": (0, 780, 0, 10, 0, 196, 0, 66, 0, 1),
    "CurrentGroupPermissionGrantMigrationException.java": (15, 15, None, None, 5, 5, 3, 3, 2, 2),
    "CurrentGroupRepositoryCreationAuthorization.java": (53, 53, None, None, 12, 12, 5, 5, 1, 1),
    "RequestRepositorySummaryUseCase.java": (95, 95, None, None, 23, 23, 7, 7, 1, 1),
    "SqliteCurrentGroupPermissionAccess.java": (116, 143, 8, 16, 29, 35, 4, 4, 1, 1),
    "SqliteCurrentGroupPermissionGrantSchema.java": (1281, 1405, 117, 188, 325, 358, 45, 46, 6, 6),
    "SqliteNamespaceCatalogAdapter.java": (1752, 2957, 55, 214, 432, 733, 72, 96, 1, 1),
    "SqliteRepositoryDetailAccess.java": (608, 669, 45, 62, 154, 170, 20, 21, 4, 4),
    "CurrentGroupPermissionGrantRow.java": (43, 43, 6, 6, 9, 9, 1, 1, 1, 1),
}
EXPECTED_LOG_SHA = "4d06b06965cff4029f67d9a0319dd84a4ad028b285940404a73e75897c310834"
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-"
    rb"[89ab][0-9a-f]{3}-[0-9a-f]{12}\b"
)
RAW_FINGERPRINT = re.compile(rb"(?i)sha256:[0-9a-f]{64}\b")
ENCODED_HOSTED_IDENTITY = re.compile(rb"\b[A-Za-z0-9_-]{40,}\.git\b")
CREDENTIAL_PATTERNS = [
    re.compile(rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;|]+"),
    re.compile(rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*[^\s,;|]+"),
    re.compile(rb"(?i)://[^\s/:@]+:[^\s/@]+@"),
    re.compile(rb"-----BEGIN\s+[A-Z ]*PRIVATE\s+KEY-----"),
    re.compile(rb"\$" + rb"argon2(?:id|i|d)\$"),
]


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def safe_relative(value: str) -> bool:
    pure = PurePosixPath(value)
    return not pure.is_absolute() and ".." not in pure.parts


def require(condition: bool, path: str, rule: str, findings: list[dict]) -> None:
    if not condition:
        findings.append({"path": path, "rule": rule})


def external_hash(path_value: str, expected: str, findings: list[dict]) -> None:
    path = PROJECT_ROOT / path_value
    require(safe_relative(path_value), path_value, "SAFE_EXTERNAL_PATH", findings)
    require(path.is_file() and not path.is_symlink(), path_value, "EXTERNAL_REGULAR_FILE", findings)
    if path.is_file():
        require(sha256(path.read_bytes()) == expected, path_value, "EXTERNAL_SHA256", findings)


def scan_text(label: str, data: bytes, log: bool, findings: list[dict]) -> None:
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


def source_item(receipt: dict, suffix: str) -> dict | None:
    for item in receipt["changedProductionCoverage"]["sourceCoverage"]:
        if item["projectPath"].endswith(suffix):
            return item
    return None


def method_item(receipt: dict, group: str, name: str, descriptor_fragment: str = "") -> dict | None:
    for item in receipt["changedProductionCoverage"]["selectedMethods"][group]:
        if item["name"] == name and descriptor_fragment in item["descriptor"]:
            return item
    return None


def compact_counter(item: dict | None, kind: str) -> tuple[int, int] | None:
    if item is None or kind not in item.get("counters", {}):
        return None
    counter = item["counters"][kind]
    return counter["covered"], counter["total"]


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
            source.get("coverageV1ManifestSha256") == COVERAGE_V1_SHA256 and
            source.get("schemaCorrectionV2ManifestSha256") == CORRECTION_V2_SHA256 and
            source.get("requirementStatus") == "not-implemented",
            "manifest.json", "SOURCE_AUTHORITIES", findings)
    for path_value, expected in EXPECTED_EXTERNAL_HASHES.items():
        external_hash(path_value, expected, findings)

    try:
        source_tree = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}^{{tree}}"], cwd=PROJECT_ROOT, text=True,
        ).strip()
        require(source_tree == SOURCE_TREE, "manifest.json", "COMMIT_TREE_BINDING", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": "manifest.json", "rule": "SOURCE_COMMIT_PRESENT"})

    for path_value, (expected_sha, expected_blob) in EXPECTED_SOURCE_HASHES.items():
        path = PROJECT_ROOT / path_value
        try:
            committed_blob = subprocess.check_output(
                ["git", "rev-parse", f"{SOURCE_COMMIT}:{path_value}"], cwd=PROJECT_ROOT, text=True,
            ).strip()
            current_blob = subprocess.check_output(
                ["git", "hash-object", str(path)], text=True,
            ).strip()
            require(path.is_file() and sha256(path.read_bytes()) == expected_sha,
                    path_value, "SOURCE_SHA256", findings)
            require(committed_blob == expected_blob == current_blob,
                    path_value, "SOURCE_BLOB", findings)
        except subprocess.CalledProcessError:
            findings.append({"path": path_value, "rule": "SOURCE_PRESENT"})

    for validation_path in (
        "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-1.json",
        "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest-validation-2.json",
    ):
        try:
            validation = json.loads((PROJECT_ROOT / validation_path).read_text(encoding="utf-8"))
            require(validation.get("result") == "PASS" and
                    validation.get("manifestSha256") == CORRECTION_V2_SHA256,
                    validation_path, "CORRECTION_VALIDATION_PASS", findings)
        except (OSError, json.JSONDecodeError):
            findings.append({"path": validation_path, "rule": "CORRECTION_VALIDATION_JSON"})

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("requirementId") == "REQ-SQLITE-013" and
                receipt.get("result") == "PASS_WITH_GAPS" and
                receipt.get("status") == "COVERAGE_GENERATED_CLEAN_REPRODUCIBLE_WITH_GAPS" and
                receipt.get("currentRequirementStatus") == "not-implemented" and
                receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "HONEST_RESULT", findings)

        boundary = receipt.get("sourceBoundary", {})
        require(boundary.get("headCommit") == SOURCE_COMMIT and
                boundary.get("headTree") == SOURCE_TREE and
                boundary.get("headAndTreeUnchangedAcrossCommand") is True and
                boundary.get("gitStatusBeforeCommand") == "CLEAN" and
                boundary.get("gitStatusAfterCommandBeforeBundleCreation") == "CLEAN" and
                boundary.get("outputDirectoryAbsentBeforeCommand") is True and
                boundary.get("allChangedProductionSourcesUnchangedAcrossCoverage") is True,
                "coverage-receipt.json", "CLEAN_SOURCE_BOUNDARY", findings)
        require(boundary.get("baseline", {}).get("sha256") == BASELINE_SHA256 and
                boundary.get("refinedCanonicalFeature", {}).get("sha256") == FEATURE_SHA256 and
                boundary.get("refinedCanonicalFeature", {}).get("effectiveStatus") == "not-implemented",
                "coverage-receipt.json", "BASELINE_FEATURE_BOUNDARY", findings)
        evidence = boundary.get("historicalAndCorrectionEvidence", {})
        require(evidence.get("technicalV1Manifest", {}).get("sha256") == TECHNICAL_V1_SHA256 and
                evidence.get("coverageV1Manifest", {}).get("sha256") == COVERAGE_V1_SHA256 and
                evidence.get("schemaCorrectionV2Manifest", {}).get("sha256") == CORRECTION_V2_SHA256 and
                evidence.get("schemaCorrectionV2Manifest", {}).get("validationResult") == "PASS_TWICE" and
                evidence.get("schemaCorrectionV2Manifest", {}).get("meaningfulRefinementRedCommittedBeforeClean") is True and
                evidence.get("historicalBundlesRewritten") is False,
                "coverage-receipt.json", "EVIDENCE_CONTINUITY", findings)
        require({item.get("path"): item.get("sha256")
                 for item in boundary.get("externalAuthorityHashes", [])} == EXPECTED_EXTERNAL_HASHES,
                "coverage-receipt.json", "EXTERNAL_HASH_INVENTORY", findings)
        production = boundary.get("changedProductionSources", [])
        require({item.get("path"): (item.get("sha256"), item.get("gitBlob")) for item in production}
                == EXPECTED_SOURCE_HASHES and
                all(item.get("preCommandCommittedSha256") == item.get("postCommandSha256") == item.get("sha256") and
                    item.get("preBoundaryWasCleanGitSource") is True and
                    item.get("postMatchesCommittedSource") is True and
                    item.get("workingTreeGitBlob") == item.get("gitBlob")
                    for item in production),
                "coverage-receipt.json", "PRODUCTION_CONTINUITY", findings)

        config = receipt.get("coverageConfiguration", {})
        require(config.get("tool") == "JaCoCo" and config.get("version") == "0.8.13" and
                config.get("profile") == "coverage" and
                config.get("result") == "EXISTING_CONFIGURATION_REUSED" and
                config.get("projectFileChangesRequired") is False,
                "coverage-receipt.json", "COVERAGE_CONFIGURATION", findings)

        execution = receipt.get("execution", {})
        require(execution.get("sequence") == 1 and
                execution.get("command") == EXACT_COMMAND and
                execution.get("coverageCommandInvocationCount") == 1 and
                execution.get("directMavenInvocation") is True and
                execution.get("mavenExit") == 0 and
                execution.get("mavenTerminalResult") == "BUILD SUCCESS" and
                execution.get("totalTime") == "28.933 s" and
                execution.get("reactorProjects") == 27 and
                execution.get("reactorFailures") == 0 and
                execution.get("result") == "PASS",
                "coverage-receipt.json", "MAVEN_EXECUTION", findings)
        clean = execution.get("cleanEvidenceBinding", {})
        require(clean.get("singleCleanVerifyProcess") is True and
                clean.get("cleanGoalExecutionLines") == 26 and
                clean.get("gitAloneInput") is True and
                clean.get("fullyBoundMeaningfulRefinementRedCommittedBeforeClean") is True and
                clean.get("correctionManifestSha256") == CORRECTION_V2_SHA256 and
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
        require(cucumber.get("result") == "PASS" and cucumber.get("scenarios") == 15 and
                cucumber.get("steps") == 258 and cucumber.get("failures") == 0 and
                cucumber.get("errors") == 0 and
                cucumber.get("mavenConsoleSummary") ==
                    {"tests": 2070, "failures": 0, "errors": 0, "skipped": 2055} and
                cucumber.get("reqSqlite013") ==
                    {"runner": "ReqSqlite013AcceptanceTest", "scenarios": 1, "steps": 60} and
                [(item.get("runner"), item.get("steps"))
                 for item in cucumber.get("byRunner", [])] == EXPECTED_RUNNERS and
                all(item.get("scenarios") == 1 and item.get("failures") == 0 and
                    item.get("errors") == 0 for item in cucumber.get("byRunner", [])),
                "coverage-receipt.json", "CUCUMBER_PASS", findings)
        require(cucumber.get("parentsPlusReqSqlite013", {}).get("scenarios") == 9 and
                cucumber.get("parentsPlusReqSqlite013", {}).get("steps") == 186 and
                cucumber.get("additionalCqrsSqliteRestRegression", {}).get("scenarios") == 6 and
                cucumber.get("additionalCqrsSqliteRestRegression", {}).get("steps") == 72,
                "coverage-receipt.json", "CUCUMBER_SUBSETS", findings)
        fixture = cucumber.get("rejectionFixtures", {})
        require(fixture.get("count") == 28 and fixture.get("names") == EXPECTED_FIXTURES and
                fixture.get("typedSafeFailures") == 28 and
                fixture.get("completeSemanticRollbacks") == 28 and
                fixture.get("result") == "PASS",
                "coverage-receipt.json", "TWENTY_EIGHT_FIXTURES", findings)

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
        require(bundles.get("namespace-catalog-reactive-application") == 68 and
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

        expected_methods = [
            ("schema", "readIndexTerms", "", "instruction", (44, 44)),
            ("schema", "readIndexTerms", "", "branch", (2, 2)),
            ("schema", "hasExactBinaryAscendingKeyTerms", "", "instruction", (86, 89)),
            ("schema", "hasExactBinaryAscendingKeyTerms", "", "branch", (17, 28)),
            ("schema", "columnOrdinal", "", "instruction", (15, 20)),
            ("schema", "requireExactIndexes", "", "instruction", (143, 143)),
            ("schema", "requireExactIndexes", "", "branch", (20, 28)),
            ("schema", "transactionally", "", "instruction", (25, 25)),
            ("schema", "restoreConnectionPolicy", "", "instruction", (23, 44)),
            ("schema", "rollback", "", "instruction", (4, 8)),
            ("schema", "combine", "", "instruction", (0, 9)),
            ("grantAccess", "findNearest", "", "instruction", (39, 39)),
            ("grantAccess", "findExact", "", "instruction", (52, 69)),
            ("namespaceAdapter", "lambda$saveCurrentGroupPermissionGrant$0", "", "instruction", (30, 30)),
            ("namespaceAdapter", "lambda$findCurrentGroupPermission$0", "", "instruction", (13, 13)),
            ("namespaceAdapter", "lambda$findNearestCurrentGroupPermission$0", "", "instruction", (13, 13)),
            ("repositoryDetail", "authorizeRepositoryRead", "", "branch", (4, 4)),
            ("repositoryCreationApplication", "mayCreate", "", "instruction", (22, 22)),
            ("repositorySummaryApplication", "authorizeResolvedRepository", "", "instruction", (24, 24)),
            ("migrationException", "<init>", "", "instruction", (4, 4)),
            ("grantRow", "<init>", "", "branch", (6, 6)),
            ("bootstrapWiring", "repositoryReadAuthorizationPort", "", "instruction", (0, 9)),
            ("bootstrapWiring", "lambda$repositoryReadAuthorizationPort$1", "", "branch", (0, 4)),
        ]
        for group, name, fragment, counter, expected in expected_methods:
            item = method_item(receipt, group, name, fragment)
            require(compact_counter(item, counter) == expected,
                    "coverage-receipt.json", f"METHOD_{group}_{name}_{counter}", findings)

        semantic = receipt.get("changedProductionCoverage", {}).get("semanticMapping", {}).get("schema", {})
        require(semantic.get("admittedSourceShapes") == ["absent", "exact legacy", "exact stable"] and
                semantic.get("independentRejectionFixtures") == 28 and
                semantic.get("typedSafeFailures") == 28 and
                semantic.get("completeSemanticRollbacks") == 28 and
                semantic.get("transactionCommitAndRejectionRollbackEntryPathsExecuted") is True and
                semantic.get("indexMetadata", {}).get("api") == "PRAGMA index_xinfo" and
                semantic.get("indexMetadata", {}).get("readIndexTermsExecuted") is True,
                "coverage-receipt.json", "SEMANTIC_MAPPING", findings)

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
                any("REQ-REPO-009" in item for item in gaps.get("uncoveredFocusedBranches", [])),
                "coverage-receipt.json", "HONEST_GAPS", findings)

        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2" and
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
                    "docs(coverage): verify binary group grant indexes",
                "coverage-receipt.json", "WRITE_BOUNDARY", findings)
    except (OSError, KeyError, TypeError, json.JSONDecodeError) as failure:
        findings.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_data = (BASE / LOG_PATH).read_bytes()
        log_meta = sanitization.get("log", {})
        require(sanitization.get("result") == "PASS" and
                log_meta.get("inputSha256") == "8b7b2e51d6554f8a19106e24d9633ec5308e856d78e1d039800b71a8979aacfb" and
                log_meta.get("inputBytes") == 216779 and
                log_meta.get("inputLfLines") == 1705 and
                log_meta.get("outputSha256") == sha256(log_data) == EXPECTED_LOG_SHA and
                log_meta.get("outputBytes") == len(log_data) == 207674 and
                log_meta.get("outputLfLines") == log_data.count(b"\n") == 1705 and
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
                transforms.get("trailingWhitespaceCharactersRemoved") == 292,
                "sanitization-report.json", "EXPECTED_TRANSFORMS", findings)

        text = log_data.decode("utf-8", errors="strict")
        require(text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26 and
                text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  28.933 s" in text,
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
                "SQLite metadata reports every primary-key and lookup-index key term" in text and
                "requireBinaryAscendingIndexMetadata" in text,
                LOG_PATH, "REQ013_STATUS_SCHEMA_STEP", findings)
        for fixture in EXPECTED_FIXTURES:
            require(f"| {fixture}" in text, LOG_PATH, "TWENTY_EIGHT_FIXTURE_ROWS", findings)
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
            "1/1 scenario and 60/60 steps",
            "9/9 scenarios and 186/186 steps",
            "all 28 independent rejection fixtures",
            "`readIndexTerms` | 44/44",
            "`hasExactBinaryAscendingKeyTerms` | 86/89",
            "`restoreConnectionPolicy` | 23/44",
            "`combine` | 0/9",
            "REQ-REPO-009 direct child-JVM instrumentation remains unresolved",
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
