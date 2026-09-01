#!/usr/bin/env python3
"""Validate the authoritative REQ-REPO-015 technical V3 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
REQUIREMENT = "REQ-REPO-015"
TECHNICAL_VERSION = "V3"
ASSEMBLY_BASE_COMMIT = "c4f2eae1872d5ff88bc75a6e782637325e421b58"
ASSEMBLY_BASE_TREE = "d7a434bdbd78183646bf637a18544ffed17519ab"
VALIDATED_SOURCE_COMMIT = "b2537f81bb025dc036dc5591a3417d4568e3993a"
VALIDATED_SOURCE_TREE = "849d27c6ddf2410d156d6df444ef2d19d6cff4a1"
REPORT_PREFIX = "docs/reports/req-repo-015-creator-push-principal-mismatch-v3/"
ATTEMPT1_MANIFEST = (
    "docs/reports/req-repo-015-creator-push-principal-mismatch/manifest.json"
)
CORRECTION_MANIFEST = (
    "docs/reports/req-repo-014-candidate-publication-ordering-correction/manifest.json"
)
ATTEMPT2_PREFIX = (
    "docs/reports/req-repo-015-creator-push-principal-mismatch-v2-attempt-2/"
)
ATTEMPT2_MANIFEST = ATTEMPT2_PREFIX + "manifest.json"
ATTEMPT1_MANIFEST_SHA256 = (
    "3a54b899777176415a1bb61225eb3a752083ee27f587089d4522200428cd0240"
)
CORRECTION_MANIFEST_SHA256 = (
    "1b613e1fd9e013e3ee866db5aebee3b23da15576a6fd7f5a81f99154eda1f2ba"
)
ATTEMPT2_MANIFEST_SHA256 = (
    "33e4acd98095173270df9cad039ed01bafa59e764ed850e7da364ae23af8b7de"
)
ATTEMPT1_CHRONOLOGY_SHA256 = (
    "fe4c522c9c4a59b0e689be23ac2411b33f49f0c55bf60f190c0ef99e9d4f3ce0"
)
ATTEMPT2_CHRONOLOGY_SHA256 = (
    "a00ddff94cd5e4650310b02bac76ca35b70d2d3240edd9c247862afd8c1243dd"
)
BASELINE_PATH = (
    "docs/baseline-repository-reconciliation-creator-push-principal-mismatch-receipt.md"
)
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
REQ015_BLOCK_SHA256 = (
    "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
)
REQ014_BLOCK_SHA256 = (
    "7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d"
)
CANONICAL_RAW_SHA256 = "f6300f5836e2e5f115f97ca17740030e29bac7d32ec4a02353503f917dacbdff"
CANONICAL_SANITIZED_SHA256 = (
    "24df7b03b6d5dfab4018230f86cbec44d1407e16f46b5c4e32658f1eedd9652a"
)
FULL_RAW_SHA256 = "858ea34eaa0eb59ea83ae2a857bd21b0234683bdf2896180a8bb4f4e97fb88ae"
FULL_SANITIZED_SHA256 = (
    "ca20120d527cde38e0cb9cc3a46841724b5d5ed05ab3b6299d60870cb659197d"
)
CORRECTED_INVENTORY_SHA256 = (
    "7b4c2f177628a9bc7432c3fbc3f623bc4e40c62e4e7dfb7d006840c48908f393"
)
HELPER_SOURCE_SHA256 = (
    "2dd42bd61de12f287d043f5df7f0b22585057cdc4af6bc2444b439cc5c8ac0b3"
)
HELPER_CLASS_AGGREGATE_SHA256 = (
    "753d280d579b9bd98d85018daeab6688f858cba7178ffacd28dcf0a5eabd61af"
)
GHERKIN_SHA256 = "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2"
MESSAGES_SHA256 = "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733"
FEATURE_SET_SHA256 = "df08e6f0d692c8b6eb3608d29e99b111912c170b6ffe1295f440f17bebd7a82b"
EXPECTED_STATUSES = {
    "implemented-and-validated": 119,
    "implemented-not-e2e-validated": 5,
    "partial": 8,
    "config-only": 0,
    "placeholder": 1,
    "absent": 0,
    "not-implemented": 17,
    "needs-review": 0,
}
EXPECTED_CLASS_FINGERPRINTS = [
    ("CorrectedOfficialInventory$CaseObservation.class",
     "bde55c1cdbdb899fea34289749ed58b7e6db97570af74c13b75c353fca391873", 1947),
    ("CorrectedOfficialInventory$CommandResult.class",
     "d3264b07b309d9b927c25e6b56a9f22c318972726f28e2a175730a898db22250", 1439),
    ("CorrectedOfficialInventory$FeatureSource.class",
     "ec48e73484fac7087923231ed920b1eb7514cf573d131a58e0ae783a5433e75f", 1741),
    ("CorrectedOfficialInventory$Requirement.class",
     "3618a09895f3c3741919d3bc187df338e7f9297d36b8ebf0e9880712cf793cae", 2463),
    ("CorrectedOfficialInventory$SourceCounters.class",
     "803a09aa09202ca252e477036ac2a8a9ed3569c363fea87305bffe144da1601d", 462),
    ("CorrectedOfficialInventory.class",
     "fc3a30f7db29b18e96a994f719c8775f34b18ddca1fb91c91614b24d9459b522", 37252),
]
SOURCE_INVENTORY = {
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo015AcceptanceTest.java": (
        "24239f2e2810174146cb084a18a81df196e926f2030d3d3bdde16cff0ffcbbdd",
        "204127896dd80c1ecf482b4c7feed9066a0f9abb",
    ),
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationSteps.java": (
        "bb7f010f63807fcb39dd0b7bff8267bfd3068aef248bb2a63e01977f598461f8",
        "b23bcaedf0c05cd19f37dba4858d8a884739e93e",
    ),
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java": (
        "6fb08018fdf71e587cd8d8df4d003104b6c77453d73a7c1e66bd8aa8fd7e3955",
        "e0093460118ae2013fbbc59666b8212fb829842d",
    ),
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/ReservationOwnerMismatchReconciliationHarness.java": (
        "34f87accf4093f07343ed25db3f20c6eea423c29f5a44c9831e93ab8dd7ece62",
        "73615504406504edc6c26c370d409704cec2653c",
    ),
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/CurrentGrantRevocationReconciliationHarness.java": (
        "746c6b6e146b0e707704b241859aec59214009dd6b40c11d75a03c9a986bc12c",
        "1a8b74dc1522327abb17fd1b3f5fbd37aceac9af",
    ),
}
EXPECTED_PAYLOADS = sorted([
    "01-canonical-nine-runner.sanitized.log",
    "02-full-reactor.sanitized.log",
    "03-corrected-official-inventory.json",
    "CorrectedOfficialInventory.java",
    "README.md",
    "chronology.json",
    "inventory-provenance.json",
    "sanitization-report.json",
    "source-boundary.json",
    "story-driven-handoff.md",
    "technical-runtime-receipt.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation.json"]
EXPECTED_COMMITTED_FILES = sorted(
    REPORT_PREFIX + path
    for path in EXPECTED_PAYLOADS + ["manifest.json", "manifest-validation.json"]
)
PRIVATE_PATH = re.compile(rb"/(?:(?:home|root|tmp)/|var/tmp/)")
JDBC_URL = re.compile(rb"jdbc:[^\s]+", re.IGNORECASE)
PHC_VALUE = re.compile(
    rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.IGNORECASE
)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.IGNORECASE
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+",
    re.IGNORECASE,
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")
SCENARIO_SUMMARY = re.compile(r"(?m)^(\d+) scenarios? \((\d+) passed\)$")
STEP_SUMMARY = re.compile(r"(?m)^(\d+) steps? \((\d+) passed\)$")
SPEC_SUMMARY = re.compile(
    r"(?m)^\[INFO\] Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0, "
    r"Time elapsed: [^\n]+ -- in spec\."
)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def lf_lines(data: bytes) -> int:
    return data.count(b"\n")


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


def load_json(path: Path, findings: list[dict[str, str]]) -> dict[str, Any]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, path.name, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, path.name, "JSON_OBJECT")
        return {}
    return value


def git_output(*arguments: str) -> bytes:
    return subprocess.check_output(["git", *arguments], cwd=PROJECT_ROOT)


def git_text(*arguments: str) -> str:
    return git_output(*arguments).decode("utf-8").strip()


def git_file(commit: str, path: str) -> bytes:
    return git_output("show", f"{commit}:{path}")


def git_blob(commit: str, path: str) -> str:
    output = git_text("ls-tree", commit, "--", path)
    fields = output.split()
    return fields[2] if len(fields) >= 3 else "UNAVAILABLE"


def classify_changes(paths: list[str]) -> dict[str, int]:
    counts = {
        "production": 0,
        "pom": 0,
        "schema": 0,
        "configuration": 0,
        "gherkin": 0,
        "baseline": 0,
    }
    for path in paths:
        if path == "pom.xml" or path.endswith("/pom.xml"):
            counts["pom"] += 1
        elif path.endswith(".feature"):
            counts["gherkin"] += 1
        elif "baseline" in path:
            counts["baseline"] += 1
        elif (path.endswith((".schema.json", ".xsd"))
              or "/schema/" in path or "/schemas/" in path):
            counts["schema"] += 1
        elif (path.endswith((".properties", ".yml", ".yaml", ".toml"))
              or "/config/" in path):
            counts["configuration"] += 1
        elif path.startswith("src/main/") or "/src/main/" in path:
            counts["production"] += 1
    return counts


def extract_requirement_block(feature: bytes, requirement_id: str) -> bytes:
    starts: list[tuple[int, list[bytes]]] = []
    offset = 0
    for line in feature.splitlines(keepends=True):
        tags = line.strip().split()
        if (tags and all(tag.startswith(b"@") for tag in tags)
                and any(tag.startswith(b"@REQ-") for tag in tags)):
            starts.append((offset, tags))
        offset += len(line)
    matches = [index for index, (_, tags) in enumerate(starts)
               if requirement_id.encode("utf-8") in tags]
    if len(matches) != 1:
        return b""
    index = matches[0]
    start = starts[index][0]
    end = starts[index + 1][0] if index + 1 < len(starts) else len(feature)
    return feature[start:end]


def count_source_steps(block: bytes) -> int:
    prefixes = (b"Given ", b"When ", b"Then ", b"And ", b"But ")
    return sum(1 for line in block.splitlines()
               if line.lstrip().startswith(prefixes))


def validate_manifest(findings: list[dict[str, str]]) -> dict[str, Any]:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == REQUIREMENT, findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("technicalVersion") == TECHNICAL_VERSION, findings,
            "manifest.json", "TECHNICAL_VERSION")
    require(manifest.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY", findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS_EVIDENCE_INTEGRITY", findings,
            "manifest.json", "RESULT")
    require(manifest.get("verificationStatus")
            == "AUTHORITATIVE_TECHNICAL_EVIDENCE_PASS_COVERAGE_PENDING",
            findings, "manifest.json", "VERIFICATION_STATUS")
    require(manifest.get("baseCommit") == ASSEMBLY_BASE_COMMIT
            and manifest.get("baseTree") == ASSEMBLY_BASE_TREE, findings,
            "manifest.json", "ASSEMBLY_BASE")
    require(manifest.get("validatedSourceCommit") == VALIDATED_SOURCE_COMMIT
            and manifest.get("validatedSourceTree") == VALIDATED_SOURCE_TREE,
            findings, "manifest.json", "VALIDATED_SOURCE")
    require(manifest.get("datasetRecordingRequested") is False, findings,
            "manifest.json", "DATASET_RECORDING")
    require(manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "manifest.json", "DATASET_WRITER")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    entries = manifest.get("entries")
    require(isinstance(entries, list), findings, "manifest.json", "ENTRIES")
    if not isinstance(entries, list):
        return manifest
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(paths == EXPECTED_PAYLOADS, findings,
            "manifest.json", "PAYLOAD_PATHS")
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        relative = entry.get("path")
        if not isinstance(relative, str):
            add(findings, "manifest.json", "ENTRY_PATH")
            continue
        path = BASE / relative
        try:
            data = path.read_bytes()
        except OSError as failure:
            add(findings, relative, "READ", str(failure))
            continue
        require(path.is_file() and not path.is_symlink(), findings,
                relative, "REGULAR_FILE")
        require(entry.get("sha256") == sha256(data), findings,
                relative, "SHA256")
        require(entry.get("bytes") == len(data), findings,
                relative, "BYTES")
        require(entry.get("lfLines") == lf_lines(data), findings,
                relative, "LF_LINES")
    actual = {path.name for path in BASE.iterdir() if path.is_file()}
    mandatory = set(EXPECTED_PAYLOADS) | {"manifest.json"}
    allowed = mandatory | {"manifest-validation.json"}
    require(mandatory <= actual <= allowed, findings,
            "manifest.json", "BUNDLE_FILE_SET",
            ",".join(sorted(actual ^ mandatory)))
    return manifest


def validate_copied_maven_evidence(findings: list[dict[str, str]]) -> None:
    canonical_path = BASE / "01-canonical-nine-runner.sanitized.log"
    full_path = BASE / "02-full-reactor.sanitized.log"
    canonical_source = PROJECT_ROOT / (ATTEMPT2_PREFIX + canonical_path.name)
    full_source = PROJECT_ROOT / (ATTEMPT2_PREFIX + full_path.name)
    canonical_data = canonical_path.read_bytes()
    full_data = full_path.read_bytes()
    require(sha256(canonical_data) == CANONICAL_SANITIZED_SHA256
            and canonical_data == canonical_source.read_bytes(), findings,
            canonical_path.name, "IMMUTABLE_ATTEMPT2_COPY")
    require(sha256(full_data) == FULL_SANITIZED_SHA256
            and full_data == full_source.read_bytes(), findings,
            full_path.name, "IMMUTABLE_ATTEMPT2_COPY")
    canonical = canonical_data.decode("utf-8")
    full = full_data.decode("utf-8")
    canonical_scenarios = [tuple(map(int, match))
                           for match in SCENARIO_SUMMARY.findall(canonical)]
    canonical_steps = [tuple(map(int, match))
                       for match in STEP_SUMMARY.findall(canonical)]
    require(len(canonical_scenarios) == 9
            and sum(value[0] for value in canonical_scenarios) == 9
            and sum(value[1] for value in canonical_scenarios) == 9, findings,
            canonical_path.name, "SCENARIO_TOTALS")
    require(len(canonical_steps) == 9
            and sum(value[0] for value in canonical_steps) == 423
            and sum(value[1] for value in canonical_steps) == 423, findings,
            canonical_path.name, "EXECUTION_TOTALS")
    require(canonical.count("1 scenarios (1 passed)\n65 steps (65 passed)") == 2,
            findings, canonical_path.name, "REQ014_REQ015_65_EXECUTIONS")
    require("Tests run: 1278, Failures: 0, Errors: 0, Skipped: 1269"
            in canonical and "BUILD SUCCESS" in canonical
            and "BUILD FAILURE" not in canonical, findings,
            canonical_path.name, "MAVEN_TOTALS")

    full_scenarios = [tuple(map(int, match))
                      for match in SCENARIO_SUMMARY.findall(full)]
    full_steps = [tuple(map(int, match))
                  for match in STEP_SUMMARY.findall(full)]
    spec_examples = [int(value) for value in SPEC_SUMMARY.findall(full)]
    require(len(full_scenarios) == 118
            and sum(value[0] for value in full_scenarios) == 178
            and sum(value[1] for value in full_scenarios) == 178, findings,
            full_path.name, "SCENARIO_TOTALS")
    require(len(full_steps) == 118
            and sum(value[0] for value in full_steps) == 2555
            and sum(value[1] for value in full_steps) == 2555, findings,
            full_path.name, "EXECUTION_TOTALS")
    require(len(spec_examples) == 41 and sum(spec_examples) == 179, findings,
            full_path.name, "JAVASPEC_TOTALS")
    require("Tests run: 16761, Failures: 0, Errors: 0, Skipped: 16583"
            in full and "BUILD SUCCESS" in full
            and "BUILD FAILURE" not in full, findings,
            full_path.name, "MAVEN_TOTALS")


def validate_corrected_inventory(findings: list[dict[str, str]]) -> None:
    inventory_path = BASE / "03-corrected-official-inventory.json"
    inventory = load_json(inventory_path, findings)
    require(sha256(inventory_path.read_bytes()) == CORRECTED_INVENTORY_SHA256,
            findings, inventory_path.name, "SHA256")
    require(inventory.get("result") == "PASS"
            and inventory.get("classification")
            == "CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE"
            and inventory.get("executionCommit") == ASSEMBLY_BASE_COMMIT
            and inventory.get("executionTree") == ASSEMBLY_BASE_TREE
            and inventory.get("worktreeCleanBefore") is True
            and inventory.get("worktreeCleanAfter") is True
            and inventory.get("projectModified") is False
            and inventory.get("officialInventoryInvocationCount") == 1
            and inventory.get("officialInventoryRetryCount") == 0
            and inventory.get("violations") == [], findings,
            inventory_path.name, "RESULT_BOUNDARY")
    prior = inventory.get("priorAttempt")
    require(isinstance(prior, dict)
            and prior.get("manifestSha256") == ATTEMPT2_MANIFEST_SHA256
            and prior.get("officialParseErrors") == 0
            and prior.get("omittedValidDottedIds") == 19, findings,
            inventory_path.name, "PRIOR_ATTEMPT")
    grammar = inventory.get("idGrammar")
    require(isinstance(grammar, dict)
            and grammar.get("pattern") == "@REQ-[A-Z0-9]+(?:[-.][A-Z0-9]+)*"
            and grammar.get("acceptsReqGov036Dot1") is True
            and grammar.get("dottedRequirementCount") == 19
            and len(grammar.get("dottedRequirementIds", [])) == 19, findings,
            inventory_path.name, "ID_GRAMMAR")
    dependencies = inventory.get("dependencies")
    require(isinstance(dependencies, dict)
            and dependencies.get("parser", {}).get("artifact")
            == "io.cucumber:gherkin:36.1.0"
            and dependencies.get("parser", {}).get("sha256") == GHERKIN_SHA256
            and dependencies.get("parser", {}).get("bytes") == 222157
            and dependencies.get("parser", {}).get("matchesPinnedHash") is True
            and dependencies.get("messages", {}).get("artifact")
            == "io.cucumber:messages:30.1.0"
            and dependencies.get("messages", {}).get("sha256") == MESSAGES_SHA256
            and dependencies.get("messages", {}).get("bytes") == 102899
            and dependencies.get("messages", {}).get("matchesPinnedHash") is True,
            findings, inventory_path.name, "DEPENDENCY_FINGERPRINTS")
    helper = inventory.get("helper")
    require(isinstance(helper, dict)
            and helper.get("sourceSha256") == HELPER_SOURCE_SHA256
            and helper.get("sourceBytes") == 38855
            and helper.get("compiledClassAggregateSha256")
            == HELPER_CLASS_AGGREGATE_SHA256
            and helper.get("compiledClassFileCount") == 6
            and helper.get("compiledClassBytes") == 45304
            and helper.get("javaRuntime") == "25.0.3+9-LTS-jvmci-b01", findings,
            inventory_path.name, "HELPER_FINGERPRINT")
    require(inventory.get("featureSetSha256") == FEATURE_SET_SHA256
            and len(inventory.get("featureFiles", [])) == 21, findings,
            inventory_path.name, "FEATURE_SET")
    totals = inventory.get("totals")
    expected_totals = {
        "features": 21,
        "sourceScenarioDefinitions": 150,
        "uniqueRequirements": 150,
        "requirementDefinitions": 150,
        "sourceSteps": 2123,
        "concreteCases": 224,
        "plainScenarios": 130,
        "scenarioOutlines": 20,
        "exampleRows": 94,
        "functionalTaggedRequirements": 137,
        "nonFunctionalTaggedRequirements": 128,
        "parseErrors": 0,
        "inventoryViolations": 0,
    }
    require(isinstance(totals, dict)
            and all(totals.get(key) == value
                    for key, value in expected_totals.items())
            and inventory.get("statuses") == EXPECTED_STATUSES, findings,
            inventory_path.name, "INVENTORY_TOTALS")
    req015 = inventory.get("reqRepo015")
    require(isinstance(req015, dict)
            and req015.get("requirementOccurrences") == 1
            and req015.get("sourceSteps") == 64
            and req015.get("scopedBlockSourceSteps") == 64
            and req015.get("concreteCases") == 1
            and req015.get("declaredStatus") == "not-implemented"
            and req015.get("scopedBlockSha256") == REQ015_BLOCK_SHA256
            and req015.get("validated") is True, findings,
            inventory_path.name, "REQ015")
    req014 = inventory.get("reqRepo014")
    require(isinstance(req014, dict)
            and req014.get("requirementOccurrences") == 1
            and req014.get("sourceSteps") == 64
            and req014.get("scopedBlockSourceSteps") == 64
            and req014.get("concreteCases") == 1
            and req014.get("declaredStatus") == "implemented-and-validated"
            and req014.get("scopedBlockSha256") == REQ014_BLOCK_SHA256
            and req014.get("expectedScopedBlockSha256") == REQ014_BLOCK_SHA256
            and req014.get("validated") is True, findings,
            inventory_path.name, "REQ014")

    helper_path = BASE / "CorrectedOfficialInventory.java"
    helper_data = helper_path.read_bytes()
    require(sha256(helper_data) == HELPER_SOURCE_SHA256
            and len(helper_data) == 38855
            and lf_lines(helper_data) == 885, findings,
            helper_path.name, "SOURCE_FINGERPRINT")
    for expected in (
        b'"c4f2eae1872d5ff88bc75a6e782637325e421b58"',
        b'"d7a434bdbd78183646bf637a18544ffed17519ab"',
        b'"33e4acd98095173270df9cad039ed01bafa59e764ed850e7da364ae23af8b7de"',
        b'"@REQ-[A-Z0-9]+(?:[-.][A-Z0-9]+)*"',
    ):
        require(helper_data.count(expected) == 1, findings,
                helper_path.name, "BOUND_CONSTANT", expected.decode("utf-8"))

    provenance = load_json(BASE / "inventory-provenance.json", findings)
    require(provenance.get("result") == "PASS"
            and provenance.get("classification")
            == "CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE", findings,
            "inventory-provenance.json", "RESULT")
    copy = provenance.get("copyProvenance")
    require(isinstance(copy, dict)
            and copy.get("sourceSha256") == CORRECTED_INVENTORY_SHA256
            and copy.get("bundleSha256") == CORRECTED_INVENTORY_SHA256
            and copy.get("sourceBytes") == len(inventory_path.read_bytes())
            and copy.get("sourceLfLines") == lf_lines(inventory_path.read_bytes())
            and copy.get("byteIdentical") is True, findings,
            "inventory-provenance.json", "COPY_PROVENANCE")
    prior_failure = provenance.get("priorHelperFailure")
    require(isinstance(prior_failure, dict)
            and prior_failure.get("authoritativeProductClassification")
            == "INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_PRODUCT_RED"
            and prior_failure.get("preservedHistoricalClassification")
            == "INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_GHERKIN_PARSE_FAILURE"
            and prior_failure.get("attempt2ManifestSha256")
            == ATTEMPT2_MANIFEST_SHA256
            and prior_failure.get("attempt2Disposition")
            == "REVIEW_REQUIRED_HISTORICAL_EVIDENCE_UNCHANGED", findings,
            "inventory-provenance.json", "PRIOR_HELPER_FAILURE")
    corrected = provenance.get("correctedRun")
    require(isinstance(corrected, dict)
            and corrected.get("classification")
            == "CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE"
            and corrected.get("helperCompilationExitCode") == 0
            and corrected.get("officialInventoryExitCode") == 0
            and corrected.get("officialInventoryInvocationCount") == 1
            and corrected.get("officialInventoryRetryCount") == 0
            and corrected.get("v3AssemblyRerunPerformed") is False, findings,
            "inventory-provenance.json", "CORRECTED_RUN")
    bound_helper = provenance.get("helper")
    fingerprints = bound_helper.get("compiledClassFingerprints", []) \
        if isinstance(bound_helper, dict) else []
    observed_fingerprints = [
        (item.get("name"), item.get("sha256"), item.get("bytes"))
        for item in fingerprints if isinstance(item, dict)
    ]
    require(isinstance(bound_helper, dict)
            and bound_helper.get("sourceSha256") == HELPER_SOURCE_SHA256
            and bound_helper.get("compiledClassAggregateSha256")
            == HELPER_CLASS_AGGREGATE_SHA256
            and bound_helper.get("compiledClassBytes") == 45304
            and observed_fingerprints == EXPECTED_CLASS_FINGERPRINTS, findings,
            "inventory-provenance.json", "CLASS_FINGERPRINTS")
    bound_dependencies = provenance.get("dependencies")
    require(isinstance(bound_dependencies, dict)
            and bound_dependencies.get("parser", {}).get("sha256")
            == GHERKIN_SHA256
            and bound_dependencies.get("messages", {}).get("sha256")
            == MESSAGES_SHA256, findings,
            "inventory-provenance.json", "DEPENDENCY_FINGERPRINTS")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "technical-runtime-receipt.json", findings)
    require(receipt.get("result") == "PASS_AUTHORITATIVE_TECHNICAL_EVIDENCE"
            and receipt.get("verificationStatus")
            == "AUTHORITATIVE_TECHNICAL_EVIDENCE_PASS_COVERAGE_PENDING"
            and receipt.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and receipt.get("declaredStatus") == "not-implemented"
            and receipt.get("statusPromotionPerformed") is False, findings,
            "technical-runtime-receipt.json", "RESULT")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("implementationTraceId")
            == "UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE"
            and provenance.get("rawEventStreamLocation")
            == "UNAVAILABLE_STORY_DRIVEN_NO_HARNESS_TRACE"
            and provenance.get("baseCommit") == ASSEMBLY_BASE_COMMIT
            and provenance.get("baseTree") == ASSEMBLY_BASE_TREE
            and provenance.get("validatedSourceCommit") == VALIDATED_SOURCE_COMMIT
            and provenance.get("validatedSourceTree") == VALIDATED_SOURCE_TREE
            and provenance.get("finalCommit")
            == "UNAVAILABLE_INSIDE_SELF_HASHED_COMMIT"
            and provenance.get("finalTree")
            == "UNAVAILABLE_INSIDE_SELF_HASHED_COMMIT", findings,
            "technical-runtime-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "technical-runtime-receipt.json", "DATASET_BOUNDARY")
    history = receipt.get("immutableHistoricalEvidence")
    require(isinstance(history, dict)
            and history.get("attempt1", {}).get("manifestSha256")
            == ATTEMPT1_MANIFEST_SHA256
            and history.get("reqRepo014Correction", {}).get("manifestSha256")
            == CORRECTION_MANIFEST_SHA256
            and history.get("attempt2", {}).get("manifestSha256")
            == ATTEMPT2_MANIFEST_SHA256
            and history.get("attempt2", {}).get("historicalDisposition")
            == "REVIEW_REQUIRED", findings,
            "technical-runtime-receipt.json", "IMMUTABLE_HISTORY")
    evidence = receipt.get("evidenceReuse")
    require(isinstance(evidence, list) and len(evidence) == 2, findings,
            "technical-runtime-receipt.json", "EVIDENCE_REUSE")
    if isinstance(evidence, list) and len(evidence) == 2:
        require(evidence[0].get("result") == "PASS"
                and evidence[0].get("executionCount") == 1
                and evidence[0].get("retryCount") == 0
                and evidence[0].get("cucumberScenarios") == 9
                and evidence[0].get("cucumberExecutionsIncludingAfterHooks") == 423
                and evidence[0].get("rawSha256") == CANONICAL_RAW_SHA256
                and evidence[0].get("v3CopySha256")
                == CANONICAL_SANITIZED_SHA256
                and evidence[0].get("byteIdenticalCopy") is True
                and evidence[0].get("rerunByV3") is False, findings,
                "technical-runtime-receipt.json", "CANONICAL_REUSE")
        require(evidence[1].get("result") == "PASS"
                and evidence[1].get("executionCount") == 1
                and evidence[1].get("retryCount") == 0
                and evidence[1].get("cucumberScenarios") == 178
                and evidence[1].get("cucumberExecutionsIncludingAfterHooks") == 2555
                and evidence[1].get("javaspecExamples") == 179
                and evidence[1].get("rawSha256") == FULL_RAW_SHA256
                and evidence[1].get("v3CopySha256") == FULL_SANITIZED_SHA256
                and evidence[1].get("byteIdenticalCopy") is True
                and evidence[1].get("rerunByV3") is False, findings,
                "technical-runtime-receipt.json", "FULL_REUSE")
    inventory = receipt.get("inventoryEvidence")
    require(isinstance(inventory, dict)
            and inventory.get("result") == "PASS"
            and inventory.get("classification")
            == "CORRECTED_INVENTORY_HELPER_PASS_NOT_PRODUCT_CHANGE"
            and inventory.get("copySha256") == CORRECTED_INVENTORY_SHA256
            and inventory.get("executionCount") == 1
            and inventory.get("retryCount") == 0
            and inventory.get("priorFailureClassification")
            == "INVENTORY_HELPER_CLASSIFIER_FAILURE_NOT_PRODUCT_RED"
            and inventory.get("statuses") == EXPECTED_STATUSES
            and inventory.get("reqRepo014", {}).get("scopedBlockSha256")
            == REQ014_BLOCK_SHA256, findings,
            "technical-runtime-receipt.json", "INVENTORY")
    totals = receipt.get("exactRuntimeTotals")
    expected_runtime_totals = {
        "freshIndexedLookupSubscriptions": 3,
        "exactIntentLoads": 2,
        "freshCurrentAuthorizationQueries": 4,
        "realCompatibleUuidOnlyJgitVerifications": 2,
        "realSqliteCompletionSubscriptions": 2,
        "sqliteCompletionRollbacks": 1,
        "sqliteCompletionCommits": 1,
        "acceptanceOnlyPushPrincipalCorruptions": 1,
        "acceptanceOnlyGuardedPushPrincipalRepairs": 1,
        "productionDirectGrantWrites": 0,
        "committedAndEmittedReadyResults": 1,
        "outerRecurringSubscriptions": 1,
        "maximumReconciliationsInFlight": 1,
    }
    require(isinstance(totals, dict)
            and all(totals.get(key) == value
                    for key, value in expected_runtime_totals.items())
            and totals.get("currentAuthorizationSequence")
            == ["ALLOW", "ALLOW", "ALLOW", "ALLOW"]
            and totals.get("scheduledOutcomes")
            == ["FAILED_SAFELY", "READY", "EMPTY"], findings,
            "technical-runtime-receipt.json", "EXACT_RUNTIME_TOTALS")
    single = receipt.get("singleRunEvidence")
    require(isinstance(single, dict)
            and single.get("canonicalSuiteInvocations") == 1
            and single.get("fullReactorInvocations") == 1
            and single.get("attempt2OfficialInventoryInvocations") == 1
            and single.get("correctedOfficialInventoryInvocations") == 1
            and single.get("semanticRetries") == 0
            and single.get("v3MavenInvocations") == 0
            and single.get("v3InventoryInvocations") == 0, findings,
            "technical-runtime-receipt.json", "SINGLE_RUN_BOUNDARY")
    coverage = receipt.get("coverage")
    scope = receipt.get("sourceBoundary")
    require(isinstance(coverage, dict)
            and coverage.get("status") == "PENDING_NOT_RUN"
            and isinstance(scope, dict)
            and scope.get("productionModified") is False
            and scope.get("pomModified") is False
            and scope.get("schemaModified") is False
            and scope.get("configurationModified") is False
            and scope.get("gherkinModified") is False, findings,
            "technical-runtime-receipt.json", "COVERAGE_AND_SCOPE")
    risks = receipt.get("residualRisksAndExclusions")
    risk_text = "\n".join(risks) if isinstance(risks, list) else ""
    require("REQ-REPO-014" in risk_text
            and "start latch" in risk_text
            and "REQ-REPO-012" in risk_text
            and "candidate count" in risk_text
            and "causal independence" in risk_text
            and "stress" in risk_text
            and "repeatability" in risk_text
            and "flake exclusion" in risk_text
            and "Coverage and clean execution remain pending" in risk_text
            and "Attempt 2 remains REVIEW_REQUIRED" in risk_text, findings,
            "technical-runtime-receipt.json", "RESIDUAL_RISKS")

    chronology = load_json(BASE / "chronology.json", findings)
    events = chronology.get("events")
    require(chronology.get("result")
            == "PASS_AUTHORITATIVE_TECHNICAL_EVIDENCE"
            and chronology.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and chronology.get("retroactiveRewritePerformed") is False
            and chronology.get("semanticRetryPerformed") is False
            and chronology.get("mavenRerunPerformedDuringV3Assembly") is False
            and isinstance(events, list) and len(events) == 17
            and [event.get("sequence") for event in events]
            == list(range(1, 18)), findings,
            "chronology.json", "CHRONOLOGY")
    historical_sources = chronology.get("historicalChronologySources")
    require(isinstance(historical_sources, dict)
            and historical_sources.get("attempt1", {}).get("sha256")
            == ATTEMPT1_CHRONOLOGY_SHA256
            and historical_sources.get("attempt2", {}).get("sha256")
            == ATTEMPT2_CHRONOLOGY_SHA256
            and chronology.get("attempt2HistoricalDisposition")
            == "REVIEW_REQUIRED_UNCHANGED_V3_RESOLVES_ONLY_HELPER_DEFECT",
            findings, "chronology.json", "HISTORICAL_CHRONOLOGY")
    boundary = chronology.get("singleRunBoundary")
    require(isinstance(boundary, dict)
            and boundary.get("canonicalSuiteInvocations") == 1
            and boundary.get("fullReactorInvocations") == 1
            and boundary.get("correctedOfficialInventoryInvocations") == 1
            and boundary.get("stressRunClaimed") is False
            and boundary.get("repeatabilityClaimed") is False
            and boundary.get("flakeExclusionClaimed") is False
            and boundary.get("causalIndependenceClaimed") is False, findings,
            "chronology.json", "SINGLE_RUN_BOUNDARY")


def validate_source_boundary(findings: list[dict[str, str]]) -> None:
    boundary = load_json(BASE / "source-boundary.json", findings)
    require(boundary.get("result") == "PASS"
            and boundary.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY", findings,
            "source-boundary.json", "RESULT")
    assembly = boundary.get("assemblyBase")
    validated = boundary.get("validatedSource")
    require(isinstance(assembly, dict)
            and assembly.get("commit") == ASSEMBLY_BASE_COMMIT
            and assembly.get("tree") == ASSEMBLY_BASE_TREE
            and assembly.get("worktreeCleanBeforeV3Assembly") is True
            and assembly.get("v3BundlePreEditState") == "ABSENT"
            and isinstance(validated, dict)
            and validated.get("commit") == VALIDATED_SOURCE_COMMIT
            and validated.get("tree") == VALIDATED_SOURCE_TREE, findings,
            "source-boundary.json", "BOUNDARIES")
    transition = boundary.get("validatedSourceToAssemblyBase")
    require(isinstance(transition, dict)
            and transition.get("changedPathCount") == 14
            and transition.get("onlyPathPrefix") == ATTEMPT2_PREFIX
            and transition.get("onlyHistoricalEvidenceBundleAdded") is True
            and all(transition.get(key) == 0 for key in (
                "productionChanges", "pomChanges", "schemaChanges",
                "configurationChanges", "gherkinChanges", "baselineChanges")),
            findings, "source-boundary.json", "VALIDATED_TO_ASSEMBLY")
    immutable = boundary.get("immutableHistoricalBundles")
    require(isinstance(immutable, dict)
            and immutable.get("attempt1", {}).get("sha256")
            == ATTEMPT1_MANIFEST_SHA256
            and immutable.get("reqRepo014Correction", {}).get("sha256")
            == CORRECTION_MANIFEST_SHA256
            and immutable.get("attempt2", {}).get("sha256")
            == ATTEMPT2_MANIFEST_SHA256
            and immutable.get("attempt2", {}).get("disposition")
            == "REVIEW_REQUIRED_HISTORICAL_EVIDENCE", findings,
            "source-boundary.json", "IMMUTABLE_BUNDLES")
    authority = boundary.get("authorityHashes")
    require(isinstance(authority, dict)
            and authority.get("baseline", {}).get("sha256") == BASELINE_SHA256
            and authority.get("feature", {}).get("sha256") == FEATURE_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("sha256")
            == REQ015_BLOCK_SHA256
            and authority.get("reqRepo015ScenarioBlock", {}).get("bytes") == 22604
            and authority.get("reqRepo015ScenarioBlock", {}).get("sourceSteps") == 64
            and authority.get("reqRepo015ScenarioBlock", {}).get("declaredStatus")
            == "not-implemented"
            and authority.get("reqRepo014ScenarioBlock", {}).get("sha256")
            == REQ014_BLOCK_SHA256
            and authority.get("reqRepo014ScenarioBlock", {}).get("bytes") == 21576
            and authority.get("reqRepo014ScenarioBlock", {}).get("sourceSteps") == 64,
            findings, "source-boundary.json", "AUTHORITY_HASHES")
    source_entries = boundary.get("sourceInventory")
    observed_sources = {
        entry.get("path"): (entry.get("sha256"), entry.get("gitBlob"))
        for entry in source_entries if isinstance(entry, dict)
    } if isinstance(source_entries, list) else {}
    require(observed_sources == SOURCE_INVENTORY, findings,
            "source-boundary.json", "SOURCE_INVENTORY")
    scope = boundary.get("taskChangeScope")
    require(isinstance(scope, dict)
            and scope.get("allowedPathPrefix") == REPORT_PREFIX
            and all(scope.get(key) == 0 for key in (
                "productionChanges", "pomChanges", "schemaChanges",
                "configurationChanges", "gherkinChanges", "baselineChanges",
                "documentationChangesOutsideV3Bundle"))
            and scope.get("mavenTestsRerun") is False
            and scope.get("cleanRunPerformed") is False
            and scope.get("coverageRunPerformed") is False
            and scope.get("statusPromotionPerformed") is False, findings,
            "source-boundary.json", "TASK_SCOPE")

    require(sha256((PROJECT_ROOT / ATTEMPT1_MANIFEST).read_bytes())
            == ATTEMPT1_MANIFEST_SHA256, findings,
            ATTEMPT1_MANIFEST, "IMMUTABLE_MANIFEST")
    require(sha256((PROJECT_ROOT / CORRECTION_MANIFEST).read_bytes())
            == CORRECTION_MANIFEST_SHA256, findings,
            CORRECTION_MANIFEST, "IMMUTABLE_MANIFEST")
    require(sha256((PROJECT_ROOT / ATTEMPT2_MANIFEST).read_bytes())
            == ATTEMPT2_MANIFEST_SHA256, findings,
            ATTEMPT2_MANIFEST, "IMMUTABLE_MANIFEST")
    attempt2_manifest = json.loads((PROJECT_ROOT / ATTEMPT2_MANIFEST).read_bytes())
    require(attempt2_manifest.get("verificationStatus") == "REVIEW_REQUIRED"
            and attempt2_manifest.get("technicalAttempt") == "V2_ATTEMPT_2",
            findings, ATTEMPT2_MANIFEST, "HISTORICAL_DISPOSITION")
    require(sha256((PROJECT_ROOT / ATTEMPT1_MANIFEST).parent
                   .joinpath("chronology.json").read_bytes())
            == ATTEMPT1_CHRONOLOGY_SHA256, findings,
            "attempt1/chronology.json", "IMMUTABLE_CHRONOLOGY")
    require(sha256((PROJECT_ROOT / ATTEMPT2_PREFIX)
                   .joinpath("chronology.json").read_bytes())
            == ATTEMPT2_CHRONOLOGY_SHA256, findings,
            "attempt2/chronology.json", "IMMUTABLE_CHRONOLOGY")

    baseline = (PROJECT_ROOT / BASELINE_PATH).read_bytes()
    feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    require(sha256(baseline) == BASELINE_SHA256
            and baseline == git_file(VALIDATED_SOURCE_COMMIT, BASELINE_PATH), findings,
            BASELINE_PATH, "BASELINE")
    require(sha256(feature) == FEATURE_SHA256
            and feature == git_file(VALIDATED_SOURCE_COMMIT, FEATURE_PATH), findings,
            FEATURE_PATH, "FEATURE")
    req015 = extract_requirement_block(feature, "@REQ-REPO-015")
    req014 = extract_requirement_block(feature, "@REQ-REPO-014")
    require(sha256(req015) == REQ015_BLOCK_SHA256
            and len(req015) == 22604 and lf_lines(req015) == 112
            and count_source_steps(req015) == 64
            and req015.splitlines()[0].endswith(b"@not-implemented"), findings,
            FEATURE_PATH, "REQ015_BLOCK")
    require(sha256(req014) == REQ014_BLOCK_SHA256
            and len(req014) == 21576 and lf_lines(req014) == 105
            and count_source_steps(req014) == 64
            and req014.splitlines()[0].endswith(b"@implemented-and-validated"),
            findings, FEATURE_PATH, "REQ014_BLOCK")
    for path, (expected_sha, expected_blob) in SOURCE_INVENTORY.items():
        current = (PROJECT_ROOT / path).read_bytes()
        require(sha256(current) == expected_sha
                and current == git_file(VALIDATED_SOURCE_COMMIT, path)
                and git_blob(VALIDATED_SOURCE_COMMIT, path) == expected_blob,
                findings, path, "SOURCE_HASH_AND_BLOB")

    req014_path = (
        "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/"
        "ReservationOwnerMismatchReconciliationHarness.java"
    )
    req012_path = (
        "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/"
        "CurrentGrantRevocationReconciliationHarness.java"
    )
    req014_source = (PROJECT_ROOT / req014_path).read_bytes()
    corrected_publication = b"""                        .doOnNext(candidate -> {
                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);
                            cycle.candidates.incrementAndGet();
                        });"""
    start_release = b"cycle.started.countDown();\n                Mono<Object> source;"
    subscription_publication = (
        b".doOnSubscribe(ignored -> realDiscoverySubscriptions.incrementAndGet())"
    )
    require(req014_source.count(corrected_publication) == 1
            and req014_source.count(start_release) == 1
            and req014_source.index(start_release)
            < req014_source.index(subscription_publication), findings,
            req014_path, "REQ014_CORRECTION_AND_RESIDUAL_START_RISK")
    req012_source = (PROJECT_ROOT / req012_path).read_bytes()
    latent_candidate_publication = b"""                        .doOnNext(candidate -> {
                            cycle.candidates.incrementAndGet();
                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);
                        });"""
    require(req012_source.count(latent_candidate_publication) == 1, findings,
            req012_path, "REQ012_RESIDUAL_CANDIDATE_PUBLICATION_RISK")


def validate_git_scope(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", ASSEMBLY_BASE_COMMIT + "^{tree}")
            == ASSEMBLY_BASE_TREE, findings, "git", "ASSEMBLY_BASE_TREE")
    require(git_text("rev-parse", VALIDATED_SOURCE_COMMIT + "^{tree}")
            == VALIDATED_SOURCE_TREE, findings, "git", "VALIDATED_SOURCE_TREE")
    source_to_base = [path for path in
                      git_text("diff", "--name-only", VALIDATED_SOURCE_COMMIT,
                               ASSEMBLY_BASE_COMMIT).splitlines() if path]
    require(len(source_to_base) == 14
            and all(path.startswith(ATTEMPT2_PREFIX) for path in source_to_base)
            and all(value == 0 for value in
                    classify_changes(source_to_base).values()), findings,
            "git", "VALIDATED_SOURCE_TO_ASSEMBLY_BASE")

    head = git_text("rev-parse", "HEAD")
    head_tree = git_text("rev-parse", "HEAD^{tree}")
    tracked_worktree = git_text("diff", "--name-only", "HEAD")
    index = git_text("diff", "--cached", "--name-only")
    status_raw = git_output(
        "status", "--porcelain=v1", "-z", "--untracked-files=all"
    ).decode("utf-8", errors="replace")
    visible_status_paths = [item[3:] for item in status_raw.split("\0") if item]
    require(tracked_worktree == "" and index == "", findings,
            "git", "TRACKED_AND_INDEX_SCOPE")
    if head == ASSEMBLY_BASE_COMMIT:
        require(head_tree == ASSEMBLY_BASE_TREE, findings,
                "git", "PRECOMMIT_TREE")
        require(visible_status_paths
                and all(path.startswith(REPORT_PREFIX)
                        for path in visible_status_paths), findings,
                "git", "PRECOMMIT_WRITE_SCOPE",
                ",".join(sorted(path for path in visible_status_paths
                                if not path.startswith(REPORT_PREFIX))))
    else:
        parents = git_text("rev-list", "--parents", "-n", "1", "HEAD").split()
        require(len(parents) == 2 and parents[1] == ASSEMBLY_BASE_COMMIT,
                findings, "git", "POSTCOMMIT_PARENT")
        committed = [path for path in
                     git_text("diff", "--name-only", ASSEMBLY_BASE_COMMIT,
                              "HEAD").splitlines() if path]
        name_status = [line for line in
                       git_text("diff", "--name-status", ASSEMBLY_BASE_COMMIT,
                                "HEAD").splitlines() if line]
        require(sorted(committed) == EXPECTED_COMMITTED_FILES
                and all(line.startswith("A\t" + REPORT_PREFIX)
                        for line in name_status), findings,
                "git", "POSTCOMMIT_BUNDLE_ONLY_SCOPE")
        require(visible_status_paths == [], findings,
                "git", "POSTCOMMIT_WORKTREE_CLEAN",
                ",".join(visible_status_paths))
        require(all(value == 0 for value in classify_changes(committed).values()),
                findings, "git", "POSTCOMMIT_ZERO_PRODUCT_CONFIG_GHERKIN")
    diff_check = subprocess.run(
        ["git", "diff", "--check"], cwd=PROJECT_ROOT,
        text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT
    )
    require(diff_check.returncode == 0, findings, "git", "DIFF_CHECK",
            diff_check.stdout.strip())


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json(BASE / "sanitization-report.json", findings)
    require(report.get("result") == "PASS_SANITIZATION"
            and report.get("rawCapturesRetainedInBundle") is False
            and report.get("privateStagingPathRetained") is False, findings,
            "sanitization-report.json", "BOUNDARY")
    transformations = report.get("copyTransformations")
    require(isinstance(transformations, list) and len(transformations) == 4,
            findings, "sanitization-report.json", "TRANSFORMATIONS")
    expected_outputs = {
        "01-canonical-nine-runner.sanitized.log": CANONICAL_SANITIZED_SHA256,
        "02-full-reactor.sanitized.log": FULL_SANITIZED_SHA256,
        "03-corrected-official-inventory.json": CORRECTED_INVENTORY_SHA256,
        "CorrectedOfficialInventory.java": HELPER_SOURCE_SHA256,
    }
    if isinstance(transformations, list):
        observed_outputs = {
            item.get("output"): item.get("outputSha256")
            for item in transformations if isinstance(item, dict)
        }
        require(observed_outputs == expected_outputs, findings,
                "sanitization-report.json", "COPY_HASHES")
    reported_findings = report.get("findings")
    require(isinstance(reported_findings, dict)
            and all(value == 0 for value in reported_findings.values()), findings,
            "sanitization-report.json", "REPORTED_FINDINGS")

    scanned = [path for path in EXPECTED_PAYLOADS
               if path != "validate-manifest.py"] + ["manifest.json"]
    patterns = [
        ("PRIVATE_PATH", PRIVATE_PATH),
        ("JDBC_URL", JDBC_URL),
        ("PHC_VALUE", PHC_VALUE),
        ("AUTHORIZATION_VALUE", AUTHORIZATION_VALUE),
        ("CREDENTIAL_ASSIGNMENT", CREDENTIAL_ASSIGNMENT),
        ("PRIVATE_KEY", PRIVATE_KEY),
    ]
    for relative in scanned:
        data = (BASE / relative).read_bytes()
        for rule, pattern in patterns:
            require(pattern.search(data) is None, findings, relative, rule)
        require(b"\x1b" not in data, findings, relative, "ANSI")
        require(b"\r" not in data, findings, relative, "CARRIAGE_RETURN")
        require(b"\0" not in data, findings, relative, "NUL")
        try:
            text = data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, relative, "UTF8")
            continue
        require(not any(line.endswith((" ", "\t"))
                        for line in text.splitlines()), findings,
                relative, "TRAILING_WHITESPACE")


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest = validate_manifest(findings)
    validate_copied_maven_evidence(findings)
    validate_corrected_inventory(findings)
    validate_receipts(findings)
    validate_source_boundary(findings)
    validate_git_scope(findings)
    validate_sanitization(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "requirementId": REQUIREMENT,
        "technicalVersion": TECHNICAL_VERSION,
        "result": result,
        "verificationStatus": (
            "AUTHORITATIVE_TECHNICAL_EVIDENCE_PASS_COVERAGE_PENDING"
        ),
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatorSha256": sha256(Path(__file__).read_bytes()),
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "assemblyBaseCommit": ASSEMBLY_BASE_COMMIT,
        "assemblyBaseTree": ASSEMBLY_BASE_TREE,
        "validatedSourceCommit": VALIDATED_SOURCE_COMMIT,
        "validatedSourceTree": VALIDATED_SOURCE_TREE,
        "authorityHashes": {
            "attempt1Manifest": ATTEMPT1_MANIFEST_SHA256,
            "reqRepo014CorrectionManifest": CORRECTION_MANIFEST_SHA256,
            "attempt2Manifest": ATTEMPT2_MANIFEST_SHA256,
            "baseline": BASELINE_SHA256,
            "feature": FEATURE_SHA256,
            "reqRepo015Block": REQ015_BLOCK_SHA256,
            "reqRepo014Block": REQ014_BLOCK_SHA256,
            "canonicalSanitizedLog": CANONICAL_SANITIZED_SHA256,
            "fullReactorSanitizedLog": FULL_SANITIZED_SHA256,
            "correctedOfficialInventory": CORRECTED_INVENTORY_SHA256,
            "correctedHelperSource": HELPER_SOURCE_SHA256,
            "correctedClassAggregate": HELPER_CLASS_AGGREGATE_SHA256,
            "gherkinDependency": GHERKIN_SHA256,
            "messagesDependency": MESSAGES_SHA256,
        },
        "checks": {
            "payloadIntegrity": result,
            "immutableMavenEvidenceCopies": result,
            "canonicalNineRunnerTotals": result,
            "fullReactorAndJavaspecTotals": result,
            "correctedOfficialInventory": result,
            "helperAndDependencyFingerprints": result,
            "immutableHistoricalBundles": result,
            "sourceAndBlockHashes": result,
            "zeroProductPomSchemaConfigGherkinChange": result,
            "precommitOrBundleOnlyPostcommitScope": result,
            "chronologyAndResidualRisks": result,
            "sanitizationAndCredentialScan": result,
            "datasetBoundary": result,
            "coveragePendingBoundary": result,
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
