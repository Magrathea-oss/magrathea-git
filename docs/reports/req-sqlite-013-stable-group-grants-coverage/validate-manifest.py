#!/usr/bin/env python3
"""Validate the immutable REQ-SQLITE-013 clean aggregate coverage bundle."""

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
SOURCE_COMMIT = "2cb1a01f39ac1b42d7db7e2224901bbd9003fd71"
SOURCE_TREE = "8c1a19b0df7a7a499ca158ed45a95a29481b51a1"
BASELINE_SHA256 = "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b"
FEATURE_SHA256 = "b3cb18a234356795b0b3d0a92e92597f3190bf531e3f503badbfbb7723e5b3df"
TECHNICAL_MANIFEST_SHA256 = "9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2"
TECHNICAL_VALIDATION_SHA256 = "feb3c3a834fd7c7df514c3664f085cc96e946abfeaf710aa232f0c091cd19c50"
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
EXPECTED_AGGREGATE_COUNTERS = {
    "branch": {"covered": 1760, "missed": 7544, "percent": 18.92, "total": 9304},
    "class": {"covered": 347, "missed": 556, "percent": 38.43, "total": 903},
    "complexity": {"covered": 1787, "missed": 7484, "percent": 19.28, "total": 9271},
    "instruction": {"covered": 32712, "missed": 88722, "percent": 26.94, "total": 121434},
    "line": {"covered": 6859, "missed": 18655, "percent": 26.88, "total": 25514},
    "method": {"covered": 1261, "missed": 3332, "percent": 27.45, "total": 4593},
}
EXPECTED_EXECUTION_DATA = {
    "identity-access-domain/target/jacoco.exec": (57030, "3c4ca837214a3673e8b86e37e4bae912baee867df572a652cee1a97a0ccdcad3"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "6f4e1f6fa74bf1d6e5a431572b21ae4fd6b3b966c0049a17d09b70c6088466e4"),
    "repository-governance-domain/target/jacoco.exec": (80399, "4d4e5bf2880f125f4480de5743e10ee04cdf35c3fd99717e45570d9633e4b67b"),
    "code-review-domain/target/jacoco.exec": (56463, "f04794660642ed61961920ed4f91ff1bb3335c2c31b9098e31a292c9aaf57a34"),
    "acceptance-tests/target/jacoco.exec": (167766, "04fc87668e45b9d541645e14248f3d7b2388a10d00f9dcb74ee8b925f2dd5149"),
}
EXPECTED_AGGREGATE_REPORTS = {
    "coverage-report/target/site/jacoco-aggregate/index.html": (20259, "274b95db5174d234cec46dd901bb3efea1c0ef1e3308d34b244ccc79560eea06"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3489247, "0844c73d762157a50724d2ecae2271f42714ad02eddce99fad1c52302412a9c1"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (169186, "c602a5f48553f20a6d2275b3d1586d0700e6dc629247e00edc3a09a98aa9cdf8"),
}
EXPECTED_EXTERNAL_HASHES = {
    "docs/baseline-stable-group-permission-grant-migration-receipt.md": BASELINE_SHA256,
    "src/test/resources/features/sqlite-operational-boundaries.feature": FEATURE_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest.json": TECHNICAL_MANIFEST_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-1.json": TECHNICAL_VALIDATION_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-2.json": TECHNICAL_VALIDATION_SHA256,
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java": "ac3cec14c2ad16fb49eb382f35c1646bd67e85f21721eeb0dbf1aba4c391176f",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "0e5264755b1ce4b2286f313c25978c7f54c4f38729bae7b2f5e466263e779ed6",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java": "11f57f5d17b7a84dd14f70a95d63c9a3ed8fdfd6728ff1179a468346f364cea6",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java": "d891ee9075a5f059327c4a465b33a2b7244782470eb3c726ff8a7c931a1d4478",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java": "eee3fed7215a84ab37bbc0f7659c46ea179b30b532faaf03da62ed85c359bb16",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java": "7f63baa673ac783e9fc01c865e60680f2c25197509d501985342a2cb259e8ed9",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java": "db7e3e042d8e285253a7473e85cc2d6b1fc3e292dda870d60077a1fe38da4d12",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": "6dfa68f108eb1ded69d9f3b9f045651fc4a7e261b8e190ace2f938ca9e667543",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java": "61e478683e45c15c516b84db262ac47b5fbfc475cc48f83439be81b9c519308f",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java": "95e4213d3d5702c1ad6bc8e930316baaa01a45893f1ba8f0d9bdb76d0a098ee6",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java": "680161f08b64de2f717caeb3d28d9bdd1486f3963a06bbd8127290ec76495062",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java": "36a356a349bb747f3edc994e8f968fb5ffd088831c47d6541d7d960ccd837ce6",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java": "9b50ff588154feced3451d469ed53ee2bc6670bf7f1e8d7e6ae0ded660bcd330",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java": "a714eb7c951db04b23d8a0dd45e13e00bf0b81cda20594249e660e88b7243b24",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java": "a2bae71f0ac91a37e4e7c6a8472f334ff15f3ae139cf7b1a91db979e6ffcf555",
}
EXPECTED_SOURCE_BLOBS = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "d1ac4e55e04968781e81d71df4fd1a406d30774d",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupPermissionGrantMigrationException.java": "ceaac1301955fb1e76ff9165f74797f64687e86c",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java": "fed45575fff9afe16ae4f46e555e0ce3744555bd",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RequestRepositorySummaryUseCase.java": "4248cef5582dda66ab25a7482dc63779be978c8b",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java": "73113b6416ff347679b732b4a8f01aa9e0c1a0a2",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionGrantSchema.java": "b3abc81068b0a1a7126a4243dc51d94142bdd18b",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": "543d8b957a642bd39a1e5c2c8798112b2e5a01ae",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryDetailAccess.java": "507df3ac07a3d12b72c561df73a2a4880a081625",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionCommandRepository.java": "ce0124ea6b93e241971f3418178f9991d153af55",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionGrantRow.java": "9fe3f965776358d6f4453270d26b9e468c5eaa33",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/CurrentGroupPermissionQueryRepository.java": "540a668fda4e024a5d8d448be16d63dc716c3e98",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogCommandRepository.java": "a3e6f800841db81bedd4af94ff3ef5b430f6a251",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceCatalogQueryRepository.java": "68bf9e4aebfeaea998940dfc54065746a6d2fcf4",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/NamespaceGroupCatalogQueryRepository.java": "7a21378cecf4853d0878231a21bb15b06ad03e2b",
}
REMOVED_SOURCE = "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/GroupPermissionGrantRow.java"
EXPECTED_SOURCE_COVERAGE_DIGEST = "5e318209e8c0df08a59e2dd39432d75afd4b48ab281efc1ef2b38695db598beb"
EXPECTED_CLASS_COVERAGE_DIGEST = "0e1d69d57a04860b41a25800e8b24953807d61b82872b3e3ff8077ae990e32fc"
EXPECTED_JAVASPEC_REPORT_DIGEST = "8f5f9b68cd782fb986d53606f631d696412364275d783d56a18412efebc94adc"
EXPECTED_CUCUMBER_REPORT_DIGEST = "e85a2be61f30e12b73a84fadffdc3071e885bafc1fd2199f0d22818090d6e8ed"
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


def selected_method(receipt: dict, class_suffix: str, method_name: str, descriptor_fragment: str = "") -> dict | None:
    for item in receipt["changedProductionCoverage"]["classCoverage"]:
        if item["class"].endswith(class_suffix):
            for candidate in item["selectedMethods"]:
                if candidate["name"] == method_name and descriptor_fragment in candidate["descriptor"]:
                    return candidate
    return None


def source_item(receipt: dict, suffix: str) -> dict | None:
    for item in receipt["changedProductionCoverage"]["sourceCoverage"]:
        if item["projectPath"].endswith(suffix):
            return item
    return None


def main() -> int:
    findings: list[dict[str, str]] = []
    scan_findings: list[dict[str, str]] = []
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
            source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256 and
            source.get("requirementStatus") == "not-implemented",
            "manifest.json", "SOURCE_AUTHORITIES", findings)
    for path_value, expected in EXPECTED_EXTERNAL_HASHES.items():
        external_hash(path_value, expected, findings)
    for path_value, expected_blob in EXPECTED_SOURCE_BLOBS.items():
        try:
            committed_blob = subprocess.check_output(
                ["git", "rev-parse", f"{SOURCE_COMMIT}:{path_value}"],
                cwd=PROJECT_ROOT, text=True,
            ).strip()
            current_blob = subprocess.check_output(
                ["git", "hash-object", str(PROJECT_ROOT / path_value)], text=True,
            ).strip()
            require(committed_blob == expected_blob == current_blob,
                    path_value, "COMMITTED_BLOB", findings)
        except subprocess.CalledProcessError:
            findings.append({"path": path_value, "rule": "SOURCE_BLOB_PRESENT"})
    require(not (PROJECT_ROOT / REMOVED_SOURCE).exists(), REMOVED_SOURCE, "REMOVED_SOURCE_ABSENT", findings)
    removed_present = subprocess.run(
        ["git", "cat-file", "-e", f"{SOURCE_COMMIT}:{REMOVED_SOURCE}"],
        cwd=PROJECT_ROOT, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    ).returncode == 0
    require(not removed_present, REMOVED_SOURCE, "REMOVED_SOURCE_NOT_IN_COMMIT", findings)
    try:
        source_tree = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}^{{tree}}"], cwd=PROJECT_ROOT, text=True,
        ).strip()
        require(source_tree == SOURCE_TREE, "manifest.json", "COMMIT_TREE_BINDING", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": "manifest.json", "rule": "SOURCE_COMMIT_PRESENT"})

    for validation_path in (
        "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-1.json",
        "docs/reports/req-sqlite-013-stable-group-grants/manifest-validation-2.json",
    ):
        try:
            validation = json.loads((PROJECT_ROOT / validation_path).read_text(encoding="utf-8"))
            require(validation.get("result") == "PASS" and
                    validation.get("manifestSha256") == TECHNICAL_MANIFEST_SHA256,
                    validation_path, "TECHNICAL_VALIDATION_PASS", findings)
        except (OSError, json.JSONDecodeError):
            findings.append({"path": validation_path, "rule": "TECHNICAL_VALIDATION_JSON"})

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("requirementId") == "REQ-SQLITE-013", "coverage-receipt.json", "REQUIREMENT", findings)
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
                boundary.get("technicalEvidence", {}).get("validationResult") == "PASS_TWICE" and
                boundary.get("technicalEvidence", {}).get("meaningfulRedCommittedBeforeClean") is True,
                "coverage-receipt.json", "AUTHORITY_BINDING", findings)
        production = boundary.get("changedProductionSources", [])
        require({item.get("path"): item.get("sha256") for item in production} ==
                {path: EXPECTED_EXTERNAL_HASHES[path] for path in EXPECTED_SOURCE_BLOBS} and
                {item.get("path"): item.get("gitBlob") for item in production} == EXPECTED_SOURCE_BLOBS and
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
                execution.get("totalTime") == "47.578 s" and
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
        expected_runners = [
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
            ("ReqSqlite013AcceptanceTest", 59),
        ]
        require(cucumber.get("result") == "PASS" and cucumber.get("scenarios") == 15 and
                cucumber.get("steps") == 257 and cucumber.get("failures") == 0 and
                cucumber.get("errors") == 0 and
                cucumber.get("mavenConsoleSummary") ==
                    {"tests": 2070, "failures": 0, "errors": 0, "skipped": 2055} and
                cucumber.get("reqSqlite013") ==
                    {"runner": "ReqSqlite013AcceptanceTest", "scenarios": 1, "steps": 59} and
                [(item.get("runner"), item.get("steps")) for item in cucumber.get("byRunner", [])] == expected_runners,
                "coverage-receipt.json", "CUCUMBER_PASS", findings)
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
        observed_exec = {
            item.get("path"): (item.get("bytes"), item.get("sha256"))
            for item in correlation.get("executionData", [])
        }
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
        schema_source = source_item(receipt, "SqliteCurrentGroupPermissionGrantSchema.java")
        access_source = source_item(receipt, "SqliteCurrentGroupPermissionAccess.java")
        adapter_source = source_item(receipt, "SqliteNamespaceCatalogAdapter.java")
        detail_source = source_item(receipt, "SqliteRepositoryDetailAccess.java")
        config_source = source_item(receipt, "LocalAuthenticationConfiguration.java")
        row_source = source_item(receipt, "CurrentGroupPermissionGrantRow.java")
        require(schema_source is not None and schema_source["counters"]["instruction"]["covered"] == 1099 and
                schema_source["counters"]["branch"] ==
                    {"covered": 91, "missed": 59, "percent": 60.67, "total": 150} and
                schema_source["counters"]["method"]["covered"] == 41,
                "coverage-receipt.json", "SCHEMA_SOURCE", findings)
        require(access_source is not None and access_source["counters"]["instruction"]["covered"] == 116 and
                access_source["counters"]["branch"]["covered"] == 8,
                "coverage-receipt.json", "ACCESS_SOURCE", findings)
        require(adapter_source is not None and adapter_source["counters"]["instruction"]["covered"] == 1752 and
                detail_source is not None and detail_source["counters"]["instruction"]["covered"] == 608 and
                config_source is not None and config_source["counters"]["instruction"]["covered"] == 0 and
                row_source is not None and row_source["counters"]["branch"]["covered"] == 6,
                "coverage-receipt.json", "CHANGED_SOURCE_TOTALS", findings)

        schema_classify = selected_method(receipt, "SqliteCurrentGroupPermissionGrantSchema", "classifyTable")
        schema_transaction = selected_method(receipt, "SqliteCurrentGroupPermissionGrantSchema", "transactionally")
        schema_rollback = selected_method(receipt, "SqliteCurrentGroupPermissionGrantSchema", "rollback")
        schema_combine = selected_method(receipt, "SqliteCurrentGroupPermissionGrantSchema", "combine")
        require(schema_classify is not None and schema_classify["counters"]["branch"]["covered"] == 9 and
                schema_transaction is not None and schema_transaction["counters"]["instruction"]["covered"] == 25 and
                schema_rollback is not None and schema_rollback["counters"]["instruction"]["covered"] == 4 and
                schema_combine is not None and schema_combine["counters"]["instruction"]["covered"] == 0,
                "coverage-receipt.json", "SCHEMA_METHODS", findings)
        exact = selected_method(receipt, "SqliteCurrentGroupPermissionAccess", "findExact")
        nearest = selected_method(receipt, "SqliteCurrentGroupPermissionAccess", "findNearest")
        creation = source_item(receipt, "CurrentGroupRepositoryCreationAuthorization.java")
        summary = source_item(receipt, "RequestRepositorySummaryUseCase.java")
        exception = source_item(receipt, "CurrentGroupPermissionGrantMigrationException.java")
        require(exact is not None and exact["counters"]["instruction"]["covered"] == 52 and
                nearest is not None and nearest["counters"]["instruction"]["covered"] == 39 and
                nearest["counters"]["branch"]["covered"] == 2 and
                creation is not None and creation["counters"]["instruction"]["covered"] == 53 and
                summary is not None and summary["counters"]["instruction"]["covered"] == 95 and
                exception is not None and exception["counters"]["instruction"]["covered"] == 15,
                "coverage-receipt.json", "APPLICATION_AND_ACCESS_METHODS", findings)
        adapter_write = selected_method(receipt, "SqliteNamespaceCatalogAdapter", "saveCurrentGroupPermissionGrant")
        adapter_write_lambda = selected_method(receipt, "SqliteNamespaceCatalogAdapter", "lambda$saveCurrentGroupPermissionGrant$0")
        adapter_group = selected_method(receipt, "SqliteNamespaceCatalogAdapter", "findCurrentPermissionGroup")
        detail_auth = selected_method(receipt, "SqliteRepositoryDetailAccess", "authorizeRepositoryRead")
        wiring = selected_method(receipt, "LocalAuthenticationConfiguration", "repositoryReadAuthorizationPort")
        require(adapter_write is not None and adapter_write["counters"]["instruction"]["covered"] == 11 and
                adapter_write_lambda is not None and adapter_write_lambda["counters"]["instruction"]["covered"] == 30 and
                adapter_group is not None and adapter_group["counters"]["instruction"]["covered"] == 20 and
                detail_auth is not None and detail_auth["counters"]["branch"]["covered"] == 4 and
                wiring is not None and wiring["counters"]["instruction"]["covered"] == 0,
                "coverage-receipt.json", "ADAPTER_DETAIL_WIRING_METHODS", findings)
        schema_semantic = changed.get("semanticMapping", {}).get("schema", {}).get("cucumberEvidence", {})
        require(schema_semantic.get("admittedSourceShapes") == ["absent", "exact legacy", "exact stable"] and
                schema_semantic.get("independentRejectionFixtures") == 20 and
                schema_semantic.get("typedSafeFailures") == 20 and
                schema_semantic.get("completeRollbacks") == 20 and
                schema_semantic.get("foreignKeyCheck") == "PASS" and
                schema_semantic.get("integrityCheck") == "PASS",
                "coverage-receipt.json", "SCHEMA_SEMANTIC_MAPPING", findings)

        cross = receipt.get("crossModuleCorrelation", {})
        require(cross.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
                cross.get("aggregateIncludesDependentReactorProductionClasses") is True and
                cross.get("namespaceApplicationModuleExecPresent") is False and
                cross.get("namespaceInfrastructureModuleExecPresent") is False and
                cross.get("bootstrapModuleExecPresent") is False and
                cross.get("separateJvmGap", {}).get("requirement") == "REQ-REPO-009" and
                cross.get("separateJvmGap", {}).get("status") == "RETAINED" and
                cross.get("separateJvmGap", {}).get("selectedInThisRun") is False,
                "coverage-receipt.json", "CROSS_MODULE_WITH_CHILD_GAP", findings)
        gaps = receipt.get("coverageGaps", {})
        require(gaps.get("artificialTestsAddedForPercentage") is False and
                len(gaps.get("uncoveredFocusedBranches", [])) == 9,
                "coverage-receipt.json", "HONEST_GAPS", findings)
        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                    "docs/reports/req-sqlite-013-stable-group-grants-coverage" and
                writes.get("existingTrackedFilesModified") == 0 and
                writes.get("sourceModified") is False and writes.get("acceptanceModified") is False and
                writes.get("gherkinOrStatusModified") is False and writes.get("baselineModified") is False and
                writes.get("pomOrCoverageConfigurationModified") is False and
                writes.get("arc42OrC4OrReadmeModified") is False and
                writes.get("recoveryInputsPersisted") is False and
                writes.get("unstableTargetLinksCreated") is False and
                writes.get("plannedCommitMessage") == "docs(coverage): verify stable group grants",
                "coverage-receipt.json", "WRITE_BOUNDARY", findings)
    except (OSError, KeyError, TypeError, json.JSONDecodeError) as failure:
        findings.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_data = (BASE / LOG_PATH).read_bytes()
        log_meta = sanitization.get("log", {})
        require(sanitization.get("result") == "PASS" and
                log_meta.get("outputSha256") == sha256(log_data) and
                log_meta.get("outputBytes") == len(log_data) == 205310 and
                log_meta.get("outputLfLines") == log_data.count(b"\n") == 1697 and
                log_meta.get("terminalLfRetained") is True,
                "sanitization-report.json", "LOG_BINDING", findings)
        require(all(value == 0 for value in sanitization.get("scan", {}).values()),
                "sanitization-report.json", "ZERO_SANITIZATION_FINDINGS", findings)
        text = log_data.decode("utf-8", errors="strict")
        require(text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26,
                LOG_PATH, "CLEAN_GOAL_COUNT", findings)
        require(text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  47.578 s" in text,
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
                steps == [(str(value), str(value)) for value in
                          (11, 11, 11, 7, 7, 9, 15, 16, 26, 12, 18, 16, 9, 30, 59)],
                LOG_PATH, "CUCUMBER_TOTALS", findings)
        require("Tests run: 2070, Failures: 0, Errors: 0, Skipped: 2055" in text and
                "@REQ-SQLITE-013 @functional-requirement @non-functional-requirement @not-implemented" in text,
                LOG_PATH, "REQ013_STATUS_AND_RESULT", findings)
        for fixture in (
            "unmapped route", "case mismatch", "normalization mismatch", "ambiguous route",
            "wrong column name", "wrong column type", "wrong column nullability", "wrong column order",
            "missing column", "extra column", "wrong primary key", "altered permission CHECK",
            "missing foreign key", "unexpected foreign key", "missing lookup index", "unique lookup index",
            "wrong-order lookup index", "residual migration table", "source foreign-key failure",
            "source integrity failure",
        ):
            require(f"| {fixture}" in text, LOG_PATH, "TWENTY_REJECTION_FIXTURES", findings)
        for path_value in EXPECTED_EXECUTION_DATA:
            require(f"Loading execution data file [PROJECT_ROOT]/{path_value}" in text,
                    LOG_PATH, "AGGREGATE_EXECUTION_DATA", findings)
        require("Analyzed bundle 'namespace-catalog-reactive-application' with 68 classes" in text and
                "Analyzed bundle 'namespace-catalog-reactive-infrastructure' with 31 classes" in text and
                "Analyzed bundle 'bootstrap-application' with 40 classes" in text,
                LOG_PATH, "DEPENDENT_REACTOR_BUNDLES", findings)
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append({"path": "sanitization-report.json", "rule": "SANITIZATION", "detail": str(failure)})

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
