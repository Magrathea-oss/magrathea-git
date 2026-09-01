#!/usr/bin/env python3
"""Validate the bounded REQ-REPO-015 authoring-marker correction bundle."""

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
MANIFEST = BASE / "manifest.json"
SOURCE_COMMIT = "5ed074bddb218ca8b90e79b3dcd33213d6bbe06c"
SOURCE_TREE = "01a2646c06d79f75425928a513fdb8c2f79a7a93"
CORRECTION_BASE = "add56cdae828e07c0715a0eb50728a5c4aec4cdd"
CORRECTION_BASE_TREE = "8118bb7b707a311c2a23d7827c38e0bf5d321b9b"
REPORT_PREFIX = "docs/reports/req-repo-015-authoring-marker-correction/"
README_PATH = "src/test/resources/features/README.md"
FEATURE_PATH = "src/test/resources/features/repository-creation-and-browsing.feature"
BASELINE_PATH = "docs/baseline-repository-reconciliation-creator-push-principal-mismatch-receipt.md"
MARKER = "EXPECTED_AUTHORING_UNDEFINED_SKIPPED_NOT_SEMANTIC_RED"
INSERTION = (
    "The historical bounded no-glue authoring disposition is "
    "`EXPECTED_AUTHORING_UNDEFINED_SKIPPED_NOT_SEMANTIC_RED`; it is authoring "
    "evidence only—not semantic RED or GREEN, implementation, promotion, completion, "
    "or release evidence. "
).encode("utf-8")
BASELINE_SHA256 = "a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2"
FEATURE_SHA256 = "a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7"
BLOCK_SHA256 = "98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e"
README_PRE_SHA256 = "7c8583c93598f82f1f69fbc4f2e557ba19e3df990999be312f465b015fc8b5f3"
README_POST_SHA256 = "6983e619377e6dd644e4fde493d838d4017ac23f741810e164b428aba6f32334"
CORRECTION_DIFF_SHA256 = "eb1ea7b1fe89c6c1a9dbd1180eac720ab053e21e13505d1e0b171c3e8b66d0fc"
CURRENT_RAW_SHA256 = "3ebbd47b99185e56e8f06517188c63c5c8c19718af74fc73029cdd373e77ae55"
CURRENT_DERIVED_SHA256 = "156ebfaf68f78314bfea1e1f42e98591eb8e49a0f358d9c3debef157e6819005"
REVIEWER_RAW_SHA256 = "b29ea8dff09d3f3d242a01e5956aef272de54c7e523417142d5454e3c5fd9606"
COMMAND = (
    "./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never "
    "-Dtest=ReqRepo015AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test"
)
EXPECTED_PAYLOADS = sorted([
    "00-focused-command.txt",
    "01-focused-req-repo-015.sanitized.log",
    "02-reviewer-finding-reference.json",
    "03-one-file-docs-diff-proof.json",
    "04-correction-receipt.json",
    "README.md",
    "sanitization-report.json",
    "validate-manifest.py",
])
EXPECTED_FILES = set(EXPECTED_PAYLOADS + ["manifest.json", "manifest-validation.json"])


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def run_git(*args: str, check: bool = True) -> bytes:
    result = subprocess.run(
        ["git", *args], cwd=PROJECT_ROOT, stdout=subprocess.PIPE,
        stderr=subprocess.PIPE, check=False)
    if check and result.returncode != 0:
        raise RuntimeError(result.stderr.decode("utf-8", "replace"))
    return result.stdout


def load_json(path: Path, findings: list[dict[str, str]]) -> dict[str, Any]:
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        findings.append({"path": path.name, "rule": "VALID_JSON", "detail": str(exc)})
        return {}
    if not isinstance(value, dict):
        findings.append({"path": path.name, "rule": "JSON_OBJECT"})
        return {}
    return value


def require(condition: bool, findings: list[dict[str, str]],
            path: str, rule: str, detail: str = "") -> None:
    if condition:
        return
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def extract_requirement_block(feature: bytes, requirement: bytes) -> bytes:
    starts: list[tuple[int, list[bytes]]] = []
    offset = 0
    for line in feature.splitlines(keepends=True):
        tags = line.strip().split()
        if (tags and all(tag.startswith(b"@") for tag in tags)
                and any(tag.startswith(b"@REQ-") for tag in tags)):
            starts.append((offset, tags))
        offset += len(line)
    matches = [index for index, (_, tags) in enumerate(starts)
               if requirement in tags]
    if len(matches) != 1:
        return b""
    index = matches[0]
    start = starts[index][0]
    end = starts[index + 1][0] if index + 1 < len(starts) else len(feature)
    return feature[start:end]


def validate_manifest(findings: list[dict[str, str]]) -> None:
    manifest = load_json(MANIFEST, findings)
    require(manifest.get("schemaVersion") == 1, findings, "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("bundleId") == "REQ-REPO-015-AUTHORING-MARKER-CORRECTION",
            findings, "manifest.json", "BUNDLE_ID")
    require(manifest.get("sourceCommit") == SOURCE_COMMIT,
            findings, "manifest.json", "SOURCE_COMMIT")
    require(manifest.get("sourceTree") == SOURCE_TREE,
            findings, "manifest.json", "SOURCE_TREE")
    require(manifest.get("datasetRecordingRequested") is False,
            findings, "manifest.json", "DATASET_RECORDING")
    require(manifest.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
            findings, "manifest.json", "DATASET_WRITER_STATUS")
    payloads = manifest.get("payloads")
    require(isinstance(payloads, list), findings, "manifest.json", "PAYLOAD_LIST")
    if not isinstance(payloads, list):
        return
    by_path = {item.get("path"): item for item in payloads if isinstance(item, dict)}
    require(sorted(by_path) == EXPECTED_PAYLOADS,
            findings, "manifest.json", "PAYLOAD_SET")
    for name in EXPECTED_PAYLOADS:
        path = BASE / name
        require(path.is_file(), findings, name, "PAYLOAD_PRESENT")
        if not path.is_file() or name not in by_path:
            continue
        data = path.read_bytes()
        entry = by_path[name]
        require(entry.get("sha256") == sha256(data), findings, name, "SHA256")
        require(entry.get("bytes") == len(data), findings, name, "BYTE_COUNT")
        require(entry.get("lfLines") == data.count(b"\n"), findings, name, "LF_LINES")


def validate_source(findings: list[dict[str, str]]) -> None:
    require(run_git("rev-parse", f"{SOURCE_COMMIT}^{{tree}}").decode().strip() == SOURCE_TREE,
            findings, README_PATH, "SOURCE_TREE")
    require(run_git("rev-parse", f"{CORRECTION_BASE}^{{tree}}").decode().strip()
            == CORRECTION_BASE_TREE, findings, README_PATH, "BASE_TREE")
    parents = run_git("rev-list", "--parents", "-n", "1", SOURCE_COMMIT).decode().split()
    require(parents == [SOURCE_COMMIT, CORRECTION_BASE],
            findings, README_PATH, "SINGLE_PARENT_BOUNDARY")
    names = run_git("diff", "--no-renames", "--name-only",
                    CORRECTION_BASE, SOURCE_COMMIT).decode().splitlines()
    require(names == [README_PATH], findings, README_PATH, "ONE_CHANGED_PATH")
    numstat = run_git("diff", "--no-renames", "--numstat",
                      CORRECTION_BASE, SOURCE_COMMIT).decode().splitlines()
    require(numstat == [f"1\t1\t{README_PATH}"],
            findings, README_PATH, "ONE_LINE_REPLACEMENT")
    check = subprocess.run(
        ["git", "diff", "--check", CORRECTION_BASE, SOURCE_COMMIT],
        cwd=PROJECT_ROOT, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        check=False)
    require(check.returncode == 0 and not check.stdout and not check.stderr,
            findings, README_PATH, "GIT_DIFF_CHECK")
    diff = run_git("diff", "--no-ext-diff", "--binary",
                   CORRECTION_BASE, SOURCE_COMMIT, "--", README_PATH)
    require(sha256(diff) == CORRECTION_DIFF_SHA256,
            findings, README_PATH, "CANONICAL_DIFF_SHA256")
    pre = run_git("show", f"{CORRECTION_BASE}:{README_PATH}")
    post = run_git("show", f"{SOURCE_COMMIT}:{README_PATH}")
    require(sha256(pre) == README_PRE_SHA256, findings, README_PATH, "PRE_SHA256")
    require(sha256(post) == README_POST_SHA256, findings, README_PATH, "POST_SHA256")
    require(pre.count(INSERTION) == 0 and post.count(INSERTION) == 1,
            findings, README_PATH, "EXACT_INSERTION_COUNT")
    require(post.replace(INSERTION, b"", 1) == pre,
            findings, README_PATH, "ALL_OTHER_BYTES_RETAINED")
    current_readme = (PROJECT_ROOT / README_PATH).read_bytes()
    require(current_readme == post, findings, README_PATH, "CURRENT_README_PIN")
    require(current_readme.count(MARKER.encode()) == 1,
            findings, README_PATH, "CURRENT_MARKER_COUNT")
    baseline = (PROJECT_ROOT / BASELINE_PATH).read_bytes()
    feature = (PROJECT_ROOT / FEATURE_PATH).read_bytes()
    block = extract_requirement_block(feature, b"@REQ-REPO-015")
    source_steps = sum(1 for line in block.splitlines()
                       if line.lstrip().startswith((b"Given ", b"When ", b"Then ", b"And ", b"But ")))
    require(sha256(baseline) == BASELINE_SHA256, findings, BASELINE_PATH, "BASELINE_SHA256")
    require(sha256(feature) == FEATURE_SHA256, findings, FEATURE_PATH, "FEATURE_SHA256")
    require(sha256(block) == BLOCK_SHA256 and len(block) == 22604,
            findings, FEATURE_PATH, "SCOPED_BLOCK_PIN")
    require(source_steps == 64, findings, FEATURE_PATH, "SOURCE_STEP_COUNT")
    require(block.splitlines()[0].strip().endswith(b"@not-implemented"),
            findings, FEATURE_PATH, "STATUS_REMAINS_NOT_IMPLEMENTED")


def validate_evidence(findings: list[dict[str, str]]) -> None:
    command = (BASE / "00-focused-command.txt").read_text(encoding="utf-8")
    require(command == f"command={COMMAND}\nattempts=1\nretryPerformed=false\nexitCode=0\n",
            findings, "00-focused-command.txt", "EXACTLY_ONCE_COMMAND")
    log = (BASE / "01-focused-req-repo-015.sanitized.log").read_bytes()
    text = log.decode("utf-8")
    require(sha256(log) == CURRENT_DERIVED_SHA256,
            findings, "01-focused-req-repo-015.sanitized.log", "DERIVED_SHA256")
    require(text.count("Running works.magrathea.git.acceptance.ReqRepo015AcceptanceTest") == 1,
            findings, "01-focused-req-repo-015.sanitized.log", "RUNNER_ONCE")
    require(text.count("1 scenarios (1 passed)") == 1,
            findings, "01-focused-req-repo-015.sanitized.log", "ONE_SCENARIO_PASS")
    require(text.count("65 steps (65 passed)") == 1,
            findings, "01-focused-req-repo-015.sanitized.log", "SIXTY_FIVE_STEP_PASS")
    require(text.count("BUILD SUCCESS") == 1 and "BUILD FAILURE" not in text,
            findings, "01-focused-req-repo-015.sanitized.log", "BUILD_SUCCESS")
    require(not re.search(rb"[ \\t]+(?=\\r?\\n)", log),
            findings, "01-focused-req-repo-015.sanitized.log", "NO_TRAILING_WHITESPACE")
    reviewer = load_json(BASE / "02-reviewer-finding-reference.json", findings)
    prior = reviewer.get("priorFocusedFailure", {})
    require(reviewer.get("findingId") == "RQR-REQ-REPO-015-DOC-EVIDENCE-001",
            findings, "02-reviewer-finding-reference.json", "FINDING_ID")
    require(prior.get("rawLogSha256") == REVIEWER_RAW_SHA256,
            findings, "02-reviewer-finding-reference.json", "REVIEWER_RAW_HASH")
    require(prior.get("artifactBytesSuppliedToThisAgent") is False
            and prior.get("localArtifactClaimed") is False
            and prior.get("bytesInventedOrReconstructed") is False,
            findings, "02-reviewer-finding-reference.json", "NO_INVENTED_BYTES")
    proof = load_json(BASE / "03-one-file-docs-diff-proof.json", findings)
    require(proof.get("result") == "PASS_ONE_FILE_DOCUMENTATION_ONLY",
            findings, "03-one-file-docs-diff-proof.json", "DIFF_RESULT")
    excluded = proof.get("excludedChangeCounts", {})
    require(all(excluded.get(key) == 0 for key in
                ["production", "gherkinFeature", "pom", "schema", "configuration", "java"]),
            findings, "03-one-file-docs-diff-proof.json", "EXCLUDED_CHANGE_COUNTS")
    receipt = load_json(BASE / "04-correction-receipt.json", findings)
    verification = receipt.get("verification", [])
    require(receipt.get("result") == "PASS_CORRECTION_VERIFIED",
            findings, "04-correction-receipt.json", "RECEIPT_RESULT")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
            findings, "04-correction-receipt.json", "STORY_DATASET_BOUNDARY")
    require(len(verification) == 1 and verification[0].get("attempts") == 1
            and verification[0].get("retryPerformed") is False
            and verification[0].get("rawCaptureSha256") == CURRENT_RAW_SHA256
            and verification[0].get("derivedLogSha256") == CURRENT_DERIVED_SHA256
            and verification[0].get("scenarios") == 1
            and verification[0].get("stepsIncludingAfterHook") == 65,
            findings, "04-correction-receipt.json", "VERIFICATION_BINDING")
    no_change = receipt.get("noChangeProof", {})
    require(all(no_change.get(key) is False for key in
                ["productionModified", "gherkinModified", "pomModified",
                 "schemaModified", "configurationModified", "javaModified",
                 "priorBundleModified", "statusPromotionPerformed"]),
            findings, "04-correction-receipt.json", "NO_CHANGE_PROOF")
    sanitation = load_json(BASE / "sanitization-report.json", findings)
    require(sanitation.get("sourceCapture", {}).get("sha256") == CURRENT_RAW_SHA256,
            findings, "sanitization-report.json", "RAW_HASH")
    require(sanitation.get("derivative", {}).get("sha256") == CURRENT_DERIVED_SHA256,
            findings, "sanitization-report.json", "DERIVED_HASH")


def validate_path_safety_and_scope(findings: list[dict[str, str]]) -> None:
    private_prefixes = [b"/" + part + b"/" for part in (b"home", b"root", b"tmp")]
    private_prefixes.append(b"/" + b"var" + b"/" + b"tmp" + b"/")
    credential = re.compile(
        rb"(?i)(?:password|passwd|client_secret|api[-_]?key|secret)\s*[=:]\s*[^\s,;]+")
    authorization = re.compile(rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+[^\s,;]+")
    private_key = b"-----BE" + b"GIN PRIVATE KEY-----"
    for path in sorted(p for p in BASE.iterdir() if p.is_file()):
        data = path.read_bytes()
        require(not any(prefix in data for prefix in private_prefixes),
                findings, path.name, "PRIVATE_ABSOLUTE_PATH")
        require(not credential.search(data), findings, path.name, "CREDENTIAL_ASSIGNMENT")
        require(not authorization.search(data), findings, path.name, "AUTHORIZATION_VALUE")
        require(private_key not in data, findings, path.name, "PRIVATE_KEY")
    actual = {path.name for path in BASE.iterdir() if path.is_file()}
    require(actual <= EXPECTED_FILES and set(EXPECTED_PAYLOADS + ["manifest.json"]) <= actual,
            findings, ".", "EXPECTED_FILE_SET")
    head_paths = run_git("diff", "--name-only", SOURCE_COMMIT, "HEAD").decode().splitlines()
    require(all(path.startswith(REPORT_PREFIX) for path in head_paths),
            findings, ".", "HEAD_DIFF_REPORT_ONLY")
    status = run_git("status", "--porcelain=v1", "--untracked-files=all").decode().splitlines()
    status_paths = [line[3:] for line in status if len(line) >= 4]
    require(all(path.startswith(REPORT_PREFIX) for path in status_paths),
            findings, ".", "WORKTREE_REPORT_ONLY")


def main() -> int:
    findings: list[dict[str, str]] = []
    try:
        validate_manifest(findings)
        validate_source(findings)
        validate_evidence(findings)
        validate_path_safety_and_scope(findings)
    except (OSError, RuntimeError, UnicodeDecodeError) as exc:
        findings.append({"path": ".", "rule": "VALIDATOR_RUNTIME", "detail": str(exc)})
    report = {
        "schemaVersion": 1,
        "validator": "req-repo-015-authoring-marker-correction-v1",
        "result": "PASS" if not findings else "FAIL",
        "findings": findings,
        "payloadCount": len(EXPECTED_PAYLOADS),
        "manifestSha256": sha256(MANIFEST.read_bytes()) if MANIFEST.is_file() else "UNAVAILABLE",
        "sourceCommit": SOURCE_COMMIT,
        "sourceTree": SOURCE_TREE,
        "focusedAcceptance": {"attempts": 1, "scenarios": 1, "passedSteps": 65},
        "reviewerRawLogSha256Reference": REVIEWER_RAW_SHA256,
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
    }
    print(json.dumps(report, indent=2, sort_keys=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
