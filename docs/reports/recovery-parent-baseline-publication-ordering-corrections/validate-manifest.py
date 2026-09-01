#!/usr/bin/env python3
"""Validate the recovery-parent publication-ordering correction evidence bundle."""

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
SLICE = "recovery-parent-baseline-publication-ordering-corrections"
CLASSIFICATION = "REPOSITORY_ACCEPTANCE_PUBLICATION_ORDERING_CORRECTION_VALIDATION"
BASE_COMMIT = "b107f5dfcd1cf816e620fc99e3f844f99f5adda5"
BASE_TREE = "0702d53793d1f3dbd6d82991ff317e9519ee9155"
SOURCE_COMMIT = "30027a182aca63be0aacf9a3476aca5891a0c8e3"
SOURCE_TREE = "8be3ca35316afc84104e61f427e0b15bf486f0d3"
REPORT_PREFIX = "docs/reports/recovery-parent-baseline-publication-ordering-corrections/"
CANONICAL_COMMAND = (
    "./mvnw -B -ntp -pl acceptance-tests -am -Dstyle.color=never "
    "-Dtest=ReqRepo005AcceptanceTest,ReqRepo010AcceptanceTest,"
    "ReqRepo012AcceptanceTest,ReqRepo013AcceptanceTest,"
    "ReqRepo014AcceptanceTest,ReqSqlite010AcceptanceTest,"
    "ReqSqlite011AcceptanceTest,ReqSqlite013AcceptanceTest "
    "-Dsurefire.failIfNoSpecifiedTests=false test"
)
FULL_COMMAND = "./mvnw -B -ntp -Dstyle.color=never test"
EXPECTED_PAYLOADS = sorted([
    "00-canonical-eight-runner.repository-evidence.sanitized.log",
    "01-full-reactor.repository-evidence.sanitized.log",
    "allowed-diff-proof.json",
    "sanitization-report.json",
    "validate-manifest.py",
    "verification-receipt.json",
])
EXPECTED_EXCLUSIONS = ["manifest.json", "manifest-validation.json"]
EXPECTED_NEW_FILES = sorted(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
HARNESS_INFO = [
    {
        "requirement": "REQ-REPO-010",
        "path": (
            "acceptance-tests/src/test/java/works/magrathea/git/reqrepo010/"
            "acceptance/ScheduledVanillaRepositoryReconciliationHarness.java"
        ),
        "baseSha256": "2a8848904ac308efdcd7cd00ac0eb373ea18ad01251a20e2e14a6f7ba67b3f6e",
        "baseBlob": "aba4cee8f5cd616a1566c6d0e6487967e9253f40",
        "sourceSha256": "983114873c871c7cd546c0108ead5643b50d455b1f0d2886aff8f38e594e250d",
        "sourceBlob": "be30d5f77d96695b48b3686db2728fb1a44c671a",
        "numstat": "4\t2",
    },
    {
        "requirement": "REQ-REPO-013",
        "path": (
            "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/"
            "acceptance/SecondAuthorizationRevocationReconciliationHarness.java"
        ),
        "baseSha256": "5a7871f8327482cd856ba5a8b546527431c6ccbf3325c116d7c9aee6ca19057c",
        "baseBlob": "8e741ebca979a0c5eb0ee73b9d9f55286ec98605",
        "sourceSha256": "8ee85974a1af180835e9b3ef5003358e9040d5b91f65bb33f6300de344497fcd",
        "sourceBlob": "3e570187b60c303996a043b6dfde41dd6169bd84",
        "numstat": "1\t1",
    },
]
PRIOR_BUNDLES = [
    {
        "path": "docs/reports/req-repo-013-candidate-publication-ordering-correction",
        "manifestSha256": "2f19bab9ac105555041f6cdcee397e1373856d2e1d92b8334af920e193f5101c",
        "validationSha256": "b431802ad8d93142cd2a2ec93f0b6fdd0eeba1be26adf8740180db6bb2c6c943",
        "fileCount": 12,
        "payloadEntries": 10,
        "payloadBytes": 518777,
    },
    {
        "path": "docs/reports/req-repo-010-cycle-start-publication-ordering-correction",
        "manifestSha256": "e7145de0b0bc31c518a464fe664770f41d7cdf91da5f943356bbc29628d19fbb",
        "validationSha256": "5a9fae0fd213cb91b27a0a0b3578a53bd99b78a473adbc31da42599d086605d6",
        "fileCount": 13,
        "payloadEntries": 11,
        "payloadBytes": 780467,
    },
]
PRIVATE_PATH = re.compile(rb"/(?:(?:home|root|tmp)/|var/tmp/)")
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


def add(
    findings: list[dict[str, str]], path: str, rule: str, detail: str = ""
) -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    findings.append(finding)


def require(
    condition: bool,
    findings: list[dict[str, str]],
    path: str,
    rule: str,
    detail: str = "",
) -> None:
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


def git_bytes(*arguments: str) -> bytes:
    return subprocess.check_output(["git", *arguments], cwd=PROJECT_ROOT)


def changed_paths(old: str, new: str) -> set[str]:
    output = git_text("diff", "--name-only", f"{old}..{new}")
    return set(output.splitlines()) if output else set()


def validate_manifest(findings: list[dict[str, str]]) -> dict[str, Any]:
    manifest = load_json(MANIFEST_PATH, findings)
    require(manifest.get("schemaVersion") == 1, findings,
            "manifest.json", "SCHEMA_VERSION")
    require(manifest.get("slice") == SLICE, findings,
            "manifest.json", "SLICE")
    require(manifest.get("classification") == CLASSIFICATION, findings,
            "manifest.json", "CLASSIFICATION")
    require(manifest.get("result") == "PASS", findings,
            "manifest.json", "RESULT")
    require(manifest.get("baseCommit") == BASE_COMMIT
            and manifest.get("baseTree") == BASE_TREE, findings,
            "manifest.json", "BASE_BOUNDARY")
    require(manifest.get("validatedSourceCommit") == SOURCE_COMMIT
            and manifest.get("validatedSourceTree") == SOURCE_TREE, findings,
            "manifest.json", "SOURCE_BOUNDARY")
    require(manifest.get("canonicalRawSha256")
            == "28a7c37cd46ab0214d026b5bc72c0a7cbaab1f0e2fd2babfa7d6cf813bc21ca9",
            findings, "manifest.json", "CANONICAL_RAW")
    require(manifest.get("fullReactorRawSha256")
            == "48113ce49dbaaeeb1a62a660e7ef2c1a2357aa8481f40f91367b9db61876868b",
            findings, "manifest.json", "FULL_RAW")
    require(manifest.get("excludedSelfReferentialFiles") == EXPECTED_EXCLUSIONS,
            findings, "manifest.json", "EXCLUSIONS")
    require(manifest.get("datasetRecordingRequested") is False, findings,
            "manifest.json", "DATASET_RECORDING")
    require(manifest.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "manifest.json", "DATASET_WRITER")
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
    actual = sorted(path.name for path in BASE.iterdir() if path.is_file())
    require(actual == EXPECTED_NEW_FILES, findings,
            "manifest.json", "BUNDLE_FILE_SET",
            ",".join(sorted(set(actual) ^ set(EXPECTED_NEW_FILES))))
    return manifest


def validate_prior_bundle(
    bundle: dict[str, Any], findings: list[dict[str, str]]
) -> set[str]:
    relative = str(bundle["path"])
    root = PROJECT_ROOT / relative
    manifest_path = root / "manifest.json"
    validation_path = root / "manifest-validation.json"
    manifest = load_json(manifest_path, findings)
    validation = load_json(validation_path, findings)
    require(sha256(manifest_path.read_bytes()) == bundle["manifestSha256"],
            findings, relative, "PRIOR_MANIFEST_SHA256")
    require(sha256(validation_path.read_bytes()) == bundle["validationSha256"],
            findings, relative, "PRIOR_VALIDATION_SHA256")
    require(validation.get("result") == "PASS", findings,
            relative, "PRIOR_VALIDATION_RESULT")
    entries = manifest.get("entries")
    require(isinstance(entries, list)
            and len(entries) == bundle["payloadEntries"], findings,
            relative, "PRIOR_PAYLOAD_COUNT")
    payload_bytes = 0
    expected_names: set[str] = set(manifest.get("excludedSelfReferentialFiles", []))
    if isinstance(entries, list):
        for entry in entries:
            if not isinstance(entry, dict) or not isinstance(entry.get("path"), str):
                add(findings, relative, "PRIOR_ENTRY")
                continue
            name = entry["path"]
            expected_names.add(name)
            data = (root / name).read_bytes()
            payload_bytes += len(data)
            require(entry.get("sha256") == sha256(data), findings,
                    f"{relative}/{name}", "PRIOR_PAYLOAD_SHA256")
            require(entry.get("bytes") == len(data), findings,
                    f"{relative}/{name}", "PRIOR_PAYLOAD_BYTES")
            require(entry.get("lfLines") == lf_lines(data), findings,
                    f"{relative}/{name}", "PRIOR_PAYLOAD_LINES")
    actual_names = {path.name for path in root.iterdir() if path.is_file()}
    require(actual_names == expected_names, findings,
            relative, "PRIOR_FILE_SET")
    require(len(actual_names) == bundle["fileCount"], findings,
            relative, "PRIOR_FILE_COUNT")
    require(payload_bytes == bundle["payloadBytes"], findings,
            relative, "PRIOR_PAYLOAD_BYTES_TOTAL")
    return {f"{relative}/{name}" for name in actual_names}


def validate_source_and_diff(findings: list[dict[str, str]]) -> None:
    require(git_text("rev-parse", f"{BASE_COMMIT}^{{tree}}") == BASE_TREE,
            findings, "git", "BASE_TREE")
    require(git_text("rev-parse", f"{SOURCE_COMMIT}^{{tree}}") == SOURCE_TREE,
            findings, "git", "SOURCE_TREE")
    ancestor = subprocess.run(
        ["git", "merge-base", "--is-ancestor", SOURCE_COMMIT, "HEAD"],
        cwd=PROJECT_ROOT,
        check=False,
    ).returncode == 0
    require(ancestor, findings, "git", "SOURCE_ANCESTOR")

    harness_paths: set[str] = set()
    for info in HARNESS_INFO:
        path = str(info["path"])
        harness_paths.add(path)
        base_data = git_bytes("show", f"{BASE_COMMIT}:{path}")
        source_data = git_bytes("show", f"{SOURCE_COMMIT}:{path}")
        current_data = (PROJECT_ROOT / path).read_bytes()
        require(sha256(base_data) == info["baseSha256"], findings,
                path, "BASE_SHA256")
        require(git_text("rev-parse", f"{BASE_COMMIT}:{path}")
                == info["baseBlob"], findings, path, "BASE_BLOB")
        require(sha256(source_data) == info["sourceSha256"], findings,
                path, "SOURCE_SHA256")
        require(git_text("rev-parse", f"{SOURCE_COMMIT}:{path}")
                == info["sourceBlob"], findings, path, "SOURCE_BLOB")
        require(current_data == source_data, findings,
                path, "CURRENT_EQUALS_VALIDATED_SOURCE")
        numstat = git_text("diff", "--numstat", BASE_COMMIT, SOURCE_COMMIT,
                           "--", path)
        require(numstat == f"{info['numstat']}\t{path}", findings,
                path, "NUMSTAT")
        require(current_data.count(b"Thread.sleep")
                == base_data.count(b"Thread.sleep"), findings,
                path, "NO_SLEEP_ADDED")

    prior_paths: set[str] = set()
    for bundle in PRIOR_BUNDLES:
        prior_paths |= validate_prior_bundle(bundle, findings)
    expected_source_paths = harness_paths | prior_paths
    observed_source_paths = changed_paths(BASE_COMMIT, SOURCE_COMMIT)
    require(observed_source_paths == expected_source_paths, findings,
            "git", "BASE_TO_VALIDATED_SOURCE_SCOPE",
            ",".join(sorted(observed_source_paths ^ expected_source_paths)))
    require(len(observed_source_paths) == 27
            and len(prior_paths) == 25, findings,
            "git", "VALIDATED_SOURCE_PATH_COUNTS")
    shortstat = git_text("diff", "--shortstat", BASE_COMMIT, SOURCE_COMMIT)
    require("27 files changed" in shortstat
            and "8808 insertions(+)" in shortstat
            and "3 deletions(-)" in shortstat, findings,
            "git", "VALIDATED_SOURCE_SHORTSTAT", shortstat)

    new_paths = {REPORT_PREFIX + name for name in EXPECTED_NEW_FILES}
    actual_new_paths = {
        REPORT_PREFIX + path.name for path in BASE.iterdir() if path.is_file()
    }
    require(actual_new_paths == new_paths, findings,
            "git", "NEW_EVIDENCE_FILE_SET")
    head = git_text("rev-parse", "HEAD")
    after_source_paths = changed_paths(SOURCE_COMMIT, head)
    if head == SOURCE_COMMIT:
        require(not after_source_paths, findings,
                "git", "PRECOMMIT_SOURCE_DELTA")
    else:
        require(after_source_paths == new_paths, findings,
                "git", "POST_SOURCE_EVIDENCE_ONLY",
                ",".join(sorted(after_source_paths ^ new_paths)))
    effective_paths = observed_source_paths | actual_new_paths
    require(effective_paths == expected_source_paths | new_paths
            and len(effective_paths) == 35, findings,
            "git", "BASE_TO_CURRENT_EFFECTIVE_SCOPE")

    status_raw = subprocess.check_output(
        ["git", "status", "--porcelain=v1", "-z", "--untracked-files=all"],
        cwd=PROJECT_ROOT,
    ).decode("utf-8", errors="replace")
    status_paths = {item[3:] for item in status_raw.split("\0") if item}
    require(status_paths <= new_paths, findings,
            "git", "WRITE_SCOPE",
            ",".join(sorted(status_paths - new_paths)))


def parse_summaries(text: str, noun: str) -> list[tuple[int, int]]:
    return [
        tuple(map(int, match.groups()))
        for match in re.finditer(
            rf"(?m)^(\d+) {noun} \((\d+) passed\)$", text
        )
    ]


def reactor_success_count(text: str) -> int:
    return len(re.findall(r"(?m)^\[INFO\] .* SUCCESS \[", text))


def validate_logs(findings: list[dict[str, str]]) -> None:
    canonical_path = BASE / EXPECTED_PAYLOADS[0]
    canonical = canonical_path.read_text("utf-8")
    scenarios = parse_summaries(canonical, "scenarios")
    steps = parse_summaries(canonical, "steps")
    require(len(scenarios) == 8
            and sum(item[0] for item in scenarios) == 8
            and sum(item[1] for item in scenarios) == 8, findings,
            canonical_path.name, "SCENARIO_TOTALS")
    require(steps == [(24, 24), (56, 56), (50, 50), (60, 60),
                      (65, 65), (16, 16), (26, 26), (61, 61)], findings,
            canonical_path.name, "STEP_TOTALS")
    for runner in [
        "ReqRepo005AcceptanceTest", "ReqRepo010AcceptanceTest",
        "ReqRepo012AcceptanceTest", "ReqRepo013AcceptanceTest",
        "ReqRepo014AcceptanceTest", "ReqSqlite010AcceptanceTest",
        "ReqSqlite011AcceptanceTest", "ReqSqlite013AcceptanceTest",
    ]:
        require(runner in canonical, findings,
                canonical_path.name, "RUNNER", runner)
    require("[WARNING] Tests run: 1128, Failures: 0, Errors: 0, Skipped: 1120"
            in canonical, findings, canonical_path.name, "SUREFIRE_TOTAL")
    require(reactor_success_count(canonical) == 26, findings,
            canonical_path.name, "REACTOR_TOTAL")
    require(canonical.count("[INFO] BUILD SUCCESS") == 1
            and "[INFO] BUILD FAILURE" not in canonical, findings,
            canonical_path.name, "BUILD_RESULT")

    full_path = BASE / EXPECTED_PAYLOADS[1]
    full = full_path.read_text("utf-8")
    scenarios = parse_summaries(full, "scenarios")
    steps = parse_summaries(full, "steps")
    require(len(scenarios) == 117
            and full.count("\n0 scenarios\n") == 1
            and sum(item[0] for item in scenarios) == 177
            and sum(item[1] for item in scenarios) == 177, findings,
            full_path.name, "SCENARIO_TOTALS")
    require(len(steps) == 117
            and full.count("\n0 steps\n") == 1
            and sum(item[0] for item in steps) == 2490
            and sum(item[1] for item in steps) == 2490, findings,
            full_path.name, "STEP_TOTALS")
    require("[WARNING] Tests run: 16502, Failures: 0, Errors: 0, Skipped: 16325"
            in full, findings, full_path.name, "ACCEPTANCE_SUREFIRE_TOTAL")
    specification_counts = [
        int(value) for value in re.findall(
            r"javaspec: generated support for (\d+) specification\(s\)", full
        )
    ]
    example_totals = [
        int(value) for value in re.findall(
            r"(?m)^\[INFO\] Tests run: (\d+), Failures: 0, Errors: 0, Skipped: 0$",
            full,
        )
    ]
    require(specification_counts == [4, 9, 22, 1, 1, 4]
            and sum(specification_counts) == 41, findings,
            full_path.name, "JAVASPEC_SPECIFICATIONS")
    require(example_totals == [6, 23, 113, 7, 3, 27]
            and sum(example_totals) == 179, findings,
            full_path.name, "JAVASPEC_EXAMPLES")
    require(full.count("javaspec: no specifications found for generation") == 1,
            findings, full_path.name, "JAVASPEC_EMPTY_MODULE")
    require(reactor_success_count(full) == 26, findings,
            full_path.name, "REACTOR_TOTAL")
    require(full.count("[INFO] BUILD SUCCESS") == 1
            and "[INFO] BUILD FAILURE" not in full, findings,
            full_path.name, "BUILD_RESULT")


def validate_receipts(findings: list[dict[str, str]]) -> None:
    receipt = load_json(BASE / "verification-receipt.json", findings)
    require(receipt.get("result") == "PASS"
            and receipt.get("classification") == CLASSIFICATION
            and receipt.get("behaviorTestClassification")
            == "STORY_BDD_CUCUMBER", findings,
            "verification-receipt.json", "RESULT")
    source = receipt.get("sourceBoundary")
    require(isinstance(source, dict)
            and source.get("admissionCommit") == SOURCE_COMMIT
            and source.get("admissionTree") == SOURCE_TREE
            and source.get("allowedDiffBaseCommit") == BASE_COMMIT
            and source.get("allowedDiffBaseTree") == BASE_TREE
            and source.get("cleanBeforeMandatedRuns") is True
            and source.get("cleanAfterMandatedRuns") is True, findings,
            "verification-receipt.json", "SOURCE_BOUNDARY")
    prior = receipt.get("priorImmutableEvidence")
    require(isinstance(prior, list) and len(prior) == 2
            and all(item.get("integrity") == "PASS" for item in prior), findings,
            "verification-receipt.json", "PRIOR_EVIDENCE")
    causal = receipt.get("causalClassification")
    require(isinstance(causal, dict)
            and causal.get("originalFailures")
            == "DETERMINISTIC_ACCEPTANCE_PUBLICATION_RACES"
            and causal.get("originalFailuresWereProductionReds") is False
            and causal.get("productBehaviorChangeClaimed") is False
            and causal.get("focusedCorrectionsAlreadyPassedOnce") is True
            and causal.get("adversarialOutOfTreeRun", {}).get("diagnosticOnly")
            is True
            and causal.get("adversarialOutOfTreeRun", {}).get("repositoryEvidence")
            is False
            and causal.get("currentMandatedRuns", {}).get("repositoryEvidence")
            is True, findings, "verification-receipt.json", "CAUSAL_CLASSIFICATION")
    runs = receipt.get("verificationRuns")
    require(isinstance(runs, list) and len(runs) == 2, findings,
            "verification-receipt.json", "RUNS")
    if isinstance(runs, list) and len(runs) == 2:
        canonical, full = runs
        require(canonical.get("command") == CANONICAL_COMMAND
                and canonical.get("executionCount") == 1
                and canonical.get("retryCount") == 0
                and canonical.get("exitCode") == 0
                and canonical.get("result") == "PASS"
                and canonical.get("rawEphemeralCaptureSha256")
                == "28a7c37cd46ab0214d026b5bc72c0a7cbaab1f0e2fd2babfa7d6cf813bc21ca9"
                and canonical.get("totals", {}).get("cucumberScenariosPassed") == 8
                and canonical.get("totals", {}).get("cucumberStepsPassed") == 358,
                findings, "verification-receipt.json", "CANONICAL_RUN")
        require(full.get("command") == FULL_COMMAND
                and full.get("executionCount") == 1
                and full.get("retryCount") == 0
                and full.get("exitCode") == 0
                and full.get("result") == "PASS"
                and full.get("rawEphemeralCaptureSha256")
                == "48113ce49dbaaeeb1a62a660e7ef2c1a2357aa8481f40f91367b9db61876868b"
                and full.get("totals", {}).get("cucumberScenariosPassed") == 177
                and full.get("totals", {}).get("cucumberStepsPassed") == 2490
                and full.get("totals", {}).get("javaspecExamplesPassed") == 179,
                findings, "verification-receipt.json", "FULL_RUN")
    risks = receipt.get("remainingRisks")
    risk_ids = {
        risk.get("requirementId") for risk in risks
        if isinstance(risk, dict) and risk.get("requirementId")
    } if isinstance(risks, list) else set()
    require(risk_ids == {"REQ-REPO-012", "REQ-REPO-014"}, findings,
            "verification-receipt.json", "LATENT_RISKS")
    scope = receipt.get("scopeBoundary")
    require(isinstance(scope, dict)
            and scope.get("newEvidenceDirectoryOnly") is True
            and scope.get("retriesPerformed") is False
            and all(scope.get(key) is False for key in (
                "productionChangedByThisValidation",
                "gherkinChangedByThisValidation",
                "pomChangedByThisValidation",
                "schemaOrConfigurationChangedByThisValidation",
                "acceptanceSourceChangedByThisValidation",
                "priorEvidenceBundlesChangedByThisValidation",
                "timeoutsOrAssertionsChangedByThisValidation",
            )), findings, "verification-receipt.json", "SCOPE")
    provenance = receipt.get("implementationProvenance")
    require(isinstance(provenance, dict)
            and provenance.get("implementationPromptVersion")
            == "bdd-java-story-driven-v6"
            and provenance.get("workflowName") == "bdd-java"
            and provenance.get("toolRegistryStatus")
            == "TOOL_REGISTRY_UNAVAILABLE"
            and provenance.get("captureMode") == "UNAVAILABLE"
            and provenance.get("baseCommit") == SOURCE_COMMIT
            and provenance.get("baseTree") == SOURCE_TREE, findings,
            "verification-receipt.json", "PROVENANCE")
    require(receipt.get("datasetRecordingRequested") is False
            and receipt.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "verification-receipt.json", "DATASET_BOUNDARY")

    proof = load_json(BASE / "allowed-diff-proof.json", findings)
    require(proof.get("result") == "PASS"
            and proof.get("classification")
            == "BASE_TO_CURRENT_ALLOWED_DIFF_PROOF", findings,
            "allowed-diff-proof.json", "RESULT")
    comparison = proof.get("comparison")
    require(isinstance(comparison, dict)
            and comparison.get("baseCommit") == BASE_COMMIT
            and comparison.get("baseTree") == BASE_TREE
            and comparison.get("validatedSourceCommit") == SOURCE_COMMIT
            and comparison.get("validatedSourceTree") == SOURCE_TREE, findings,
            "allowed-diff-proof.json", "BOUNDARY")
    delta = proof.get("validatedSourceDelta")
    require(isinstance(delta, dict)
            and delta.get("changedPathCount") == 27
            and delta.get("acceptanceHarnessPathCount") == 2
            and delta.get("immutableEvidencePathCount") == 25
            and delta.get("insertions") == 8808
            and delta.get("deletions") == 3
            and delta.get("otherPathCount") == 0, findings,
            "allowed-diff-proof.json", "DELTA")
    new_evidence = proof.get("newEvidenceDirectory")
    require(isinstance(new_evidence, dict)
            and new_evidence.get("preEditState") == "ABSENT"
            and new_evidence.get("expectedFileCount") == 8
            and new_evidence.get("finalEffectiveChangedPathCountFromBase") == 35
            and new_evidence.get("evidenceOnly") is True, findings,
            "allowed-diff-proof.json", "NEW_EVIDENCE")
    forbidden = proof.get("forbiddenChanges")
    require(isinstance(forbidden, dict)
            and all(value is False for value in forbidden.values()), findings,
            "allowed-diff-proof.json", "FORBIDDEN_CHANGES")
    require(proof.get("datasetRecordingRequested") is False
            and proof.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "allowed-diff-proof.json", "DATASET_BOUNDARY")


def validate_sanitization(findings: list[dict[str, str]]) -> None:
    report = load_json(BASE / "sanitization-report.json", findings)
    require(report.get("result") == "PASS"
            and report.get("rawCapturesRetainedInBundle") is False
            and report.get("rawCopyClaimed") is False, findings,
            "sanitization-report.json", "BOUNDARY")
    transformations = report.get("transformations")
    require(isinstance(transformations, list) and len(transformations) == 2,
            findings, "sanitization-report.json", "TRANSFORMATIONS")
    expected_raw = [
        ("28a7c37cd46ab0214d026b5bc72c0a7cbaab1f0e2fd2babfa7d6cf813bc21ca9",
         300441, 1392),
        ("48113ce49dbaaeeb1a62a660e7ef2c1a2357aa8481f40f91367b9db61876868b",
         1063880, 5082),
    ]
    if isinstance(transformations, list) and len(transformations) == 2:
        for transformation, expected in zip(transformations, expected_raw):
            output = transformation.get("sanitizedOutput")
            if not isinstance(output, str):
                add(findings, "sanitization-report.json", "OUTPUT")
                continue
            data = (BASE / output).read_bytes()
            require((transformation.get("rawSha256"),
                     transformation.get("rawBytes"),
                     transformation.get("rawLfLines")) == expected, findings,
                    "sanitization-report.json", "RAW_PROVENANCE", output)
            require(transformation.get("rawRetainedInRepository") is False
                    and transformation.get("byteIdentical") is False, findings,
                    "sanitization-report.json", "DERIVATION_BOUNDARY", output)
            require(transformation.get("sanitizedSha256") == sha256(data), findings,
                    "sanitization-report.json", "OUTPUT_SHA256", output)
            require(transformation.get("sanitizedBytes") == len(data), findings,
                    "sanitization-report.json", "OUTPUT_BYTES", output)
            require(transformation.get("sanitizedLfLines") == lf_lines(data), findings,
                    "sanitization-report.json", "OUTPUT_LINES", output)
            post = transformation.get("postSanitizationRuleCounts")
            require(isinstance(post, dict)
                    and all(value == 0 for value in post.values()), findings,
                    "sanitization-report.json", "OUTPUT_RULES", output)
    rules = report.get("rules")
    require(isinstance(rules, dict)
            and all(value == 0 for value in rules.values()), findings,
            "sanitization-report.json", "RULES")
    require(report.get("datasetRecordingRequested") is False
            and report.get("datasetWriterStatus")
            == "NOT_APPLICABLE_STORY_DRIVEN", findings,
            "sanitization-report.json", "DATASET_BOUNDARY")


def validate_sensitive_content(findings: list[dict[str, str]]) -> None:
    scanned = [name for name in EXPECTED_PAYLOADS
               if name != "validate-manifest.py"] + ["manifest.json"]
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
        require(b"\t" not in data, findings, relative, "HORIZONTAL_TAB")
        require(b"\0" not in data, findings, relative, "NUL")
        try:
            text = data.decode("utf-8", errors="strict")
        except UnicodeDecodeError:
            add(findings, relative, "UTF8")
            continue
        require(not any(line.endswith((" ", "\t")) for line in text.splitlines()),
                findings, relative, "TRAILING_WHITESPACE")


def main() -> int:
    findings: list[dict[str, str]] = []
    manifest = validate_manifest(findings)
    validate_source_and_diff(findings)
    validate_logs(findings)
    validate_receipts(findings)
    validate_sanitization(findings)
    validate_sensitive_content(findings)
    result = "PASS" if not findings else "FAIL"
    output: dict[str, Any] = {
        "schemaVersion": 1,
        "slice": SLICE,
        "classification": CLASSIFICATION,
        "result": result,
        "manifestSha256": sha256(MANIFEST_PATH.read_bytes())
        if MANIFEST_PATH.is_file() else "UNAVAILABLE",
        "payloadEntries": len(manifest.get("entries", []))
        if isinstance(manifest, dict) else 0,
        "baseCommit": BASE_COMMIT,
        "baseTree": BASE_TREE,
        "validatedSourceCommit": SOURCE_COMMIT,
        "validatedSourceTree": SOURCE_TREE,
        "checks": {
            "payloadIntegrity": result,
            "priorImmutableEvidenceIntegrity": result,
            "sourceAndAllowedDiffBoundary": result,
            "canonicalEightRunnerRepositoryEvidence": result,
            "fullReactorRepositoryEvidence": result,
            "sanitization": result,
            "writeScope": result,
            "datasetBoundary": result,
        },
        "findingCount": len(findings),
        "findings": findings,
    }
    print(json.dumps(output, indent=2, ensure_ascii=True))
    return 0 if not findings else 1


if __name__ == "__main__":
    sys.exit(main())
