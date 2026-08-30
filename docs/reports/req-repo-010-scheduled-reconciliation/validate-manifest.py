#!/usr/bin/env python3
"""Deterministically validate the bounded REQ-REPO-010 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_SOURCE = {
    "commit": "34469f462026482d50455bc308692820f1154885",
    "tree": "7439246336096c149a0398113cd873fdc7d1e181",
}
EXPECTED_PAYLOADS = sorted([
    "01-scheduled-retry-red.log",
    "02-deadline-draining-red.log",
    "03-focused-req-repo-010.log",
    "04-combined-regression.log",
    "05-reactor-test-compile.log",
    "06-affected-reactor-verify.log",
    "07-full-unfiltered-verify-attempt-1.log",
    "08-full-unfiltered-verify-attempt-2.log",
    "09-full-unfiltered-verify-attempt-3.log",
    "10-full-unfiltered-verify-pass.log",
    "README.md",
    "acceptance-receipt.json",
    "chronology.md",
    "deadline-draining-red-receipt.json",
    "sanitization-report.json",
    "scheduled-retry-red-receipt.json",
    "technical-runtime-receipt.json",
    "validate-manifest.py",
])
EXPECTED_EXCLUSIONS = [
    "manifest.json",
    "manifest-validation-1.json",
    "manifest-validation-2.json",
]
REPORT_PREFIX = "docs/reports/req-repo-010-scheduled-reconciliation/"
EXPECTED_CHANGED_PATHS = {REPORT_PREFIX + path for path in EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS}
TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)(?<![0-9a-f])[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?![0-9a-f])"
)
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+(?!<AUTHORIZATION_VALUE>)[^\s,;]+"
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*(?!<CREDENTIAL_VALUE>)[^\s,;]+"
)
JDBC_URL = re.compile(rb"(?i)" + b"jd" + rb"bc:[^\s]+")
PRIVATE_KEY = re.compile(b"-----BE" + rb"GIN[^\n]*PRIVATE " + b"KEY-----")
SSH_KEY = re.compile(
    rb"(?i)\b(?:ssh-(?:rsa|ed25519)|ecdsa-sha2-\S+)\s+[A-Za-z0-9+/=]{16,}"
)
STACK_FRAME = re.compile(
    rb"(?m)^\s*at\s+[A-Za-z_$][\w.$]*(?:\.[A-Za-z_$][\w$]*)+\([^\n]+\)$"
)
STACK_CAUSE = re.compile(rb"(?m)^\s*(?:Caused by:|Suppressed:)\s+[^<\n][^\n]*$")
SQL_STATEMENT = re.compile(
    rb"(?im)^.*\b(?:"
    + b"SEL" + rb"ECT\s+.+\s+FR" + b"OM|"
    + b"INS" + rb"ERT\s+IN" + b"TO|"
    + b"UPD" + rb"ATE\s+\S+\s+S" + b"ET|"
    + b"DEL" + rb"ETE\s+FR" + b"OM|"
    + b"CRE" + rb"ATE\s+TA" + b"BLE|"
    + b"ALT" + rb"ER\s+TA" + b"BLE|"
    + b"DR" + rb"OP\s+TA" + b"BLE|"
    + b"PRA" + rb"GMA\s+\S+).*$"
)
RAW_CLASSPATH = re.compile(
    rb"(?i)(?:surefire\.test\.class\.path|java\.class\.path|child classpath)\s*[=:]\s*(?!<RAW_CLASSPATH>)\S+"
)
RAW_PROCESS_INVOCATION = re.compile(
    rb"(?im)^\s*(?:command|child command|argument vector|process invocation)\s*[=:]\s*(?!<RAW_COMMAND>)[^\n]+$"
)
ENVIRONMENT_DUMP = re.compile(
    rb"(?im)^(?:PATH|HOME|JAVA_HOME|MAVEN_OPTS|JAVA_TOOL_OPTIONS|SPRING_[A-Z0-9_]+)="
)
ENCODED_HOSTED_IDENTITY = re.compile(
    rb"(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{40,}\.git(?![A-Za-z0-9_.-])"
)
RAW_FINGERPRINT = re.compile(rb"(?i)\bsha256:[A-Za-z0-9+/=_-]{16,}\b")
CUCUMBER_SCENARIOS = re.compile(rb"(?m)^(\d+) scenarios? \(([^)]*)\)$")
CUCUMBER_STEPS = re.compile(rb"(?m)^(\d+) steps? \(([^)]*)\)$")
MAVEN_FINAL = re.compile(
    rb"(?m)^\[(?:INFO|WARNING|ERROR)\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)$"
)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def add(violations: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    violations.append(finding)


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        add(findings, label, "UTF8")
        return

    private_home = b"/" + b"home/"
    temporary_roots = [b"/" + b"tmp/", b"/" + b"var/" + b"tmp/"]
    other_filesystem_roots = [
        b"/" + b"srv/",
        b"/" + b"opt/",
        b"/" + b"data/",
        b"/" + b"root/",
    ]
    raw_capture_directory = b"target/" + b"req-repo-010-scheduled-reconciliation"
    localized_bind_text = "Indirizzo " .encode("utf-8") + "già in uso".encode("utf-8")
    checks = [
        ("PRIVATE_HOME_PATH", private_home in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in temporary_roots)),
        ("ABSOLUTE_FILESYSTEM_PATH", any(value in data for value in other_filesystem_roots)),
        ("RAW_TARGET_CAPTURE_DIRECTORY", raw_capture_directory in data),
        ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
        ("PHC_VALUE", PHC_VALUE.search(data) is not None),
        ("AUTHORIZATION_VALUE", AUTHORIZATION_VALUE.search(data) is not None),
        ("CREDENTIAL_ASSIGNMENT", CREDENTIAL_ASSIGNMENT.search(data) is not None),
        ("JDBC_URL", JDBC_URL.search(data) is not None),
        ("SQL_STATEMENT", SQL_STATEMENT.search(data) is not None),
        ("PRIVATE_OR_SSH_KEY_MATERIAL", PRIVATE_KEY.search(data) is not None or SSH_KEY.search(data) is not None),
        ("RAW_FINGERPRINT", RAW_FINGERPRINT.search(data) is not None),
        ("ENCODED_HOSTED_IDENTITY", ENCODED_HOSTED_IDENTITY.search(data) is not None),
        ("RAW_CLASSPATH", RAW_CLASSPATH.search(data) is not None),
        ("RAW_CHILD_COMMAND", RAW_PROCESS_INVOCATION.search(data) is not None),
        ("ENVIRONMENT_DUMP", ENVIRONMENT_DUMP.search(data) is not None),
        ("STACK_FRAME", STACK_FRAME.search(data) is not None),
        ("STACK_CAUSE", STACK_CAUSE.search(data) is not None),
        ("LOCALIZED_FAILURE_TEXT", localized_bind_text in data),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
    ]
    for rule, matched in checks:
        if matched:
            add(findings, label, rule)


def load_json(path: str, violations: list[dict[str, str]]) -> object:
    try:
        return json.loads((BASE / path).read_bytes())
    except (OSError, json.JSONDecodeError) as failure:
        add(violations, path, "JSON", str(failure))
        return {}


def status_totals(pattern: re.Pattern[bytes], data: bytes) -> dict[str, int]:
    result = {
        "runnerSummaries": 0,
        "total": 0,
        "passed": 0,
        "failed": 0,
        "skipped": 0,
        "undefined": 0,
    }
    for total, body in pattern.findall(data):
        result["runnerSummaries"] += 1
        result["total"] += int(total)
        for count, status in re.findall(
                rb"(\d+) (passed|failed|skipped|undefined|pending|ambiguous)", body):
            key = status.decode("ascii")
            if key in result:
                result[key] += int(count)
    return result


def log_summary(data: bytes) -> dict[str, object]:
    return {
        "build": "SUCCESS" if b"[INFO] BUILD SUCCESS" in data else
                 "FAILURE" if b"[INFO] BUILD FAILURE" in data else "UNKNOWN",
        "scenarios": status_totals(CUCUMBER_SCENARIOS, data),
        "steps": status_totals(CUCUMBER_STEPS, data),
        "mavenFinals": [list(map(int, match)) for match in MAVEN_FINAL.findall(data)],
    }


EXPECTED_LOG_SUMMARIES = {
    "01-scheduled-retry-red.log": {
        "build": "FAILURE",
        "scenarios": [1, 0, 1, 0, 0, 1],
        "steps": [38, 18, 1, 19, 0, 1],
        "mavenFinals": [[136, 1, 0, 135]],
    },
    "02-deadline-draining-red.log": {
        "build": "FAILURE",
        "scenarios": [1, 0, 1, 0, 0, 1],
        "steps": [56, 32, 1, 23, 0, 1],
        "mavenFinals": [[136, 1, 0, 135]],
    },
    "03-focused-req-repo-010.log": {
        "build": "SUCCESS",
        "scenarios": [1, 1, 0, 0, 0, 1],
        "steps": [56, 56, 0, 0, 0, 1],
        "mavenFinals": [[136, 0, 0, 135]],
    },
    "04-combined-regression.log": {
        "build": "SUCCESS",
        "scenarios": [7, 7, 0, 0, 0, 7],
        "steps": [224, 224, 0, 0, 0, 7],
        "mavenFinals": [[952, 0, 0, 945]],
    },
    "05-reactor-test-compile.log": {
        "build": "SUCCESS",
        "scenarios": [0, 0, 0, 0, 0, 0],
        "steps": [0, 0, 0, 0, 0, 0],
        "mavenFinals": [],
    },
    "06-affected-reactor-verify.log": {
        "build": "SUCCESS",
        "scenarios": [0, 0, 0, 0, 0, 0],
        "steps": [0, 0, 0, 0, 0, 0],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
        ],
    },
    "07-full-unfiltered-verify-attempt-1.log": {
        "build": "FAILURE",
        "scenarios": [172, 171, 1, 0, 0, 112],
        "steps": [2214, 2195, 1, 18, 0, 112],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
            [15237, 0, 1, 15065],
        ],
    },
    "08-full-unfiltered-verify-attempt-2.log": {
        "build": "FAILURE",
        "scenarios": [172, 171, 1, 0, 0, 112],
        "steps": [2214, 2204, 1, 9, 0, 112],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
            [15237, 0, 1, 15065],
        ],
    },
    "09-full-unfiltered-verify-attempt-3.log": {
        "build": "FAILURE",
        "scenarios": [172, 171, 1, 0, 0, 112],
        "steps": [2214, 2213, 1, 0, 0, 112],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
            [15237, 0, 1, 15065],
        ],
    },
    "10-full-unfiltered-verify-pass.log": {
        "build": "SUCCESS",
        "scenarios": [172, 172, 0, 0, 0, 112],
        "steps": [2214, 2214, 0, 0, 0, 112],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
            [15237, 0, 0, 15065],
        ],
    },
}


def compact_status(value: dict[str, int]) -> list[int]:
    return [
        value["total"], value["passed"], value["failed"], value["skipped"],
        value["undefined"], value["runnerSummaries"],
    ]


def validate_logs(violations: list[dict[str, str]]) -> None:
    full_names = {
        "07-full-unfiltered-verify-attempt-1.log",
        "08-full-unfiltered-verify-attempt-2.log",
        "09-full-unfiltered-verify-attempt-3.log",
        "10-full-unfiltered-verify-pass.log",
    }
    for name, expected in EXPECTED_LOG_SUMMARIES.items():
        data = (BASE / name).read_bytes()
        observed = log_summary(data)
        if observed["build"] != expected["build"]:
            add(violations, name, "BUILD_RESULT")
        if compact_status(observed["scenarios"]) != expected["scenarios"]:
            add(violations, name, "CUCUMBER_SCENARIOS")
        if compact_status(observed["steps"]) != expected["steps"]:
            add(violations, name, "CUCUMBER_STEPS")
        if observed["mavenFinals"] != expected["mavenFinals"]:
            add(violations, name, "MAVEN_FINALS")
        if name in full_names:
            marker = b"[INFO] Running works.magrathea.git.acceptance.ReqRepo010AcceptanceTest"
            start = data.find(marker)
            end = data.find(b"[INFO] Running ", start + len(marker)) if start >= 0 else -1
            segment = data[start:end if end >= 0 else len(data)] if start >= 0 else b""
            scenarios = status_totals(CUCUMBER_SCENARIOS, segment)
            steps = status_totals(CUCUMBER_STEPS, segment)
            if compact_status(scenarios) != [1, 1, 0, 0, 0, 1] or compact_status(steps) != [56, 56, 0, 0, 0, 1]:
                add(violations, name, "REQ_REPO_010_NOT_GREEN_IN_FULL_ATTEMPT")


def validate_red_receipts(violations: list[dict[str, str]]) -> None:
    first = load_json("scheduled-retry-red-receipt.json", violations)
    second = load_json("deadline-draining-red-receipt.json", violations)
    if not isinstance(first, dict) or not isinstance(second, dict):
        return
    if first.get("classification") != "MEANINGFUL_PRODUCTION_RED" or first.get("result") != "EXPECTED_RED_CONFIRMED":
        add(violations, "scheduled-retry-red-receipt.json", "CLASSIFICATION")
    if first.get("producerEvidence", {}).get("rawSha256") != "5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed":
        add(violations, "scheduled-retry-red-receipt.json", "RAW_SHA256")
    if first.get("semanticBinding", {}).get("undefinedSteps") != 0 or first.get("sourceBoundary", {}).get("productionChangedBeforeRed") is not False:
        add(violations, "scheduled-retry-red-receipt.json", "FULLY_BOUND_UNCHANGED_PRODUCTION")
    if second.get("classification") != "MEANINGFUL_PRODUCTION_DEADLINE_RED" or second.get("result") != "EXPECTED_RED_CONFIRMED":
        add(violations, "deadline-draining-red-receipt.json", "CLASSIFICATION")
    if second.get("producerEvidence", {}).get("rawSha256") != "6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c":
        add(violations, "deadline-draining-red-receipt.json", "RAW_SHA256")
    if second.get("producerEvidence", {}).get("producerReceiptSha256") != "825e82a942315862e17ac19f4457d9adfb468acf3e5a3cbf3a8114971ad595db":
        add(violations, "deadline-draining-red-receipt.json", "PRODUCER_RECEIPT_SHA256")
    if second.get("semanticBinding", {}).get("undefinedSteps") != 0 or second.get("semanticBinding", {}).get("safeProgressWasImpossible") is not True:
        add(violations, "deadline-draining-red-receipt.json", "FULLY_BOUND_DEADLINE_RED")
    if second.get("requirementsBeforeProductionCorrection", {}).get("gherkinAndArchitecturePrecededDeadlineProductionEdit") is not True:
        add(violations, "deadline-draining-red-receipt.json", "REQUIREMENTS_FIRST")


def validate_runtime_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("technical-runtime-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "technical-runtime-receipt.json", "OBJECT")
        return
    if value.get("result") != "PASS" or value.get("source", {}).get("commit") != EXPECTED_SOURCE["commit"] or value.get("source", {}).get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "technical-runtime-receipt.json", "SOURCE_OR_RESULT")
    boundary = value.get("runtimeBoundary", {})
    expected_boundary = {
        "readyEventsPublished": 1,
        "outerSubscriptionsStarted": 1,
        "cyclesStarted": 5,
        "cycle6AfterClose": 0,
        "maximumInFlightCycles": 1,
        "overlappingCycles": 0,
    }
    if any(boundary.get(key) != required for key, required in expected_boundary.items()):
        add(violations, "technical-runtime-receipt.json", "RUNTIME_BOUNDARY")
    timing = value.get("configuredTiming", {})
    if timing.get("acceptanceFixedDelayMilliseconds") != 3000 or timing.get("acceptanceMaximumCycleDurationMilliseconds") != 1000 or timing.get("timingThreadCap") != 1 or timing.get("timingQueueCap") != 1:
        add(violations, "technical-runtime-receipt.json", "TIMING")
    monotonic = value.get("monotonicRuntimeAssertions", {})
    bounds = monotonic.get("bounds", [])
    if len(bounds) != 6 or any(bound.get("result") != "PASS" for bound in bounds) or monotonic.get("exactMeasuredNanosecondsExported") is not False:
        add(violations, "technical-runtime-receipt.json", "MONOTONIC_BOUNDS")
    shared = value.get("sharedTerminalAndQuiescenceSemantics", {})
    required_true = [
        "perCycleMonoCache",
        "cacheConstructedInsideRepeatedDefer",
        "cacheRetainedSoleUpstreamSubscriptionAfterOutcomeCancellation",
        "independentQuiescenceSubscriberRemainedAttached",
        "monoWhenWaitedForOutcomeAndActualSourceQuiescence",
    ]
    required_false = [
        "timeoutCancellationTreatedAsSourceQuiescence",
        "fixedDelayStartedBeforeActualSourceQuiescence",
        "successorStartedBeforeQuiescencePlusFullDelay",
        "lateTerminalCouldEmitReadyAfterDeadline",
    ]
    if any(shared.get(key) is not True for key in required_true) or any(shared.get(key) is not False for key in required_false):
        add(violations, "technical-runtime-receipt.json", "CACHE_QUIESCENCE_SEMANTICS")
    if shared.get("actualSourceSubscriptionsPerCycle") != [1, 1, 1, 1, 1] or shared.get("totalActualSourceSubscriptions") != 5 or shared.get("duplicateSourceSubscriptions") != 0:
        add(violations, "technical-runtime-receipt.json", "SOURCE_SUBSCRIPTIONS")
    cycles = value.get("cycles", [])
    expected_cycles = [
        [1, 1, 1, 1, 2, 1, 0, 0, "CONTROLLED_FAILURE"],
        [2, 1, 1, 1, 2, 1, 1, 0, "SUCCESS"],
        [3, 1, 0, 0, 0, 0, 0, 0, "EMPTY"],
        [4, 1, 0, 0, 0, 0, 0, 1, "TIMED_OUT_DRAINING"],
        [5, 1, 0, 0, 0, 0, 0, 0, "EMPTY"],
    ]
    observed_cycles = [
        [cycle.get("cycle"), cycle.get("sourceSubscriptions"), cycle.get("candidates"),
         cycle.get("completionDelegations"), cycle.get("currentStableParentAuthorizations"),
         cycle.get("realJGitVerifications"), cycle.get("readyResults"),
         cycle.get("deadlineOutcomes"), cycle.get("outcome")]
        for cycle in cycles if isinstance(cycle, dict)
    ]
    if observed_cycles != expected_cycles:
        add(violations, "technical-runtime-receipt.json", "PER_CYCLE_TOTALS")
    totals = value.get("exactObservedTotals", {})
    expected_totals = {
        "candidates": 2,
        "completionDelegations": 2,
        "currentStableParentAuthorizations": 4,
        "realJGitVerifications": 2,
        "realCompletionDelegations": 1,
        "readyResults": 1,
        "deadlineOutcomes": 1,
        "deadlineOutcomeCycle": 4,
        "sourceSubscriptions": 5,
        "cycles": 5,
        "overlaps": 0,
    }
    if any(totals.get(key) != required for key, required in expected_totals.items()):
        add(violations, "technical-runtime-receipt.json", "EXACT_TOTALS")
    durable = value.get("durableFinalTotals", {})
    if durable.get("repositoryAggregates") != 1 or durable.get("stableSiblingReservations") != 1 or durable.get("creatorDirectRepositoryGrants") != 2 or durable.get("completedRevision2CreationWalRows") != 1 or durable.get("uuidAddressedHostedRepositories") != 1 or durable.get("committedAndEmittedReadyResults") != 1 or durable.get("hostedRefsObjectsAndBytesUnchanged") is not True:
        add(violations, "technical-runtime-receipt.json", "DURABLE_TOTALS")
    exclusions = value.get("excludedEffects", {})
    if not exclusions or any(observed != 0 for observed in exclusions.values()):
        add(violations, "technical-runtime-receipt.json", "EXCLUDED_EFFECTS")
    shutdown = value.get("shutdown", {})
    expected_shutdown_true = [
        "contextClosedWhileWaitingAfterCycle5", "pendingCycle6Cancelled",
        "outerSubscriptionDisposed", "timingSchedulerDisposed",
        "allContextSchedulersDisposed",
    ]
    expected_shutdown_false = [
        "cycle6OrLaterObserved", "successfulOutcomeAfterClose",
        "schedulerThreadLeakObserved", "catalogOrJGitHandleLeakObserved",
        "installationLockLeakObserved", "descendantProcessLeakObserved",
    ]
    if any(shutdown.get(key) is not True for key in expected_shutdown_true) or any(shutdown.get(key) is not False for key in expected_shutdown_false):
        add(violations, "technical-runtime-receipt.json", "SHUTDOWN")
    semantics = value.get("sourceSemantics", {})
    if semantics.get("lifecycleSha256") != "3cfb982b6646738bd646fd8b4a4adff05fc7dee0851fca99eb8f2116d95812c3" or set(semantics.get("constructs", [])) != {"Mono.defer", "materialize", "Mono.cache", "timeout", "Mono.when", "Mono.delay", "repeat"}:
        add(violations, "technical-runtime-receipt.json", "SOURCE_SEMANTICS")
    inventory = value.get("sourceInventory", [])
    if len(inventory) != 13 or len({item.get("path") for item in inventory if isinstance(item, dict)}) != 13:
        add(violations, "technical-runtime-receipt.json", "SOURCE_INVENTORY")
    coverage = value.get("coverage", {})
    if coverage.get("cleanCommandRun") is not False or coverage.get("freshCoverageRunPerformed") is not False or coverage.get("coverageClaimMade") is not False or coverage.get("status") != "PENDING_JAVA_COVERAGE_TOOL":
        add(violations, "technical-runtime-receipt.json", "COVERAGE_BOUNDARY")


def validate_acceptance_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json("acceptance-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "acceptance-receipt.json", "OBJECT")
        return
    source = value.get("source", {})
    if source.get("commit") != EXPECTED_SOURCE["commit"] or source.get("tree") != EXPECTED_SOURCE["tree"]:
        add(violations, "acceptance-receipt.json", "SOURCE_BOUNDARY")
    expected = {
        "declaredStatusUnchanged": True,
        "commitCreated": False,
        "productionBytecodeChangedByThisTask": False,
        "datasetRecordingRequested": False,
        "datasetWriterStatus": "NOT_APPLICABLE_STORY_DRIVEN",
    }
    for key, required in expected.items():
        candidate = source.get(key) if key == "declaredStatusUnchanged" else value.get(key)
        if candidate != required:
            add(violations, "acceptance-receipt.json", key.upper())
    verification = value.get("currentVerification", [])
    expected_results = [
        [1, "focused-req-repo-010", 0, "PASS"],
        [2, "combined-repository-and-catalog-regression", 0, "PASS"],
        [3, "reactor-test-compile", 0, "PASS"],
        [4, "affected-reactor-verify", 0, "PASS"],
        [5, "full-unfiltered-reactor-verify-attempt-1", 1, "BUILD_ENVIRONMENT_FAILURE"],
        [6, "full-unfiltered-reactor-verify-attempt-2", 1, "BROWSER_HARNESS_FAILURE"],
        [7, "full-unfiltered-reactor-verify-attempt-3", 1, "BROWSER_HARNESS_FAILURE"],
        [8, "full-unfiltered-reactor-verify-pass", 0, "PASS"],
    ]
    observed_results = [
        [entry.get("executionSequence"), entry.get("id"), entry.get("exitCode"), entry.get("result")]
        for entry in verification if isinstance(entry, dict)
    ]
    if observed_results != expected_results:
        add(violations, "acceptance-receipt.json", "VERIFICATION_SEQUENCE")
    if any(entry.get("productionRed") is not False for entry in verification[4:7]):
        add(violations, "acceptance-receipt.json", "UNRELATED_FAILURE_CLASSIFICATION")
    final = verification[-1] if verification else {}
    if final.get("cucumber", {}).get("scenarios", {}).get("passed") != 172 or final.get("cucumber", {}).get("steps", {}).get("passed") != 2214 or final.get("mavenTests") != {"total": 15416, "failures": 0, "errors": 0, "skipped": 15065, "nonSkipped": 351}:
        add(violations, "acceptance-receipt.json", "FINAL_TOTALS")
    coverage = value.get("coverageEvidence", {})
    if coverage.get("cleanCommandRun") is not False or coverage.get("coverageRunPerformed") is not False or coverage.get("coverageClaimMade") is not False or coverage.get("status") != "PENDING_JAVA_COVERAGE_TOOL":
        add(violations, "acceptance-receipt.json", "COVERAGE_BOUNDARY")
    ancestry = value.get("concurrentOutOfScopeAncestry", {})
    if ancestry.get("commit") != "2da9a07a88a9766bb0b29fd8f26d7d49505f7c99" or ancestry.get("usedAsEvidence") is not False:
        add(violations, "acceptance-receipt.json", "OUT_OF_SCOPE_ANCESTRY")
    provenance = value.get("implementationProvenance", {})
    if provenance.get("implementationPromptVersion") != "bdd-java-story-driven-v6" or provenance.get("workflowName") != "bdd-java" or provenance.get("captureMode") != "UNAVAILABLE":
        add(violations, "acceptance-receipt.json", "IMPLEMENTATION_PROVENANCE")
    if set(value.get("filesChanged", [])) != EXPECTED_CHANGED_PATHS:
        add(violations, "acceptance-receipt.json", "EXACT_CHANGED_PATHS")
    git_check = value.get("gitDiffCheck", {})
    if git_check.get("result") != "PASS" or git_check.get("ignoredLogsForceStaged") is not True or git_check.get("allBundleFilesUnstagedAfterCheck") is not True or git_check.get("unexpectedPathCount") != 0:
        add(violations, "acceptance-receipt.json", "GIT_DIFF_CHECK")


def validate_sanitization_report(violations: list[dict[str, str]]) -> None:
    value = load_json("sanitization-report.json", violations)
    if not isinstance(value, dict):
        add(violations, "sanitization-report.json", "OBJECT")
        return
    logs = value.get("logs", [])
    totals = value.get("totals", {})
    if len(logs) != 10 or totals.get("inputLfLines") != 23131 or totals.get("inputLfLines") != totals.get("outputLfLines"):
        add(violations, "sanitization-report.json", "LINE_PRESERVATION")
    scan = value.get("postSanitizationLogScan", {})
    if scan.get("result") != "PASS" or scan.get("findingCount") != 0 or scan.get("filesScanned") != 10:
        add(violations, "sanitization-report.json", "POST_SCAN")
    for item in logs:
        if not isinstance(item, dict):
            add(violations, "sanitization-report.json", "LOG_OBJECT")
            continue
        path = BASE / str(item.get("path", ""))
        if not path.is_file():
            add(violations, "sanitization-report.json", "LOG_PRESENT")
            continue
        data = path.read_bytes()
        if item.get("inputLfLines") != item.get("outputLfLines") or item.get("outputSha256") != sha256(data) or item.get("outputBytes") != len(data) or item.get("outputLfLines") != data.count(b"\n"):
            add(violations, "sanitization-report.json", "LOG_BINDING", item.get("path", ""))


def validate_chronology(violations: list[dict[str, str]]) -> None:
    data = (BASE / "chronology.md").read_text(encoding="utf-8")
    required = [
        "5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed",
        "6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c",
        "825e82a942315862e17ac19f4457d9adfb468acf3e5a3cbf3a8114971ad595db",
        EXPECTED_SOURCE["commit"],
        "datasetRecordingRequested`: `false",
        "datasetWriterStatus`: `NOT_APPLICABLE_STORY_DRIVEN",
    ]
    if any(item not in data for item in required):
        add(violations, "chronology.md", "REQUIRED_CHRONOLOGY_BINDING")


def main() -> int:
    violations: list[dict[str, str]] = []
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError) as failure:
        receipt = {
            "schemaVersion": 1,
            "result": "FAIL",
            "manifestSha256": "UNAVAILABLE" if not MANIFEST_PATH.exists() else sha256(MANIFEST_PATH.read_bytes()),
            "violations": [{"path": "manifest.json", "rule": "JSON", "detail": str(failure)}],
        }
        print(json.dumps(receipt, indent=2, sort_keys=True))
        return 1

    if manifest.get("schemaVersion") != 1:
        add(violations, "manifest.json", "SCHEMA_VERSION")
    if manifest.get("source") != EXPECTED_SOURCE:
        add(violations, "manifest.json", "SOURCE_BOUNDARY")
    if manifest.get("excludedSelfReferentialFiles") != EXPECTED_EXCLUSIONS:
        add(violations, "manifest.json", "EXCLUSION_SET")

    entries = manifest.get("entries")
    if not isinstance(entries, list):
        entries = []
        add(violations, "manifest.json", "ENTRIES_ARRAY")
    paths = [entry.get("path") for entry in entries if isinstance(entry, dict)]
    if paths != EXPECTED_PAYLOADS:
        add(violations, "manifest.json", "EXACT_PAYLOAD_SET")
    if paths != sorted(paths) or len(paths) != len(set(paths)):
        add(violations, "manifest.json", "SORTED_UNIQUE_PATHS")

    actual_names = {path.name for path in BASE.iterdir() if path.is_file()}
    permitted_names = set(EXPECTED_PAYLOADS + EXPECTED_EXCLUSIONS)
    unexpected = sorted(actual_names - permitted_names)
    if unexpected:
        add(violations, "manifest.json", "UNEXPECTED_BUNDLE_FILES", ",".join(unexpected))

    scan_findings: list[dict[str, str]] = []
    for entry in entries:
        if not isinstance(entry, dict):
            add(violations, "manifest.json", "ENTRY_OBJECT")
            continue
        relative = entry.get("path")
        if not isinstance(relative, str):
            add(violations, "manifest.json", "ENTRY_PATH")
            continue
        pure = PurePosixPath(relative)
        if pure.is_absolute() or ".." in pure.parts or relative in EXPECTED_EXCLUSIONS:
            add(violations, relative, "SAFE_BOUNDED_PATH")
            continue
        path = BASE / relative
        if not path.is_file() or path.is_symlink():
            add(violations, relative, "REGULAR_FILE_PRESENT")
            continue
        data = path.read_bytes()
        actual = {"sha256": sha256(data), "bytes": len(data), "lines": data.count(b"\n")}
        for key, observed in actual.items():
            if entry.get(key) != observed:
                add(violations, relative, key.upper())
        scan_text(relative, data, scan_findings)

    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)
    validate_logs(violations)
    validate_red_receipts(violations)
    validate_runtime_receipt(violations)
    validate_acceptance_receipt(violations)
    validate_sanitization_report(violations)
    validate_chronology(violations)

    canonical_entries = json.dumps(
        entries, ensure_ascii=False, separators=(",", ":"), sort_keys=True
    ).encode("utf-8")
    receipt = {
        "schemaVersion": 1,
        "result": "PASS" if not violations else "FAIL",
        "manifestPath": "manifest.json",
        "manifestSha256": sha256(manifest_bytes),
        "entryCount": len(entries),
        "entriesDigest": sha256(canonical_entries),
        "exactPayloadSetMatched": paths == EXPECTED_PAYLOADS,
        "sourceBoundaryMatched": manifest.get("source") == EXPECTED_SOURCE,
        "sanitizationScan": {
            "filesScanned": len(entries) + 1,
            "findingCount": len(scan_findings),
            "result": "PASS" if not scan_findings else "FAIL",
        },
        "semanticReceiptChecks": {
            "acceptanceReceipt": "PASS" if not any(v["path"] == "acceptance-receipt.json" for v in violations) else "FAIL",
            "chronology": "PASS" if not any(v["path"] == "chronology.md" for v in violations) else "FAIL",
            "deadlineDrainingRedReceipt": "PASS" if not any(v["path"] == "deadline-draining-red-receipt.json" for v in violations) else "FAIL",
            "freshLogs": "PASS" if not any(v["path"] in EXPECTED_LOG_SUMMARIES for v in violations) else "FAIL",
            "sanitizationReport": "PASS" if not any(v["path"] == "sanitization-report.json" for v in violations) else "FAIL",
            "scheduledRetryRedReceipt": "PASS" if not any(v["path"] == "scheduled-retry-red-receipt.json" for v in violations) else "FAIL",
            "technicalRuntimeReceipt": "PASS" if not any(v["path"] == "technical-runtime-receipt.json" for v in violations) else "FAIL",
        },
        "violations": violations,
    }
    print(json.dumps(receipt, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
