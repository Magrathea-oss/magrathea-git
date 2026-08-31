#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-012 clean aggregate coverage bundle."""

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
SOURCE_COMMIT = "dcdbca0060226753c3a475cd7e63f30abd443ddf"
SOURCE_TREE = "9d5186f18cc8a1a7af8db0e98ed9d8f3286ddc40"
IMPLEMENTATION_COMMIT = "39b009272cc34090bc7775ee94f329724c5e1837"
IMPLEMENTATION_TREE = "56598bff51b1e2122a98c5d215e985c9e6ed0ef1"
BASELINE_ID = "BL-REPOSITORY-RECONCILIATION-CURRENT-GRANT-REVOCATION-v1"
BASELINE_SHA256 = "89fa44b1cad86b4cbbb203d5d7c211804828a650e70df955f3b827f0a885f72a"
FEATURE_SHA256 = "d8e9791b35076e14600de423534c21c3c5982952a78ad2d47a0a26b60e794237"
SCENARIO_BLOCK_SHA256 = "eba90a2956a2a8dba6416f088392be946d1c0279e672cf57ffe1be08fccdb0d6"
TECHNICAL_MANIFEST_SHA256 = "9b051e9049e2e39e25d90508124d4ef846110d269698a7ac7a68e1eb17b6cc36"
TECHNICAL_VALIDATION_SHA256 = "f034b9c8515c8b05712031716e8bcaa8168b82e2fdeff113e2757f084fb3855f"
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
    "TransactionEffectSpec,TransactionGroupSpec,ReqRepo001AcceptanceTest,"
    "ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,"
    "ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,"
    "ReqRepo011AcceptanceTest,ReqRepo012AcceptanceTest,"
    "ReqSqlite013AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false "
    "-Dstyle.color=never"
)
EXPECTED_AGGREGATE_COUNTERS = {
    "branch": {"covered": 1759, "missed": 7579, "percent": 18.84, "total": 9338},
    "class": {"covered": 361, "missed": 544, "percent": 39.89, "total": 905},
    "complexity": {"covered": 1784, "missed": 7516, "percent": 19.18, "total": 9300},
    "instruction": {"covered": 32093, "missed": 89561, "percent": 26.38, "total": 121654},
    "line": {"covered": 6790, "missed": 18773, "percent": 26.56, "total": 25563},
    "method": {"covered": 1285, "missed": 3319, "percent": 27.91, "total": 4604},
}
EXPECTED_BUNDLES = [
    ("identity-access-domain", 9),
    ("identity-access-reactive-repository-application", 5),
    ("identity-access-reactive-application", 15),
    ("identity-access-reactive-infrastructure", 24),
    ("namespace-catalog-domain", 14),
    ("namespace-catalog-reactive-repository-application", 33),
    ("namespace-catalog-reactive-application", 68),
    ("namespace-catalog-reactive-infrastructure", 32),
    ("git-repository-domain", 0),
    ("git-repository-reactive-repository-application", 0),
    ("git-repository-reactive-application", 47),
    ("git-repository-reactive-infrastructure", 10),
    ("repository-governance-domain", 187),
    ("repository-governance-reactive-repository-application", 139),
    ("repository-governance-reactive-application", 120),
    ("repository-governance-reactive-infrastructure", 55),
    ("code-review-domain", 7),
    ("code-review-reactive-repository-application", 7),
    ("code-review-reactive-application", 14),
    ("code-review-reactive-infrastructure", 3),
    ("ssh-transport-reactive-application", 21),
    ("ssh-transport-reactive-infrastructure", 31),
    ("web-experience-adapter", 23),
    ("bootstrap-application", 41),
]
EXPECTED_EXECUTION_DATA = {
    "identity-access-domain/target/jacoco.exec": (57030, "72286053dd6fcc20e896091682b526c585c2a704beb2f7ef13b431ce663fc234"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "0767de2b3315c0af1a1b41f2cfc145c0b8e04612624e4462a1f0bfd44e3300b2"),
    "repository-governance-domain/target/jacoco.exec": (80399, "bc40660eb4e1d513c8eaed9167c5295fdad7ac9404b8382e4fe4682cb982ab50"),
    "code-review-domain/target/jacoco.exec": (56464, "8e3d3129d5b1c4f81a55dd726a4ba0b2220c3fac67dc13dce6600c36a557c6a8"),
    "acceptance-tests/target/jacoco.exec": (365957, "a89b83a3bf9f90f11614fbd9fad0552121059de9749fa950fb8bcc6505673c18"),
}
EXPECTED_AGGREGATE_REPORTS = {
    "coverage-report/target/site/jacoco-aggregate/index.html": (20525, "6b9cf801a5946f3242238d3016611497e3ca2e6e47179fd205451d8aa03b48df"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3496728, "2845ebdf9533f26c4899c4367f565669509329087f3891495f166b85db1e100d"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (169592, "4590c4acd6677b6c8bb3f56723e6bef881d83424721c8abc76302cc8d848a102"),
}
EXPECTED_EXTERNAL_HASHES = {
    "docs/baseline-repository-reconciliation-current-grant-revocation-receipt.md": BASELINE_SHA256,
    "src/test/resources/features/repository-creation-and-browsing.feature": FEATURE_SHA256,
    "docs/reports/req-repo-012-current-grant-revocation/manifest.json": TECHNICAL_MANIFEST_SHA256,
    "docs/reports/req-repo-012-current-grant-revocation/validation.log": TECHNICAL_VALIDATION_SHA256,
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java": "ac3cec14c2ad16fb49eb382f35c1646bd67e85f21721eeb0dbf1aba4c391176f",
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java": "1e41f02cc0b425122d1b35b31c420ce8c30e59201643ae990f3f3de04a008728",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "4e07ac72d76ef0c474e24ef93f4eed26e399c49c0887595b8c1262274b600f29",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": "2d9333ea4cd8e5b4f884d1ad1c3307de342e79789b9795c0004d399574c53472",
}
EXPECTED_SOURCE_BLOBS = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java": "89e8cd72aaa65d30f8c93d6d72ab20f7b882fb92",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java": "f6d90355147eed06828fa17d51f70e6d742ab647",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": "473a495b093d6786648410b09a32126ef9a9fe04",
}
EXPECTED_DIGESTS = {
    "aggregate": "07687626aa2ba201c6bc35d067d7c245e10c24f88b138167c04a525ea8d0d51f",
    "changed": "4ba0a6328b4796901b7358cd2cf31a31037482356cb3ebca83237058f5611c89",
    "tests": "f55799a2c89c30b86cfad3f1e866178d071d3c825d37599a060f42c6f83ef46f",
    "cross": "607d2427adbaa5ce66824d9e479eec58bb59572f09209af3e48c3e93056ca2d8",
    "gaps": "5af719176e916c6cb9ef55819d3ee27279ffb589aeb14888519418dd1d6c0db9",
    "sources": "f043baaac1da36c6e1e15c3d42d8325098a46a539cb239f39bb21298e1c32752",
    "authorities": "86a28cf7b07b4fb084f52e75f184423f0a9f5021e3d1704c888752fbd216fe17",
}
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b"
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
        ("PRIVATE_HOME_PATH", b"/" + b"home/" in data or b"/" + b"Users/" in data),
        ("TEMPORARY_PATH", b"/" + b"tmp/" in data or b"/var/" + b"tmp/" in data),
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


def find_class(receipt: dict, suffix: str, support: bool = False) -> dict | None:
    key = "requirementRelevantSupport" if support else "classCoverage"
    for item in receipt["changedProductionCoverage"][key]:
        if item["class"].endswith(suffix):
            return item
    return None


def find_method(class_item: dict | None, name: str, descriptor_prefix: str | None = None) -> dict | None:
    if class_item is None:
        return None
    for method in class_item["selectedMethods"]:
        if method["name"] == name and (
            descriptor_prefix is None or method["descriptor"].startswith(descriptor_prefix)
        ):
            return method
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
    allowed_files = set(EXPECTED_ENTRIES + EXPECTED_EXCLUSIONS)
    required_files = set(EXPECTED_ENTRIES + ["manifest.json"])
    require(required_files.issubset(bundle_files) and bundle_files.issubset(allowed_files),
            ".", "NO_EXTRA_OR_MISSING_FILES", findings)

    source = manifest.get("source", {})
    require(source.get("commit") == SOURCE_COMMIT and source.get("tree") == SOURCE_TREE,
            "manifest.json", "SOURCE_REVISION", findings)
    require(source.get("implementationCommit") == IMPLEMENTATION_COMMIT and
            source.get("implementationTree") == IMPLEMENTATION_TREE,
            "manifest.json", "IMPLEMENTATION_REVISION", findings)
    require(source.get("baselineId") == BASELINE_ID and
            source.get("baselineSha256") == BASELINE_SHA256 and
            source.get("featureSha256") == FEATURE_SHA256 and
            source.get("scenarioBlockSha256") == SCENARIO_BLOCK_SHA256 and
            source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256 and
            source.get("requirementStatus") == "not-implemented",
            "manifest.json", "SOURCE_AUTHORITIES", findings)

    for path_value, expected in EXPECTED_EXTERNAL_HASHES.items():
        external_hash(path_value, expected, findings)
    for path_value, expected_blob in EXPECTED_SOURCE_BLOBS.items():
        try:
            actual_blob = subprocess.check_output(
                ["git", "hash-object", str(PROJECT_ROOT / path_value)], text=True
            ).strip()
            require(actual_blob == expected_blob, path_value, "COMMITTED_BLOB", findings)
        except subprocess.CalledProcessError:
            findings.append({"path": path_value, "rule": "GIT_HASH_OBJECT"})
    try:
        source_tree = subprocess.check_output(
            ["git", "rev-parse", f"{SOURCE_COMMIT}^{{tree}}"],
            cwd=PROJECT_ROOT, text=True,
        ).strip()
        implementation_tree = subprocess.check_output(
            ["git", "rev-parse", f"{IMPLEMENTATION_COMMIT}^{{tree}}"],
            cwd=PROJECT_ROOT, text=True,
        ).strip()
        require(source_tree == SOURCE_TREE, "manifest.json", "COMMIT_TREE_BINDING", findings)
        require(implementation_tree == IMPLEMENTATION_TREE,
                "manifest.json", "IMPLEMENTATION_TREE_BINDING", findings)
        ancestor = subprocess.run(
            ["git", "merge-base", "--is-ancestor", IMPLEMENTATION_COMMIT, SOURCE_COMMIT],
            cwd=PROJECT_ROOT, check=False,
        ).returncode == 0
        require(ancestor, "manifest.json", "IMPLEMENTATION_ANCESTOR", findings)
    except subprocess.CalledProcessError:
        findings.append({"path": "manifest.json", "rule": "SOURCE_COMMITS_PRESENT"})

    try:
        baseline = (PROJECT_ROOT /
            "docs/baseline-repository-reconciliation-current-grant-revocation-receipt.md").read_bytes()
        feature = (PROJECT_ROOT /
            "src/test/resources/features/repository-creation-and-browsing.feature").read_bytes()
        require(sha256(baseline) == BASELINE_SHA256, "baseline", "BASELINE_SHA256", findings)
        require(sha256(feature) == FEATURE_SHA256, "feature", "FEATURE_SHA256", findings)
        feature_text = feature.decode("utf-8")
        tag = "  @REQ-REPO-012 @functional-requirement @non-functional-requirement @not-implemented"
        start = feature_text.index(tag)
        end = feature_text.index("\n  @REQ-REPO-007 ", start)
        block = feature_text[start:end + 1].encode("utf-8")
        require(sha256(block) == SCENARIO_BLOCK_SHA256,
                "feature", "SCENARIO_BLOCK_SHA256", findings)
        require(feature_text.count("@REQ-REPO-012") == 1,
                "feature", "UNIQUE_REQUIREMENT_TAG", findings)
    except (OSError, UnicodeDecodeError, ValueError) as failure:
        findings.append({"path": "feature", "rule": "FEATURE_BOUNDARY", "detail": str(failure)})

    try:
        child = (PROJECT_ROOT /
            "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java"
        ).read_text(encoding="utf-8")
        require("new ProcessBuilder(command)" in child and "environment.clear();" in child and
                '"-javaagent' not in child,
                "BoundedChildJvm.java", "UNINSTRUMENTED_CHILD_JVM_GAP", findings)
    except OSError as failure:
        findings.append({"path": "BoundedChildJvm.java", "rule": "READ", "detail": str(failure)})

    try:
        receipt = json.loads((BASE / "coverage-receipt.json").read_text(encoding="utf-8"))
        require(receipt.get("requirementId") == "REQ-REPO-012",
                "coverage-receipt.json", "REQUIREMENT", findings)
        require(receipt.get("result") == "PASS_WITH_GAPS" and
                receipt.get("status") == "COVERAGE_GENERATED_CLEAN_REPRODUCIBLE_WITH_GAPS" and
                receipt.get("currentRequirementStatus") == "not-implemented" and
                receipt.get("finalCompletionClaim") is False,
                "coverage-receipt.json", "HONEST_RESULT", findings)
        boundary = receipt.get("sourceBoundary", {})
        require(boundary.get("headCommit") == SOURCE_COMMIT and
                boundary.get("headTree") == SOURCE_TREE and
                boundary.get("implementationCommit") == IMPLEMENTATION_COMMIT and
                boundary.get("implementationTree") == IMPLEMENTATION_TREE and
                boundary.get("headAndTreeUnchangedAcrossCommand") is True and
                boundary.get("gitStatusBeforeCommand") == "CLEAN" and
                boundary.get("gitStatusAfterCommandBeforeBundleCreation") == "CLEAN" and
                boundary.get("outputDirectoryAbsentBeforeCommand") is True and
                boundary.get("allChangedProductionSourcesUnchangedAcrossCoverage") is True,
                "coverage-receipt.json", "CLEAN_SOURCE_BOUNDARY", findings)
        technical = boundary.get("technicalEvidence", {})
        require(technical.get("sha256") == TECHNICAL_MANIFEST_SHA256 and
                technical.get("validationSha256") == TECHNICAL_VALIDATION_SHA256 and
                technical.get("repeatCountObservedBeforeCoverage") == 2 and
                technical.get("validationResult") == "PASS_TWICE",
                "coverage-receipt.json", "TECHNICAL_AUTHORITY", findings)
        require(canonical_digest(boundary.get("changedProductionSources")) == EXPECTED_DIGESTS["sources"] and
                canonical_digest(boundary.get("externalAuthorities")) == EXPECTED_DIGESTS["authorities"],
                "coverage-receipt.json", "SOURCE_HASH_CONTINUITY", findings)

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
                execution.get("capturePipelineUsed") is True and
                execution.get("mavenExitReadFromPipeStatus") is True,
                "coverage-receipt.json", "EXACT_COMMAND", findings)
        require(execution.get("mavenExit") == 0 and
                execution.get("mavenTerminalResult") == "BUILD SUCCESS" and
                execution.get("totalTime") == "01:26 min" and
                execution.get("reactorProjects") == 27 and
                execution.get("reactorFailures") == 0 and
                execution.get("result") == "PASS",
                "coverage-receipt.json", "MAVEN_PASS", findings)
        clean = execution.get("cleanEvidenceBinding", {})
        require(clean.get("singleCleanVerifyMavenProcess") is True and
                clean.get("cleanGoalExecutionLines") == 26 and
                clean.get("gitAloneInput") is True and
                clean.get("fullyBoundMeaningfulRedCommittedBeforeClean") is True and
                clean.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256 and
                clean.get("targetRestorationPerformed") is False and
                clean.get("copyOrSynthesisIntoTargetBetweenCleanAndVerify") is False and
                clean.get("interposedCommandBetweenCleanAndVerify") is False and
                clean.get("focusedRerunRequired") is False and clean.get("result") == "PASS",
                "coverage-receipt.json", "CLEAN_GIT_ONLY_BINDING", findings)
        require(execution.get("rawCapture") == {
                    "bytes": 323593,
                    "destroyAfterBundleValidation": True,
                    "durable": False,
                    "lfLines": 1899,
                    "sha256": "b853e40d9da52ee03821546c1989957dd43d240d8c9c8b22c9dfa4d6cf1e4aa7",
                }, "coverage-receipt.json", "RAW_CAPTURE_BINDING", findings)
        require(execution.get("sanitizedLog") == {
                    "bytes": 311844,
                    "lines": 1899,
                    "path": LOG_PATH,
                    "sha256": "f248b23533982d1b45c0cfb44411c9f46b38a9fdcf3640540123505a2490bd9d",
                }, "coverage-receipt.json", "SANITIZED_LOG_BINDING", findings)

        require(canonical_digest(receipt.get("testEvidence")) == EXPECTED_DIGESTS["tests"],
                "coverage-receipt.json", "TEST_EVIDENCE_DIGEST", findings)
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
        cucumber = tests.get("cucumber", {})
        expected_runners = [
            ("ReqRepo001AcceptanceTest", "REQ-REPO-001", 9),
            ("ReqRepo005AcceptanceTest", "REQ-REPO-005", 24),
            ("ReqRepo008AcceptanceTest", "REQ-REPO-008", 37),
            ("ReqRepo009AcceptanceTest", "REQ-REPO-009", 40),
            ("ReqRepo010AcceptanceTest", "REQ-REPO-010", 56),
            ("ReqRepo011AcceptanceTest", "REQ-REPO-011", 40),
            ("ReqRepo012AcceptanceTest", "REQ-REPO-012", 50),
            ("ReqSqlite013AcceptanceTest", "REQ-SQLITE-013", 61),
        ]
        require(cucumber.get("result") == "PASS" and cucumber.get("scenarios") == 8 and
                cucumber.get("steps") == 317 and cucumber.get("failures") == 0 and
                cucumber.get("errors") == 0 and
                cucumber.get("mavenConsoleSummary") ==
                    {"tests": 1112, "failures": 0, "errors": 0, "skipped": 1104} and
                [(item.get("runner"), item.get("requirement"), item.get("steps"))
                 for item in cucumber.get("byRunner", [])] == expected_runners,
                "coverage-receipt.json", "CUCUMBER_PASS", findings)
        focused = cucumber.get("focusedReqRepo012", {})
        require(focused.get("runner") == "ReqRepo012AcceptanceTest" and
                focused.get("scenarios") == 1 and focused.get("sourceSteps") == 49 and
                focused.get("reportedPassingStepExecutionsIncludingHook") == 50 and
                focused.get("separatePostCleanRerunPerformed") is False,
                "coverage-receipt.json", "FOCUSED_REQ012", findings)
        correlation = tests.get("correlation", {})
        require(correlation.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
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

        require(canonical_digest(receipt.get("aggregateReport")) == EXPECTED_DIGESTS["aggregate"],
                "coverage-receipt.json", "AGGREGATE_DIGEST", findings)
        aggregate = receipt.get("aggregateReport", {})
        require(aggregate.get("result") == "PASS" and
                aggregate.get("counters") == EXPECTED_AGGREGATE_COUNTERS and
                [(item.get("module"), item.get("classes"))
                 for item in aggregate.get("bundles", [])] == EXPECTED_BUNDLES and
                {item.get("path"): (item.get("bytes"), item.get("sha256"))
                 for item in aggregate.get("reports", [])} == EXPECTED_AGGREGATE_REPORTS,
                "coverage-receipt.json", "AGGREGATE_REPORT", findings)

        require(canonical_digest(receipt.get("changedProductionCoverage")) == EXPECTED_DIGESTS["changed"],
                "coverage-receipt.json", "CHANGED_COVERAGE_DIGEST", findings)
        acl = find_class(receipt, "CurrentStableGroupRepositoryCreationAuthorizationAcl")
        config_class = find_class(receipt, "LocalAuthenticationConfiguration")
        adapter = find_class(receipt, "SqliteNamespaceCatalogAdapter")
        access = find_class(receipt, "SqliteCurrentGroupPermissionAccess", support=True)
        require(acl is not None and acl.get("counters", {}).get("instruction") ==
                    {"covered": 43, "missed": 3, "percent": 93.48, "total": 46} and
                acl.get("counters", {}).get("branch") ==
                    {"covered": 1, "missed": 1, "percent": 50.0, "total": 2},
                "coverage-receipt.json", "ACL_CLASS", findings)
        acl_resolve = find_method(acl, "resolveCurrentPrincipalCapabilities")
        require(acl_resolve is not None and acl_resolve["counters"]["instruction"] ==
                    {"covered": 21, "missed": 3, "percent": 87.5, "total": 24} and
                acl_resolve["counters"]["branch"] ==
                    {"covered": 1, "missed": 1, "percent": 50.0, "total": 2},
                "coverage-receipt.json", "ACL_RESOLVE", findings)
        changed_beans = {
            "groupCatalogService": 12,
            "groupCatalogAuthorizationPort": 5,
            "currentStableGroupRepositoryCreationAuthorizationAcl": 5,
            "onlineVanillaRepositoryCreationUseCase": 7,
            "onlineVanillaRepositoryCompletionUseCase": 8,
        }
        for name, instructions in changed_beans.items():
            bean = find_method(config_class, name)
            require(bean is not None and
                    bean["counters"]["instruction"] ==
                        {"covered": instructions, "missed": 0, "percent": 100.0, "total": instructions} and
                    "branch" not in bean["counters"],
                    "coverage-receipt.json", f"BEAN_{name}", findings)
        point_query = find_method(adapter, "findCurrentGroupPermission")
        point_lambda = find_method(adapter, "lambda$findCurrentGroupPermission$0")
        open_existing = find_method(adapter, "openExistingSchema")
        open_boolean = find_method(adapter, "open", "(Z)")
        find_exact = find_method(access, "findExact")
        require(point_query is not None and point_query["counters"]["instruction"]["covered"] == 8 and
                point_lambda is not None and point_lambda["counters"]["instruction"]["covered"] == 13 and
                open_existing is not None and open_existing["counters"]["instruction"]["covered"] == 4,
                "coverage-receipt.json", "EXACT_POINT_QUERY", findings)
        require(open_boolean is not None and open_boolean["counters"]["instruction"] ==
                    {"covered": 42, "missed": 6, "percent": 87.5, "total": 48} and
                open_boolean["counters"]["branch"] ==
                    {"covered": 4, "missed": 2, "percent": 66.67, "total": 6},
                "coverage-receipt.json", "OPEN_BOOLEAN", findings)
        require(find_exact is not None and find_exact["counters"]["instruction"] ==
                    {"covered": 64, "missed": 5, "percent": 92.75, "total": 69} and
                find_exact["counters"]["branch"] ==
                    {"covered": 5, "missed": 3, "percent": 62.5, "total": 8},
                "coverage-receipt.json", "FIND_EXACT", findings)

        require(canonical_digest(receipt.get("crossModuleCorrelation")) == EXPECTED_DIGESTS["cross"] and
                canonical_digest(receipt.get("coverageGaps")) == EXPECTED_DIGESTS["gaps"],
                "coverage-receipt.json", "GAP_DIGESTS", findings)
        cross = receipt.get("crossModuleCorrelation", {})
        require(cross.get("result") == "PASS_WITH_SEPARATE_JVM_GAP" and
                cross.get("bootstrapModuleExecPresent") is False and
                cross.get("namespaceCatalogInfrastructureModuleExecPresent") is False and
                cross.get("dependentProductionClassesCoveredFromAcceptanceJvm") is True and
                cross.get("bootstrapAnalyzedClasses") == 41 and
                cross.get("separateJvmGap", {}).get("status") == "RETAINED",
                "coverage-receipt.json", "CROSS_MODULE_GAP", findings)
        gaps = receipt.get("coverageGaps", {})
        require(gaps.get("artificialTestsAddedForPercentage") is False and
                gaps.get("directJUnitBehaviorTestsAdded") is False and
                gaps.get("changedProductionZeroCoveredMethods") == [] and
                len(gaps.get("unrelatedBootstrapZeroCoveredMethods", [])) == 9 and
                gaps.get("separateChildJvmInstrumentationGap") == "REQ-REPO-009",
                "coverage-receipt.json", "HONEST_GAPS", findings)
        writes = receipt.get("taskWriteBoundary", {})
        require(writes.get("createdOnlyUnder") ==
                    "docs/reports/req-repo-012-current-grant-revocation-coverage" and
                writes.get("existingTrackedFilesModified") == 0 and
                writes.get("sourceModified") is False and
                writes.get("acceptanceModified") is False and
                writes.get("gherkinOrStatusModified") is False and
                writes.get("baselineModified") is False and
                writes.get("pomOrCoverageConfigurationModified") is False and
                writes.get("targetArtifactsPersistedInBundle") is False and
                writes.get("plannedCommitMessage") ==
                    "docs(coverage): record current-grant recovery coverage",
                "coverage-receipt.json", "WRITE_BOUNDARY", findings)
    except (OSError, KeyError, TypeError, json.JSONDecodeError) as failure:
        findings.append({"path": "coverage-receipt.json", "rule": "RECEIPT", "detail": str(failure)})

    try:
        sanitization = json.loads((BASE / "sanitization-report.json").read_text(encoding="utf-8"))
        log_data = (BASE / LOG_PATH).read_bytes()
        log_meta = sanitization.get("log", {})
        require(sanitization.get("result") == "PASS" and
                log_meta.get("inputSha256") ==
                    "b853e40d9da52ee03821546c1989957dd43d240d8c9c8b22c9dfa4d6cf1e4aa7" and
                log_meta.get("inputBytes") == 323593 and log_meta.get("inputLfLines") == 1899 and
                log_meta.get("outputSha256") == sha256(log_data) ==
                    "f248b23533982d1b45c0cfb44411c9f46b38a9fdcf3640540123505a2490bd9d" and
                log_meta.get("outputBytes") == len(log_data) == 311844 and
                log_meta.get("outputLfLines") == log_data.count(b"\n") == 1899 and
                log_meta.get("terminalLfRetained") is True,
                "sanitization-report.json", "LOG_BINDING", findings)
        require(all(value == 0 for value in sanitization.get("scan", {}).values()),
                "sanitization-report.json", "ZERO_SANITIZATION_FINDINGS", findings)
        text = log_data.decode("utf-8", errors="strict")
        require(text.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26,
                LOG_PATH, "CLEAN_GOAL_COUNT", findings)
        require(text.count("[INFO] BUILD SUCCESS") == 1 and
                "[INFO] Total time:  01:26 min" in text,
                LOG_PATH, "BUILD_SUCCESS", findings)
        require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", text, re.MULTILINE)) == 39 and
                "[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0" in text and
                "[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0" in text,
                LOG_PATH, "ALL_DOMAIN_JAVASPEC", findings)
        scenarios = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", text, re.MULTILINE)
        steps = re.findall(r"^(\d+) steps \((\d+) passed\)$", text, re.MULTILINE)
        require(scenarios == [("1", "1")] * 8 and
                steps == [("9", "9"), ("24", "24"), ("37", "37"), ("40", "40"),
                          ("56", "56"), ("40", "40"), ("50", "50"), ("61", "61")],
                LOG_PATH, "CUCUMBER_TOTALS", findings)
        require("Tests run: 1112, Failures: 0, Errors: 0, Skipped: 1104" in text and
                "@REQ-REPO-012 @functional-requirement @non-functional-requirement @not-implemented" in text,
                LOG_PATH, "REQ012_STATUS_AND_RESULT", findings)
        for path_value in EXPECTED_EXECUTION_DATA:
            require(f"Loading execution data file [PROJECT_ROOT]/{path_value}" in text,
                    LOG_PATH, "AGGREGATE_EXECUTION_DATA", findings)
        require("Analyzed bundle 'namespace-catalog-reactive-infrastructure' with 32 classes" in text and
                "Analyzed bundle 'bootstrap-application' with 41 classes" in text,
                LOG_PATH, "DEPENDENT_MODULE_ANALYSIS", findings)
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append({"path": "sanitization-report.json", "rule": "SANITIZATION", "detail": str(failure)})

    try:
        summary = (BASE / "coverage-summary.md").read_text(encoding="utf-8")
        for required in (
            "`PASS_WITH_GAPS`",
            "39 committed domain javaspec classes passed 169/169 examples",
            "**8/8** | **317/317**",
            "32,093",
            "CurrentStableGroupRepositoryCreationAuthorizationAcl",
            "REQ-REPO-009 launches child JVMs",
            "@not-implemented",
        ):
            require(required in summary, "coverage-summary.md", "SUMMARY_FACT", findings)
    except OSError as failure:
        findings.append({"path": "coverage-summary.md", "rule": "READ", "detail": str(failure)})

    canonical_entries = json.dumps(entries, sort_keys=True, separators=(",", ":")).encode("utf-8")
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-012",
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
