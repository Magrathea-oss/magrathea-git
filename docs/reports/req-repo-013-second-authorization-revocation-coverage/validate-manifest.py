#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-013 clean aggregate coverage bundle."""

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
REPORT_PREFIX = "docs/reports/req-repo-013-second-authorization-revocation-coverage/"
SOURCE_COMMIT = "a55462d2a500bba4001b16457470340597a805fb"
SOURCE_TREE = "bd0dcb215ff38f4fbf6df81d562f44ddb33696ea"
BASELINE_ID = "BL-REPOSITORY-RECONCILIATION-SECOND-AUTHORIZATION-REVOCATION-v1"
BASELINE_SHA256 = "f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838"
TECHNICAL_MANIFEST_SHA256 = "19da226ed4e6efd5e3b0a7d96a4c0efb8c63ee3ae0319f8cedc510c28a3b2c72"
TECHNICAL_VALIDATION_SHA256 = "1c09b5d90b5e0c7dd03eb223af7b0fc18277a200014930fd3af67692c474154e"
LOG_1 = "00-clean-dual-bdd-aggregate-coverage-attempt-1-failed.log"
LOG_2 = "01-clean-dual-bdd-aggregate-coverage-attempt-2-passed.log"
EXPECTED_ENTRIES = sorted([
    LOG_1,
    LOG_2,
    "coverage-receipt.json",
    "coverage-summary.md",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
EXPECTED_PAYLOAD_HASHES = {
    LOG_1: "f0df5e28fe661208ccb23eb57fb49d29aab7a986e7beaf9af7423370b2386bf9",
    LOG_2: "d50d549e12b1e3b100746d40dd9108d3f1fb7d661d9f7116d91f096638e6d216",
    "coverage-receipt.json": "3e98bb25db0cb6a4246a4411b4c6c01f4fd16a52f2d870dcf0c5289f4588530e",
    "coverage-summary.md": "e7016d2c9c43719afdc22527827334d71b32cf6e4a5e521747ad71c83b844afe",
    "sanitization-report.json": "138d4038a6eb476ab41edcfaa8d1bdd47ecb254d0b0995a97a95a932c2d563b0",
}
EXPECTED_PAYLOAD_SIZES = {
    LOG_1: (359145, 2004),
    LOG_2: (359548, 2020),
    "coverage-receipt.json": (71634, 2313),
    "coverage-summary.md": (13429, 127),
    "sanitization-report.json": (3927, 106),
}
EXPECTED_DIGESTS = {
    "authority": "9139da3c6ff878d880a5680437aa9dde1595063ad9dba6116a55b7f3f7a55562",
    "attempts": "1d83934200c79120ecc21626e13b1a878adc4a4045456e9e271bada87b9aca09",
    "tests": "f0f8269652d9c7e385a89031f2b7de297571910042216189288272c017b075b2",
    "aggregate": "dc5358bdb45ad05042988e65caf2a218d3af28c551f974b80f4588aae554a110",
    "targets": "f6b867448e27288984f95d21941a18984bd205f4f67b8a42db024a7544d0accb",
    "correlation": "aa9aa8ae2b518c6c8af602591a43a79fd0901c37c679714b02ac69bca3016583",
    "gaps": "aed00ab856abc43360ac77c4827497853a0c2487df0be9ce525842f1e5ce880c",
    "sources": "ca9164b67fa51d813e095037a9c151ae6e710307e8ea8a52f02f7d38fd13265a",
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
    "TransactionEffectSpec,TransactionGroupSpec,ReqRepo001AcceptanceTest,"
    "ReqRepo005AcceptanceTest,ReqRepo008AcceptanceTest,"
    "ReqRepo009AcceptanceTest,ReqRepo010AcceptanceTest,"
    "ReqRepo011AcceptanceTest,ReqRepo012AcceptanceTest,"
    "ReqRepo013AcceptanceTest,ReqSqlite013AcceptanceTest "
    "-Dsurefire.failIfNoSpecifiedTests=false -Dstyle.color=never"
)
EXPECTED_AGGREGATE_COUNTERS = {
    "instruction": {"covered": 32093, "missed": 89561, "percent": 26.38, "total": 121654},
    "branch": {"covered": 1759, "missed": 7579, "percent": 18.84, "total": 9338},
    "line": {"covered": 6790, "missed": 18773, "percent": 26.56, "total": 25563},
    "complexity": {"covered": 1784, "missed": 7516, "percent": 19.18, "total": 9300},
    "method": {"covered": 1285, "missed": 3319, "percent": 27.91, "total": 4604},
    "class": {"covered": 361, "missed": 544, "percent": 39.89, "total": 905},
}
EXPECTED_CLASS_COUNTERS = {
    "works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase":
        {"instruction": (153, 153), "branch": (2, 2), "line": (29, 29), "method": (12, 12)},
    "works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl":
        {"instruction": (43, 46), "branch": (1, 2), "line": (10, 11), "method": (5, 5)},
    "works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle":
        {"instruction": (297, 341), "branch": (26, 40), "line": (83, 93), "method": (17, 19)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter":
        {"instruction": (878, 2967), "branch": (22, 216), "line": (215, 736), "method": (39, 98)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteCurrentGroupPermissionAccess":
        {"instruction": (128, 143), "branch": (11, 16), "line": (32, 35), "method": (4, 4)},
    "works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction":
        {"instruction": (714, 839), "branch": (46, 88), "line": (186, 230), "method": (22, 25)},
    "works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl":
        {"instruction": (44, 49), "branch": (1, 2), "line": (9, 10), "method": (4, 4)},
    "works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter":
        {"instruction": (389, 455), "branch": (31, 54), "line": (98, 111), "method": (18, 19)},
}
EXPECTED_SOURCE_HASHES = {
    "acceptance-tests/pom.xml": "19eefb2ea16d16c51712d4c67402910909d979e653403ebcb126f4b2af3259c0",
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo013AcceptanceTest.java": "448ad0912249fbc025cda0fff5b8c40440328312d313818f513db4f9f37299aa",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo009/acceptance/BoundedChildJvm.java": "ac3cec14c2ad16fb49eb382f35c1646bd67e85f21721eeb0dbf1aba4c391176f",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/SecondAuthorizationRevocationReconciliationHarness.java": "6881fe78ee48750242723f4f6ba83b7a790488273184fef6d0d5682f701a6f09",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/SecondAuthorizationRevocationReconciliationSteps.java": "a67d184349e10cf91233d1f41ac0c7d933b6554dd8e709a9989fa1872bf5deaf",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/CurrentStableGroupRepositoryCreationAuthorizationAcl.java": "1e41f02cc0b425122d1b35b31c420ce8c30e59201643ae990f3f3de04a008728",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalHostedRepositoryReadinessAcl.java": "68b606e63d3192f21302b33197ab246f8d95c155680c219da99ca380fe449989",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java": "49e4498e61942d9c5676134ffc759ecb8ccc64313cb74280cf242a57ff3cdc41",
    "coverage-report/pom.xml": "a2380d2ecbf15e1d84fad05151b1b8d1a55a29c2e4b8e73148ba9b9769f9c54a",
    "docs/baseline-repository-reconciliation-second-authorization-revocation-receipt.md": BASELINE_SHA256,
    "docs/reports/req-repo-013-second-authorization-revocation/manifest.json": TECHNICAL_MANIFEST_SHA256,
    "git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryProvisioningAdapter.java": "38412059b1c6d97176a0411260542422f2d53d88342eaf9c9431a6abbf164bec",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/OnlineVanillaRepositoryCompletionUseCase.java": "d403c71940fff9bd303f4e70d642a8c946cc1676e3f02f5d25fbc6ea93a63284",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteCurrentGroupPermissionAccess.java": "7f63baa673ac783e9fc01c865e60680f2c25197509d501985342a2cb259e8ed9",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java": "2d9333ea4cd8e5b4f884d1ad1c3307de342e79789b9795c0004d399574c53472",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteOnlineVanillaRepositoryCompletionTransaction.java": "307754b3e26f5df06329fadc8aa19a4c21fe272cea8f916189e05559db3075ce",
    "pom.xml": "6bd16f797bb767aea0a1679b337b91dcada2ff355e97e398ece53bc7ea7a3206",
    "src/test/resources/features/repository-creation-and-browsing.feature": "e1ddbccb5a118460d5be79c382333535b522bb339680759577f1a09bb9ce953e",
}
EXPECTED_ARTIFACTS = {
    "identity-access-domain/target/jacoco.exec": (57030, "16ec82fedeb1a36450e639e5705232f8bfeb6dadb75da0b3f799c9f3c629e385"),
    "namespace-catalog-domain/target/jacoco.exec": (59974, "1dd5aaf1db74ed0a30fa53f786ca55fed5b7c4c38f9e092208a6035fe8e0a1d3"),
    "repository-governance-domain/target/jacoco.exec": (80399, "3eb307c1b264cc0046b0a38bdba370025e09f7452ce0b06b9dd024623ac96143"),
    "code-review-domain/target/jacoco.exec": (56464, "c1e1c2a0c316065a3a373cdadc9faac062cec24514bcc9a496d52713f8899c1b"),
    "acceptance-tests/target/jacoco.exec": (368691, "439f819669591b31fe5caaa6f39c95b34e67ecb4855d0056d46abac39b6b20e9"),
    "coverage-report/target/site/jacoco-aggregate/index.html": (20525, "6b9cf801a5946f3242238d3016611497e3ca2e6e47179fd205451d8aa03b48df"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.xml": (3496728, "76b77cf5a6e01323052bee2af86383b8b38fbfa2cadbb438d2736ac881d3614b"),
    "coverage-report/target/site/jacoco-aggregate/jacoco.csv": (169592, "4590c4acd6677b6c8bb3f56723e6bef881d83424721c8abc76302cc8d848a102"),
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


def canonical_digest(value: object) -> str:
    data = json.dumps(value, sort_keys=True, separators=(",", ":")).encode("utf-8")
    return sha256(data)


def safe_relative(value: str) -> bool:
    path = PurePosixPath(value)
    return not path.is_absolute() and ".." not in path.parts


def git_text(*args: str) -> str:
    return subprocess.check_output(
        ["git", *args], cwd=PROJECT_ROOT, text=True
    ).strip()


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


def load_json(path: Path, findings: list[dict[str, str]]) -> dict[str, object]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, path.name, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, path.name, "JSON_OBJECT")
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
            cwd=PROJECT_ROOT,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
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
    require(manifest.get("schemaVersion") == 1, findings, "manifest.json", "SCHEMA")
    require(manifest.get("requirementId") == "REQ-REPO-013", findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
            findings, "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS_WITH_GAPS", findings,
            "manifest.json", "RESULT")
    source = manifest.get("source", {})
    require(isinstance(source, dict) and source.get("commit") == SOURCE_COMMIT
            and source.get("tree") == SOURCE_TREE
            and source.get("baselineId") == BASELINE_ID
            and source.get("baselineSha256") == BASELINE_SHA256
            and source.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and source.get("technicalValidationSha256") == TECHNICAL_VALIDATION_SHA256,
            findings, "manifest.json", "SOURCE_BOUNDARY")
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
        if not path.is_file():
            continue
        data = path.read_bytes()
        require(entry.get("sha256") == sha256(data), findings, value, "SHA256")
        require(entry.get("bytes") == len(data), findings, value, "BYTES")
        require(entry.get("lines") == data.count(b"\n"), findings, value, "LINES")
    allowed = set(EXPECTED_ENTRIES + EXPECTED_EXCLUSIONS)
    actual = {path.name for path in BASE.iterdir() if path.is_file()}
    require(actual <= allowed and set(EXPECTED_ENTRIES + ["manifest.json"]) <= actual,
            findings, ".", "FILE_SET")
    return manifest_bytes, entries


def validate_payload_hashes(findings: list[dict[str, str]]) -> None:
    for name, expected_hash in EXPECTED_PAYLOAD_HASHES.items():
        path = BASE / name
        if not path.is_file():
            add(findings, name, "MISSING_PAYLOAD")
            continue
        data = path.read_bytes()
        expected_bytes, expected_lines = EXPECTED_PAYLOAD_SIZES[name]
        require(sha256(data) == expected_hash, findings, name, "PINNED_SHA256")
        require(len(data) == expected_bytes, findings, name, "PINNED_BYTES")
        require(data.count(b"\n") == expected_lines, findings, name, "PINNED_LINES")


def validate_external_sources(receipt: dict[str, object],
                              findings: list[dict[str, str]]) -> None:
    source_hashes = receipt.get("sourceHashes")
    require(source_hashes == EXPECTED_SOURCE_HASHES, findings,
            "coverage-receipt.json", "SOURCE_HASH_SET")
    if not isinstance(source_hashes, dict):
        return
    for value, expected in EXPECTED_SOURCE_HASHES.items():
        require(safe_relative(value), findings, value, "SAFE_EXTERNAL_PATH")
        path = PROJECT_ROOT / value
        require(path.is_file() and not path.is_symlink(), findings,
                value, "EXTERNAL_REGULAR_FILE")
        if path.is_file():
            require(sha256(path.read_bytes()) == expected, findings,
                    value, "EXTERNAL_SHA256")


def validate_receipt(findings: list[dict[str, str]]) -> dict[str, object]:
    receipt = load_json(BASE / "coverage-receipt.json", findings)
    require(receipt.get("schemaVersion") == 1
            and receipt.get("requirementId") == "REQ-REPO-013"
            and receipt.get("classification") == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and receipt.get("result") == "PASS_WITH_GAPS",
            findings, "coverage-receipt.json", "HEADER")
    require(receipt.get("coverageCommand") == EXACT_COMMAND, findings,
            "coverage-receipt.json", "EXACT_COMMAND")
    digest_fields = {
        "authority": receipt.get("authorityBoundary"),
        "attempts": receipt.get("attempts"),
        "tests": receipt.get("successfulTestEvidence"),
        "aggregate": receipt.get("aggregateReport"),
        "targets": receipt.get("targetCoverage"),
        "correlation": receipt.get("authorizationPathCorrelation"),
        "gaps": receipt.get("honestGaps"),
        "sources": receipt.get("sourceHashes"),
    }
    for name, value in digest_fields.items():
        require(canonical_digest(value) == EXPECTED_DIGESTS[name], findings,
                "coverage-receipt.json", f"{name.upper()}_DIGEST")
    authority = receipt.get("authorityBoundary", {})
    require(isinstance(authority, dict)
            and authority.get("sourceCommit") == SOURCE_COMMIT
            and authority.get("sourceTree") == SOURCE_TREE
            and authority.get("technicalManifestSha256") == TECHNICAL_MANIFEST_SHA256
            and authority.get("technicalValidatorOutputsByteIdentical") is True
            and authority.get("productionModified") is False
            and authority.get("acceptanceOrGherkinModified") is False
            and authority.get("pomOrCoverageConfigurationModified") is False,
            findings, "coverage-receipt.json", "ZERO_SOURCE_CONFIG_DIFF")
    tests = receipt.get("successfulTestEvidence", {})
    java = tests.get("javaspec", {}) if isinstance(tests, dict) else {}
    cucumber = tests.get("cucumber", {}) if isinstance(tests, dict) else {}
    require(java.get("specificationClasses") == 39 and java.get("examples") == 169,
            findings, "coverage-receipt.json", "JAVASPEC_COUNTS")
    require(cucumber.get("scenarios") == 9
            and cucumber.get("passingExecutions") == 377,
            findings, "coverage-receipt.json", "CUCUMBER_COUNTS")
    aggregate = receipt.get("aggregateReport", {})
    require(isinstance(aggregate, dict)
            and aggregate.get("counters") == EXPECTED_AGGREGATE_COUNTERS
            and len(aggregate.get("bundles", [])) == 24,
            findings, "coverage-receipt.json", "AGGREGATE_COUNTERS")
    targets = receipt.get("targetCoverage", [])
    target_map = {target.get("class"): target for target in targets
                  if isinstance(target, dict)} if isinstance(targets, list) else {}
    require(set(target_map) == set(EXPECTED_CLASS_COUNTERS), findings,
            "coverage-receipt.json", "TARGET_CLASS_SET")
    for class_name, expected in EXPECTED_CLASS_COUNTERS.items():
        actual = target_map.get(class_name, {}).get("counters", {})
        for counter, (covered, total) in expected.items():
            value = actual.get(counter, {}) if isinstance(actual, dict) else {}
            require(value.get("covered") == covered and value.get("total") == total,
                    findings, "coverage-receipt.json", "TARGET_COUNTER",
                    f"{class_name} {counter}")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_COVERAGE",
            findings, "coverage-receipt.json", "DATASET_BOUNDARY")
    validate_external_sources(receipt, findings)
    return receipt


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    sanitation = load_json(BASE / "sanitization-report.json", findings)
    require(sanitation.get("result") == "PASS"
            and sanitation.get("scan", {}).get("result") == "PASS"
            and sanitation.get("scan", {}).get("findingCount") == 0,
            findings, "sanitization-report.json", "SANITIZATION_RESULT")
    logs = sanitation.get("logs", [])
    require(isinstance(logs, list) and len(logs) == 2,
            findings, "sanitization-report.json", "LOG_COUNT")
    expected = {
        1: {
            "input": (371117, 2004, "1bf4bb4ce6af789ba529732becb40559fd3683754f1d3efbdda96a738dd0b302"),
            "output": (359145, 2004, EXPECTED_PAYLOAD_HASHES[LOG_1], LOG_1),
        },
        2: {
            "input": (371785, 2020, "f32cb931de25de6ea7beb68ba45235c316a9b6b05cf101f34983aa92c03ddf7c"),
            "output": (359548, 2020, EXPECTED_PAYLOAD_HASHES[LOG_2], LOG_2),
        },
    }
    if isinstance(logs, list):
        for log in logs:
            if not isinstance(log, dict) or log.get("attempt") not in expected:
                add(findings, "sanitization-report.json", "LOG_ENTRY")
                continue
            item = expected[log["attempt"]]
            input_bytes, input_lines, input_hash = item["input"]
            output_bytes, output_lines, output_hash, output_path = item["output"]
            require(log.get("inputBytes") == input_bytes
                    and log.get("inputLfLines") == input_lines
                    and log.get("inputSha256") == input_hash
                    and log.get("outputBytes") == output_bytes
                    and log.get("outputLfLines") == output_lines
                    and log.get("outputSha256") == output_hash
                    and log.get("outputPath") == output_path
                    and log.get("terminalLfRetained") is True
                    and all(value == 0 for value in log.get("scan", {}).values()),
                    findings, "sanitization-report.json", "LOG_BINDING",
                    f"attempt {log.get('attempt')}")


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
            and "[INFO] Total time:  02:38 min" in first,
            findings, LOG_1, "FAILED_ATTEMPT_RESULT")
    require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", first, re.MULTILINE)) == 39
            and first.count("1 scenarios (1 passed)") == 8
            and first.count("1 scenarios (1 failed)") == 1
            and "50 steps (16 passed, 33 skipped, 1 failed)" in first
            and "1 scenarios (1 passed)\n60 steps (60 passed)" in first,
            findings, LOG_1, "FAILED_ATTEMPT_TESTS")
    require("Cycle 1 did not freshly emit only the canonical key" in first
            and "Tests run: 1260, Failures: 1, Errors: 0, Skipped: 1251" in first
            and "Magrathea Git :: aggregate coverage report ......... SKIPPED" in first,
            findings, LOG_1, "RETAINED_REQ012_FAILURE")

    require(second.count("[INFO] BUILD SUCCESS") == 1
            and second.count("[INFO] BUILD FAILURE") == 0
            and second.count("[INFO] --- clean:3.2.0:clean (default-clean)") == 26
            and "[INFO] Total time:  01:59 min" in second,
            findings, LOG_2, "SUCCESS_RESULT")
    require(len(re.findall(r"^\[INFO\] Running spec\..*Spec$", second, re.MULTILINE)) == 39
            and "[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 23, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 113, Failures: 0, Errors: 0, Skipped: 0" in second
            and "[INFO] Tests run: 27, Failures: 0, Errors: 0, Skipped: 0" in second,
            findings, LOG_2, "ALL_JAVASPEC")
    scenarios = re.findall(r"^(\d+) scenarios \((\d+) passed\)$", second, re.MULTILINE)
    steps = re.findall(r"^(\d+) steps \((\d+) passed\)$", second, re.MULTILINE)
    require(scenarios == [("1", "1")] * 9
            and steps == [("9", "9"), ("24", "24"), ("37", "37"),
                          ("40", "40"), ("56", "56"), ("40", "40"),
                          ("50", "50"), ("60", "60"), ("61", "61")]
            and "Tests run: 1260, Failures: 0, Errors: 0, Skipped: 1251" in second,
            findings, LOG_2, "ALL_CUCUMBER")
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
            findings, LOG_2, "DEPENDENT_MODULE_ANALYSIS")


def validate_summary(findings: list[dict[str, str]]) -> None:
    try:
        summary = (BASE / "coverage-summary.md").read_text(encoding="utf-8")
    except OSError as failure:
        add(findings, "coverage-summary.md", "READ", str(failure))
        return
    required = [
        "`PASS_WITH_GAPS`",
        SOURCE_COMMIT,
        SOURCE_TREE,
        BASELINE_SHA256,
        TECHNICAL_MANIFEST_SHA256,
        TECHNICAL_VALIDATION_SHA256,
        "39 committed domain javaspec specification classes passed 169/169 examples",
        "**9/9** | **377/377**",
        "32,093",
        "OnlineVanillaRepositoryCompletionUseCase",
        "153/153 (100.00%)",
        "CurrentStableGroupRepositoryCreationAuthorizationAcl",
        "VanillaRepositoryStartupReconciliationLifecycle",
        "SqliteOnlineVanillaRepositoryCompletionTransaction",
        "LocalHostedRepositoryReadinessAcl",
        "LocalBareHostedRepositoryProvisioningAdapter",
        "first exact clean aggregate attempt failed",
        "REQ-REPO-009",
        "@not-implemented",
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


def validate_observation_artifacts(receipt: dict[str, object],
                                   findings: list[dict[str, str]]) -> None:
    aggregate = receipt.get("aggregateReport", {})
    entries = []
    if isinstance(aggregate, dict):
        entries = list(aggregate.get("executionData", [])) + list(aggregate.get("reports", []))
    receipt_map = {
        item.get("path"): (item.get("bytes"), item.get("sha256"))
        for item in entries if isinstance(item, dict)
    }
    require(receipt_map == EXPECTED_ARTIFACTS, findings,
            "coverage-receipt.json", "OBSERVATION_ARTIFACTS")
    for value, (expected_bytes, expected_hash) in EXPECTED_ARTIFACTS.items():
        path = PROJECT_ROOT / value
        if path.is_file():
            data = path.read_bytes()
            require(len(data) == expected_bytes and sha256(data) == expected_hash,
                    findings, value, "PRESENT_OBSERVATION_ARTIFACT")


def main() -> int:
    findings: list[dict[str, str]] = []
    validate_git_boundary(findings)
    manifest_bytes, entries = validate_manifest(findings)
    validate_payload_hashes(findings)
    receipt = validate_receipt(findings)
    validate_sanitization(findings)
    validate_logs(findings)
    validate_summary(findings)
    validate_observation_artifacts(receipt, findings)
    scan_count = validate_scans(findings)
    canonical_entries = json.dumps(
        entries, sort_keys=True, separators=(",", ":")
    ).encode("utf-8")
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-013",
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": "PASS" if not findings else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes) if manifest_bytes else "UNAVAILABLE",
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "externalAuthorityCount": len(EXPECTED_SOURCE_HASHES),
        "sourceCommit": SOURCE_COMMIT,
        "sourceTree": SOURCE_TREE,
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
