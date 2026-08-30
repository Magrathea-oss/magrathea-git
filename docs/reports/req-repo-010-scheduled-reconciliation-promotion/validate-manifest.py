#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-010 post-promotion evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from pathlib import Path, PurePosixPath

BASE = Path(__file__).resolve().parent
ROOT = BASE.parents[2]
MANIFEST_PATH = BASE / "manifest.json"
EXPECTED_SOURCE = {
    "commit": "ad859e07d971afaca83925cb3aacc2d4f2d56494",
    "tree": "79370802e184648eff31abb468c3a6aeae093ae7",
}
EXPECTED_PAYLOADS = sorted([
    "01-focused-req-repo-010.log",
    "02-combined-regression.log",
    "03-reactor-test-compile.log",
    "04-affected-reactor-verify.log",
    "05-full-unfiltered-verify-attempt-1.log",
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

CURRENT_HASHES = {
    "docs/baseline-repository-scheduled-single-candidate-reconciliation-receipt.md":
        "470edfb9525dac26b7e65d977bcb893a3c06d8ccf28adb5d900b37f09555da1d",
    "src/test/resources/features/repository-creation-and-browsing.feature":
        "9f8dec2a1906695ebd8196e6b7198dde190f0be60f5e95b39ba0eecf2cde0b2a",
    "src/test/resources/features/README.md":
        "139b0971f1bce84ba7edfbefa559cf97ca73740a22db9727bf4b4885893fcd78",
    "acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqRepo010AcceptanceTest.java":
        "dd821fb6a7c20140ce0ded021a97ef55c2298535399bd8c42a2d053fc6cb5700",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo010/acceptance/ScheduledVanillaRepositoryReconciliationHarness.java":
        "e4efce1c0a323ba04ba8ad0e75e609b5f018297852062e0287fa5d5f87aecfd7",
    "acceptance-tests/src/test/java/works/magrathea/git/reqrepo010/acceptance/ScheduledVanillaRepositoryReconciliationSteps.java":
        "1c8504589eb82d8e9019e4df18d6c68ecbf5fe87ded6604bab0721b9f4cdac32",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java":
        "cc7fd7fc40991f862e85f3ada2325b1ee620f6e1dd7f9b9020b7042a5f7fb072",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationProperties.java":
        "e07907fe19a548d9ba6beeb0ad9386c02614b8d3aae5189c9645b96c04ca1488",
    "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/VanillaRepositoryStartupReconciliationLifecycle.java":
        "3cfb982b6646738bd646fd8b4a4adff05fc7dee0851fca99eb8f2116d95812c3",
    "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/VanillaRepositoryStartupReconciler.java":
        "8a00c19ec015c3be7c5852034de9e647cd56d0b94fb4b4e9aea1681d05d8103c",
    "namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.java":
        "2f5baa1818bb43ba308ce1e5710bace8c8fbe196644ef0379f688ee6b26b6f36",
    "namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/PendingOnlineVanillaRepositoryReconciliationPort.java":
        "2a4417976167e315d6f65bee9bb6d0e2b009a67887b60202fccc3002ad134382",
}
PRODUCTION_HASHES = {
    path: digest for path, digest in CURRENT_HASHES.items()
    if path.startswith("bootstrap-application/src/main/java/")
    or path.startswith("namespace-catalog-reactive-")
}
HISTORICAL_HASHES = {
    "docs/reports/req-repo-010-scheduled-reconciliation/manifest.json":
        "54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae",
    "docs/reports/req-repo-010-scheduled-reconciliation/scheduled-retry-red-receipt.json":
        "9287db9d9eade87ad60267894eacb3959f1ab9e0c39e7f113b01bf3b4fd26d17",
    "docs/reports/req-repo-010-scheduled-reconciliation/deadline-draining-red-receipt.json":
        "516eba9021364f1d13e5f3174e630d1d91d74815477c87e0c4053e909ec49d6d",
    "docs/reports/req-repo-010-scheduled-reconciliation/01-scheduled-retry-red.log":
        "7dee74e7317c4fc6db8afa7f79365a897c25964630d63699cbb78c55301dc856",
    "docs/reports/req-repo-010-scheduled-reconciliation/02-deadline-draining-red.log":
        "00eb99c4ba0082d00ea81975c406998972d61ba043c7aa9f8300f37a3469c437",
    "docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/manifest.json":
        "ac93b561c414774e8c5db1d896e331b718679946f73f4540936011e945b16ff7",
}
TARGET_REFERENCE = b"req-repo-010-scheduled-reconciliation-promotion"

TRAILING_WHITESPACE = re.compile(rb"[ \t]+(?=\n|\Z)")
UUID_LITERAL = re.compile(
    rb"(?i)(?<![0-9a-f])[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}(?![0-9a-f])"
)
PHC_VALUE = re.compile(rb"\$(?:argon2(?:id|i|d)|2[aby]|scrypt)\$[^\s]+", re.I)
AUTHORIZATION_VALUE = re.compile(
    rb"(?i)authorization\s*:\s*(?:basic|bearer)\s+(?!<AUTHORIZATION_VALUE_REDACTED>)[^\s,;]+"
)
CREDENTIAL_ASSIGNMENT = re.compile(
    rb"(?i)(?:password|passwd|client_secret|api[-_]?key)\s*[=:]\s*(?!<CREDENTIAL_VALUE_REDACTED>)[^\s,;]+"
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
    rb"(?i)(?:surefire\.test\.class\.path|java\.class\.path|child classpath)\s*[=:]\s*(?!<RAW_CLASSPATH_REDACTED>)\S+"
)
RAW_PROCESS_INVOCATION = re.compile(
    rb"(?im)^\s*(?:command|child command|argument vector|process invocation)\s*[=:]\s*(?!<PROCESS_INVOCATION_REDACTED>)[^\n]+$"
)
RAW_BUILD_SCRIPT = re.compile(rb"(?m)^> .+$")
QUOTED_RAW_INVOCATION = re.compile(
    b'"(?:git-' + b'(?:upload|receive)-pack|sh\\s+-c)\\b[^"\\r\\n]*"', re.I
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

EXPECTED_LOG_SUMMARIES = {
    "01-focused-req-repo-010.log": {
        "scenarios": [1, 1, 0, 0, 0, 1],
        "steps": [56, 56, 0, 0, 0, 1],
        "mavenFinals": [[136, 0, 0, 135]],
    },
    "02-combined-regression.log": {
        "scenarios": [7, 7, 0, 0, 0, 7],
        "steps": [224, 224, 0, 0, 0, 7],
        "mavenFinals": [[952, 0, 0, 945]],
    },
    "03-reactor-test-compile.log": {
        "scenarios": [0, 0, 0, 0, 0, 0],
        "steps": [0, 0, 0, 0, 0, 0],
        "mavenFinals": [],
    },
    "04-affected-reactor-verify.log": {
        "scenarios": [0, 0, 0, 0, 0, 0],
        "steps": [0, 0, 0, 0, 0, 0],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
        ],
    },
    "05-full-unfiltered-verify-attempt-1.log": {
        "scenarios": [172, 172, 0, 0, 0, 112],
        "steps": [2214, 2214, 0, 0, 0, 112],
        "mavenFinals": [
            [6, 0, 0, 0], [23, 0, 0, 0], [113, 0, 0, 0],
            [7, 0, 0, 0], [3, 0, 0, 0], [27, 0, 0, 0],
            [15237, 0, 0, 15065],
        ],
    },
}


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def add(violations: list[dict[str, str]], path: str, rule: str, detail: str = "") -> None:
    finding = {"path": path, "rule": rule}
    if detail:
        finding["detail"] = detail
    violations.append(finding)


def read_bytes(relative: str, violations: list[dict[str, str]]) -> bytes:
    try:
        return (ROOT / relative).read_bytes()
    except OSError:
        add(violations, relative, "READ")
        return b""


def load_json_at(path: Path, label: str, violations: list[dict[str, str]]) -> object:
    try:
        return json.loads(path.read_bytes())
    except (OSError, json.JSONDecodeError):
        add(violations, label, "JSON")
        return {}


def scan_text(label: str, data: bytes, findings: list[dict[str, str]]) -> None:
    try:
        data.decode("utf-8", errors="strict")
    except UnicodeDecodeError:
        add(findings, label, "UTF8")
        return

    private_home = b"/" + b"home/"
    temporary_roots = [b"/" + b"tmp/", b"/" + b"var/" + b"tmp/"]
    private_roots = [
        b"/" + b"srv/", b"/" + b"opt/", b"/" + b"data/", b"/" + b"root/",
    ]
    checks = [
        ("PRIVATE_HOME_PATH", private_home in data),
        ("TEMPORARY_ROOT_PATH", any(value in data for value in temporary_roots)),
        ("ABSOLUTE_PRIVATE_PATH", any(value in data for value in private_roots)),
        ("UUID_LITERAL", UUID_LITERAL.search(data) is not None),
        ("PHC_VALUE", PHC_VALUE.search(data) is not None),
        ("AUTHORIZATION_VALUE", AUTHORIZATION_VALUE.search(data) is not None),
        ("CREDENTIAL_ASSIGNMENT", CREDENTIAL_ASSIGNMENT.search(data) is not None),
        ("JDBC_URL", JDBC_URL.search(data) is not None),
        ("RAW_PERSISTENCE_STATEMENT", SQL_STATEMENT.search(data) is not None),
        ("PRIVATE_OR_SSH_KEY_MATERIAL", PRIVATE_KEY.search(data) is not None or SSH_KEY.search(data) is not None),
        ("RAW_FINGERPRINT", RAW_FINGERPRINT.search(data) is not None),
        ("ENCODED_HOSTED_IDENTITY", ENCODED_HOSTED_IDENTITY.search(data) is not None),
        ("RAW_CLASSPATH", RAW_CLASSPATH.search(data) is not None),
        ("RAW_PROCESS_INVOCATION", RAW_PROCESS_INVOCATION.search(data) is not None),
        ("RAW_BUILD_SCRIPT", RAW_BUILD_SCRIPT.search(data) is not None),
        ("QUOTED_RAW_INVOCATION", QUOTED_RAW_INVOCATION.search(data) is not None),
        ("ENVIRONMENT_DUMP", ENVIRONMENT_DUMP.search(data) is not None),
        ("STACK_FRAME", STACK_FRAME.search(data) is not None),
        ("STACK_CAUSE", STACK_CAUSE.search(data) is not None),
        ("ANSI", b"\x1b" in data),
        ("CARRIAGE_RETURN", b"\r" in data),
        ("TRAILING_WHITESPACE", TRAILING_WHITESPACE.search(data) is not None),
    ]
    for rule, matched in checks:
        if matched:
            add(findings, label, rule)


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


def compact_status(value: dict[str, int]) -> list[int]:
    return [
        value["total"], value["passed"], value["failed"], value["skipped"],
        value["undefined"], value["runnerSummaries"],
    ]


def validate_logs(violations: list[dict[str, str]]) -> None:
    for name, expected in EXPECTED_LOG_SUMMARIES.items():
        data = (BASE / name).read_bytes()
        if b"[INFO] BUILD SUCCESS" not in data or b"[INFO] BUILD FAILURE" in data:
            add(violations, name, "BUILD_RESULT")
        if compact_status(status_totals(CUCUMBER_SCENARIOS, data)) != expected["scenarios"]:
            add(violations, name, "CUCUMBER_SCENARIOS")
        if compact_status(status_totals(CUCUMBER_STEPS, data)) != expected["steps"]:
            add(violations, name, "CUCUMBER_STEPS")
        observed_finals = [list(map(int, match)) for match in MAVEN_FINAL.findall(data)]
        if observed_finals != expected["mavenFinals"]:
            add(violations, name, "MAVEN_FINALS")

    marker = b"[INFO] Running works.magrathea.git.acceptance.ReqRepo010AcceptanceTest"
    current_tag = (
        b"@REQ-REPO-010 @functional-requirement @non-functional-requirement "
        b"@implemented-and-validated"
    )
    gate_step = b"requireStatusGateRemainsHonest()"
    for name in ["01-focused-req-repo-010.log", "05-full-unfiltered-verify-attempt-1.log"]:
        data = (BASE / name).read_bytes()
        start = data.find(marker)
        end = data.find(b"[INFO] Running ", start + len(marker)) if start >= 0 else -1
        segment = data[start:end if end >= 0 else len(data)] if start >= 0 else b""
        if current_tag not in segment or gate_step not in segment:
            add(violations, name, "CURRENT_STATUS_GATE_BINDING")
        if compact_status(status_totals(CUCUMBER_SCENARIOS, segment)) != [1, 1, 0, 0, 0, 1]:
            add(violations, name, "REQ_REPO_010_SCENARIO_TOTAL")
        if compact_status(status_totals(CUCUMBER_STEPS, segment)) != [56, 56, 0, 0, 0, 1]:
            add(violations, name, "REQ_REPO_010_STEP_TOTAL")


def extract_scenario_body(feature: bytes) -> bytes:
    start_marker = (
        b"  Scenario: Recover one pending VANILLA creation through serial fixed-delay reconciliation\n"
    )
    next_marker = b"\n  @REQ-REPO-007 "
    start = feature.index(start_marker)
    end = feature.index(next_marker, start)
    return feature[start:end]


def validate_external_bindings(violations: list[dict[str, str]]) -> None:
    for relative, expected in {**CURRENT_HASHES, **HISTORICAL_HASHES}.items():
        data = read_bytes(relative, violations)
        if data and sha256(data) != expected:
            add(violations, relative, "SHA256")

    feature_path = "src/test/resources/features/repository-creation-and-browsing.feature"
    feature = read_bytes(feature_path, violations)
    current_tag = (
        b"  @REQ-REPO-010 @functional-requirement @non-functional-requirement "
        b"@implemented-and-validated\n"
    )
    if feature.count(current_tag) != 1:
        add(violations, feature_path, "CURRENT_EFFECTIVE_TAG")
    try:
        body = extract_scenario_body(feature)
    except ValueError:
        add(violations, feature_path, "SCENARIO_BODY")
    else:
        if len(body) != 16158 or body.count(b"\n") != 91 or sha256(body) != "a6d232fcfe631856882616afa6db7e3f963639563f442bbc7bf0749beb5f8618":
            add(violations, feature_path, "SCENARIO_BODY_CONTINUITY")

    index_path = "src/test/resources/features/README.md"
    index = read_bytes(index_path, violations)
    required_index_lines = [
        b"- **21 feature files**",
        b"- **144 unique requirements**",
        b"- **131 functional-tagged / 122 non-functional-tagged requirements**",
        b"- **218 concrete cases**",
        b"- **114 `@implemented-and-validated`**",
        b"- **5 `@implemented-not-e2e-validated`**",
        b"- **8 `@partial`**",
        b"- **1 `@placeholder`**",
        b"- **16 `@not-implemented`**",
        b"- **0 `@needs-review`**",
    ]
    if any(line not in index for line in required_index_lines):
        add(violations, index_path, "INVENTORY_BINDING")

    technical_manifest_path = ROOT / "docs/reports/req-repo-010-scheduled-reconciliation/manifest.json"
    technical = load_json_at(technical_manifest_path, "historical-technical-manifest", violations)
    expected_red = {
        "scheduledRetryRawSha256": "5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed",
        "deadlineDrainingRawSha256": "6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c",
        "deadlineProducerReceiptSha256": "825e82a942315862e17ac19f4457d9adfb468acf3e5a3cbf3a8114971ad595db",
    }
    if not isinstance(technical, dict):
        add(violations, "historical-technical-manifest", "OBJECT")
    else:
        source = technical.get("requirementSource", {})
        if source.get("requirementId") != "REQ-REPO-010" or source.get("declaredStatus") != "not-implemented":
            add(violations, "historical-technical-manifest", "PRE_PROMOTION_STATUS")
        if technical.get("historicalRedAuthority") != expected_red:
            add(violations, "historical-technical-manifest", "RED_AUTHORITY")

    first = load_json_at(
        ROOT / "docs/reports/req-repo-010-scheduled-reconciliation/scheduled-retry-red-receipt.json",
        "scheduled-retry-red-receipt", violations)
    second = load_json_at(
        ROOT / "docs/reports/req-repo-010-scheduled-reconciliation/deadline-draining-red-receipt.json",
        "deadline-draining-red-receipt", violations)
    if not isinstance(first, dict) or first.get("classification") != "MEANINGFUL_PRODUCTION_RED" or first.get("result") != "EXPECTED_RED_CONFIRMED" or first.get("producerEvidence", {}).get("rawSha256") != expected_red["scheduledRetryRawSha256"]:
        add(violations, "scheduled-retry-red-receipt", "BINDING")
    if not isinstance(second, dict) or second.get("classification") != "MEANINGFUL_PRODUCTION_DEADLINE_RED" or second.get("result") != "EXPECTED_RED_CONFIRMED" or second.get("producerEvidence", {}).get("rawSha256") != expected_red["deadlineDrainingRawSha256"] or second.get("producerEvidence", {}).get("producerReceiptSha256") != expected_red["deadlineProducerReceiptSha256"]:
        add(violations, "deadline-draining-red-receipt", "BINDING")

    runtime = load_json_at(
        ROOT / "docs/reports/req-repo-010-scheduled-reconciliation/technical-runtime-receipt.json",
        "technical-runtime-receipt", violations)
    historical_inventory = {}
    if isinstance(runtime, dict):
        historical_inventory = {
            item.get("path"): item.get("sha256")
            for item in runtime.get("sourceInventory", []) if isinstance(item, dict)
        }
    for path, digest in PRODUCTION_HASHES.items():
        if historical_inventory.get(path) != digest:
            add(violations, path, "PRODUCTION_HASH_CONTINUITY")

    relevant_precondition_sources = [
        path for path in CURRENT_HASHES
        if path != "docs/baseline-repository-scheduled-single-candidate-reconciliation-receipt.md"
    ]
    observed_references = sum(
        read_bytes(path, violations).count(TARGET_REFERENCE)
        for path in relevant_precondition_sources
    )
    if observed_references != 0:
        add(violations, "source-boundary", "TARGET_PRECONDITION_REFERENCE")


def validate_receipt(violations: list[dict[str, str]]) -> None:
    value = load_json_at(BASE / "promotion-receipt.json", "promotion-receipt.json", violations)
    if not isinstance(value, dict):
        add(violations, "promotion-receipt.json", "OBJECT")
        return
    if value.get("result") != "PASS" or value.get("evidenceClass") != "POST_PROMOTION_TECHNICAL_VERIFICATION":
        add(violations, "promotion-receipt.json", "RESULT")
    source = value.get("source", {})
    expected_source = {
        **EXPECTED_SOURCE,
        "cleanAtAdmission": True,
        "sourceTreeUnchangedDuringVerification": True,
        "cleanGoalRun": False,
        "commitCreated": False,
    }
    if source != expected_source:
        add(violations, "promotion-receipt.json", "SOURCE")

    review = value.get("reviewBoundary", {})
    pre = review.get("prePromotionVerdict", {})
    final = review.get("finalSameRevisionReview", {})
    if pre.get("result") != "PASS" or pre.get("source") != "DELEGATED_INPUT" or pre.get("selfIssuedByThisAgent") is not False or pre.get("reviewArtifactSuppliedToThisAgent") is not False:
        add(violations, "promotion-receipt.json", "PRE_PROMOTION_REVIEW_BOUNDARY")
    if final.get("status") != "PENDING" or final.get("requiredRevision") != EXPECTED_SOURCE["commit"] or final.get("requiredTree") != EXPECTED_SOURCE["tree"]:
        add(violations, "promotion-receipt.json", "FINAL_REVIEW_BOUNDARY")

    promotion = value.get("promotionBoundary", {})
    if promotion.get("productionPathChanges") != 0 or promotion.get("scenarioTitleBodyAndTablesUnchanged") is not True or promotion.get("scenarioBodySha256BeforeAndAfter") != "a6d232fcfe631856882616afa6db7e3f963639563f442bbc7bf0749beb5f8618" or promotion.get("declaredStatusBefore") != "not-implemented" or promotion.get("declaredStatusAfter") != "implemented-and-validated":
        add(violations, "promotion-receipt.json", "PROMOTION_BOUNDARY")

    current = value.get("currentRequirementSource", {})
    if current.get("featureSha256") != CURRENT_HASHES["src/test/resources/features/repository-creation-and-browsing.feature"] or current.get("effectiveTag") != "implemented-and-validated" or current.get("featureIndexSha256") != CURRENT_HASHES["src/test/resources/features/README.md"]:
        add(violations, "promotion-receipt.json", "CURRENT_REQUIREMENT_SOURCE")

    inventory = value.get("inventory", {})
    expected_inventory = {
        "features": 21,
        "uniqueRequirements": 144,
        "concreteCases": 218,
        "functionalTaggedRequirements": 131,
        "nonFunctionalTaggedRequirements": 122,
        "featureIndexRowsMatched": 21,
    }
    if any(inventory.get(key) != expected for key, expected in expected_inventory.items()):
        add(violations, "promotion-receipt.json", "INVENTORY_TOTALS")
    expected_statuses = {
        "implemented-and-validated": 114,
        "implemented-not-e2e-validated": 5,
        "partial": 8,
        "placeholder": 1,
        "not-implemented": 16,
        "needs-review": 0,
    }
    if inventory.get("statuses") != expected_statuses or inventory.get("selfIssuedParserVerdict") is not False:
        add(violations, "promotion-receipt.json", "INVENTORY_BOUNDARY")

    gate = value.get("statusGateProof", {})
    historical = gate.get("historicalTechnicalManifest", {})
    first = gate.get("scheduledRetryRed", {})
    second = gate.get("deadlineDrainingRed", {})
    if gate.get("freshFocusedStatusGateStepPassed") is not True or gate.get("currentImplementedTagAndFeatureHashCheckedByAcceptanceHarness") is not True:
        add(violations, "promotion-receipt.json", "FRESH_STATUS_GATE")
    if historical.get("sha256") != HISTORICAL_HASHES["docs/reports/req-repo-010-scheduled-reconciliation/manifest.json"] or historical.get("requirementSourceDeclaredStatus") != "not-implemented":
        add(violations, "promotion-receipt.json", "HISTORICAL_MANIFEST")
    if first.get("bound") is not True or first.get("receiptSha256") != HISTORICAL_HASHES["docs/reports/req-repo-010-scheduled-reconciliation/scheduled-retry-red-receipt.json"] or first.get("rawCaptureSha256") != "5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed":
        add(violations, "promotion-receipt.json", "SCHEDULED_RETRY_RED")
    if second.get("bound") is not True or second.get("receiptSha256") != HISTORICAL_HASHES["docs/reports/req-repo-010-scheduled-reconciliation/deadline-draining-red-receipt.json"] or second.get("rawCaptureSha256") != "6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c":
        add(violations, "promotion-receipt.json", "DEADLINE_DRAINING_RED")

    target = value.get("targetPreconditionBoundary", {})
    target_expected = {
        "absentBeforeAllFiveVerificationCaptures": True,
        "createdOnlyAfterAllFiveVerificationCaptures": True,
        "trackedReferencesBeforeCreation": 0,
        "targetUsedAsTestInput": False,
        "circularEvidenceDependency": False,
    }
    if any(target.get(key) != expected for key, expected in target_expected.items()):
        add(violations, "promotion-receipt.json", "TARGET_PRECONDITION_BOUNDARY")

    continuity = value.get("productionHashContinuity", [])
    observed_continuity = {
        item.get("path"): item.get("sha256")
        for item in continuity if isinstance(item, dict)
    }
    if observed_continuity != PRODUCTION_HASHES or any(
            item.get("unchangedFromTechnicalEvidence") is not True
            for item in continuity if isinstance(item, dict)):
        add(violations, "promotion-receipt.json", "PRODUCTION_HASH_CONTINUITY")

    expected_verification = [
        [1, "focused-req-repo-010", 0, "SUCCESS"],
        [2, "combined-repository-and-catalog-regression", 0, "SUCCESS"],
        [3, "reactor-test-compile", 0, "SUCCESS"],
        [4, "affected-reactor-verify", 0, "SUCCESS"],
        [5, "full-unfiltered-reactor-verify-attempt-1", 0, "SUCCESS"],
    ]
    verification = value.get("verification", [])
    observed_verification = [
        [item.get("executionSequence"), item.get("id"), item.get("exitCode"), item.get("build")]
        for item in verification if isinstance(item, dict)
    ]
    if observed_verification != expected_verification:
        add(violations, "promotion-receipt.json", "VERIFICATION_SEQUENCE")
    full = verification[-1] if verification else {}
    if full.get("firstAttempt") is not True or full.get("retryPerformed") is not False or full.get("cucumber", {}).get("scenarios", {}).get("passed") != 172 or full.get("cucumber", {}).get("steps", {}).get("passed") != 2214 or full.get("mavenTests") != {"total": 15416, "failures": 0, "errors": 0, "skipped": 15065, "nonSkipped": 351}:
        add(violations, "promotion-receipt.json", "FIRST_ATTEMPT_FULL_RESULT")

    coverage = value.get("coverageBoundary", {})
    if coverage.get("coverageRerunByThisTask") is not False or coverage.get("coverageBundleModified") is not False or coverage.get("newCoverageClaim") is not False or coverage.get("currentSeparateAuthority", {}).get("sha256") != HISTORICAL_HASHES["docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/manifest.json"]:
        add(violations, "promotion-receipt.json", "COVERAGE_BOUNDARY")

    writes = value.get("taskWriteBoundary", {})
    if writes.get("existingFilesModified") != 0 or any(
            writes.get(key) is not False for key in [
                "sourceModified", "gherkinOrStatusModified", "baselineModified",
                "technicalEvidenceBundleModified", "coverageBundleModified",
                "arc42OrC4Modified", "pomModified", "frontendModified",
                "datasetModified",
            ]):
        add(violations, "promotion-receipt.json", "TASK_WRITE_BOUNDARY")

    process = value.get("bundleProcess", {})
    expected_process = {
        "sanitizedLogs": 5,
        "rawCapturesRetainedInBundle": False,
        "allCausalLfLinesPreserved": True,
        "manifestValidatedTwice": True,
        "validationReceiptsByteIdentical": True,
        "ignoredLogsForceStagedOnlyForCachedChecks": True,
        "allBundleFilesUnstagedAfterCachedChecks": True,
    }
    if process != expected_process:
        add(violations, "promotion-receipt.json", "BUNDLE_PROCESS")

    provenance = value.get("implementationProvenance", {})
    if provenance.get("implementationPromptVersion") != "bdd-java-story-driven-v6" or provenance.get("workflowName") != "bdd-java" or provenance.get("toolRegistryStatus") != "TOOL_REGISTRY_UNAVAILABLE" or provenance.get("captureMode") != "UNAVAILABLE" or provenance.get("implementationTraceId") != "UNAVAILABLE" or provenance.get("rawEventStreamLocation") != "UNAVAILABLE":
        add(violations, "promotion-receipt.json", "PROVENANCE")
    if value.get("datasetRecordingRequested") is not False or value.get("datasetWriterStatus") != "NOT_APPLICABLE_STORY_DRIVEN":
        add(violations, "promotion-receipt.json", "DATASET_BOUNDARY")


def validate_sanitization(violations: list[dict[str, str]]) -> None:
    value = load_json_at(BASE / "sanitization-report.json", "sanitization-report.json", violations)
    if not isinstance(value, dict):
        add(violations, "sanitization-report.json", "OBJECT")
        return
    logs = value.get("logs", [])
    totals = value.get("totals", {})
    if len(logs) != 5 or totals.get("inputLfLines") != 7753 or totals.get("outputLfLines") != 7753:
        add(violations, "sanitization-report.json", "LINE_TOTALS")
    if totals.get("inputLfLines") != totals.get("outputLfLines") or totals.get("uuidLiterals") != 341 or totals.get("buildScriptInvocations") != 30 or totals.get("quotedRawCommands") != 5:
        add(violations, "sanitization-report.json", "TRANSFORMATION_TOTALS")
    scan = value.get("postSanitizationLogScan", {})
    if scan.get("result") != "PASS" or scan.get("findingCount") != 0 or scan.get("filesScanned") != 5:
        add(violations, "sanitization-report.json", "POST_SCAN")
    for item in logs:
        if not isinstance(item, dict):
            add(violations, "sanitization-report.json", "LOG_OBJECT")
            continue
        output = item.get("output", {})
        path = BASE / str(output.get("path", ""))
        if not path.is_file():
            add(violations, "sanitization-report.json", "LOG_PRESENT")
            continue
        data = path.read_bytes()
        input_value = item.get("input", {})
        if input_value.get("retainedInBundle") is not False or item.get("lineOrderPreserved") is not True or item.get("lineFilteringOrTruncation") is not False or item.get("terminalLfPreserved") is not True:
            add(violations, "sanitization-report.json", "PRESERVATION", str(output.get("path", "")))
        if input_value.get("lfLines") != output.get("lfLines") or output.get("sha256") != sha256(data) or output.get("bytes") != len(data) or output.get("lfLines") != data.count(b"\n"):
            add(violations, "sanitization-report.json", "OUTPUT_BINDING", str(output.get("path", "")))


def main() -> int:
    violations: list[dict[str, str]] = []
    try:
        manifest_bytes = MANIFEST_PATH.read_bytes()
        manifest = json.loads(manifest_bytes)
    except (OSError, json.JSONDecodeError):
        receipt = {
            "schemaVersion": 1,
            "result": "FAIL",
            "manifestPath": "manifest.json",
            "manifestSha256": "UNAVAILABLE" if not MANIFEST_PATH.exists() else sha256(MANIFEST_PATH.read_bytes()),
            "violations": [{"path": "manifest.json", "rule": "JSON"}],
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
        actual = {
            "sha256": sha256(data),
            "bytes": len(data),
            "lines": data.count(b"\n"),
        }
        for key, observed in actual.items():
            if entry.get(key) != observed:
                add(violations, relative, key.upper())
        scan_text(relative, data, scan_findings)

    scan_text("manifest.json", manifest_bytes, scan_findings)
    violations.extend(scan_findings)
    validate_logs(violations)
    validate_external_bindings(violations)
    validate_receipt(violations)
    validate_sanitization(violations)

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
        "semanticChecks": {
            "currentPromotedSource": "PASS" if not any(v["path"].startswith("src/test/resources/features/") for v in violations) else "FAIL",
            "historicalStatusAndRedBindings": "PASS" if not any(v["path"] in {"historical-technical-manifest", "scheduled-retry-red-receipt", "deadline-draining-red-receipt"} for v in violations) else "FAIL",
            "freshLogs": "PASS" if not any(v["path"] in EXPECTED_LOG_SUMMARIES for v in violations) else "FAIL",
            "productionHashContinuity": "PASS" if not any(v["rule"] == "PRODUCTION_HASH_CONTINUITY" for v in violations) else "FAIL",
            "promotionReceipt": "PASS" if not any(v["path"] == "promotion-receipt.json" for v in violations) else "FAIL",
            "sanitizationReport": "PASS" if not any(v["path"] == "sanitization-report.json" for v in violations) else "FAIL",
            "targetPreconditionBoundary": "PASS" if not any(v["rule"] == "TARGET_PRECONDITION_REFERENCE" for v in violations) else "FAIL",
        },
        "violations": violations,
    }
    print(json.dumps(receipt, indent=2, sort_keys=True))
    return 0 if not violations else 1


if __name__ == "__main__":
    sys.exit(main())
