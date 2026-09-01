#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-014 promotion-only evidence bundle."""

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
REQUIREMENT = "REQ-REPO-014"
REVIEW_COMMIT = "1aeb93d4db1e0e371a140d1e206c72f11231fdcf"
REVIEW_TREE = "c3386e836561b5d914939432b15a17a0a7a1a931"
TRANSITION_COMMIT = "a48b5c4d73296d23c1daf86685b415f3cd3773a5"
TRANSITION_TREE = "ea1667d5b718447711a474cd0aec8b0a864e0be3"
PROMOTION_COMMIT = "2af18125bbb3a9c78075ef199defa410f68fe645"
PROMOTION_TREE = "c8242747d4bed1406a8a06c6f84fa68f10fd5b7b"
SEAL_COMMIT = "ee1250fec8e3055cf5393f6512a0c427a560304b"
SEAL_TREE = "47bad6ddfecc3193af31e75141171045a51c62ea"
BASELINE_PATH = (
    "docs/baseline-repository-reconciliation-reservation-owner-mismatch-receipt.md"
)
BASELINE_SHA256 = "4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2"
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
FEATURE_SHA256 = "47e2028faf978038294bafd2b0e71e77a63f93826900f12fa6fde06c8ad4dea6"
FEATURE_BLOB = "38dd9d316799f4c16a16715566eec6e0aa51c060"
PRE_FEATURE_SHA256 = "adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de"
PRE_FEATURE_BLOB = "18b793b33545aca5cc7085b735e402fa7f145904"
PROMOTED_BLOCK_SHA256 = "7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d"
HISTORICAL_BLOCK_SHA256 = "4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb"
HARNESS_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/"
    "ReservationOwnerMismatchReconciliationHarness.java"
)
PRE_HARNESS_SHA256 = "79182d9b9e041fc1b4f069802de06283eb13900778f819d5aa811ae512b6ac3e"
SEALED_HARNESS_SHA256 = "c8b9ce6f297319d36c8af4540576cf40dd44006d1452856e473c6a5b22fb06fc"
SEALED_HARNESS_BLOB = "26f97bf4f38fafa25a5a958cf296ef5471aa152d"
TECHNICAL_MANIFEST_PATH = (
    "docs/reports/req-repo-014-reservation-owner-mismatch/manifest.json"
)
TECHNICAL_MANIFEST_SHA256 = (
    "97e1091b6b437aa3a8de0c99ce5c58e67eced131223bb0f68cbf6ed622493a36"
)
COVERAGE_MANIFEST_PATH = (
    "docs/reports/req-repo-014-reservation-owner-mismatch-coverage/manifest.json"
)
COVERAGE_MANIFEST_SHA256 = (
    "01ccb5ce2bd89b51d0f019aaf25a2c27bcd50a45330623ab8727247821f46171"
)
FEATURE_SET_SHA256 = "64ec0af95233ad19cef8203374473451a26e5cdb36b6fae96139a0da5e6e47a1"
PARSER_SHA256 = "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2"
MESSAGES_SHA256 = "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733"
EXPECTED_PAYLOADS = sorted([
    "01-focused-req-repo-014.log",
    "02-reactor-test-compile.log",
    "03-official-inventory.json",
    "04-downgrade-mutation-probe.json",
    "05-historical-technical-manifest-pin.json",
    "06-historical-coverage-manifest-pin.json",
    "07-one-token-promotion-diff.json",
    "08-pending-documentation-boundary.json",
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
PROMOTED_TAG_LINE = (
    "  @REQ-REPO-014 @functional-requirement @non-functional-requirement "
    "@implemented-and-validated\n"
)
HISTORICAL_TAG_LINE = (
    "  @REQ-REPO-014 @functional-requirement @non-functional-requirement "
    "@not-implemented\n"
)
STATUS_TOTALS = {
    "implemented-and-validated": 119,
    "implemented-not-e2e-validated": 5,
    "partial": 8,
    "config-only": 0,
    "placeholder": 1,
    "absent": 0,
    "not-implemented": 16,
    "needs-review": 0,
}
REPORT_PREFIX = (
    "docs/reports/req-repo-014-reservation-owner-mismatch-promotion/"
)
PRIVATE_PATH = re.compile(
    rb"/(?:(?:" + b"home|root|tmp" + rb")/|var/" + b"tmp" + rb"/)"
)
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.IGNORECASE)
PHC_VALUE = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.IGNORECASE)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.IGNORECASE
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+",
    re.IGNORECASE,
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")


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


def git_text(*arguments: str) -> str:
    return subprocess.check_output(
        ["git", *arguments], cwd=PROJECT_ROOT, text=True
    ).strip()


def git_bytes(revision: str, path: str) -> bytes:
    return subprocess.check_output(
        ["git", "show", f"{revision}:{path}"], cwd=PROJECT_ROOT
    )


def extract_requirement_block(feature: str) -> tuple[str, int]:
    start = -1
    end = len(feature)
    target_lines = 0
    cursor = 0
    while cursor < len(feature):
        newline = feature.find("\n", cursor)
        line_end = len(feature) if newline < 0 else newline
        next_line = len(feature) if newline < 0 else newline + 1
        trimmed = feature[cursor:line_end].strip()
        tags = [] if not trimmed else trimmed.split()
        requirement_line = (
            bool(tags)
            and all(tag.startswith("@") for tag in tags)
            and any(tag.startswith("@REQ-") for tag in tags)
        )
        if requirement_line:
            if "@REQ-REPO-014" in tags:
                target_lines += 1
                if start < 0:
                    start = cursor
            elif start >= 0 and end == len(feature):
                end = cursor
        cursor = next_line
    return (feature[start:end] if start >= 0 else "", target_lines)


def count_source_steps(block: str) -> int:
    prefixes = ("Given ", "When ", "Then ", "And ", "But ")
    return sum(
        1 for line in block.splitlines()
        if line.lstrip().startswith(prefixes)
    )


def feature_set_sha256() -> str:
    digest = hashlib.sha256()
    root = PROJECT_ROOT / "src/test/resources/features"
    for path in sorted(root.glob("*.feature")):
        digest.update(path.relative_to(PROJECT_ROOT).as_posix().encode("utf-8"))
        digest.update(b"\0")
        digest.update(path.read_bytes())
        digest.update(b"\xff")
    return digest.hexdigest()


def validate_payload_manifest(findings: list[dict[str, str]]) -> dict[str, Any]:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("requirementId") == REQUIREMENT, findings,
            "manifest.json", "REQUIREMENT")
    require(manifest.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY", findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings,
            "manifest.json", "RESULT")
    require(manifest.get("datasetRecordingRequested") is False, findings,
            "manifest.json", "DATASET_RECORDING")
    require(manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "manifest.json", "DATASET_WRITER")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    entries = manifest.get("entries")
    require(isinstance(entries, list), findings,
            "manifest.json", "ENTRIES")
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
    allowed = set(EXPECTED_PAYLOADS) | set(EXPECTED_EXCLUSIONS)
    require(set(EXPECTED_PAYLOADS) | {"manifest.json"} <= actual,
            findings, "manifest.json", "MISSING_BUNDLE_FILE")
    require(actual <= allowed, findings,
            "manifest.json", "UNEXPECTED_BUNDLE_FILE",
            ",".join(sorted(actual - allowed)))
    return manifest


def validate_git_and_source(findings: list[dict[str, str]]) -> None:
    boundaries = [
        (REVIEW_COMMIT, REVIEW_TREE),
        (TRANSITION_COMMIT, TRANSITION_TREE),
        (PROMOTION_COMMIT, PROMOTION_TREE),
        (SEAL_COMMIT, SEAL_TREE),
    ]
    for commit, tree in boundaries:
        require(git_text("rev-parse", f"{commit}^{{tree}}") == tree,
                findings, "git", "TREE", commit)
    require(git_text("rev-parse", f"{TRANSITION_COMMIT}^") == REVIEW_COMMIT,
            findings, "git", "TRANSITION_PARENT")
    require(git_text("rev-parse", f"{PROMOTION_COMMIT}^") == TRANSITION_COMMIT,
            findings, "git", "PROMOTION_PARENT")
    require(git_text("rev-parse", f"{SEAL_COMMIT}^") == PROMOTION_COMMIT,
            findings, "git", "SEAL_PARENT")

    promotion_paths = git_text(
        "diff", "--name-only", TRANSITION_COMMIT, PROMOTION_COMMIT
    ).splitlines()
    require(promotion_paths == [FEATURE_PATH], findings,
            "07-one-token-promotion-diff.json", "PROMOTION_PATHS")
    require(git_text("diff", "--numstat", TRANSITION_COMMIT, PROMOTION_COMMIT)
            == f"1\t1\t{FEATURE_PATH}", findings,
            "07-one-token-promotion-diff.json", "PROMOTION_NUMSTAT")
    old_feature = git_bytes(TRANSITION_COMMIT, FEATURE_PATH)
    new_feature = git_bytes(PROMOTION_COMMIT, FEATURE_PATH)
    require(sha256(old_feature) == PRE_FEATURE_SHA256, findings,
            FEATURE_PATH, "PRE_FEATURE_SHA256")
    require(sha256(new_feature) == FEATURE_SHA256, findings,
            FEATURE_PATH, "FEATURE_SHA256")
    require(git_text("rev-parse", f"{TRANSITION_COMMIT}:{FEATURE_PATH}")
            == PRE_FEATURE_BLOB, findings, FEATURE_PATH, "PRE_FEATURE_BLOB")
    require(git_text("rev-parse", f"{PROMOTION_COMMIT}:{FEATURE_PATH}")
            == FEATURE_BLOB, findings, FEATURE_PATH, "FEATURE_BLOB")
    require(old_feature.count(HISTORICAL_TAG_LINE.encode("utf-8")) == 1,
            findings, FEATURE_PATH, "HISTORICAL_TAG_COUNT")
    require(new_feature.count(PROMOTED_TAG_LINE.encode("utf-8")) == 1,
            findings, FEATURE_PATH, "PROMOTED_TAG_COUNT")
    require(old_feature.replace(
        HISTORICAL_TAG_LINE.encode("utf-8"),
        PROMOTED_TAG_LINE.encode("utf-8"), 1) == new_feature,
        findings, FEATURE_PATH, "ONE_TOKEN_PROMOTION")

    current_feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    require(current_feature == git_bytes(SEAL_COMMIT, FEATURE_PATH), findings,
            FEATURE_PATH, "CURRENT_FEATURE_BOUNDARY")
    current_block, occurrences = extract_requirement_block(
        current_feature.decode("utf-8")
    )
    require(occurrences == 1, findings,
            FEATURE_PATH, "REQUIREMENT_OCCURRENCES")
    require(current_block.startswith(PROMOTED_TAG_LINE), findings,
            FEATURE_PATH, "PROMOTED_TAG")
    require(sha256(current_block.encode("utf-8")) == PROMOTED_BLOCK_SHA256,
            findings, FEATURE_PATH, "PROMOTED_BLOCK_SHA256")
    require(count_source_steps(current_block) == 64, findings,
            FEATURE_PATH, "SOURCE_STEPS")
    downgraded = current_block.replace(
        PROMOTED_TAG_LINE, HISTORICAL_TAG_LINE, 1
    )
    require(downgraded[len(HISTORICAL_TAG_LINE):]
            == current_block[len(PROMOTED_TAG_LINE):], findings,
            FEATURE_PATH, "DOWNGRADE_CONTENT_IDENTITY")
    require(sha256(downgraded.encode("utf-8")) == HISTORICAL_BLOCK_SHA256,
            findings, FEATURE_PATH, "DOWNGRADED_BLOCK_SHA256")

    seal_paths = git_text(
        "diff", "--name-only", PROMOTION_COMMIT, SEAL_COMMIT
    ).splitlines()
    require(seal_paths == [HARNESS_PATH], findings,
            HARNESS_PATH, "SEAL_PATHS")
    require(git_text("diff", "--numstat", PROMOTION_COMMIT, SEAL_COMMIT)
            == f"55\t67\t{HARNESS_PATH}", findings,
            HARNESS_PATH, "SEAL_NUMSTAT")
    pre_harness = git_bytes(PROMOTION_COMMIT, HARNESS_PATH)
    sealed_harness = git_bytes(SEAL_COMMIT, HARNESS_PATH)
    current_harness = (PROJECT_ROOT / HARNESS_PATH).read_bytes()
    require(sha256(pre_harness) == PRE_HARNESS_SHA256, findings,
            HARNESS_PATH, "PRE_HARNESS_SHA256")
    require(sha256(sealed_harness) == SEALED_HARNESS_SHA256, findings,
            HARNESS_PATH, "SEALED_HARNESS_SHA256")
    require(current_harness == sealed_harness, findings,
            HARNESS_PATH, "CURRENT_HARNESS_BOUNDARY")
    require(git_text("rev-parse", f"{SEAL_COMMIT}:{HARNESS_PATH}")
            == SEALED_HARNESS_BLOB, findings,
            HARNESS_PATH, "SEALED_HARNESS_BLOB")
    pre_text = pre_harness.decode("utf-8")
    harness_text = sealed_harness.decode("utf-8")
    require(HISTORICAL_BLOCK_SHA256 in pre_text
            and "HISTORICAL_REQUIREMENT_TAG_LINE" in pre_text
            and "isAuthorizedScenarioBlock" in pre_text,
            findings, HARNESS_PATH, "TRANSITION_PAIR_PRESENT")
    require(HISTORICAL_BLOCK_SHA256 not in harness_text, findings,
            HARNESS_PATH, "HISTORICAL_HASH_REMOVED")
    require("HISTORICAL_REQUIREMENT_TAG_LINE" not in harness_text, findings,
            HARNESS_PATH, "HISTORICAL_TAG_REMOVED")
    require("AUTHORIZED_FUTURE_" not in harness_text
            and "INITIAL_FEATURE_SHA256" not in harness_text, findings,
            HARNESS_PATH, "TRANSITION_ALIAS_REMOVED")
    require("PROMOTED_SCENARIO_BLOCK_SHA256" in harness_text
            and PROMOTED_BLOCK_SHA256 in harness_text, findings,
            HARNESS_PATH, "PROMOTED_HASH_REQUIRED")
    require("PROMOTED_REQUIREMENT_TAG_LINE" in harness_text
            and "@implemented-and-validated\\n" in harness_text, findings,
            HARNESS_PATH, "PROMOTED_TAG_REQUIRED")
    require("tryExtractRequirementScenarioBlock" in harness_text
            and "isPromotedScenarioBlock" in harness_text
            and "isPromotedScenarioStatusHashPair" in harness_text
            and "countSourceSteps(scenarioBlock) == 64" in harness_text,
            findings, HARNESS_PATH, "PROMOTED_DYNAMIC_PREDICATE")
    gate_proofs = [
        "A byte-identical in-memory REQ-REPO-014 status downgrade was accepted",
        "A mismatched or historical REQ-REPO-014 status/hash pair was accepted",
        "Inserted in-memory REQ-REPO-014 content was accepted",
        "Unrelated later content affected the REQ-REPO-014 scoped block or hash",
    ]
    require(all(proof in harness_text for proof in gate_proofs), findings,
            HARNESS_PATH, "IN_MEMORY_GATE_PROOFS")


def validate_external_pins(findings: list[dict[str, str]]) -> None:
    pins = {
        BASELINE_PATH: BASELINE_SHA256,
        TECHNICAL_MANIFEST_PATH: TECHNICAL_MANIFEST_SHA256,
        COVERAGE_MANIFEST_PATH: COVERAGE_MANIFEST_SHA256,
    }
    pending = load_json(
        BASE / "08-pending-documentation-boundary.json", findings
    )
    artifacts = pending.get("pendingArtifacts")
    require(isinstance(artifacts, list) and len(artifacts) == 11,
            findings, "08-pending-documentation-boundary.json", "ARTIFACTS")
    if isinstance(artifacts, list):
        for artifact in artifacts:
            if not isinstance(artifact, dict):
                add(findings, "08-pending-documentation-boundary.json",
                    "ARTIFACT_OBJECT")
                continue
            path = artifact.get("path")
            expected = artifact.get("sha256")
            if isinstance(path, str) and isinstance(expected, str):
                pins[path] = expected
            else:
                add(findings, "08-pending-documentation-boundary.json",
                    "ARTIFACT_PIN")
    for relative, expected in pins.items():
        path = PROJECT_ROOT / relative
        try:
            data = path.read_bytes()
        except OSError as failure:
            add(findings, relative, "READ", str(failure))
            continue
        require(sha256(data) == expected, findings,
                relative, "EXTERNAL_PIN_SHA256")
    feature_index = (
        PROJECT_ROOT / "src/test/resources/features/README.md"
    ).read_text("utf-8")
    appendix = (
        PROJECT_ROOT / "docs/arc42/appendix-requirements.adoc"
    ).read_text("utf-8")
    require("118 `@implemented-and-validated`" in feature_index
            and "17 `@not-implemented`" in feature_index
            and "REQ-REPO-014" in feature_index,
            findings, "src/test/resources/features/README.md",
            "PENDING_RECONCILIATION")
    require("source-declared `@not-implemented`" in appendix
            and "REQ-REPO-014" in appendix
            and "118/5/8/0/1/0/17/0" in appendix,
            findings, "docs/arc42/appendix-requirements.adoc",
            "PENDING_RECONCILIATION")


def validate_captures(findings: list[dict[str, str]]) -> None:
    focused = (BASE / "01-focused-req-repo-014.log").read_text("utf-8")
    require("1 scenarios (1 passed)" in focused, findings,
            "01-focused-req-repo-014.log", "SCENARIO_TOTAL")
    require("65 steps (65 passed)" in focused, findings,
            "01-focused-req-repo-014.log", "STEP_TOTAL")
    require("BUILD FAILURE" not in focused, findings,
            "01-focused-req-repo-014.log", "FOCUSED_FAILURE")
    require("<PROJECT_ROOT>" in focused and "<MAVEN_HOME>" in focused,
            findings, "01-focused-req-repo-014.log", "SANITIZED_ROOTS")

    compile_log = (BASE / "02-reactor-test-compile.log").read_text("utf-8")
    require("PASS emitted icon inventory" in compile_log
            and "package:static" in compile_log
            and "BUILD FAILURE" not in compile_log,
            findings, "02-reactor-test-compile.log", "TEST_COMPILE_CAPTURE")
    require("<PROJECT_ROOT>" in compile_log and "<MAVEN_HOME>" in compile_log,
            findings, "02-reactor-test-compile.log", "SANITIZED_ROOTS")

    inventory = load_json(BASE / "03-official-inventory.json", findings)
    parser = inventory.get("parser")
    messages = inventory.get("messages")
    require(inventory.get("result") == "PASS", findings,
            "03-official-inventory.json", "RESULT")
    require(isinstance(parser, dict)
            and parser.get("artifact") == "io.cucumber:gherkin:36.1.0"
            and parser.get("sha256") == PARSER_SHA256,
            findings, "03-official-inventory.json", "PARSER")
    require(isinstance(messages, dict)
            and messages.get("artifact") == "io.cucumber:messages:30.1.0"
            and messages.get("sha256") == MESSAGES_SHA256,
            findings, "03-official-inventory.json", "MESSAGES")
    expected_inventory = {
        "features": 21,
        "uniqueRequirements": 149,
        "sourceSteps": 2059,
        "concreteCases": 223,
        "functionalTaggedRequirements": 136,
        "nonFunctionalTaggedRequirements": 127,
        "parseErrors": 0,
        "inventoryViolations": 0,
    }
    for key, expected in expected_inventory.items():
        require(inventory.get(key) == expected, findings,
                "03-official-inventory.json", key)
    require(inventory.get("statuses") == STATUS_TOTALS, findings,
            "03-official-inventory.json", "STATUSES")
    require(inventory.get("featureSetSha256") == FEATURE_SET_SHA256
            and feature_set_sha256() == FEATURE_SET_SHA256,
            findings, "03-official-inventory.json", "FEATURE_SET_SHA256")
    target = inventory.get("reqRepo014")
    require(isinstance(target, dict)
            and target.get("requirementOccurrences") == 1
            and target.get("concreteCases") == 1
            and target.get("sourceSteps") == 64
            and target.get("executedStepsIncludingAfterHook") == 65
            and target.get("declaredStatus") == "implemented-and-validated",
            findings, "03-official-inventory.json", "REQ_REPO_014")
    require(inventory.get("violations") == [], findings,
            "03-official-inventory.json", "VIOLATIONS")

    probe = load_json(BASE / "04-downgrade-mutation-probe.json", findings)
    mutation = probe.get("mutation")
    require(probe.get("result") == "PASS"
            and probe.get("predicate") == "isPromotedScenarioBlock"
            and probe.get("canonicalGateAccepted") is True
            and probe.get("canonicalScopedBlockSha256")
            == PROMOTED_BLOCK_SHA256
            and probe.get("canonicalSourceSteps") == 64
            and probe.get("downgradedGateAccepted") is False
            and probe.get("downgradedGateRejected") is True
            and probe.get("downgradedScopedBlockSha256")
            == HISTORICAL_BLOCK_SHA256
            and probe.get("trackedFilesWritten") is False,
            findings, "04-downgrade-mutation-probe.json", "PROBE")
    require(isinstance(mutation, dict)
            and mutation.get("from") == "implemented-and-validated"
            and mutation.get("to") == "not-implemented"
            and mutation.get("replacementCount") == 1
            and mutation.get("allOtherCharactersRetained") is True,
            findings, "04-downgrade-mutation-probe.json", "MUTATION")


def validate_pin_receipts(findings: list[dict[str, str]]) -> None:
    technical = load_json(
        BASE / "05-historical-technical-manifest-pin.json", findings
    )
    coverage = load_json(
        BASE / "06-historical-coverage-manifest-pin.json", findings
    )
    technical_chronology = technical.get("timedHarnessChronology")
    coverage_chronology = coverage.get("timedHarnessChronology")
    require(technical.get("result") == "PASS"
            and technical.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY"
            and technical.get("path") == TECHNICAL_MANIFEST_PATH
            and technical.get("sha256") == TECHNICAL_MANIFEST_SHA256
            and technical.get("bundleCommit")
            == "c9969d60091f5ae88c3ccd55d6b91d522af56eec"
            and technical.get("bundleTree")
            == "50dce4455b93733efaec75d12f718e76e82052e2"
            and technical.get("historicalDeclaredStatus") == "not-implemented"
            and technical.get("validatorRerunAgainstPromotedSource") is False
            and technical.get("rewrittenByPromotion") is False,
            findings, "05-historical-technical-manifest-pin.json", "PIN")
    require(isinstance(technical_chronology, dict)
            and technical_chronology.get("causality") == "UNKNOWN"
            and technical_chronology.get("independenceClaimed") is False
            and technical_chronology.get("unqualifiedRepeatabilityClaimed") is False,
            findings, "05-historical-technical-manifest-pin.json", "CHRONOLOGY")
    require(coverage.get("result") == "PASS"
            and coverage.get("historicalResult") == "PASS_WITH_GAPS"
            and coverage.get("path") == COVERAGE_MANIFEST_PATH
            and coverage.get("sha256") == COVERAGE_MANIFEST_SHA256
            and coverage.get("bundleCommit")
            == "64943ca097fb8693682e966bce3c4f0d345bbc99"
            and coverage.get("bundleTree")
            == "62713fe1aacee6c7a03b52c80a78a43c2ddf8be9"
            and coverage.get("historicalDeclaredStatus") == "not-implemented"
            and coverage.get("coverageRerunByPromotionTask") is False
            and coverage.get("validatorRerunAgainstPromotedSource") is False
            and coverage.get("rewrittenByPromotion") is False,
            findings, "06-historical-coverage-manifest-pin.json", "PIN")
    require(isinstance(coverage_chronology, dict)
            and coverage_chronology.get("causality") == "UNKNOWN"
            and coverage_chronology.get("independenceClaimed") is False
            and coverage_chronology.get("twiceGreenAggregateReproducibilityClaimed")
            is False,
            findings, "06-historical-coverage-manifest-pin.json", "CHRONOLOGY")

    diff_proof = load_json(BASE / "07-one-token-promotion-diff.json", findings)
    require(diff_proof.get("result") == "PASS"
            and diff_proof.get("changedPaths") == [FEATURE_PATH]
            and diff_proof.get("changedPathCount") == 1
            and diff_proof.get("insertions") == 1
            and diff_proof.get("deletions") == 1
            and diff_proof.get("oldStatusToken") == "@not-implemented"
            and diff_proof.get("newStatusToken")
            == "@implemented-and-validated"
            and diff_proof.get("replacementCount") == 1
            and diff_proof.get("allOtherFeatureCharactersRetained") is True
            and diff_proof.get("oldScenarioBlockSha256")
            == HISTORICAL_BLOCK_SHA256
            and diff_proof.get("newScenarioBlockSha256")
            == PROMOTED_BLOCK_SHA256
            and diff_proof.get("productionPathChanges") == 0
            and diff_proof.get("broaderStatusChanges") == 0,
            findings, "07-one-token-promotion-diff.json", "DIFF_PROOF")

    pending = load_json(
        BASE / "08-pending-documentation-boundary.json", findings
    )
    require(pending.get("result") == "PENDING"
            and pending.get("modifiedByThisTask") is False
            and pending.get("finalIndependentSameRevisionReview") == "PENDING"
            and pending.get("completionClaimed") is False
            and pending.get("releaseClaimed") is False
            and pending.get("adr0017CompletionClaimed") is False,
            findings, "08-pending-documentation-boundary.json", "PENDING")
    source = pending.get("sourceOfTruth")
    require(isinstance(source, dict)
            and source.get("featureSha256") == FEATURE_SHA256
            and source.get("scopedBlockSha256") == PROMOTED_BLOCK_SHA256
            and source.get("declaredStatus") == "implemented-and-validated"
            and source.get("officialStatusTotals") == STATUS_TOTALS,
            findings, "08-pending-documentation-boundary.json", "SOURCE")


def validate_receipt_and_sanitization(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "promotion-receipt.json", findings)
    require(receipt.get("result") == "PASS"
            and receipt.get("evidenceClass")
            == "PROMOTION_ONLY_ACCEPTANCE_EVIDENCE"
            and receipt.get("classification")
            == "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
            findings, "promotion-receipt.json", "RESULT")
    admission = receipt.get("taskAdmission")
    require(isinstance(admission, dict)
            and admission.get("commit") == PROMOTION_COMMIT
            and admission.get("tree") == PROMOTION_TREE
            and admission.get("cleanAtAdmission") is True
            and admission.get("targetDirectoryAbsentAtAdmission") is True,
            findings, "promotion-receipt.json", "ADMISSION")
    red = receipt.get("promotionSealRedEvidence")
    require(isinstance(red, dict)
            and red.get("classification") == "MEANINGFUL_ACCEPTANCE_GATE_RED"
            and red.get("executionCommit") == PROMOTION_COMMIT
            and red.get("canonicalGateAccepted") is True
            and red.get("byteIdenticalDowngradeGateAccepted") is True
            and red.get("allOtherCharactersRetained") is True
            and red.get("exitCode") == 1
            and red.get("rawCaptureSha256")
            == "d3751cd7d2d049b9be64ab53259625fa4d808ff74e476465652af058aa3e803c",
            findings, "promotion-receipt.json", "RED_EVIDENCE")
    review = receipt.get("reviewBoundary")
    require(isinstance(review, dict), findings,
            "promotion-receipt.json", "REVIEW")
    if isinstance(review, dict):
        pre = review.get("independentPrePromotionVerdict")
        final = review.get("finalSameRevisionReview")
        require(isinstance(pre, dict)
                and pre.get("result") == "PASS"
                and pre.get("source") == "DELEGATED_INPUT"
                and pre.get("selfIssuedByThisAgent") is False
                and pre.get("reviewedCommit") == REVIEW_COMMIT
                and pre.get("reviewedTree") == REVIEW_TREE,
                findings, "promotion-receipt.json", "PRE_REVIEW")
        require(isinstance(final, dict)
                and final.get("status") == "PENDING"
                and final.get("completionStatus") == "WITHHELD",
                findings, "promotion-receipt.json", "FINAL_REVIEW")
    transition = receipt.get("transitionGateBoundary")
    promotion = receipt.get("promotionBoundary")
    seal = receipt.get("sealBoundary")
    require(isinstance(transition, dict)
            and transition.get("commit") == TRANSITION_COMMIT
            and transition.get("tree") == TRANSITION_TREE
            and transition.get("requiredSourceSteps") == 64,
            findings, "promotion-receipt.json", "TRANSITION")
    require(isinstance(promotion, dict)
            and promotion.get("commit") == PROMOTION_COMMIT
            and promotion.get("tree") == PROMOTION_TREE
            and promotion.get("allOtherFeatureCharactersRetained") is True,
            findings, "promotion-receipt.json", "PROMOTION")
    require(isinstance(seal, dict)
            and seal.get("commit") == SEAL_COMMIT
            and seal.get("tree") == SEAL_TREE
            and seal.get("postEditHarnessSha256") == SEALED_HARNESS_SHA256
            and seal.get("historicalTagOrHashAcceptanceRemoved") is True
            and seal.get("dynamicScopedExtractionRetained") is True
            and seal.get("unrelatedLaterContentIndependenceRetained") is True,
            findings, "promotion-receipt.json", "SEAL")
    current = receipt.get("currentRequirementSource")
    require(isinstance(current, dict)
            and current.get("featureSha256") == FEATURE_SHA256
            and current.get("featureGitBlob") == FEATURE_BLOB
            and current.get("scopedBlockSha256") == PROMOTED_BLOCK_SHA256
            and current.get("sourceSteps") == 64
            and current.get("executedStepsIncludingAfterHook") == 65,
            findings, "promotion-receipt.json", "CURRENT_SOURCE")
    require(receipt.get("officialInventory", {}).get("statuses")
            == STATUS_TOTALS, findings,
            "promotion-receipt.json", "INVENTORY")
    downgrade = receipt.get("downgradeProof")
    require(isinstance(downgrade, dict)
            and downgrade.get("canonicalGateAccepted") is True
            and downgrade.get("downgradedGateAccepted") is False
            and downgrade.get("downgradedGateRejected") is True
            and downgrade.get("allOtherCharactersRetained") is True,
            findings, "promotion-receipt.json", "DOWNGRADE")
    chronology = receipt.get("timedHarnessChronology")
    require(isinstance(chronology, dict)
            and chronology.get("causality") == "UNKNOWN"
            and chronology.get("independenceClaimed") is False
            and chronology.get("unqualifiedRepeatabilityClaimed") is False,
            findings, "promotion-receipt.json", "CHRONOLOGY")
    documentation = receipt.get("documentationAndCompletionBoundary")
    require(isinstance(documentation, dict)
            and documentation.get("featureIndexReconciliation") == "PENDING"
            and documentation.get("arc42Reconciliation") == "PENDING"
            and documentation.get("c4Reconciliation")
            == "PENDING_FINAL_ARC42_C4_REVIEW"
            and documentation.get("finalIndependentReview") == "PENDING"
            and documentation.get("completionClaimed") is False
            and documentation.get("releaseClaimed") is False,
            findings, "promotion-receipt.json", "COMPLETION_BOUNDARY")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("implementationTraceId") == "UNAVAILABLE"
            and provenance.get("rawEventStreamLocation") == "UNAVAILABLE"
            and provenance.get("baseCommit") == PROMOTION_COMMIT
            and provenance.get("baseTree") == PROMOTION_TREE
            and provenance.get("finalAcceptanceCommit") == SEAL_COMMIT
            and provenance.get("finalAcceptanceTree") == SEAL_TREE,
            findings, "promotion-receipt.json", "PROVENANCE")
    require(isinstance(receipt.get("redEvidence"), list)
            and isinstance(receipt.get("greenEvidence"), list)
            and isinstance(receipt.get("verificationCommands"), list)
            and isinstance(receipt.get("filesChanged"), list)
            and receipt.get("preEditHashes", {}).get(HARNESS_PATH)
            == PRE_HARNESS_SHA256
            and receipt.get("postEditHashes", {}).get(HARNESS_PATH)
            == SEALED_HARNESS_SHA256,
            findings, "promotion-receipt.json", "HANDOFF_FIELDS")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            findings, "promotion-receipt.json", "DATASET_BOUNDARY")

    sanitization = load_json(BASE / "sanitization-report.json", findings)
    require(sanitization.get("result") == "PASS"
            and sanitization.get("rawCapturesRetainedInBundle") is False
            and sanitization.get("targetDirectoryAbsentDuringCaptures") is True,
            findings, "sanitization-report.json", "BOUNDARY")
    transformations = sanitization.get("transformations")
    require(isinstance(transformations, list)
            and len(transformations) == 4,
            findings, "sanitization-report.json", "TRANSFORMATIONS")
    if isinstance(transformations, list):
        for transformation in transformations:
            if not isinstance(transformation, dict):
                add(findings, "sanitization-report.json", "TRANSFORMATION_OBJECT")
                continue
            output = transformation.get("sanitizedOutput")
            if not isinstance(output, str):
                add(findings, "sanitization-report.json", "OUTPUT")
                continue
            data = (BASE / output).read_bytes()
            require(transformation.get("sanitizedSha256") == sha256(data),
                    findings, "sanitization-report.json", "OUTPUT_SHA256", output)
            require(transformation.get("sanitizedBytes") == len(data),
                    findings, "sanitization-report.json", "OUTPUT_BYTES", output)
            require(transformation.get("sanitizedLfLines") == lf_lines(data),
                    findings, "sanitization-report.json", "OUTPUT_LINES", output)
    rules = sanitization.get("rules")
    require(isinstance(rules, dict)
            and all(value == 0 for value in rules.values()),
            findings, "sanitization-report.json", "RULES")


def validate_summary(findings: list[dict[str, str]]) -> None:
    summary = (BASE / "README.md").read_text("utf-8")
    required = [
        "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        REVIEW_COMMIT,
        TRANSITION_COMMIT,
        PROMOTION_COMMIT,
        SEAL_COMMIT,
        FEATURE_SHA256,
        PROMOTED_BLOCK_SHA256,
        SEALED_HARNESS_SHA256,
        "1 scenario / 65 executed steps",
        "119 `implemented-and-validated`",
        TECHNICAL_MANIFEST_SHA256,
        COVERAGE_MANIFEST_SHA256,
        "causality is unknown",
        "no independence",
        "final requirements-quality review",
        "Completion, ADR-0017 completion, and release remain withheld.",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    require(all(value in summary for value in required), findings,
            "README.md", "SUMMARY_BOUNDARY")


def validate_sensitive_content_and_scope(findings: list[dict[str, str]]) -> None:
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
        require(not any(line.endswith((" ", "\t")) for line in text.splitlines()),
                findings, relative, "TRAILING_WHITESPACE")
    validator = (BASE / "validate-manifest.py").read_bytes()
    private_literals = (
        b"/" + b"home" + b"/",
        b"/" + b"root" + b"/",
        b"/" + b"tmp" + b"/",
        b"/" + b"var" + b"/" + b"tmp" + b"/",
    )
    for literal in private_literals:
        require(literal not in validator, findings,
                "validate-manifest.py", "PRIVATE_PATH_LITERAL")
    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z"], cwd=PROJECT_ROOT
    ).decode("utf-8", errors="replace")
    for item in status.split("\0"):
        if not item:
            continue
        path = item[3:] if len(item) > 3 else ""
        require(path.startswith(REPORT_PREFIX), findings,
                path or ".", "EVIDENCE_WRITE_SCOPE")


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest = validate_payload_manifest(findings)
    validate_git_and_source(findings)
    validate_external_pins(findings)
    validate_captures(findings)
    validate_pin_receipts(findings)
    validate_receipt_and_sanitization(findings)
    validate_summary(findings)
    validate_sensitive_content_and_scope(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "requirementId": REQUIREMENT,
        "classification": "ALREADY_IMPLEMENTED_VALIDATION_ONLY",
        "result": result,
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "promotionCommit": PROMOTION_COMMIT,
        "promotionTree": PROMOTION_TREE,
        "sealCommit": SEAL_COMMIT,
        "sealTree": SEAL_TREE,
        "checks": {
            "payloadIntegrity": result,
            "sourceAndGitBoundary": result,
            "semanticEvidence": result,
            "historicalPins": result,
            "timedHarnessChronology": result,
            "documentationBoundary": result,
            "sanitization": result,
            "datasetBoundary": result,
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
