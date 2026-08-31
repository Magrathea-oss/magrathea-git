#!/usr/bin/env python3
"""Validate the immutable REQ-SQLITE-013 promotion acceptance bundle."""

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
TARGET_REFERENCE = "req-sqlite-013-stable-group-grants-promotion"
ADMISSION_COMMIT = "84cd9496ea3ace0220ad9579ed7e1c4978a5805c"
ADMISSION_TREE = "e4e3b704e6ab41e49e41069031ec075e3b6268aa"
PRE_PROMOTION_COMMIT = "76c750dec5f63f3acbb404429a942a90153f2f96"
PRE_PROMOTION_TREE = "1eaa6dc92726eb15195be195ea8112acc80522c4"
CORRECTED_V3_COMMIT = "98154f55b540ffa26a521b40448879ca9b4820b6"
CORRECTED_V3_TREE = "5260c94073855950e78bef859a251718bde99be0"
COVERAGE_REPORT_COMMIT = "5b0222177100f843549cbcb863bd63dc019fcfcf"
COVERAGE_REPORT_TREE = "72c36fe64ceb366d1d85d9f11983992d13e7e135"
ORIGINAL_COMMIT = "2cb1a01f39ac1b42d7db7e2224901bbd9003fd71"
ORIGINAL_TREE = "8c1a19b0df7a7a499ca158ed45a95a29481b51a1"
FEATURE_PATH = "src/test/resources/features/sqlite-operational-boundaries.feature"
FEATURE_SHA256 = "a41dc66ec001ef5cf3d5369a22ae9eb7f3369f14cb0991da7fc4fa856508d3a9"
FEATURE_BLOB = "51a4f69cd45ddc49ff4ac3ea8c11bfe770af5f10"
PRE_FEATURE_SHA256 = "328546f7dc1349b0c1b30b2b694585fd55e928614ce945e9435649c78a0b2dec"
PRE_FEATURE_BLOB = "3a2b7a686e412ea4c89295bd82fa00d289565312"
REQUIREMENT_TAG = "@REQ-SQLITE-013"
PROMOTED_TAG_LINE = (
    "@REQ-SQLITE-013 @functional-requirement @non-functional-requirement "
    "@implemented-and-validated"
)
PROMOTED_TITLE = (
    "Scenario: Migrate current Group grants from canonical routes "
    "to stable GroupId authority"
)
PROMOTED_BLOCK_SHA256 = "1ddd0f224294634b503c8eec3285fe0d7f9ad30f0f4d80949a8b3df01a14d9f4"
PRE_PROMOTION_BLOCK_SHA256 = "0d5bb0539ca1b60e8753da7bfdab8b468d8fd816abb4ef1981186aa061197701"
PROMOTED_GATE_FOUR = (
    "inventory and ARC42/C4 were synchronized and independent pre-promotion "
    "review passed before promotion; completion remains withheld until a fresh "
    "independent final review passes on the exact promoted revision"
)
OBSOLETE_GATE_FOUR = (
    "inventory and ARC42/C4 are synchronized, an independent pre-promotion "
    "requirements-quality review passes, only then is REQ-SQLITE-013 promoted, "
    "and a fresh independent final review passes on that exact promoted revision"
)
BASELINE_SHA256 = "d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b"
TECHNICAL_V1_SHA256 = "9c9574860aeca34a7a8539e3fc0f84ea380bebfd16cea1ccfe58f696695603c2"
COVERAGE_V1_SHA256 = "83b4bc2e426d52fadd6339263d97e6f818070374d0ab61f3dba516597a29feff"
TECHNICAL_V2_SHA256 = "a729af40fb09c6cde653082218f405578c597dbf906be153cdf340a471212da3"
COVERAGE_V2_SHA256 = "7a3647df7595e059bad1f68d32c58dc96cb916fddd9b9751342d794a87d97195"
TECHNICAL_V3_SHA256 = "626ce7bded6009a5e9487e6b00d448a6d293181f2097ff02166084cd3d412e3e"
COVERAGE_V3_SHA256 = "aaff05bc98acb005e16eded6029247df6dd3e3f29705d45175ba3b78dbc55a1c"
RED_V3_RECEIPT_SHA256 = "3d0446690b44611625d4d87eefe9af2452c48b6c15044c351cdfbf9b2df724e3"
RED_V3_LOG_SHA256 = "22b0bf9f60dd0ad6e4872d5f9ffd01e203c92a9bc9b40f01f5ecf396d57c741c"
PRE_HARNESS_SHA256 = "1cf0635dff6fd0024fc1bd0bc7d2323c3f546b011853248f5d82cd42ab740883"
POST_HARNESS_SHA256 = "e7696cdfd42828a7d98c0551d865cb0efa627248435d5ce5e53a3ffceec85f28"
STEPS_SHA256 = "21204fa337e72fd97f92c0407cc77b271a824618862db3d155db4f916a754632"
RUNNER_SHA256 = "8e3b4c1974bac57d6305211ee98f7034943e27c714fcacf8133de4877c1925ac"
FEATURE_SET_SHA256 = "de72ba266c94a419e9e89fdfb3b92bc7e8140288695ec9e553ecd340027e1e34"
EXPECTED_PAYLOADS = sorted([
    "00-pre-edit-baseline.json",
    "01-focused-req-sqlite-013.log",
    "02-parents-plus-req-sqlite-013.log",
    "03-reactor-test-compile.log",
    "04-official-inventory.json",
    "05-v3-technical-validation.json",
    "06-v3-coverage-validation.json",
    "07-downgrade-mutation-probe.json",
    "08-production-hash-continuity.json",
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
HARNESS_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/"
    "SqliteGroupPermissionGrantMigrationHarness.java"
)
STEPS_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/"
    "SqliteGroupPermissionGrantMigrationSteps.java"
)
RUNNER_PATH = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqsqlite013/acceptance/"
    "ReqSqlite013AcceptanceTest.java"
)
EXTERNAL_PINS = {
    "docs/baseline-stable-group-permission-grant-migration-receipt.md": BASELINE_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants/manifest.json": TECHNICAL_V1_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-coverage/manifest.json": COVERAGE_V1_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v2/manifest.json": TECHNICAL_V2_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v2/manifest.json": COVERAGE_V2_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/manifest.json": TECHNICAL_V3_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-coverage-v3/manifest.json": COVERAGE_V3_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/refinement-red-receipt.json": RED_V3_RECEIPT_SHA256,
    "docs/reports/req-sqlite-013-stable-group-grants-schema-v3/refinement-red.log": RED_V3_LOG_SHA256,
}
PRIVATE_PATH = re.compile(rb"/(?:" + b"home|root|tmp|var/tmp" + rb")/")
JDBC_URL = re.compile((b"jd" + b"bc:") + rb"[^\s]+", re.I)
PHC_VALUE = re.compile(rb"\$(?:argon(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+", re.I
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?:password|passwd|client_secret|api[-_]?key|token|secret)"
    rb"\s*[=:]\s*[^\s,;]+", re.I
)
PRIVATE_KEY = re.compile(b"-----BE" + b"GIN[^\n]*PRIVATE KEY-----")


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def line_count(data: bytes) -> int:
    return data.count(b"\n")


def add(findings: list[dict[str, str]], path: str, rule: str,
        detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def require(condition: bool, path: str, rule: str,
            findings: list[dict[str, str]], detail: str = "") -> None:
    if not condition:
        add(findings, path, rule, detail)


def load_json(path: Path, label: str,
              findings: list[dict[str, str]]) -> dict[str, object]:
    try:
        value = json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(findings, label, "JSON", str(failure))
        return {}
    if not isinstance(value, dict):
        add(findings, label, "JSON_OBJECT")
        return {}
    return value


def git_bytes(revision: str, path: str) -> bytes:
    return subprocess.check_output(
        ["git", "show", f"{revision}:{path}"], cwd=PROJECT_ROOT
    )


def git_text(*args: str) -> str:
    return subprocess.check_output(
        ["git", *args], cwd=PROJECT_ROOT, text=True
    ).strip()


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
            if REQUIREMENT_TAG in tags:
                target_lines += 1
                if start < 0:
                    start = cursor
            elif start >= 0 and end == len(feature):
                end = cursor
        cursor = next_line
    return (feature[start:end] if start >= 0 else "", target_lines)


def feature_set_sha256() -> str:
    digest = hashlib.sha256()
    root = PROJECT_ROOT / "src/test/resources/features"
    for path in sorted(root.glob("*.feature")):
        digest.update(path.relative_to(PROJECT_ROOT).as_posix().encode())
        digest.update(b"\0")
        digest.update(path.read_bytes())
        digest.update(b"\xff")
    return digest.hexdigest()


def validate_manifest(findings: list[dict[str, str]]) -> int:
    manifest = load_json(MANIFEST_PATH, "manifest.json", findings)
    require(manifest.get("schemaVersion") == 1,
            "manifest.json", "SCHEMA_VERSION", findings)
    require(manifest.get("requirementId") == "REQ-SQLITE-013",
            "manifest.json", "REQUIREMENT", findings)
    require(manifest.get("result") == "PASS",
            "manifest.json", "RESULT", findings)
    require(manifest.get("datasetRecordingRequested") is False
            and manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            "manifest.json", "DATASET_BOUNDARY", findings)
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            "manifest.json", "EXCLUSIONS", findings)
    entries = manifest.get("entries")
    if not isinstance(entries, list):
        add(findings, "manifest.json", "ENTRIES")
        return 0
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    require(sorted(paths) == EXPECTED_PAYLOADS,
            "manifest.json", "ENTRY_PATHS", findings)
    for entry in entries:
        if not isinstance(entry, dict):
            add(findings, "manifest.json", "ENTRY_OBJECT")
            continue
        name = entry.get("path")
        if not isinstance(name, str):
            add(findings, "manifest.json", "ENTRY_NAME")
            continue
        pure = PurePosixPath(name)
        require(not pure.is_absolute() and ".." not in pure.parts,
                name, "SAFE_RELATIVE_PATH", findings)
        path = BASE / name
        require(path.is_file() and not path.is_symlink(),
                name, "REGULAR_FILE", findings)
        if path.is_file():
            data = path.read_bytes()
            require(entry.get("sha256") == sha256(data),
                    name, "SHA256", findings)
            require(entry.get("bytes") == len(data),
                    name, "BYTES", findings)
            require(entry.get("lines") == line_count(data),
                    name, "LINES", findings)
    return len(entries)


def validate_source_and_gate(findings: list[dict[str, str]]) -> None:
    feature_path = PROJECT_ROOT / FEATURE_PATH
    feature_bytes = feature_path.read_bytes()
    feature = feature_bytes.decode("utf-8")
    block, occurrences = extract_requirement_block(feature)
    promoted_header = f"  {PROMOTED_TAG_LINE}\n  {PROMOTED_TITLE}\n"
    require(sha256(feature_bytes) == FEATURE_SHA256,
            FEATURE_PATH, "FEATURE_SHA256", findings)
    require(git_text("rev-parse", f"{ADMISSION_COMMIT}:{FEATURE_PATH}")
            == FEATURE_BLOB,
            FEATURE_PATH, "FEATURE_BLOB", findings)
    require(occurrences == 1,
            FEATURE_PATH, "UNIQUE_REQUIREMENT_TAG_LINE", findings)
    require(block.startswith(promoted_header)
            and sha256(block.encode()) == PROMOTED_BLOCK_SHA256
            and len(block.encode()) == 23627
            and block.count("\n") == 132,
            FEATURE_PATH, "PROMOTED_SCOPED_BLOCK", findings)
    require(PROMOTED_GATE_FOUR in block and OBSOLETE_GATE_FOUR not in block,
            FEATURE_PATH, "PROMOTED_GATE_FOUR", findings)

    pre_bytes = git_bytes(PRE_PROMOTION_COMMIT, FEATURE_PATH)
    pre_block, pre_occurrences = extract_requirement_block(pre_bytes.decode("utf-8"))
    require(sha256(pre_bytes) == PRE_FEATURE_SHA256
            and git_text("rev-parse", f"{PRE_PROMOTION_COMMIT}:{FEATURE_PATH}")
            == PRE_FEATURE_BLOB
            and pre_occurrences == 1
            and sha256(pre_block.encode()) == PRE_PROMOTION_BLOCK_SHA256,
            FEATURE_PATH, "PRE_PROMOTION_SOURCE", findings)
    changed = git_text(
        "diff", "--name-only", PRE_PROMOTION_COMMIT, ADMISSION_COMMIT
    ).splitlines()
    require(changed == [FEATURE_PATH],
            FEATURE_PATH, "PROMOTION_CHANGE_SCOPE", findings)
    require(git_text("rev-parse", f"{ADMISSION_COMMIT}^{{tree}}")
            == ADMISSION_TREE
            and git_text("rev-parse", f"{PRE_PROMOTION_COMMIT}^{{tree}}")
            == PRE_PROMOTION_TREE,
            FEATURE_PATH, "PROMOTION_COMMIT_TREES", findings)

    harness_path = PROJECT_ROOT / HARNESS_PATH
    steps_path = PROJECT_ROOT / STEPS_PATH
    runner_path = PROJECT_ROOT / RUNNER_PATH
    harness_bytes = harness_path.read_bytes()
    harness = harness_bytes.decode("utf-8")
    pre_harness = git_bytes(ADMISSION_COMMIT, HARNESS_PATH)
    require(sha256(pre_harness) == PRE_HARNESS_SHA256,
            HARNESS_PATH, "PRE_EDIT_SHA256", findings)
    require(sha256(harness_bytes) == POST_HARNESS_SHA256,
            HARNESS_PATH, "POST_EDIT_SHA256", findings)
    require(sha256(steps_path.read_bytes()) == STEPS_SHA256
            and sha256(runner_path.read_bytes()) == RUNNER_SHA256,
            STEPS_PATH, "UNCHANGED_GLUE_AND_RUNNER", findings)
    required_literals = [
        PROMOTED_BLOCK_SHA256,
        BASELINE_SHA256,
        TECHNICAL_V3_SHA256,
        COVERAGE_V3_SHA256,
        RED_V3_RECEIPT_SHA256,
        RED_V3_LOG_SHA256,
        "extractRequirementScenarioBlock",
        "promotedRequirementBlockAccepted",
        "replaceExactlyOnce",
        "@not-implemented",
        "PROMOTED_GATE_FOUR",
        "OBSOLETE_GATE_FOUR",
        "inventory and ARC42/C4 were synchronized and independent ",
        "inventory and ARC42/C4 are synchronized, an independent ",
    ]
    require(all(literal in harness for literal in required_literals),
            HARNESS_PATH, "PROMOTION_GATE_BINDINGS", findings)
    require(FEATURE_SHA256 not in harness
            and TARGET_REFERENCE not in harness
            and "FEATURE_SHA256" not in harness,
            HARNESS_PATH, "NO_WHOLE_FEATURE_OR_TARGET_DEPENDENCY", findings)
    require(PROMOTED_BLOCK_SHA256 not in pre_harness.decode("utf-8")
            and "requirePinnedFile" not in pre_harness.decode("utf-8"),
            HARNESS_PATH, "PRE_EDIT_GAP", findings)


def validate_external_pins(findings: list[dict[str, str]]) -> None:
    for relative, expected in EXTERNAL_PINS.items():
        path = PROJECT_ROOT / relative
        require(path.is_file() and not path.is_symlink()
                and sha256(path.read_bytes()) == expected,
                relative, "EXTERNAL_PIN", findings)
    trees = {
        ORIGINAL_COMMIT: ORIGINAL_TREE,
        CORRECTED_V3_COMMIT: CORRECTED_V3_TREE,
        COVERAGE_REPORT_COMMIT: COVERAGE_REPORT_TREE,
    }
    for commit, tree in trees.items():
        require(git_text("rev-parse", f"{commit}^{{tree}}") == tree,
                commit, "PINNED_TREE", findings)


def validate_pre_edit_receipt(findings: list[dict[str, str]]) -> None:
    value = load_json(BASE / "00-pre-edit-baseline.json",
                      "00-pre-edit-baseline.json", findings)
    admission = value.get("admission", {})
    source = value.get("preEditSource", {})
    verification = value.get("verification", [])
    require(value.get("result") == "PASS_WITH_ACCEPTANCE_GATE_GAP",
            "00-pre-edit-baseline.json", "RESULT", findings)
    require(isinstance(admission, dict)
            and admission.get("commit") == ADMISSION_COMMIT
            and admission.get("tree") == ADMISSION_TREE
            and admission.get("clean") is True
            and admission.get("targetDirectoryAbsent") is True,
            "00-pre-edit-baseline.json", "ADMISSION", findings)
    require(isinstance(source, dict)
            and source.get("sha256") == PRE_HARNESS_SHA256
            and source.get("gapClassification")
            == "ACCEPTANCE_PROMOTION_GATE_UNBOUND"
            and source.get("productionRedRequiredForThisAcceptanceOnlyCorrection")
            is False,
            "00-pre-edit-baseline.json", "PRE_EDIT_GAP", findings)
    require(isinstance(verification, list) and len(verification) == 2
            and [item.get("result") for item in verification]
            == ["PASS", "PASS"]
            and verification[0].get("reactorProjects") == 26
            and verification[1].get("scenarios") == 1
            and verification[1].get("steps") == 61,
            "00-pre-edit-baseline.json", "BASELINE_VERIFICATION", findings)


def validate_semantic_logs(findings: list[dict[str, str]]) -> None:
    focused = (BASE / "01-focused-req-sqlite-013.log").read_text()
    parents = (BASE / "02-parents-plus-req-sqlite-013.log").read_text()
    compile_log = (BASE / "03-reactor-test-compile.log").read_text()
    require(focused.count("1 scenarios (1 passed)") == 1
            and focused.count("61 steps (61 passed)") == 1
            and "@implemented-and-validated" in focused
            and PROMOTED_TITLE.removeprefix("Scenario: ") in focused,
            "01-focused-req-sqlite-013.log", "FOCUSED_TOTALS", findings)
    scenario_summaries = re.findall(
        r"(?m)^(\d+) scenarios \((\d+) passed\)$", parents
    )
    step_summaries = re.findall(
        r"(?m)^(\d+) steps \((\d+) passed\)$", parents
    )
    require(len(scenario_summaries) == 9
            and sum(int(total) for total, _ in scenario_summaries) == 9
            and all(total == passed for total, passed in scenario_summaries)
            and len(step_summaries) == 9
            and sum(int(total) for total, _ in step_summaries) == 187
            and all(total == passed for total, passed in step_summaries),
            "02-parents-plus-req-sqlite-013.log", "PARENT_TOTALS", findings)
    require("[ERROR]" not in compile_log
            and "BUILD FAILURE" not in compile_log
            and "verify:icon-build" in compile_log,
            "03-reactor-test-compile.log", "TEST_COMPILE_RESULT", findings)


def validate_inventory(findings: list[dict[str, str]]) -> None:
    value = load_json(BASE / "04-official-inventory.json",
                      "04-official-inventory.json", findings)
    parser = value.get("parser", {})
    messages = value.get("messages", {})
    current = value.get("promotionAdmission", {})
    previous = value.get("prePromotionBoundary", {})
    transition = value.get("statusTransition", {})
    require(value.get("result") == "PASS"
            and value.get("featureSetSha256") == FEATURE_SET_SHA256
            and feature_set_sha256() == FEATURE_SET_SHA256,
            "04-official-inventory.json", "FEATURE_SET", findings)
    require(isinstance(parser, dict)
            and parser.get("artifact") == "io.cucumber:gherkin:36.1.0"
            and parser.get("sha256")
            == "6dc395ac9d8b1a0b1b86c26a8664626b3a50fd7464729029f6324b87f382b2b2",
            "04-official-inventory.json", "PARSER", findings)
    require(isinstance(messages, dict)
            and messages.get("artifact") == "io.cucumber:messages:30.1.0"
            and messages.get("sha256")
            == "287910c8ee20e4ffe832d4d321479ac56bc9ef4e945b34d5f8f07ea52d01b733",
            "04-official-inventory.json", "MESSAGES", findings)
    expected_totals = {
        "features": 21,
        "uniqueRequirements": 146,
        "sourceSteps": 1887,
        "concreteCases": 220,
        "functionalTaggedRequirements": 133,
        "nonFunctionalTaggedRequirements": 124,
        "parseErrors": 0,
        "inventoryViolations": 0,
    }
    expected_current_status = {
        "implemented-and-validated": 116,
        "implemented-not-e2e-validated": 5,
        "partial": 8,
        "config-only": 0,
        "placeholder": 1,
        "absent": 0,
        "not-implemented": 16,
        "needs-review": 0,
    }
    expected_previous_status = dict(expected_current_status)
    expected_previous_status["implemented-and-validated"] = 115
    expected_previous_status["not-implemented"] = 17
    require(isinstance(current, dict)
            and all(current.get(key) == expected
                    for key, expected in expected_totals.items())
            and current.get("statuses") == expected_current_status,
            "04-official-inventory.json", "CURRENT_TOTALS", findings)
    require(isinstance(previous, dict)
            and all(previous.get(key) == expected
                    for key, expected in expected_totals.items())
            and previous.get("statuses") == expected_previous_status,
            "04-official-inventory.json", "PREVIOUS_TOTALS", findings)
    require(isinstance(transition, dict)
            and transition.get("implemented-and-validated") == 1
            and transition.get("not-implemented") == -1
            and transition.get("allOtherStatuses") == 0,
            "04-official-inventory.json", "STATUS_TRANSITION", findings)


def validate_historical_outputs(findings: list[dict[str, str]]) -> None:
    technical = load_json(BASE / "05-v3-technical-validation.json",
                          "05-v3-technical-validation.json", findings)
    coverage = load_json(BASE / "06-v3-coverage-validation.json",
                         "06-v3-coverage-validation.json", findings)
    require(technical.get("result") == "PASS"
            and technical.get("manifestSha256") == TECHNICAL_V3_SHA256
            and technical.get("validatedPayloadCount") == 11
            and technical.get("findings") == [],
            "05-v3-technical-validation.json", "RESULT", findings)
    require(coverage.get("result") == "PASS"
            and coverage.get("manifestSha256") == COVERAGE_V3_SHA256
            and coverage.get("sourceContinuityCount") == 14
            and coverage.get("violations") == [],
            "06-v3-coverage-validation.json", "RESULT", findings)


def validate_mutation_probe(findings: list[dict[str, str]]) -> None:
    value = load_json(BASE / "07-downgrade-mutation-probe.json",
                      "07-downgrade-mutation-probe.json", findings)
    downgrade = value.get("downgradeMutation", {})
    obsolete = value.get("obsoleteGateFourMutation", {})
    require(value.get("result") == "PASS"
            and value.get("canonicalFeatureSha256") == FEATURE_SHA256
            and value.get("canonicalScopedBlockSha256")
            == PROMOTED_BLOCK_SHA256
            and value.get("canonicalGateAccepted") is True
            and value.get("trackedFilesWritten") is False,
            "07-downgrade-mutation-probe.json", "CANONICAL", findings)
    require(isinstance(downgrade, dict)
            and downgrade.get("status") == "not-implemented"
            and downgrade.get("gateAccepted") is False
            and downgrade.get("gateRejected") is True,
            "07-downgrade-mutation-probe.json", "DOWNGRADE", findings)
    require(isinstance(obsolete, dict)
            and obsolete.get("wording") == OBSOLETE_GATE_FOUR
            and obsolete.get("gateAccepted") is False
            and obsolete.get("gateRejected") is True,
            "07-downgrade-mutation-probe.json", "OBSOLETE_GATE", findings)


def validate_production_continuity(findings: list[dict[str, str]]) -> int:
    value = load_json(BASE / "08-production-hash-continuity.json",
                      "08-production-hash-continuity.json", findings)
    entries = value.get("entries", [])
    require(value.get("result") == "PASS"
            and value.get("productionPathCount") == 14
            and value.get("allPathsUnchangedFromCorrectedV3") is True
            and value.get("pathsUnchangedFromOriginal") == 13,
            "08-production-hash-continuity.json", "SUMMARY", findings)
    if not isinstance(entries, list):
        add(findings, "08-production-hash-continuity.json", "ENTRIES")
        return 0
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
            add(findings, "08-production-hash-continuity.json", "ENTRY")
            continue
        path = entry["path"]
        for label, revision in [
            ("originalImplementation", ORIGINAL_COMMIT),
            ("correctedV3", CORRECTED_V3_COMMIT),
            ("promotionAdmission", ADMISSION_COMMIT),
        ]:
            recorded = entry.get(label, {})
            data = git_bytes(revision, path)
            blob = git_text("rev-parse", f"{revision}:{path}")
            require(isinstance(recorded, dict)
                    and recorded.get("sha256") == sha256(data)
                    and recorded.get("gitBlob") == blob
                    and recorded.get("bytes") == len(data),
                    path, f"{label.upper()}_CONTINUITY", findings)
        current = (PROJECT_ROOT / path).read_bytes()
        require(current == git_bytes(ADMISSION_COMMIT, path),
                path, "NO_TASK_PRODUCTION_CHANGE", findings)
    return len(entries)


def validate_receipt(findings: list[dict[str, str]]) -> None:
    value = load_json(BASE / "promotion-receipt.json",
                      "promotion-receipt.json", findings)
    admission = value.get("admissionSource", {})
    review = value.get("reviewBoundary", {})
    source = value.get("currentRequirementSource", {})
    gate = value.get("acceptanceGateChange", {})
    inventory = value.get("officialInventory", {})
    verification = value.get("verification", [])
    continuity = value.get("productionHashContinuity", {})
    completion = value.get("documentationAndCompletionBoundary", {})
    target = value.get("targetPreconditionBoundary", {})
    provenance = value.get("implementationProvenance", {})
    require(value.get("result") == "PASS"
            and value.get("requirementId") == "REQ-SQLITE-013",
            "promotion-receipt.json", "RESULT", findings)
    require(isinstance(admission, dict)
            and admission.get("commit") == ADMISSION_COMMIT
            and admission.get("tree") == ADMISSION_TREE
            and admission.get("cleanAtAdmission") is True
            and admission.get("cleanGoalRun") is False,
            "promotion-receipt.json", "ADMISSION", findings)
    pre_review = review.get("independentPrePromotionVerdict", {}) \
        if isinstance(review, dict) else {}
    final_review = review.get("finalSameRevisionReview", {}) \
        if isinstance(review, dict) else {}
    require(isinstance(pre_review, dict)
            and pre_review.get("result") == "PASS"
            and pre_review.get("source") == "DELEGATED_INPUT"
            and pre_review.get("selfIssuedByThisAgent") is False
            and pre_review.get("reviewArtifactSuppliedToThisAgent") is False
            and pre_review.get("reviewedCommit") == PRE_PROMOTION_COMMIT
            and pre_review.get("reviewedTree") == PRE_PROMOTION_TREE,
            "promotion-receipt.json", "PRE_PROMOTION_REVIEW", findings)
    require(isinstance(final_review, dict)
            and final_review.get("status") == "PENDING"
            and final_review.get("completionStatus") == "WITHHELD",
            "promotion-receipt.json", "FINAL_REVIEW", findings)
    require(isinstance(source, dict)
            and source.get("featureSha256") == FEATURE_SHA256
            and source.get("scopedBlockSha256") == PROMOTED_BLOCK_SHA256
            and source.get("wholeFeaturePinnedByAcceptanceHarness") is False
            and source.get("promotionReportUsedAsAcceptanceDependency") is False,
            "promotion-receipt.json", "CURRENT_SOURCE", findings)
    require(isinstance(gate, dict)
            and gate.get("changedExistingPaths") == [HARNESS_PATH]
            and gate.get("historicalNotImplementedBlockAcceptedAfterChange")
            is False
            and gate.get("obsoletePhraseBindingPresent") is False
            and gate.get("wholeFeaturePinned") is False
            and gate.get("targetDirectoryDependency") is False,
            "promotion-receipt.json", "GATE_CHANGE", findings)
    require(isinstance(inventory, dict)
            and inventory.get("features") == 21
            and inventory.get("uniqueRequirements") == 146
            and inventory.get("sourceSteps") == 1887
            and inventory.get("concreteCases") == 220
            and inventory.get("statusTransitionOnly") is True,
            "promotion-receipt.json", "INVENTORY", findings)
    expected_verification = [
        [1, "focused-req-sqlite-013", "PASS"],
        [2, "parents-plus-req-sqlite-013", "PASS"],
        [3, "reactor-test-compile", "PASS"],
        [4, "official-gherkin-inventory", "PASS"],
        [5, "v3-technical-evidence-validator", "PASS"],
        [6, "v3-coverage-evidence-validator", "PASS"],
        [7, "in-memory-promotion-gate-mutations", "PASS"],
        [8, "production-hash-continuity", "PASS"],
    ]
    actual_verification = [
        [item.get("sequence"), item.get("id"), item.get("result")]
        for item in verification if isinstance(item, dict)
    ] if isinstance(verification, list) else []
    require(actual_verification == expected_verification,
            "promotion-receipt.json", "VERIFICATION_SEQUENCE", findings)
    require(isinstance(continuity, dict)
            and continuity.get("productionPathCount") == 14
            and continuity.get("pathsUnchangedFromCorrectedV3") == 14
            and continuity.get("pathsUnchangedFromOriginalImplementation") == 13
            and continuity.get("unchangedAtPromotionAdmission") is True,
            "promotion-receipt.json", "PRODUCTION_CONTINUITY", findings)
    require(isinstance(completion, dict)
            and completion.get("productionModifiedByThisTask") is False
            and completion.get("gherkinModifiedByThisTask") is False
            and completion.get("finalIndependentReview") == "PENDING"
            and completion.get("completionClaimed") is False
            and completion.get("releaseClaimed") is False,
            "promotion-receipt.json", "NO_COMPLETION_CLAIM", findings)
    require(isinstance(target, dict)
            and target.get("targetDirectory")
            == "docs/reports/" + TARGET_REFERENCE
            and target.get("targetUsedAsAcceptanceInput") is False
            and target.get("circularEvidenceDependency") is False,
            "promotion-receipt.json", "TARGET_PRECONDITION", findings)
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("baseCommit") == ADMISSION_COMMIT
            and provenance.get("baseTree") == ADMISSION_TREE,
            "promotion-receipt.json", "PROVENANCE", findings)
    require(value.get("datasetRecordingRequested") is False
            and value.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            "promotion-receipt.json", "DATASET_BOUNDARY", findings)


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    value = load_json(BASE / "sanitization-report.json",
                      "sanitization-report.json", findings)
    require(value.get("result") == "PASS"
            and value.get("datasetRecordingRequested") is False
            and value.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN",
            "sanitization-report.json", "RESULT", findings)
    excluded = set(EXPECTED_EXCLUSIONS + ["manifest.json"])
    for path in sorted(BASE.iterdir()):
        if not path.is_file() or path.name in excluded:
            continue
        data = path.read_bytes()
        try:
            data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, path.name, "UTF8")
            continue
        rules = {
            "PRIVATE_PATH": PRIVATE_PATH.search(data),
            "JDBC_URL": JDBC_URL.search(data),
            "PHC_VALUE": PHC_VALUE.search(data),
            "AUTHORIZATION_VALUE": AUTHORIZATION_VALUE.search(data),
            "CREDENTIAL_ASSIGNMENT": CREDENTIAL_ASSIGNMENT.search(data),
            "PRIVATE_KEY": PRIVATE_KEY.search(data),
            "ANSI": b"\x1b" in data,
            "CARRIAGE_RETURN": b"\r" in data,
        }
        for rule, matched in rules.items():
            if matched:
                add(findings, path.name, rule)
        require(not path.is_symlink(), path.name, "NO_SYMLINK", findings)


def validate_readme_and_scope(findings: list[dict[str, str]]) -> None:
    readme = (BASE / "README.md").read_text()
    required = [
        "promotion acceptance PASS",
        "final review against the final committed promotion-evidence revision",
        "PENDING",
        "does **not** pin the whole feature",
        PROMOTED_BLOCK_SHA256,
        TECHNICAL_V3_SHA256,
        COVERAGE_V3_SHA256,
        "1 scenario / 61 steps",
        "9 scenarios / 187 steps",
        "21 features / 146 requirements / 1,887 source steps / 220 cases",
        "datasetRecordingRequested: false",
        "datasetWriterStatus: NOT_APPLICABLE_STORY_DRIVEN",
    ]
    require(all(text in readme for text in required),
            "README.md", "REQUIRED_BOUNDARY_TEXT", findings)
    forbidden = [
        "final requirements-quality PASS",
        "release approved",
        "deployment validated",
        "requirement completion PASS",
    ]
    require(all(text not in readme for text in forbidden),
            "README.md", "FALSE_COMPLETION_TEXT", findings)
    status = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z"], cwd=PROJECT_ROOT
    ).decode("utf-8", errors="replace")
    for item in status.split("\0"):
        if not item:
            continue
        path = item[3:] if len(item) > 3 else ""
        require(path == HARNESS_PATH
                or path.startswith("docs/reports/" + TARGET_REFERENCE + "/"),
                path or ".", "TASK_WRITE_SCOPE", findings)


def main() -> int:
    findings: list[dict[str, str]] = []
    entry_count = validate_manifest(findings)
    validate_source_and_gate(findings)
    validate_external_pins(findings)
    validate_pre_edit_receipt(findings)
    validate_semantic_logs(findings)
    validate_inventory(findings)
    validate_historical_outputs(findings)
    validate_mutation_probe(findings)
    continuity_count = validate_production_continuity(findings)
    validate_receipt(findings)
    validate_sanitization(findings)
    validate_readme_and_scope(findings)
    output = {
        "schemaVersion": 1,
        "requirementId": "REQ-SQLITE-013",
        "result": "PASS" if not findings else "FAIL",
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "validatedPayloadCount": entry_count,
        "externalAuthorityCount": len(EXTERNAL_PINS),
        "productionContinuityCount": continuity_count,
        "sanitizationScan": {
            "result": "PASS" if not any(
                finding["rule"] in {
                    "PRIVATE_PATH", "JDBC_URL", "PHC_VALUE",
                    "AUTHORIZATION_VALUE", "CREDENTIAL_ASSIGNMENT",
                    "PRIVATE_KEY", "ANSI", "CARRIAGE_RETURN", "UTF8",
                } for finding in findings
            ) else "FAIL",
            "findingCount": sum(
                finding["rule"] in {
                    "PRIVATE_PATH", "JDBC_URL", "PHC_VALUE",
                    "AUTHORIZATION_VALUE", "CREDENTIAL_ASSIGNMENT",
                    "PRIVATE_KEY", "ANSI", "CARRIAGE_RETURN", "UTF8",
                } for finding in findings
            ),
        },
        "findings": findings,
    }
    print(json.dumps(output, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
