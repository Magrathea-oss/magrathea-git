#!/usr/bin/env python3
"""Validate the REQ-REPO-015 promoted-source evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

REPORT = Path(__file__).resolve().parent
ROOT = REPORT.parents[2]
MANIFEST_PATH = REPORT / "manifest.json"
VALIDATION_PATH = REPORT / "manifest-validation.json"
REPORT_PREFIX = "docs/reports/req-repo-015-creator-push-principal-mismatch-promotion/"
HEAD_COMMIT = "b4d6470acd0c2db41765736892e7c9ac2f780882"
HEAD_TREE = "e86098dc2baf0b353af1e9b71ec8bc8f7ac8d615"
BASELINE = "docs/baseline-repository-reconciliation-creator-push-principal-mismatch-receipt.md"
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_SHA256 = "caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76"
FEATURE_BLOB = "cdcedcae3dbe67293d55b582b7e9d7d5b6405021"
PROMOTED_BLOCK_SHA256 = "598b448f344e621a6af7f01ce60b264c19a1fffbb8e3f76005687775370648ad"
HISTORICAL_FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
HISTORICAL_BLOCK_SHA256 = "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
REQ014_BLOCK_SHA256 = "7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d"
PROMOTED_TAG_LINE = (
    "  @REQ-REPO-015 @functional-requirement @non-functional-requirement "
    "@implemented-and-validated\n"
)
HISTORICAL_TAG_LINE = PROMOTED_TAG_LINE.replace(
    "@implemented-and-validated", "@not-implemented"
)
REQ015_HARNESS = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/"
    "CreatorPushPrincipalMismatchReconciliationHarness.java"
)
REQ015_HARNESS_SHA256 = "e5ed449ecd5455295e4b8a7b5f485016c907fc34c9279c5749fb032a1ff965ca"
REQ015_HARNESS_BLOB = "75de69429756b20da25e5779b88f3a9bba84ba37"
REQ012_HARNESS = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/"
    "CurrentGrantRevocationReconciliationHarness.java"
)
REQ012_HARNESS_SHA256 = "3897843ccdf8423eca9a405c64f297209dc8c2bd6289be5627cbc8ad3652412a"
CORRECTION_REPORT = "docs/reports/req-repo-012-candidate-observer-publication-order-correction"
CORRECTION_MANIFEST_SHA256 = "dcfa40886b825965024d40252a781300590a53301f39965b3eef6ceee3263e5a"
CORRECTION_RECEIPT_SHA256 = "b3f94da6769333f3fc9d17856e764fb87927dfc1921e054a08e66a73c6fc1101"
CORRECTION_FAILED_V1_SHA256 = "332152b41043a6f5951931f0636976886e0439aa29400637bad7145f0b925cc4"
CANONICAL_LOG_SHA256 = "c0a3ba1b8131af33f975dcaf37d1daf6114dd5b104d40d9192715e3273835fda"
FULL_LOG_SHA256 = "59c8e44765e598f73c949c158e1439ad1f52dabd8686c38668aed822bcc18b4d"
INVENTORY_SHA256 = "d49bff66b42da559c0787cbc2415210490587eee3a890a03aec99039cadb424c"
HELPER_SHA256 = "eddd9b7bb792c40d3e922d6bd827db025c1566aa23191793b2fd11a9a30f9ab4"
EXPECTED_STATUSES = {
    "implemented-and-validated": 120,
    "implemented-not-e2e-validated": 5,
    "partial": 8,
    "config-only": 0,
    "placeholder": 1,
    "absent": 0,
    "not-implemented": 16,
    "needs-review": 0,
}
EXPECTED_CANONICAL_RUNNERS = {
    "ReqRepo005AcceptanceTest": 24,
    "ReqRepo010AcceptanceTest": 56,
    "ReqRepo012AcceptanceTest": 50,
    "ReqRepo013AcceptanceTest": 60,
    "ReqRepo014AcceptanceTest": 65,
    "ReqRepo015AcceptanceTest": 65,
    "ReqSqlite010AcceptanceTest": 16,
    "ReqSqlite011AcceptanceTest": 26,
    "ReqSqlite013AcceptanceTest": 61,
}
PINNED_FILES = [
    (
        "c22584a87c52b445d77a674025adb4d4dd61d522",
        "2cd7fd92b0f2ae86af4f53f707d3f627dcda1e39",
        "docs/reports/req-repo-015-creator-push-principal-mismatch-v3/manifest.json",
        "a44fec539b58fbf6dcc38d0befb1d232cef4013c9c674e952430578625e20c93",
    ),
    (
        "c22584a87c52b445d77a674025adb4d4dd61d522",
        "2cd7fd92b0f2ae86af4f53f707d3f627dcda1e39",
        "docs/reports/req-repo-015-creator-push-principal-mismatch-v3/manifest-validation.json",
        "f84220861394f187f365136d41930fd3d7b4a6563ea63f27f21156d7a59cf962",
    ),
    (
        "30a789a881d4f88df5985cb8cd4c71ddcdf62891",
        "22cd8f1e0a7dc7e11066a05f505a7ed3d61a40d3",
        "docs/reports/req-repo-015-creator-push-principal-mismatch-coverage/manifest.json",
        "59c48050d6e892b7a4eb76d381cb8efe4ba289567ce845dfcec0147a0bbf6a70",
    ),
    (
        "30a789a881d4f88df5985cb8cd4c71ddcdf62891",
        "22cd8f1e0a7dc7e11066a05f505a7ed3d61a40d3",
        "docs/reports/req-repo-015-creator-push-principal-mismatch-coverage/manifest-validation-2.json",
        "8fccef10be639ca879a0800e7bb52adea97b52234ebabcdbf4f399f101cf643c",
    ),
    (
        "5f122c89742dbb0a381bb9d50091ced668ec57c3",
        "6992ffdc26ab5c632b789e3ccf530066af4159ae",
        "docs/reports/req-repo-015-authoring-marker-correction/manifest.json",
        "d5035aca5b234465816fe0199641d7d0a086397ae60867a5864876e4dbf44396",
    ),
    (
        "5f122c89742dbb0a381bb9d50091ced668ec57c3",
        "6992ffdc26ab5c632b789e3ccf530066af4159ae",
        "docs/reports/req-repo-015-authoring-marker-correction/manifest-validation.json",
        "37751b1d261afa03f5bc252d2c2fc5d0bd86afd6df48e67f563e0e7002f84225",
    ),
]

findings: list[str] = []
checks: dict[str, str] = {}


def check(condition: bool, message: str) -> None:
    if not condition:
        findings.append(message)


def section(name: str, start: int) -> None:
    checks[name] = "PASS" if len(findings) == start else "FAIL"


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_path(path: Path) -> str:
    return sha256_bytes(path.read_bytes())


def load_json(path: Path) -> dict[str, Any]:
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append(f"Cannot load {path.name}: {failure}")
        return {}
    check(isinstance(value, dict), f"{path.name} must contain one JSON object")
    return value if isinstance(value, dict) else {}


def git_bytes(*arguments: str, input_bytes: bytes | None = None) -> bytes:
    try:
        return subprocess.check_output(
            ["git", *arguments], cwd=ROOT, input=input_bytes, stderr=subprocess.STDOUT
        )
    except subprocess.CalledProcessError as failure:
        findings.append(
            f"git {' '.join(arguments)} failed with {failure.returncode}: "
            + failure.output.decode("utf-8", errors="replace").strip()
        )
        return b""


def git_text(*arguments: str) -> str:
    return git_bytes(*arguments).decode("utf-8", errors="replace").strip()


def extract_requirement_block(feature: str, requirement: str) -> str | None:
    start = -1
    end = len(feature)
    count = 0
    cursor = 0
    while cursor < len(feature):
        newline = feature.find("\n", cursor)
        line_end = len(feature) if newline < 0 else newline
        next_line = len(feature) if newline < 0 else newline + 1
        tags = feature[cursor:line_end].strip().split()
        is_requirement_line = (
            bool(tags)
            and all(tag.startswith("@") for tag in tags)
            and any(tag.startswith("@REQ-") for tag in tags)
        )
        if is_requirement_line:
            if requirement in tags:
                count += 1
                if start < 0:
                    start = cursor
            elif start >= 0 and end == len(feature):
                end = cursor
        cursor = next_line
    return feature[start:end] if count == 1 and start >= 0 else None


def source_steps(block: str) -> int:
    prefixes = ("Given ", "When ", "Then ", "And ", "But ")
    return sum(line.lstrip().startswith(prefixes) for line in block.splitlines())


def runner_steps(log: str) -> dict[str, int]:
    result: dict[str, int] = {}
    active: str | None = None
    for line in log.splitlines():
        running = re.search(r"^\[INFO\] Running (.+AcceptanceTest)$", line)
        if running:
            active = running.group(1).rsplit(".", 1)[-1]
        total = re.fullmatch(r"(\d+) steps \((\d+) passed\)", line)
        if total and active:
            check(total.group(1) == total.group(2), f"Runner did not pass every execution: {active}")
            result[active] = int(total.group(1))
            active = None
    return result


manifest = load_json(MANIFEST_PATH)
receipt = load_json(REPORT / "promotion-receipt.json")
chronology = load_json(REPORT / "chronology.json")
canonical_pin = load_json(REPORT / "04-canonical-nine-evidence-pin.json")
historical_pins = load_json(REPORT / "05-historical-evidence-pins.json")
seal_proof = load_json(REPORT / "06-promotion-seal-proof.json")
full_receipt = load_json(REPORT / "07-full-reactor-receipt.json")
inventory_provenance = load_json(REPORT / "08-inventory-provenance.json")
scope_proof = load_json(REPORT / "09-source-and-scope-proof.json")
sanitization = load_json(REPORT / "sanitization-report.json")

# Closed payload inventory and exact hashes.
start = len(findings)
entries = manifest.get("entries", [])
check(isinstance(entries, list), "Manifest entries must be an array")
declared: set[str] = set()
if isinstance(entries, list):
    for entry in entries:
        if not isinstance(entry, dict):
            findings.append("Every manifest entry must be an object")
            continue
        name = entry.get("path")
        check(isinstance(name, str) and bool(name), "Every manifest entry needs a path")
        if not isinstance(name, str) or not name:
            continue
        check(name not in declared, f"Duplicate manifest entry: {name}")
        declared.add(name)
        path = REPORT / name
        check(path.is_file(), f"Manifest payload is absent: {name}")
        if not path.is_file():
            continue
        data = path.read_bytes()
        check(entry.get("sha256") == sha256_bytes(data), f"SHA-256 mismatch: {name}")
        check(entry.get("bytes") == len(data), f"Byte-count mismatch: {name}")
        check(entry.get("lfLines") == data.count(b"\n"), f"LF-line mismatch: {name}")
check(
    manifest.get("excludedSelfReferentialFiles") == ["manifest.json", "manifest-validation.json"],
    "Only manifest.json and manifest-validation.json may be excluded",
)
actual = {
    path.name
    for path in REPORT.iterdir()
    if path.is_file() and path.name not in {"manifest.json", "manifest-validation.json"}
}
check(declared == actual, "Manifest entries do not equal the closed payload inventory")
section("payloadIntegrity", start)

# Manifest and Story BDD provenance metadata.
start = len(findings)
check(manifest.get("schemaVersion") == 1, "Unexpected manifest schemaVersion")
check(manifest.get("requirementId") == "REQ-REPO-015", "Unexpected manifest requirementId")
check(manifest.get("slice") == "creator-push-principal-mismatch-promotion", "Unexpected slice")
check(manifest.get("result") == "PASS_PROMOTION_EVIDENCE", "Manifest result is not PASS")
check(manifest.get("baseCommit") == HEAD_COMMIT, "Manifest base commit changed")
check(manifest.get("baseTree") == HEAD_TREE, "Manifest base tree changed")
check(manifest.get("baselineSha256") == BASELINE_SHA256, "Manifest baseline hash changed")
check(manifest.get("featureSha256") == FEATURE_SHA256, "Manifest feature hash changed")
check(manifest.get("reqRepo015BlockSha256") == PROMOTED_BLOCK_SHA256, "Manifest target block hash changed")
check(manifest.get("reqRepo014BlockSha256") == REQ014_BLOCK_SHA256, "Manifest REQ-REPO-014 block hash changed")
check(manifest.get("datasetRecordingRequested") is False, "Manifest requests dataset recording")
check(manifest.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN", "Manifest dataset status changed")
provenance = receipt.get("implementationProvenance", {})
check(provenance.get("implementationPromptVersion") == "bdd-java-story-driven-v6", "Prompt version changed")
check(provenance.get("workflowName") == "bdd-java", "Workflow name changed")
check(provenance.get("toolRegistryStatus") == "TOOL_REGISTRY_UNAVAILABLE", "Tool-registry status changed")
check(provenance.get("captureMode") == "UNAVAILABLE", "Story capture mode changed")
check(bool(provenance.get("implementationTraceId")), "implementationTraceId is null")
check(bool(provenance.get("rawEventStreamLocation")), "rawEventStreamLocation is null")
check(receipt.get("datasetRecordingRequested") is False, "Receipt requests dataset recording")
check(receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN", "Receipt dataset status changed")
section("metadataAndProvenance", start)

# Clean source pins and bundle-only write scope.
start = len(findings)
check(git_text("rev-parse", "HEAD") == HEAD_COMMIT, "HEAD commit differs from the admitted source")
check(git_text("rev-parse", "HEAD^{tree}") == HEAD_TREE, "HEAD tree differs from the admitted source")
check(sha256_path(ROOT / BASELINE) == BASELINE_SHA256, "Baseline bytes changed")
check(sha256_path(ROOT / FEATURE) == FEATURE_SHA256, "Feature bytes changed")
check(git_text("hash-object", FEATURE) == FEATURE_BLOB, "Feature Git blob changed")
check(sha256_path(ROOT / REQ015_HARNESS) == REQ015_HARNESS_SHA256, "REQ-REPO-015 harness changed")
check(git_text("hash-object", REQ015_HARNESS) == REQ015_HARNESS_BLOB, "REQ-REPO-015 harness blob changed")
check(sha256_path(ROOT / REQ012_HARNESS) == REQ012_HARNESS_SHA256, "REQ-REPO-012 corrected harness changed")
check(not git_text("diff", "--name-only"), "A tracked unstaged path changed")
check(not git_text("diff", "--cached", "--name-only"), "A tracked staged path changed before validation")
for line in git_bytes("status", "--porcelain=v1", "--untracked-files=all").decode().splitlines():
    path = line[3:].split(" -> ")[-1]
    check(path.startswith(REPORT_PREFIX), f"Unexpected worktree path: {path}")
check(scope_proof.get("result") == "PASS_BUNDLE_ONLY", "Scope proof is not PASS")
change_exclusions = scope_proof.get("taskChangeExclusions", {})
check(change_exclusions and all(value is False for value in change_exclusions.values()), "A task change exclusion is not false")
section("sourcePinsAndWriteScope", start)

# Current promoted source and sealed downgrade rejection.
start = len(findings)
feature_text = (ROOT / FEATURE).read_text(encoding="utf-8")
promoted_block = extract_requirement_block(feature_text, "@REQ-REPO-015")
req014_block = extract_requirement_block(feature_text, "@REQ-REPO-014")
check(promoted_block is not None, "REQ-REPO-015 scoped block is absent or ambiguous")
check(req014_block is not None, "REQ-REPO-014 scoped block is absent or ambiguous")
if promoted_block is not None:
    check(promoted_block.startswith(PROMOTED_TAG_LINE), "Promoted tag line changed")
    check(sha256_bytes(promoted_block.encode()) == PROMOTED_BLOCK_SHA256, "Promoted block hash changed")
    check(source_steps(promoted_block) == 64, "Promoted block does not contain 64 source steps")
    check(feature_text.count(PROMOTED_TAG_LINE) == 1, "Promoted tag line is not unique")
    historical_feature = feature_text.replace(PROMOTED_TAG_LINE, HISTORICAL_TAG_LINE)
    historical_block = extract_requirement_block(historical_feature, "@REQ-REPO-015")
    check(sha256_bytes(historical_feature.encode()) == HISTORICAL_FEATURE_SHA256, "Historical feature probe hash changed")
    check(historical_block is not None, "Historical downgrade block cannot be extracted")
    if historical_block is not None:
        check(sha256_bytes(historical_block.encode()) == HISTORICAL_BLOCK_SHA256, "Historical block probe hash changed")
        check(source_steps(historical_block) == 64, "Historical block does not retain 64 steps")
        check(historical_block[len(HISTORICAL_TAG_LINE):] == promoted_block[len(PROMOTED_TAG_LINE):], "Downgrade changed scenario content")
        promoted_predicate = (
            sha256_bytes(feature_text.encode()) == FEATURE_SHA256
            and promoted_block.startswith(PROMOTED_TAG_LINE)
            and sha256_bytes(promoted_block.encode()) == PROMOTED_BLOCK_SHA256
            and source_steps(promoted_block) == 64
        )
        historical_predicate = (
            sha256_bytes(historical_feature.encode()) == FEATURE_SHA256
            and historical_block.startswith(PROMOTED_TAG_LINE)
            and sha256_bytes(historical_block.encode()) == PROMOTED_BLOCK_SHA256
            and source_steps(historical_block) == 64
        )
        check(promoted_predicate, "Promoted pair is not admitted by the bound predicate")
        check(not historical_predicate, "Historical downgrade is admitted by the promoted predicate")
if req014_block is not None:
    check(sha256_bytes(req014_block.encode()) == REQ014_BLOCK_SHA256, "REQ-REPO-014 block hash changed")
    check(source_steps(req014_block) == 64, "REQ-REPO-014 source-step count changed")
harness_text = (ROOT / REQ015_HARNESS).read_text(encoding="utf-8")
for token in (
    "PROMOTED_FEATURE_SHA256",
    "PROMOTED_SCENARIO_BLOCK_SHA256",
    "PROMOTED_REQUIREMENT_TAG_LINE",
    "isPromotedFeatureScenarioPair",
    "isPromotedScenarioBlock",
    "isPromotedScenarioStatusHashPair",
    "The exact in-memory historical REQ-REPO-015 tag/block/whole-feature downgrade was accepted",
):
    check(token in harness_text, f"Current promoted gate token is absent: {token}")
for token in (
    "HISTORICAL_FEATURE_SHA256",
    "HISTORICAL_SCENARIO_BLOCK_SHA256",
    "AUTHORIZED_FUTURE_FEATURE_SHA256",
    "isAuthorizedFeatureScenarioPair",
):
    check(token not in harness_text, f"Transition-gate token remains after seal: {token}")
check(HISTORICAL_FEATURE_SHA256 not in harness_text, "Historical feature hash remains in current positive gate")
check(HISTORICAL_BLOCK_SHA256 not in harness_text, "Historical block hash remains in current positive gate")
transition_source = git_bytes("show", f"edc7b6d204c20b90adc673fe9622ca1abe1339ad:{REQ015_HARNESS}").decode()
check(HISTORICAL_FEATURE_SHA256 in transition_source and FEATURE_SHA256 in transition_source, "Transition gate did not bind both feature hashes")
check(HISTORICAL_BLOCK_SHA256 in transition_source and PROMOTED_BLOCK_SHA256 in transition_source, "Transition gate did not bind both block hashes")
patches = {
    "edc7b6d204c20b90adc673fe9622ca1abe1339ad": "32de5905827c6b881f6c274a267d53eca30a48cb304cbb57362246daef2ea865",
    "012fba8c18f3b71518c886e4019346dc611777a5": "d9ba0fd270bd8612f89bc4acab94dce7ac8fa4ad04c4efe63f49a29db3cc5638",
    "ff1183e77f15e43fc20cdc8f316b190df1edc63c": "dd871c58cec128ca184a41e58a9e0b3b41a66956b7f4e6e565950d79cb7239e3",
}
for revision, expected in patches.items():
    changed = REQ015_HARNESS if revision != "012fba8c18f3b71518c886e4019346dc611777a5" else FEATURE
    patch = git_bytes("show", "--format=", "--full-index", "--binary", revision, "--", changed)
    check(sha256_bytes(patch) == expected, f"Promotion chronology patch changed: {revision}")
check(seal_proof.get("result") == "PASS_PROMOTED_PAIR_ONLY_AND_HISTORICAL_DOWNGRADE_REJECTED", "Seal proof result changed")
section("promotedOnlyGateAndDowngradeRejection", start)

# Fresh full-reactor semantic totals.
start = len(findings)
full_log_path = REPORT / "01-full-reactor.sanitized.log"
check(sha256_path(full_log_path) == FULL_LOG_SHA256, "Full-reactor log hash changed")
full_log = full_log_path.read_text(encoding="utf-8")
scenario_totals = [tuple(map(int, match.groups())) for match in re.finditer(r"^(\d+) scenarios \((\d+) passed\)$", full_log, re.MULTILINE)]
step_totals = [tuple(map(int, match.groups())) for match in re.finditer(r"^(\d+) steps \((\d+) passed\)$", full_log, re.MULTILINE)]
check(len(scenario_totals) == 118, "Full-reactor scenario summary-line count changed")
check(sum(total for total, _ in scenario_totals) == 178, "Full-reactor scenario total changed")
check(sum(passed for _, passed in scenario_totals) == 178, "Not every full-reactor scenario passed")
check(len(step_totals) == 118, "Full-reactor execution summary-line count changed")
check(sum(total for total, _ in step_totals) == 2555, "Full-reactor execution total changed")
check(sum(passed for _, passed in step_totals) == 2555, "Not every full-reactor execution passed")
full_runners = runner_steps(full_log)
check(full_runners.get("ReqRepo012AcceptanceTest") == 50, "Fresh REQ-REPO-012 execution total changed")
check(full_runners.get("ReqRepo014AcceptanceTest") == 65, "Fresh REQ-REPO-014 execution total changed")
check(full_runners.get("ReqRepo015AcceptanceTest") == 65, "Fresh REQ-REPO-015 execution total changed")
check("@REQ-REPO-015 @functional-requirement @non-functional-requirement @implemented-and-validated" in full_log, "Fresh log lacks the promoted REQ-REPO-015 tag")
check("CreatorPushPrincipalMismatchReconciliationSteps.requireStatusGates" in full_log, "Fresh log lacks the executed status-gate step")
module_summaries = [tuple(map(int, match.groups())) for match in re.finditer(r"^\[INFO\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)$", full_log, re.MULTILINE)]
check(module_summaries == [(6, 0, 0, 0), (23, 0, 0, 0), (113, 0, 0, 0), (7, 0, 0, 0), (3, 0, 0, 0), (27, 0, 0, 0)], "Javaspec module totals changed")
check(sum(item[0] for item in module_summaries) == 179, "Javaspec example total changed")
check("Tests run: 16761, Failures: 0, Errors: 0, Skipped: 16583" in full_log, "Acceptance Surefire aggregate changed")
check(len(re.findall(r"^\[INFO\] Building .+ \[\s*\d+/26\]$", full_log, re.MULTILINE)) == 26, "Reactor build-order total changed")
check(full_log.count("[INFO] BUILD SUCCESS") == 1, "Full-reactor log lacks exactly one BUILD SUCCESS")
check(full_receipt.get("result") == "PASS", "Full-reactor receipt is not PASS")
check(full_receipt.get("execution", {}).get("invocationCount") == 1, "Full reactor was not recorded as one invocation")
check(full_receipt.get("execution", {}).get("retryCount") == 0, "Full reactor records a retry")
section("freshFullReactorEvidence", start)

# Immutable corrected same-source canonical evidence and validator lineage.
start = len(findings)
correction_manifest_path = ROOT / CORRECTION_REPORT / "manifest.json"
correction_validation_path = ROOT / CORRECTION_REPORT / "manifest-validation.json"
failed_v1_path = ROOT / CORRECTION_REPORT / "manifest-validation.failed-v1.json"
canonical_path = ROOT / CORRECTION_REPORT / "02-canonical-nine.sanitized.log"
check(sha256_path(correction_manifest_path) == CORRECTION_MANIFEST_SHA256, "Correction manifest hash changed")
check(sha256_path(correction_validation_path) == CORRECTION_RECEIPT_SHA256, "Correction validation receipt hash changed")
check(sha256_path(failed_v1_path) == CORRECTION_FAILED_V1_SHA256, "Correction V1 failed receipt hash changed")
check(sha256_path(canonical_path) == CANONICAL_LOG_SHA256, "Canonical-nine log hash changed")
correction_manifest = load_json(correction_manifest_path)
correction_validation = load_json(correction_validation_path)
failed_v1 = load_json(failed_v1_path)
check(correction_manifest.get("result") == "PASS", "Correction manifest is not PASS")
check(correction_manifest.get("featureSha256") == FEATURE_SHA256, "Correction evidence is not same-feature source")
check(correction_manifest.get("postEditHarnessSha256") == REQ012_HARNESS_SHA256, "Correction evidence harness hash changed")
check(correction_validation.get("result") == "PASS" and correction_validation.get("findingCount") == 0, "Correction validator is not final PASS")
check(failed_v1.get("result") == "FAIL" and failed_v1.get("findingCount") == 1, "Correction V1 lineage changed")
check(failed_v1.get("findings") == ["validate-manifest.py contains JDBC URL"], "Correction V1 false-positive finding changed")
canonical_log = canonical_path.read_text(encoding="utf-8")
check(runner_steps(canonical_log) == EXPECTED_CANONICAL_RUNNERS, "Canonical-nine runner totals changed")
check(sum(EXPECTED_CANONICAL_RUNNERS.values()) == 423, "Canonical expected total is not 423")
check(canonical_log.count("1 scenarios (1 passed)") == 9, "Canonical scenario total changed")
check("Tests run: 1278, Failures: 0, Errors: 0, Skipped: 1269" in canonical_log, "Canonical Surefire aggregate changed")
check(canonical_log.count("[INFO] BUILD SUCCESS") == 1, "Canonical log lacks one BUILD SUCCESS")
continuation_log = (REPORT / "03-req-repo-012-correction-validator.sanitized.log").read_text(encoding="utf-8")
check(continuation_log.count("PASS: REQ-REPO-012 candidate observer publication-order correction bundle") == 1, "Current correction validator PASS is absent")
check("executionCount=1" in continuation_log and "retryCount=0" in continuation_log, "Current correction validator count changed")
check(canonical_pin.get("result") == "PASS_REUSED_NOT_RERUN", "Canonical evidence was not marked reused")
reuse = canonical_pin.get("reuseBoundary", {})
check(reuse.get("canonicalNineRerunByPromotionBundle") is False, "Canonical nine was marked rerun")
check(reuse.get("flakeExclusionClaimed") is False and reuse.get("causalIndependenceClaimed") is False, "Canonical evidence adds a forbidden claim")
section("canonicalReuseAndCorrectionLineage", start)

# Fresh official Gherkin 36.1 promoted-source inventory.
start = len(findings)
inventory_path = REPORT / "02-official-gherkin-inventory.json"
helper_path = REPORT / "PromotedOfficialInventory.java"
check(sha256_path(inventory_path) == INVENTORY_SHA256, "Official inventory output hash changed")
check(sha256_path(helper_path) == HELPER_SHA256, "Promotion inventory helper hash changed")
inventory = load_json(inventory_path)
check(inventory.get("result") == "PASS", "Official inventory is not PASS")
check(inventory.get("classification") == "PROMOTED_SOURCE_OFFICIAL_INVENTORY_PASS", "Inventory classification changed")
check(inventory.get("executionCommit") == HEAD_COMMIT and inventory.get("executionTree") == HEAD_TREE, "Inventory source boundary changed")
check(inventory.get("worktreeCleanBefore") is True and inventory.get("worktreeCleanAfter") is True, "Inventory worktree was not clean")
check(inventory.get("officialInventoryInvocationCount") == 1, "Inventory invocation count changed")
check(inventory.get("officialInventoryRetryCount") == 0, "Inventory retry count changed")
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
check(inventory.get("totals") == expected_totals, "Official inventory totals changed")
check(inventory.get("statuses") == EXPECTED_STATUSES, "Official inventory status vector changed")
req015 = inventory.get("reqRepo015", {})
check(req015.get("declaredStatus") == "implemented-and-validated", "Inventory target status changed")
check(req015.get("sourceSteps") == 64 and req015.get("concreteCases") == 1, "Inventory target cardinality changed")
check(req015.get("scopedBlockSha256") == PROMOTED_BLOCK_SHA256, "Inventory target block hash changed")
req014 = inventory.get("reqRepo014", {})
check(req014.get("scopedBlockSha256") == REQ014_BLOCK_SHA256, "Inventory REQ-REPO-014 hash changed")
check(inventory.get("featureSetSha256") == "dcadf265a85107f50f4fdac11ce6ef4f1ad4dc5a6078ee95de169522ae4cc289", "Inventory feature-set hash changed")
check(inventory.get("idGrammar", {}).get("pattern") == "@REQ-[A-Z0-9]+(?:[-.][A-Z0-9]+)*", "Corrected dotted-ID grammar changed")
check(inventory.get("idGrammar", {}).get("dottedRequirementCount") == 19, "Dotted-ID count changed")
check(inventory.get("dependencies", {}).get("parser", {}).get("sha256") == "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2", "Gherkin dependency hash changed")
check(inventory.get("dependencies", {}).get("messages", {}).get("sha256") == "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733", "Messages dependency hash changed")
check(inventory.get("helper", {}).get("sourceSha256") == HELPER_SHA256, "Inventory helper fingerprint changed")
check(inventory.get("helper", {}).get("compiledClassAggregateSha256") == "edc1b9ddb8d5b2b8772c097cd138c9a433bd9ffda494b980783860d9176391cb", "Inventory class aggregate changed")
check(inventory.get("correctionEvidence", {}).get("manifestSha256") == CORRECTION_MANIFEST_SHA256, "Inventory correction binding changed")
check(inventory_provenance.get("result") == "PASS", "Inventory provenance is not PASS")
section("freshOfficialInventory", start)

# Historical V3, coverage, and marker bytes are pinned at their revisions only.
start = len(findings)
for revision, tree, path, expected_hash in PINNED_FILES:
    check(git_text("rev-parse", f"{revision}^{{tree}}") == tree, f"Pinned tree changed: {revision}")
    data = git_bytes("show", f"{revision}:{path}")
    check(sha256_bytes(data) == expected_hash, f"Pinned historical file changed: {path}")
check(historical_pins.get("result") == "PASS_PINNED_HISTORICAL_BOUNDARIES_NOT_REVALIDATED_AGAINST_LATER_SOURCE", "Historical pin result changed")
check(historical_pins.get("technicalV3", {}).get("validatorRunAgainstCurrentPromotedSource") is False, "V3 validator was marked current")
check(historical_pins.get("coverage", {}).get("coverageRerunByPromotionBundle") is False, "Coverage was marked rerun")
check(historical_pins.get("coverage", {}).get("validatorRunAgainstCurrentPromotedSource") is False, "Coverage validator was marked current")
check(historical_pins.get("authoringMarkerCorrection", {}).get("validatorRunAgainstCurrentPromotedSource") is False, "Marker validator was marked current")
marker_text = (ROOT / "src/test/resources/features/README.md").read_text(encoding="utf-8")
check(marker_text.count("EXPECTED_AUTHORING_UNDEFINED_SKIPPED_NOT_SEMANTIC_RED") == 1, "Authoring marker count changed")
section("historicalPinnedBoundaries", start)

# Chronology and claim boundaries.
start = len(findings)
events = chronology.get("events", [])
check(isinstance(events, list) and [event.get("sequence") for event in events] == list(range(1, 16)), "Chronology sequence changed")
by_id = {event.get("id"): event for event in events if isinstance(event, dict)}
check(by_id.get("initial-promotion-gate1-canonical-nine", {}).get("result") == "FAIL_REQ_REPO_012_WHILE_REQ_REPO_015_PASSED", "Initial gate failure chronology changed")
check(by_id.get("correction-validator-v1", {}).get("result") == "FAIL_VALIDATOR_SELF_SCAN_FALSE_POSITIVE", "Validator V1 chronology changed")
check(by_id.get("correction-validator-final", {}).get("result") == "PASS", "Final correction validator chronology changed")
check(by_id.get("independent-correction-review", {}).get("result") == "PASS", "Independent correction review PASS changed")
claim_boundary = chronology.get("claimBoundary", {})
check(claim_boundary.get("flakeExclusionClaimed") is False, "Chronology claims flake exclusion")
check(claim_boundary.get("causalIndependenceClaimed") is False, "Chronology claims causal independence")
check(claim_boundary.get("canonicalNineRerun") is False, "Chronology marks canonical rerun")
check(claim_boundary.get("coverageRerun") is False, "Chronology marks coverage rerun")
check(receipt.get("scopeBoundary", {}).get("flakeExclusionClaimed") is False, "Receipt claims flake exclusion")
check(receipt.get("scopeBoundary", {}).get("causalIndependenceClaimed") is False, "Receipt claims causal independence")
section("chronologyAndClaimBoundary", start)

# Sanitization and text safety. Scanner source is excluded because it contains detection literals.
start = len(findings)
check(sanitization.get("result") == "PASS_SANITIZATION", "Sanitization report is not PASS")
check(sanitization.get("rawCapturesRetainedInBundle") is False, "Raw captures are marked retained")
check(sanitization.get("rawCaptureLocationsPublished") is False, "Raw capture locations are marked published")
for path in sorted(REPORT.iterdir()):
    if not path.is_file() or path.name in {"validate-manifest.py", "manifest-validation.json"}:
        continue
    data = path.read_bytes()
    for token, label in (
        (b"/home/", "private home path"),
        (b"/root/", "privileged-user path"),
        (b"/tmp/", "temporary path"),
        (b"/var/tmp/", "variable temporary path"),
        (b"jdbc:sqlite:", "JDBC URL"),
        (b"$argon2", "password hash"),
        (b"BEGIN PRIVATE KEY", "private key"),
        (bytes([27]), "ANSI escape"),
        (b"\r", "carriage return"),
        (b"\x00", "NUL"),
        (b"\t", "horizontal tab"),
    ):
        check(token not in data, f"{path.name} contains {label}")
    try:
        text = data.decode("utf-8")
    except UnicodeDecodeError:
        findings.append(f"{path.name} is not valid UTF-8")
        continue
    check(all(line == line.rstrip(" ") for line in text.splitlines()), f"{path.name} has trailing spaces")
    check(not re.search(r"(?i)authorization\s*[:=]\s*\S", text), f"{path.name} contains an authorization value")
    check(not re.search(r"(?i)(password|secret|token|credential)\s*=\s*\S", text), f"{path.name} contains a credential assignment")
section("sanitizationAndTextSafety", start)

validation = {
    "schemaVersion": 1,
    "requirementId": "REQ-REPO-015",
    "slice": "creator-push-principal-mismatch-promotion",
    "classification": "PROMOTED_SOURCE_EVIDENCE_VALIDATOR",
    "result": "PASS" if not findings else "FAIL",
    "manifestSha256": sha256_path(MANIFEST_PATH) if MANIFEST_PATH.is_file() else "UNAVAILABLE",
    "payloadEntries": len(entries) if isinstance(entries, list) else 0,
    "baseCommit": HEAD_COMMIT,
    "baseTree": HEAD_TREE,
    "baselineSha256": BASELINE_SHA256,
    "featureSha256": FEATURE_SHA256,
    "reqRepo015BlockSha256": PROMOTED_BLOCK_SHA256,
    "canonicalLogSha256": CANONICAL_LOG_SHA256,
    "fullReactorLogSha256": FULL_LOG_SHA256,
    "officialInventorySha256": INVENTORY_SHA256,
    "checks": checks,
    "findingCount": len(findings),
    "findings": findings,
    "executionCount": 1,
    "retryCount": 0,
    "datasetRecordingRequested": False,
    "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
}
VALIDATION_PATH.write_text(json.dumps(validation, indent=2) + "\n", encoding="utf-8")
if findings:
    print(f"FAIL: {len(findings)} finding(s); see {VALIDATION_PATH.relative_to(ROOT)}")
    for finding in findings:
        print(f"- {finding}")
    sys.exit(1)
print(
    "PASS: REQ-REPO-015 promoted-source evidence bundle "
    f"({len(entries)} payload entries, 0 findings)"
)
