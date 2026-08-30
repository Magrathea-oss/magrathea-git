#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-011 promotion acceptance bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
PROJECT_ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"

EXPECTED_PAYLOADS = sorted([
    "01-focused-req-repo-011.log",
    "02-combined-seven-runners.log",
    "03-reactor-test-compile.log",
    "04-official-inventory.json",
    "05-historical-technical-validation.json",
    "06-historical-coverage-validation.json",
    "07-downgrade-mutation-probe.json",
    "README.md",
    "promotion-receipt.json",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
EXPECTED_ADMISSION = {
    "commit": "e8cee036035958b5ecb1023730efdd9bf16112a6",
    "tree": "c04edabcbae44e57f06190ef64c9e20c37df34c5",
}
EXPECTED_REVIEW = {
    "commit": "314fb079b954fa18b91728b4f9ab5868fc049ec3",
    "tree": "9fb53ac5b0c21dc218f44d50a90c7fb679c2d16e",
}
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_INDEX_PATH = "src/test/resources/features/README.md"
FEATURE_SHA256 = "13b9566ad98dd8f043e4403f0a2c8ada0403fc48b92966529918ddb249b470bd"
FEATURE_INDEX_SHA256 = "e1465b1a209b9d14d0a455b9f8f9b306d6a1a72b9fbfd6b3d182471d9a48445e"
FEATURE_SET_SHA256 = "a8dac6ec76b76e47fd12c66e66b4f11e731ade44192fe4d1d39c94de16222b3b"
PROMOTED_BLOCK_SHA256 = "3c34bb6a1e2dcc36c553f32dc8c2dcddedbc26bc84c2c02ed35b808b8f81c826"
HISTORICAL_BLOCK_SHA256 = "696c66cc0eb22d4a1c1e7333a4b4afd3ff849558efef16ca2efae0255386913f"
DOWNGRADED_BLOCK_SHA256 = "a71c584c2bbf5de4643e5ed9b169b94e1a66ae2a5af5fdd368666ac5069c713e"
PROMOTED_TAG_LINE = (
    "@REQ-REPO-011 @functional-requirement @non-functional-requirement "
    "@implemented-and-validated"
)
PROMOTED_TITLE_LINE = (
    "Scenario: Reconcile at most two pending VANILLA creations serially in each scheduled cycle"
)
PROMOTION_PHRASE = "REQ-REPO-011 is promoted only after the pinned fully bound RED"
TARGET_REFERENCE = "req-repo-011-bounded-batch-reconciliation-promotion"

EXTERNAL_HASHES = {
    "docs/baseline-repository-bounded-batch-reconciliation-receipt.md":
        "30f63e454c91eac033f66c4562e0c24e6ee7c7beb4fb056eb5116a54d098665e",
    "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest.json":
        "18553dcc758cdfb52a779769d1dfe6d5f70ca1d44ce8cc568b285e3c0cb6dd27",
    "docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/manifest.json":
        "8ae398849b63d6222ac42d5242567d3daeca9646ae990d1add6e770bbf8c19d5",
    "docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red-receipt.json":
        "9aa4e7f882201bc1e635aeeb3cd03cce1871b5a9e17e7561513aadce0f102cb3",
    "docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red.log":
        "7e5730f95d64f55ae50c83de6a2feec51074cd669b9a4567be975eda99c2afb2",
}
ACCEPTANCE_HASHES = {
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo011/acceptance/BoundedBatchRepositoryReconciliationHarness.java":
        "3cc78a0b6586665f75338fc633f931a97118aeb4aec2dbe528d12ad920969c8c",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo011/acceptance/BoundedBatchRepositoryReconciliationSteps.java":
        "2dd10795815b9bbc6b17275e1d1148a02669520208515c1b0b7643797fa3eaab",
}
PRODUCTION_HASHES = {
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java":
        "8cdde357b3bb3aa06c929ef38ef71236838c81eedffe921b961755f9693d0973",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java":
        "06297bbd51a348783d0ab9401289a52c0e1afc814c3db82f691f747b6d274aba",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java":
        "49e4498e61942d9c5676134ffc759ecb8ccc64313cb74280cf242a57ff3cdc41",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java":
        "5ce42ac9d3ecd0d3004e428bc73069e824b340a67a2d5ba1fb00bea8094fcce5",
}

PRIVATE_PATH = re.compile(rb"/(?:home|root|tmp|var/tmp)/")
JDBC_URL = re.compile(rb"(?i)jdbc:[^\s]+")
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+"
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?i)(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+"
)
PRIVATE_KEY = re.compile(rb"-----BEGIN[^\n]*PRIVATE KEY-----")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def lf_count(data: bytes) -> int:
    return data.count(b"\n")


def add(findings: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def read_project(relative: str, findings: list[dict[str, str]]) -> bytes:
    path = PROJECT_ROOT / relative
    if not path.is_file() or path.is_symlink():
        add(findings, relative, "REGULAR_FILE")
        return b""
    return path.read_bytes()


def load_json(path: Path, label: str, findings: list[dict[str, str]]) -> dict[str, object]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, label, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, label, "JSON_OBJECT")
        return {}
    return value


def extract_requirement_block(feature: str) -> str:
    start = -1
    end = len(feature)
    target_lines = 0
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
            if "@REQ-REPO-011" in tags:
                target_lines += 1
                if start < 0:
                    start = cursor
            elif start >= 0 and end == len(feature):
                end = cursor
        cursor = next_line
    if target_lines != 1 or start < 0:
        raise ValueError("expected exactly one REQ-REPO-011 requirement-tag line")
    return feature[start:end]


def feature_set_sha256() -> str:
    root = PROJECT_ROOT / "src/test/resources/features"
    parts: list[bytes] = []
    for path in sorted(root.glob("*.feature")):
        data = path.read_bytes()
        parts.append(path.name.encode("utf-8") + b"\0" + sha256(data).encode("ascii") + b"\n")
    return sha256(b"".join(parts))


def validate_manifest(findings: list[dict[str, str]]) -> None:
    manifest = load_json(MANIFEST_PATH, "manifest.json", findings)
    if manifest.get("schemaVersion") != 1 or manifest.get("requirementId") != "REQ-REPO-011":
        add(findings, "manifest.json", "IDENTITY")
    if manifest.get("result") != "PASS":
        add(findings, "manifest.json", "RESULT")
    if manifest.get("excludedSelfReferentialFiles") != EXPECTED_EXCLUSIONS:
        add(findings, "manifest.json", "EXCLUSIONS")
    source = manifest.get("admissionSource", {})
    if not isinstance(source, dict) or any(
            source.get(key) != expected for key, expected in EXPECTED_ADMISSION.items()):
        add(findings, "manifest.json", "ADMISSION_SOURCE")
    entries = manifest.get("entries", [])
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if paths != EXPECTED_PAYLOADS:
        add(findings, "manifest.json", "EXACT_PAYLOADS", repr(paths))
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = entry.get("path")
        if not isinstance(name, str):
            add(findings, "manifest.json", "ENTRY_PATH")
            continue
        pure = PurePosixPath(name)
        if pure.is_absolute() or ".." in pure.parts or len(pure.parts) != 1:
            add(findings, name, "SAFE_RELATIVE_PATH")
            continue
        path = BASE / name
        if not path.is_file() or path.is_symlink():
            add(findings, name, "REGULAR_FILE")
            continue
        data = path.read_bytes()
        if entry.get("sha256") != sha256(data):
            add(findings, name, "SHA256")
        if entry.get("bytes") != len(data):
            add(findings, name, "BYTES")
        if entry.get("lines") != lf_count(data):
            add(findings, name, "LINES")
    actual = sorted(path.name for path in BASE.iterdir() if path.is_file())
    expected = sorted(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    if actual != expected:
        add(findings, ".", "EXACT_DIRECTORY_INVENTORY", repr(actual))


def validate_external_sources(findings: list[dict[str, str]]) -> None:
    for relative, expected in {**EXTERNAL_HASHES, **ACCEPTANCE_HASHES, **PRODUCTION_HASHES}.items():
        data = read_project(relative, findings)
        if data and sha256(data) != expected:
            add(findings, relative, "SHA256")

    feature_bytes = read_project(FEATURE_PATH, findings)
    if not feature_bytes:
        return
    if sha256(feature_bytes) != FEATURE_SHA256:
        add(findings, FEATURE_PATH, "FEATURE_SHA256")
    try:
        feature = feature_bytes.decode("utf-8", errors="strict")
        block = extract_requirement_block(feature)
    except (UnicodeDecodeError, ValueError) as failure:
        add(findings, FEATURE_PATH, "SCOPED_EXTRACTION", str(failure))
        return
    expected_header = "  " + PROMOTED_TAG_LINE + "\n  " + PROMOTED_TITLE_LINE + "\n"
    if not block.startswith(expected_header):
        add(findings, FEATURE_PATH, "PROMOTED_TAG_OR_TITLE")
    block_bytes = block.encode("utf-8")
    if sha256(block_bytes) != PROMOTED_BLOCK_SHA256 or len(block_bytes) != 20592 or (
            lf_count(block_bytes) != 110):
        add(findings, FEATURE_PATH, "PROMOTED_SCOPED_BLOCK")
    if feature.count(PROMOTION_PHRASE) != 1:
        add(findings, FEATURE_PATH, "ORDERED_PROMOTION_PHRASE")

    index = read_project(FEATURE_INDEX_PATH, findings)
    if index and sha256(index) != FEATURE_INDEX_SHA256:
        add(findings, FEATURE_INDEX_PATH, "INDEX_SHA256")
    required_stale_lines = [
        b"- **21 feature files**",
        b"- **145 unique requirements**",
        b"- **219 concrete cases**",
        b"- **114 `@implemented-and-validated`**",
        b"- **17 `@not-implemented`**",
    ]
    if index and any(line not in index for line in required_stale_lines):
        add(findings, FEATURE_INDEX_PATH, "EXPLICIT_UNCHANGED_INDEX_BOUNDARY")
    if feature_set_sha256() != FEATURE_SET_SHA256:
        add(findings, "src/test/resources/features", "FEATURE_SET_SHA256")

    harness_path, steps_path = list(ACCEPTANCE_HASHES)
    harness = read_project(harness_path, findings).decode("utf-8", errors="replace")
    steps = read_project(steps_path, findings).decode("utf-8", errors="replace")
    required_harness_values = [
        PROMOTED_BLOCK_SHA256,
        EXTERNAL_HASHES["docs/baseline-repository-bounded-batch-reconciliation-receipt.md"],
        EXTERNAL_HASHES["docs/reports/req-repo-011-bounded-batch-reconciliation/manifest.json"],
        EXTERNAL_HASHES["docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/manifest.json"],
        EXTERNAL_HASHES["docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red-receipt.json"],
        EXTERNAL_HASHES["docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red.log"],
        "scenarioBlock.startsWith(promotedHeader)",
        "extractRequirementScenarioBlock(feature)",
    ]
    if any(value not in harness for value in required_harness_values):
        add(findings, harness_path, "REQUIRED_PROMOTION_GATE")
    forbidden_source_values = [
        HISTORICAL_BLOCK_SHA256,
        FEATURE_SHA256,
        TARGET_REFERENCE,
        "CURRENT_SCENARIO_BLOCK_SHA256",
        "void requireStatusGate()",
    ]
    if any(value in harness for value in forbidden_source_values):
        add(findings, harness_path, "FORBIDDEN_TRANSITION_OR_DEPENDENCY")
    if PROMOTION_PHRASE not in steps or "harness.requirePromotedStatusGate();" not in steps:
        add(findings, steps_path, "PROMOTED_PHRASE_BINDING")
    if "the `@not-implemented` status cannot advance" in steps or (
            "harness.requireStatusGate();" in steps) or TARGET_REFERENCE in steps:
        add(findings, steps_path, "OBSOLETE_BINDING_OR_DEPENDENCY")

    try:
        pom = ET.parse(PROJECT_ROOT / "pom.xml").getroot()
        namespace = {"m": "http://maven.apache.org/POM/4.0.0"}
        modules = pom.findall("m:modules/m:module", namespace)
        if len(modules) + 1 != 26:
            add(findings, "pom.xml", "REACTOR_PROJECT_COUNT")
    except (OSError, ET.ParseError) as failure:
        add(findings, "pom.xml", "XML", str(failure))


def validate_run_outputs(findings: list[dict[str, str]]) -> None:
    focused = (BASE / "01-focused-req-repo-011.log").read_text(encoding="utf-8")
    focused_required = [
        "@REQ-REPO-011 @functional-requirement @non-functional-requirement @implemented-and-validated",
        "1 scenarios (1 passed)",
        "40 steps (40 passed)",
        "BoundedBatchRepositoryReconciliationSteps.requirePromotedStatusGate()",
        "VANILLA Repository reconciliation cycle failed safely",
        "VANILLA Repository reconciliation batch cycle outcome COMPLETED",
        "VANILLA Repository reconciliation cycle completed empty",
    ]
    if any(value not in focused for value in focused_required):
        add(findings, "01-focused-req-repo-011.log", "FOCUSED_SUMMARY_OR_GATE")
    if "the `@not-implemented` status cannot advance" in focused:
        add(findings, "01-focused-req-repo-011.log", "OBSOLETE_BINDING")

    combined = (BASE / "02-combined-seven-runners.log").read_text(encoding="utf-8")
    scenarios = [int(value) for value in re.findall(r"^(\d+) scenarios \(\d+ passed\)$", combined, re.M)]
    steps = [int(value) for value in re.findall(r"^(\d+) steps \(\d+ passed\)$", combined, re.M)]
    if len(scenarios) != 7 or sum(scenarios) != 7 or len(steps) != 7 or sum(steps) != 245:
        add(findings, "02-combined-seven-runners.log", "COMBINED_TOTALS")
    if "BoundedBatchRepositoryReconciliationSteps.requirePromotedStatusGate()" not in combined:
        add(findings, "02-combined-seven-runners.log", "PROMOTED_GATE_BINDING")
    obsolete_req_repo_011 = (
        "the `@not-implemented` status cannot advance until current pinned test compilation "
        "and the relevant REQ-REPO-005/008/009/010"
    )
    if obsolete_req_repo_011 in combined:
        add(findings, "02-combined-seven-runners.log", "OBSOLETE_REQ_REPO_011_BINDING")

    compile_log = (BASE / "03-reactor-test-compile.log").read_text(encoding="utf-8")
    compile_required = [
        "PASS emitted icon inventory: 14 assets",
        "PASS retained bytes and approved V8 chevron provenance match production output",
        "copied <PROJECT_ROOT>/graphical-web-frontend/dist -> <PROJECT_ROOT>/web-experience-adapter/target/classes/graphical-web",
    ]
    if any(value not in compile_log for value in compile_required) or (
            "BUILD FAILURE" in compile_log) or "[ERROR]" in compile_log:
        add(findings, "03-reactor-test-compile.log", "TEST_COMPILE_RESULT")

    inventory = load_json(BASE / "04-official-inventory.json", "04-official-inventory.json", findings)
    expected_inventory = {
        "result": "PASS",
        "features": 21,
        "uniqueRequirements": 145,
        "concreteCases": 219,
        "functionalTaggedRequirements": 132,
        "nonFunctionalTaggedRequirements": 123,
        "parseErrors": 0,
    }
    if any(inventory.get(key) != expected for key, expected in expected_inventory.items()):
        add(findings, "04-official-inventory.json", "INVENTORY_TOTALS")
    expected_statuses = {
        "implemented-and-validated": 115,
        "implemented-not-e2e-validated": 5,
        "partial": 8,
        "config-only": 0,
        "placeholder": 1,
        "absent": 0,
        "not-implemented": 16,
        "needs-review": 0,
    }
    if inventory.get("statuses") != expected_statuses:
        add(findings, "04-official-inventory.json", "INVENTORY_STATUSES")
    parser = inventory.get("parser", {})
    messages = inventory.get("messages", {})
    if not isinstance(parser, dict) or parser.get("artifact") != "io.cucumber:gherkin:36.1.0" or (
            parser.get("sha256") != "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2"):
        add(findings, "04-official-inventory.json", "PARSER_PROVENANCE")
    if not isinstance(messages, dict) or messages.get("artifact") != "io.cucumber:messages:30.1.0" or (
            messages.get("sha256") != "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733"):
        add(findings, "04-official-inventory.json", "MESSAGES_PROVENANCE")

    technical = load_json(
        BASE / "05-historical-technical-validation.json",
        "05-historical-technical-validation.json", findings)
    if technical.get("result") != "PASS" or technical.get("findings") != [] or (
            technical.get("manifestSha256") != EXTERNAL_HASHES[
                "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest.json"]):
        add(findings, "05-historical-technical-validation.json", "HISTORICAL_TECHNICAL_PASS")
    coverage = load_json(
        BASE / "06-historical-coverage-validation.json",
        "06-historical-coverage-validation.json", findings)
    if coverage.get("result") != "PASS" or coverage.get("violations") != [] or (
            coverage.get("manifestSha256") != EXTERNAL_HASHES[
                "docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/manifest.json"]):
        add(findings, "06-historical-coverage-validation.json", "HISTORICAL_COVERAGE_PASS")

    mutation = load_json(
        BASE / "07-downgrade-mutation-probe.json",
        "07-downgrade-mutation-probe.json", findings)
    mutation_expected = {
        "result": "PASS",
        "trackedFilesWritten": False,
        "canonicalFeatureSha256": FEATURE_SHA256,
        "canonicalScopedBlockSha256": PROMOTED_BLOCK_SHA256,
        "canonicalGateAccepted": True,
        "mutatedStatus": "not-implemented",
        "mutatedScopedBlockSha256": DOWNGRADED_BLOCK_SHA256,
        "mutatedGateAccepted": False,
        "mutatedGateRejected": True,
    }
    if any(mutation.get(key) != expected for key, expected in mutation_expected.items()):
        add(findings, "07-downgrade-mutation-probe.json", "DOWNGRADE_REJECTION")


def validate_receipt(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "promotion-receipt.json", "promotion-receipt.json", findings)
    if receipt.get("result") != "PASS" or receipt.get("evidenceClass") != (
            "PROMOTION_ACCEPTANCE_AND_TECHNICAL_EVIDENCE"):
        add(findings, "promotion-receipt.json", "RESULT")
    admission = receipt.get("admissionSource", {})
    if not isinstance(admission, dict) or any(
            admission.get(key) != expected for key, expected in EXPECTED_ADMISSION.items()) or (
            admission.get("cleanAtAdmission") is not True):
        add(findings, "promotion-receipt.json", "ADMISSION")
    review = receipt.get("reviewBoundary", {})
    pre = review.get("independentPrePromotionVerdict", {}) if isinstance(review, dict) else {}
    final = review.get("finalSameRevisionReview", {}) if isinstance(review, dict) else {}
    if pre.get("result") != "PASS" or pre.get("source") != "DELEGATED_INPUT" or (
            pre.get("selfIssuedByThisAgent") is not False) or (
            pre.get("reviewedCommit") != EXPECTED_REVIEW["commit"]) or (
            pre.get("reviewedTree") != EXPECTED_REVIEW["tree"]):
        add(findings, "promotion-receipt.json", "PRE_PROMOTION_REVIEW")
    if final.get("status") != "PENDING" or final.get("completionStatus") != "WITHHELD":
        add(findings, "promotion-receipt.json", "FINAL_REVIEW")

    current = receipt.get("currentRequirementSource", {})
    current_expected = {
        "featureSha256": FEATURE_SHA256,
        "scopedBlockSha256": PROMOTED_BLOCK_SHA256,
        "wholeFeaturePinnedByAcceptanceHarness": False,
        "promotionReportUsedAsAcceptanceDependency": False,
    }
    if not isinstance(current, dict) or any(
            current.get(key) != expected for key, expected in current_expected.items()):
        add(findings, "promotion-receipt.json", "CURRENT_SOURCE")

    inventory = receipt.get("officialInventory", {})
    if not isinstance(inventory, dict) or inventory.get("featureSetSha256") != FEATURE_SET_SHA256 or (
            inventory.get("featureIndexSha256") != FEATURE_INDEX_SHA256) or (
            inventory.get("featureIndexSynchronizedWithPromotedSource") is not False) or (
            inventory.get("synchronizationStatus") != "PENDING_OUTSIDE_THIS_TASK_BOUNDARY"):
        add(findings, "promotion-receipt.json", "INVENTORY_BOUNDARY")

    gate = receipt.get("acceptanceGateChange", {})
    required_gate_values = {
        "historicalNotImplementedBlockAccepted": False,
        "obsoletePhraseBindingPresent": False,
        "promotedTagAndTitleRequired": True,
        "promotedScopedBlockRequired": True,
        "orderedPromotionPhraseBoundToRealGate": True,
        "baselineTechnicalCoverageAndRedPinsRequired": True,
    }
    if not isinstance(gate, dict) or any(
            gate.get(key) != expected for key, expected in required_gate_values.items()):
        add(findings, "promotion-receipt.json", "GATE_CHANGE")
    if isinstance(gate, dict) and gate.get("postEditSha256") != ACCEPTANCE_HASHES:
        add(findings, "promotion-receipt.json", "POST_EDIT_HASHES")

    verification = receipt.get("verification", [])
    expected_sequence = [
        [1, "focused-req-repo-011", "PASS"],
        [2, "combined-seven-runners", "PASS"],
        [3, "reactor-test-compile", "PASS"],
        [4, "official-gherkin-inventory", "PASS"],
        [5, "historical-technical-evidence-validator", "PASS"],
        [6, "historical-coverage-evidence-validator", "PASS"],
        [7, "in-memory-status-downgrade-probe", "PASS"],
    ]
    observed = [
        [item.get("sequence"), item.get("id"), item.get("result")]
        for item in verification if isinstance(item, dict)
    ] if isinstance(verification, list) else []
    if observed != expected_sequence:
        add(findings, "promotion-receipt.json", "VERIFICATION_SEQUENCE")

    continuity = receipt.get("productionHashContinuity", {})
    paths = continuity.get("paths", []) if isinstance(continuity, dict) else []
    observed_hashes = {
        item.get("path"): item.get("sha256")
        for item in paths if isinstance(item, dict)
    }
    if observed_hashes != PRODUCTION_HASHES or continuity.get("unchangedAtPromotionAdmission") is not True:
        add(findings, "promotion-receipt.json", "PRODUCTION_CONTINUITY")

    docs = receipt.get("documentationAndCompletionBoundary", {})
    pending = ["inventorySynchronization", "arc42AndC4Synchronization", "finalIndependentReview"]
    if not isinstance(docs, dict) or any(docs.get(key) != "PENDING" for key in pending) or (
            docs.get("completionClaimed") is not False) or docs.get("releaseClaimed") is not False:
        add(findings, "promotion-receipt.json", "NO_COMPLETION_CLAIM")
    target = receipt.get("targetPreconditionBoundary", {})
    if not isinstance(target, dict) or target.get("targetUsedAsTestInput") is not False or (
            target.get("circularEvidenceDependency") is not False) or (
            target.get("trackedReferencesBeforeCreation") != 0):
        add(findings, "promotion-receipt.json", "TARGET_PRECONDITION")

    provenance = receipt.get("implementationProvenance", {})
    required_provenance = [
        "implementationPromptVersion", "workflowName", "toolRegistryStatus",
        "captureMode", "implementationTraceId", "rawEventStreamLocation",
    ]
    if not isinstance(provenance, dict) or any(
            provenance.get(key) in (None, "") for key in required_provenance) or (
            provenance.get("implementationPromptVersion") != "bdd-java-story-driven-v6") or (
            provenance.get("workflowName") != "bdd-java"):
        add(findings, "promotion-receipt.json", "PROVENANCE")
    if receipt.get("datasetRecordingRequested") is not False or (
            receipt.get("datasetWriterStatus") != "NOT_APPLICABLE_STORY_DRIVEN"):
        add(findings, "promotion-receipt.json", "DATASET_BOUNDARY")


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json(BASE / "sanitization-report.json", "sanitization-report.json", findings)
    if report.get("result") != "PASS" or report.get("rawCapturesRetainedInBundle") is not False:
        add(findings, "sanitization-report.json", "RESULT")
    transformations = report.get("transformations", [])
    if not isinstance(transformations, list) or len(transformations) != 7:
        add(findings, "sanitization-report.json", "TRANSFORMATIONS")
    else:
        for entry in transformations:
            if not isinstance(entry, dict):
                add(findings, "sanitization-report.json", "TRANSFORMATION_OBJECT")
                continue
            output = entry.get("sanitizedOutput")
            if not isinstance(output, str) or output not in EXPECTED_PAYLOADS:
                add(findings, "sanitization-report.json", "OUTPUT_PATH")
                continue
            data = (BASE / output).read_bytes()
            if entry.get("sanitizedSha256") != sha256(data) or (
                    entry.get("sanitizedBytes") != len(data)) or (
                    entry.get("sanitizedLfLines") != lf_count(data)):
                add(findings, output, "SANITIZATION_BINDING")
    rules = report.get("rules", {})
    if not isinstance(rules, dict) or not rules or any(value != 0 for value in rules.values()):
        add(findings, "sanitization-report.json", "RULE_TOTALS")

    for name in EXPECTED_PAYLOADS + ["manifest.json"]:
        path = BASE / name
        if not path.is_file():
            continue
        data = path.read_bytes()
        try:
            data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, name, "UTF8")
            continue
        basic_rules = {
            "ANSI": b"\x1b" in data,
            "CARRIAGE_RETURN": b"\r" in data,
            "NUL": b"\0" in data,
        }
        for rule, matched in basic_rules.items():
            if matched:
                add(findings, name, rule)
        if name == "validate-manifest.py":
            continue
        sensitive_rules = {
            "PRIVATE_PATH": PRIVATE_PATH.search(data),
            "JDBC_URL": JDBC_URL.search(data),
            "PHC_VALUE": PHC_VALUE.search(data),
            "AUTHORIZATION_VALUE": AUTHORIZATION_VALUE.search(data),
            "CREDENTIAL_ASSIGNMENT": CREDENTIAL_ASSIGNMENT.search(data),
            "PRIVATE_KEY": PRIVATE_KEY.search(data),
        }
        for rule, matched in sensitive_rules.items():
            if matched:
                add(findings, name, rule)


def validate_readme(findings: list[dict[str, str]]) -> None:
    readme = (BASE / "README.md").read_text(encoding="utf-8")
    required = [
        "promotion acceptance PASS",
        "final review against the final committed revision and tree remains **PENDING**",
        PROMOTED_BLOCK_SHA256,
        HISTORICAL_BLOCK_SHA256,
        "21 features, 145 unique requirements, 219 concrete cases",
        "still carries the pre-promotion `114 / 17` status pair",
        "Completion and release are explicitly withheld",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    if any(value not in readme for value in required):
        add(findings, "README.md", "BOUNDARY_SUMMARY")


def main() -> int:
    findings: list[dict[str, str]] = []
    validate_manifest(findings)
    validate_external_sources(findings)
    validate_run_outputs(findings)
    validate_receipt(findings)
    validate_sanitization(findings)
    validate_readme(findings)
    result = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-011",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes()) if MANIFEST_PATH.is_file() else None,
        "validatedPayloadCount": len(EXPECTED_PAYLOADS),
        "promotedScopedBlockSha256": PROMOTED_BLOCK_SHA256,
        "findings": findings,
    }
    json.dump(result, sys.stdout, indent=2, sort_keys=True)
    sys.stdout.write("\n")
    return 0 if not findings else 1


if __name__ == "__main__":
    raise SystemExit(main())
