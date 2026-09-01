#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-012 observer-order correction bundle."""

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
HISTORICAL_VALIDATION_NAME = "manifest-validation.failed-v1.json"
HISTORICAL_VALIDATION_PATH = REPORT / HISTORICAL_VALIDATION_NAME
BASE_COMMIT = "ff1183e77f15e43fc20cdc8f316b190df1edc63c"
BASE_TREE = "615c5d4180479d5d9bdaedfbcdca24274fed28e3"
CLASSIFICATION = "TEST_HARNESS_OBSERVER_PUBLICATION_RACE_NOT_PRODUCTION_RED"
HISTORICAL_VALIDATION_SHA256 = "332152b41043a6f5951931f0636976886e0439aa29400637bad7145f0b925cc4"
HISTORICAL_MANIFEST_SHA256 = "4d68acee21173205e4367e66d342b7e97052ff8c32f550caf0001943caab93e4"
HISTORICAL_FINDING = "validate-manifest.py contains JDBC URL"
VALIDATOR_LINEAGE = {
    "classification": "EVIDENCE_VALIDATOR_SELF_SCAN_FALSE_POSITIVE",
    "historicalFailedReceipt": HISTORICAL_VALIDATION_NAME,
    "historicalFailedReceiptSha256": HISTORICAL_VALIDATION_SHA256,
    "historicalFailedManifestSha256": HISTORICAL_MANIFEST_SHA256,
    "historicalFailedResult": "FAIL",
    "historicalFailedFindingCount": 1,
    "historicalFailedFinding": HISTORICAL_FINDING,
    "correctedValidationReceipt": "manifest-validation.json",
    "correctedValidationExecutionCount": 1,
    "correctedValidationRetryCount": 0,
    "policyCorrection": (
        "Construct the forbidden JDBC URL bytes from separated source literals while retaining "
        "the validator and every manifest payload in scan scope."
    ),
}
FORBIDDEN_JDBC_URL = b"".join((b"jdbc", b":sqlite", b":"))
HARNESS = (
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo012/acceptance/"
    "CurrentGrantRevocationReconciliationHarness.java"
)
REPORT_PREFIX = "docs/reports/req-repo-012-candidate-observer-publication-order-correction/"
BASELINE = "docs/baseline-repository-reconciliation-current-grant-revocation-receipt.md"
FEATURE = "src/test/resources/features/repository-creation-and-browsing.feature"
BASELINE_SHA256 = "89fa44b1cad86b4cbbb203d5d7c211804828a650e70df955f3b827f0a885f72a"
FEATURE_SHA256 = "caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76"
PRE_SHA256 = "746c6b6e146b0e707704b241859aec59214009dd6b40c11d75a03c9a986bc12c"
PRE_BLOB = "1a8b74dc1522327abb17fd1b3f5fbd37aceac9af"
POST_SHA256 = "3897843ccdf8423eca9a405c64f297209dc8c2bd6289be5627cbc8ad3652412a"
POST_BLOB = "75c08357d507aeb15688eefacc10b4c429115ee8"
PRE_FAILURE_HASHES = {
    "rawSha256": "13114c4953396b0c84e76f3d5e187ae1c0e42ab5f5a64d2665d96467d334c3d4",
    "sanitizedSha256": "5b8ca86f8089560a46cc5ccc6151b6a30cc8fe5c6ad2fe65db57292c1cb5cc9c",
    "childFailureManifestSha256": "2564bbe74bebbf54c8b7012ee928b6695ce8f77bf0fcf021c02628207c4e5597",
}
EXPECTED_GREEN_LOGS = {
    "00-test-compile.sanitized.log": "b122f79bc859f692286419f0e0ca167483f5ba9384f388b674dce138c7ffdd23",
    "01-focused-req-repo-012.sanitized.log": "91d97aebb7d2706e6b8eacf591f07864c936a386f811cccbbae19d9f838df0d7",
    "02-canonical-nine.sanitized.log": "c0a3ba1b8131af33f975dcaf37d1daf6114dd5b104d40d9192715e3273835fda",
}
EXPECTED_RUNNER_STEPS = {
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
REFERENCE_HARNESSES = {
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/SecondAuthorizationRevocationReconciliationHarness.java":
        "8ee85974a1af180835e9b3ef5003358e9040d5b91f65bb33f6300de344497fcd",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo014/acceptance/ReservationOwnerMismatchReconciliationHarness.java":
        "34f87accf4093f07343ed25db3f20c6eea423c29f5a44c9831e93ab8dd7ece62",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo015/acceptance/CreatorPushPrincipalMismatchReconciliationHarness.java":
        "e5ed449ecd5455295e4b8a7b5f485016c907fc34c9279c5749fb032a1ff965ca",
}

findings: list[str] = []
checks: dict[str, str] = {}


def check(condition: bool, message: str) -> None:
    if not condition:
        findings.append(message)


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_path(path: Path) -> str:
    return sha256_bytes(path.read_bytes())


def load_json(name: str) -> dict[str, Any]:
    path = REPORT / name
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as failure:
        findings.append(f"Cannot load {name}: {failure}")
        return {}
    check(isinstance(value, dict), f"{name} must contain one JSON object")
    return value if isinstance(value, dict) else {}


def git(*arguments: str, input_bytes: bytes | None = None) -> bytes:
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


manifest = load_json("manifest.json")
receipt = load_json("acceptance-receipt.json")
pre_failure = load_json("pre-failure-hash-receipt.json")
source_proof = load_json("source-order-proof.json")
sanitization = load_json("sanitization-report.json")
exclusions = load_json("exclusions.json")
historical_validation = load_json(HISTORICAL_VALIDATION_NAME)

# Manifest payload integrity and closed file inventory.
entries = manifest.get("entries", [])
check(isinstance(entries, list), "manifest entries must be an array")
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
excluded = manifest.get("excludedSelfReferentialFiles")
check(
    excluded == ["manifest.json", "manifest-validation.json"],
    "Only manifest.json and manifest-validation.json may be self-referential exclusions",
)
actual_payload = {
    path.name
    for path in REPORT.iterdir()
    if path.is_file() and path.name not in {"manifest.json", "manifest-validation.json"}
}
check(declared == actual_payload, "Manifest entries do not equal the closed payload inventory")
checks["payloadIntegrity"] = "PASS" if not findings else "FAIL"

# Stable metadata and cross-file hashes.
check(manifest.get("schemaVersion") == 1, "Unexpected manifest schemaVersion")
check(manifest.get("requirementId") == "REQ-REPO-012", "Unexpected requirementId")
check(manifest.get("slice") == "candidate-observer-publication-order-correction", "Unexpected slice")
check(manifest.get("classification") == CLASSIFICATION, "Unexpected classification")
check(manifest.get("result") == "PASS", "Manifest result must be PASS")
check(manifest.get("baseCommit") == BASE_COMMIT, "Manifest base commit changed")
check(manifest.get("baseTree") == BASE_TREE, "Manifest base tree changed")
check(manifest.get("baselineSha256") == BASELINE_SHA256, "Manifest baseline hash changed")
check(manifest.get("postEditHarnessSha256") == POST_SHA256, "Manifest harness hash changed")
check(manifest.get("preFailureHashReferences") == PRE_FAILURE_HASHES, "Manifest pre-failure hashes changed")
check(manifest.get("validatorLineage") == VALIDATOR_LINEAGE, "Manifest validator lineage changed")
receipt_bindings = manifest.get("receiptBindings", {})
check(
    receipt_bindings.get("historicalFailedValidationSha256") == HISTORICAL_VALIDATION_SHA256,
    "Manifest historical failed validation binding changed",
)
check(
    receipt_bindings.get("acceptanceReceiptSha256")
    == sha256_path(REPORT / "acceptance-receipt.json"),
    "Manifest acceptance receipt binding changed",
)
check(manifest.get("datasetRecordingRequested") is False, "Dataset recording must remain false")
check(
    manifest.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
    "Dataset writer status changed",
)
for name, expected in EXPECTED_GREEN_LOGS.items():
    check(manifest.get("greenLogSha256", {}).get(name) == expected, f"Manifest green-log hash changed: {name}")
checks["metadataBindings"] = "PASS" if not findings else "FAIL"

# Immutable validator-only failure lineage.
check(HISTORICAL_VALIDATION_PATH.is_file(), "Historical failed validation receipt is absent")
if HISTORICAL_VALIDATION_PATH.is_file():
    check(
        sha256_path(HISTORICAL_VALIDATION_PATH) == HISTORICAL_VALIDATION_SHA256,
        "Historical failed validation receipt hash changed",
    )
check(historical_validation.get("schemaVersion") == 1, "Historical validation schema changed")
check(historical_validation.get("requirementId") == "REQ-REPO-012", "Historical validation requirement changed")
check(
    historical_validation.get("slice") == "candidate-observer-publication-order-correction",
    "Historical validation slice changed",
)
check(historical_validation.get("classification") == CLASSIFICATION, "Historical validation classification changed")
check(historical_validation.get("result") == "FAIL", "Historical validation result is not FAIL")
check(
    historical_validation.get("manifestSha256") == HISTORICAL_MANIFEST_SHA256,
    "Historical validation manifest lineage changed",
)
check(historical_validation.get("payloadEntries") == 10, "Historical validation payload count changed")
check(
    historical_validation.get("checks")
    == {
        "payloadIntegrity": "PASS",
        "metadataBindings": "PASS",
        "sourceOrderAndExactDiff": "PASS",
        "preFailureHashOnlyBoundary": "PASS",
        "greenEvidence": "PASS",
        "sanitizationScopeAndDatasetBoundary": "FAIL",
    },
    "Historical validation check results changed",
)
check(historical_validation.get("findingCount") == 1, "Historical validation finding count changed")
check(
    historical_validation.get("findings") == [HISTORICAL_FINDING],
    "Historical validation finding changed",
)
check(
    historical_validation.get("datasetRecordingRequested") is False
    and historical_validation.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
    "Historical validation dataset boundary changed",
)
check(receipt.get("validationLineage") == VALIDATOR_LINEAGE, "Acceptance receipt validator lineage changed")
checks["historicalValidatorFailureLineage"] = "PASS" if not findings else "FAIL"

# Admission baseline, exact source order, base blob, and canonical patch.
check(sha256_path(ROOT / BASELINE) == BASELINE_SHA256, "Pinned baseline bytes changed")
check(sha256_path(ROOT / FEATURE) == FEATURE_SHA256, "Feature bytes changed")
feature_text = (ROOT / FEATURE).read_text(encoding="utf-8")
check(
    "@REQ-REPO-012 @functional-requirement @non-functional-requirement @implemented-and-validated"
    in feature_text,
    "REQ-REPO-012 status/tag line changed",
)
base_source = git("show", f"{BASE_COMMIT}:{HARNESS}")
current_source_path = ROOT / HARNESS
current_source = current_source_path.read_bytes()
check(sha256_bytes(base_source) == PRE_SHA256, "Base harness SHA-256 changed")
base_blob = git("hash-object", "--stdin", input_bytes=base_source).decode().strip()
check(base_blob == PRE_BLOB, "Base harness Git blob changed")
check(sha256_bytes(current_source) == POST_SHA256, "Current harness SHA-256 changed")
current_blob = git("hash-object", "--stdin", input_bytes=current_source).decode().strip()
check(current_blob == POST_BLOB, "Current harness Git blob changed")
old_core = """                            cycle.candidates.incrementAndGet();
                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);"""
new_core = """                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);
                            cycle.candidates.incrementAndGet();"""
base_text = base_source.decode("utf-8")
current_text = current_source.decode("utf-8")
check(base_text.count(old_core) == 1, "Base source does not contain exactly one pre-edit observer order")
check(current_text.count(new_core) == 1, "Current source does not contain exactly one corrected observer order")
check(old_core not in current_text, "Pre-edit observer order remains in current source")
check(current_text.count(".doOnNext(candidate -> {") == 1, "REQ-REPO-012 does not have exactly one candidate doOnNext")
check(
    "while (cycle.candidates.get() == 0 && System.nanoTime() < deadline)" in current_text
    and "cycle.candidates.get() == 1\n                        && cycle.candidateKeys.equals(List.of(IDEMPOTENCY_KEY))"
    in current_text,
    "The unchanged count-then-key consumer proof is absent",
)
expected_patch = git("diff", "--full-index", "--binary", BASE_COMMIT, "--", HARNESS)
actual_patch = (REPORT / "03-harness-candidate-publication-order.patch").read_bytes()
check(actual_patch == expected_patch, "Canonical patch does not equal the exact base-to-current harness diff")
check(sha256_bytes(actual_patch) == "5cbc34f3a10621646571e6d7ef3dcafde62a74c1f9f28bad7518b7b666939721", "Canonical patch hash changed")
for path, expected_hash in REFERENCE_HARNESSES.items():
    reference = (ROOT / path).read_bytes()
    check(sha256_bytes(reference) == expected_hash, f"Corrected reference harness hash changed: {path}")
    check(reference.decode("utf-8").count(new_core) == 1, f"Corrected reference order mismatch: {path}")
check(source_proof.get("classification") == CLASSIFICATION, "Source proof classification changed")
check(source_proof.get("result") == "ESTABLISHED", "Source proof must be ESTABLISHED")
check(source_proof.get("finalReadinessSignal") == "cycle.candidates.incrementAndGet();", "Final readiness signal changed")
checks["sourceOrderAndExactDiff"] = "PASS" if not findings else "FAIL"

# Supplied hash-only failure evidence must remain hash-only and claim-bounded.
check(pre_failure.get("classification") == CLASSIFICATION, "Pre-failure classification changed")
check(pre_failure.get("result") == "PRESERVED_HASH_ONLY", "Pre-failure receipt is not hash-only")
availability = pre_failure.get("evidenceAvailability", {})
for key in (
    "sourceBytesAvailableToThisRun",
    "rawBytesCopied",
    "sanitizedBytesCopied",
    "failureManifestBytesCopied",
    "reconstructionPerformed",
    "hashVerificationPerformedByThisRun",
):
    check(availability.get(key) is False, f"Pre-failure hash-only boundary changed: {key}")
check(pre_failure.get("suppliedHashReferences") == PRE_FAILURE_HASHES, "Supplied pre-failure hashes changed")
red = pre_failure.get("canonicalNineRunner", {})
check(
    [red.get("scenarios"), red.get("passedScenarios"), red.get("failedScenarios")]
    == [9, 8, 1],
    "Pre-failure scenario totals changed",
)
check(
    [red.get("executions"), red.get("passedExecutions"), red.get("skippedExecutions"), red.get("failedExecutions")]
    == [423, 389, 33, 1],
    "Pre-failure execution totals changed",
)
check(red.get("reqRepo015PassedExecutions") == 65, "Pre-failure REQ-REPO-015 total changed")
claim_boundary = pre_failure.get("claimBoundary", {})
check(claim_boundary.get("flakeExclusionClaimed") is False, "A flake-exclusion claim was added")
check(
    claim_boundary.get("causalIndependenceFromReqRepo015Claimed") is False
    and claim_boundary.get("broaderCausalIndependenceClaimed") is False,
    "A causal-independence claim was added",
)
checks["preFailureHashOnlyBoundary"] = "PASS" if not findings else "FAIL"

# Green logs: exact command order is bound by the receipt; semantic totals are read from logs.
test_compile = (REPORT / "00-test-compile.sanitized.log").read_text(encoding="utf-8")
focused = (REPORT / "01-focused-req-repo-012.sanitized.log").read_text(encoding="utf-8")
canonical = (REPORT / "02-canonical-nine.sanitized.log").read_text(encoding="utf-8")
check(test_compile.count("[INFO] BUILD SUCCESS") == 1, "test-compile does not contain one BUILD SUCCESS")
check(
    len(re.findall(r"^\[INFO\] Building .+ \[\d+/26\]$", test_compile, re.MULTILINE)) == 26,
    "test-compile does not contain the 26-project build order",
)
check(focused.count("1 scenarios (1 passed)") == 1, "Focused scenario total changed")
check(focused.count("50 steps (50 passed)") == 1, "Focused execution total changed")
check("ReqRepo012AcceptanceTest" in focused, "Focused runner is absent")
check("Tests run: 224, Failures: 0, Errors: 0, Skipped: 223" in focused, "Focused Surefire total changed")
check(focused.count("[INFO] BUILD SUCCESS") == 1, "Focused log does not contain one BUILD SUCCESS")
runner_steps: dict[str, int] = {}
active_runner: str | None = None
for line in canonical.splitlines():
    running = re.search(r"\[INFO\] Running (.+AcceptanceTest)$", line)
    if running:
        active_runner = running.group(1).rsplit(".", 1)[-1]
    step_total = re.fullmatch(r"(\d+) steps \((\d+) passed\)", line)
    if step_total and active_runner:
        check(step_total.group(1) == step_total.group(2), f"Runner did not pass every execution: {active_runner}")
        runner_steps[active_runner] = int(step_total.group(1))
        active_runner = None
check(runner_steps == EXPECTED_RUNNER_STEPS, "Canonical runner execution totals changed")
check(sum(runner_steps.values()) == 423, "Canonical execution total is not 423")
check(canonical.count("1 scenarios (1 passed)") == 9, "Canonical scenario total is not nine passed")
check("Tests run: 1278, Failures: 0, Errors: 0, Skipped: 1269" in canonical, "Canonical Surefire total changed")
check(canonical.count("[INFO] BUILD SUCCESS") == 1, "Canonical log does not contain one BUILD SUCCESS")
sequence = receipt.get("greenEvidence", [])
check([item.get("sequence") for item in sequence] == [1, 2, 3], "Green command sequence changed")
check([item.get("retryCount") for item in sequence] == [0, 0, 0], "A green retry was recorded")
check([item.get("result") for item in sequence] == ["PASS", "PASS", "PASS"], "A green result is not PASS")
checks["greenEvidence"] = "PASS" if not findings else "FAIL"

# Sanitization, scope, exclusion, and Story-BDD provenance boundaries.
check(sanitization.get("result") == "PASS", "Sanitization report is not PASS")
check(sanitization.get("rawCapturesRetainedInRepository") is False, "Raw captures were marked retained")
check(sanitization.get("rawCaptureLocationsPublished") is False, "Raw capture locations were published")
check(not list(REPORT.glob("*.raw.log")), "A raw log exists in the report bundle")
check(
    FORBIDDEN_JDBC_URL.hex() == "6a6462633a73716c6974653a",
    "Forbidden JDBC URL byte construction changed",
)
for path in sorted(REPORT.iterdir()):
    if not path.is_file() or path.name == "manifest-validation.json":
        continue
    data = path.read_bytes()
    private_home = ("/" + "home" + "/").encode()
    private_tmp = ("/" + "tmp" + "/").encode()
    for token, label in (
        (private_home, "private home path"),
        (private_tmp, "private temporary path"),
        (FORBIDDEN_JDBC_URL, "JDBC URL"),
        (bytes([27]), "escape control"),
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
change_exclusions = exclusions.get("changeExclusions", {})
check(change_exclusions and all(value is False for value in change_exclusions.values()), "A forbidden change exclusion is not false")
verification_exclusions = exclusions.get("verificationExclusions", {})
check(verification_exclusions.get("retryPerformed") is False, "Retry exclusion changed")
check(receipt.get("classification") == CLASSIFICATION, "Acceptance receipt classification changed")
check(receipt.get("datasetRecordingRequested") is False, "Acceptance receipt requests a dataset")
check(receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN", "Acceptance receipt dataset status changed")
provenance = receipt.get("implementationProvenance", {})
check(provenance.get("implementationPromptVersion") == "bdd-java-story-driven-v6", "Prompt provenance changed")
check(provenance.get("workflowName") == "bdd-java", "Workflow provenance changed")
check(provenance.get("toolRegistryStatus") == "TOOL_REGISTRY_UNAVAILABLE", "Tool-registry status changed")
check(provenance.get("captureMode") == "UNAVAILABLE", "Story-driven capture mode changed")
check(bool(provenance.get("implementationTraceId")), "implementationTraceId is null")
check(bool(provenance.get("rawEventStreamLocation")), "rawEventStreamLocation is null")
status_lines = git("status", "--porcelain").decode("utf-8", errors="replace").splitlines()
for line in status_lines:
    path = line[3:].split(" -> ")[-1]
    check(path == HARNESS or path.startswith(REPORT_PREFIX), f"Unexpected worktree path: {path}")
base_changed = git("diff", "--name-only", BASE_COMMIT, "--").decode("utf-8").splitlines()
check(HARNESS in base_changed, "Harness is absent from the base-to-current diff")
for path in base_changed:
    check(path == HARNESS or path.startswith(REPORT_PREFIX), f"Unexpected base-to-current path: {path}")
checks["sanitizationScopeAndDatasetBoundary"] = "PASS" if not findings else "FAIL"

validation = {
    "schemaVersion": 1,
    "requirementId": "REQ-REPO-012",
    "slice": "candidate-observer-publication-order-correction",
    "classification": CLASSIFICATION,
    "result": "PASS" if not findings else "FAIL",
    "manifestSha256": sha256_path(MANIFEST_PATH) if MANIFEST_PATH.is_file() else "UNAVAILABLE",
    "payloadEntries": len(entries) if isinstance(entries, list) else 0,
    "baseCommit": BASE_COMMIT,
    "baseTree": BASE_TREE,
    "postEditHarnessSha256": POST_SHA256,
    "baselineSha256": BASELINE_SHA256,
    "preFailureHashReferences": PRE_FAILURE_HASHES,
    "validatorLineage": VALIDATOR_LINEAGE,
    "checks": checks,
    "findingCount": len(findings),
    "findings": findings,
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
    "PASS: REQ-REPO-012 candidate observer publication-order correction bundle "
    f"({len(entries)} payload entries, 0 findings)"
)
