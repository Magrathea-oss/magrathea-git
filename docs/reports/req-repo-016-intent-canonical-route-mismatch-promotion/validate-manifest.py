#!/usr/bin/env python3
"""Self-validator for the REQ-REPO-016 intent canonical-route mismatch promotion bundle.

Checks are deterministic and read-only except for the emitted manifest-validation.json.
Run from the repository root: python3 docs/reports/req-repo-016-intent-canonical-route-mismatch-promotion/validate-manifest.py
"""

import hashlib
import json
import pathlib
import re
import sys

REPO = pathlib.Path(__file__).resolve().parents[3]
BUNDLE = pathlib.Path(__file__).resolve().parent
FEATURE = REPO / "src/test/resources/features/repository-creation-and-browsing.feature"
SELF_EXCLUDED = {"manifest.json", "manifest-validation.json", "validate-manifest.py"}

def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def is_requirement_tag(line):
    tokens = line.strip().split()
    return bool(tokens) and all(t.startswith("@") for t in tokens) and any(t.startswith("@REQ-") for t in tokens)

def scenario_block(text, requirement):
    """Harness scoped-block extractor: the requirement tag line through the next tag line."""
    lines = text.split("\n")
    offsets = []
    cursor = 0
    for line in lines:
        offsets.append(cursor)
        cursor += len(line.encode("utf-8")) + 1
    tag_indexes = [i for i, line in enumerate(lines) if is_requirement_tag(line)]
    for position, index in enumerate(tag_indexes):
        if ("@" + requirement) in lines[index]:
            end_index = tag_indexes[position + 1] if position + 1 < len(tag_indexes) else len(lines)
            end = offsets[end_index] if end_index < len(lines) else len(text)
            return text[offsets[index]:end]
    return None

def count_source_steps(block):
    return len([line for line in block.split("\n")
                if line.strip().startswith(("Given ", "When ", "Then ", "And ", "But "))])

checks = []
def check(name, passed, detail=""):
    checks.append({"check": name, "result": "PASS" if passed else "FAIL", "detail": detail})
    return passed

def main():
    manifest = json.loads((BUNDLE / "manifest.json").read_text(encoding="utf-8"))
    receipt = json.loads((BUNDLE / "promotion-receipt.json").read_text(encoding="utf-8"))
    feature_text = FEATURE.read_text(encoding="utf-8")

    check("manifest.requirementId", manifest["requirementId"] == "REQ-REPO-016", manifest["requirementId"])
    check("manifest.result", manifest["result"] == "PASS_PROMOTION_EVIDENCE", manifest["result"])
    check("manifest.verificationStatusPending",
          "PENDING_MISSING_AGENT_CAPABILITY" in manifest["verificationStatus"], manifest["verificationStatus"])

    entries_ok = True
    for entry in manifest["entries"]:
        path = BUNDLE / entry["path"]
        if not path.is_file():
            entries_ok = False
            break
        data = path.read_bytes()
        if (hashlib.sha256(data).hexdigest() != entry["sha256"]
                or len(data) != entry["bytes"] or data.count(b"\n") != entry["lines"]):
            entries_ok = False
            break
    check("manifest.entries.digestBytesLines", entries_ok,
          "%d entries verified" % len(manifest["entries"]))
    check("manifest.selfExcluded",
          set(manifest["excludedSelfReferentialFiles"]) == SELF_EXCLUDED,
          ", ".join(sorted(manifest["excludedSelfReferentialFiles"])))

    check("source.featureSha256", sha256(FEATURE) == manifest["featureSha256"],
          "%s == %s" % (sha256(FEATURE)[:16], manifest["featureSha256"][:16]))

    block16 = scenario_block(feature_text, "REQ-REPO-016")
    check("source.block16.exists", block16 is not None, "")
    if block16:
        check("source.block16.sha256", hashlib.sha256(block16.encode("utf-8")).hexdigest() == manifest["reqRepo016BlockSha256"],
              manifest["reqRepo016BlockSha256"][:16])
        check("source.block16.steps", count_source_steps(block16) == 64, str(count_source_steps(block16)))
    block15 = scenario_block(feature_text, "REQ-REPO-015")
    check("source.block15.sha256",
          block15 is not None and hashlib.sha256(block15.encode("utf-8")).hexdigest() == manifest["reqRepo015BlockSha256"],
          manifest["reqRepo015BlockSha256"][:16])
    check("source.promotedTagLine", feature_text.count(manifest["promotedTagLine"]) == 1,
          "count %d" % feature_text.count(manifest["promotedTagLine"]))
    check("source.notDowngraded", "@REQ-REPO-016 @functional-requirement @non-functional-requirement @not-implemented" not in feature_text, "")

    extra_log_labels = {"promotedSealGreenAfterBaselineCorrectionSha256": "13-promoted-seal-green-after-baseline-correction.sanitized.log",
                        "fullReactorAfterBaselineCorrectionSha256": "14-full-reactor-after-baseline-correction.sanitized.log"}
    for label, digest in manifest["authorityHashes"].items():
        if label in extra_log_labels:
            check("authority.%s" % label, sha256(BUNDLE / extra_log_labels[label]) == digest, extra_log_labels[label])
        if label.endswith("SanitizedLogSha256"):
            name = {"meaningfulRedSanitizedLogSha256": "00-meaningful-red.sanitized.log",
                    "promotedSealGreenSanitizedLogSha256": "03-promoted-seal-green-reqrepo016-and-015.sanitized.log",
                    "fullReactorSanitizedLogSha256": "10-full-reactor.sanitized.log",
                    "domainJavaSpecSanitizedLogSha256": "09-domain-javaspec.sanitized.log"}[label]
            check("authority.%s" % label, sha256(BUNDLE / name) == digest, name)
        if label == "currentInventoryJsonSha256":
            check("authority.inventory", sha256(BUNDLE / "11-current-gherkin-inventory.json") == digest,
                  "11-current-gherkin-inventory.json")

    inventory = json.loads((BUNDLE / "11-current-gherkin-inventory.json").read_text(encoding="utf-8"))
    totals = manifest["evidenceTotals"]["inventory"]
    check("inventory.agreesWithManifest",
          (inventory["featureFiles"], inventory["uniqueRequirements"], inventory["sourceSteps"],
           inventory["concreteCases"], inventory["functionalTagged"], inventory["nonFunctionalTagged"])
          == (totals["features"], totals["requirements"], totals["sourceSteps"],
              totals["concreteCases"], totals["functional"], totals["nonFunctional"]),
          json.dumps(inventory["statusVector"]))

    gates = [g["status"] for g in manifest["reviewGates"]]
    check("reviews.bothPending", all(g == "pending: missing-agent-capability" for g in gates) and len(gates) == 2, str(gates))
    check("receipt.noApprovalClaim",
          all(not gate["approvalClaimed"] for gate in receipt["reviewGates"]), "")
    check("receipt.classificationNotValidationOnly",
          receipt["productionChange"]["classification"] == "NOT_ALREADY_IMPLEMENTED_VALIDATION_ONLY", "")
    check("receipt.coverageNotRecorded", receipt["coverage"]["status"] == "NOT_RECORDED_FOR_THIS_SLICE", "")
    check("receipt.noCausalIndependence",
          not receipt["testOnlyTeardownCorrection"]["causalIndependenceClaimed"]
          and not receipt["testOnlyTeardownCorrection"]["flakeExclusionClaimed"], "")
    check("manifest.noCausalIndependence",
          not manifest["executionBoundary"]["causalIndependenceClaimed"]
          and not manifest["executionBoundary"]["flakeExclusionClaimed"], "")

    result = "PASS" if all(c["result"] == "PASS" for c in checks) else "FAIL"
    outcome = {
        "schemaVersion": 1,
        "requirementId": "REQ-REPO-016",
        "validator": "validate-manifest.py",
        "result": result,
        "checksExecuted": len(checks),
        "checksPassed": sum(1 for c in checks if c["result"] == "PASS"),
        "checks": checks,
        "manifestSha256": sha256(BUNDLE / "manifest.json"),
        "featureSha256": sha256(FEATURE),
        "scope": "Self-validation of the promotion bundle contents, sealed source hashes, recomputed inventory, and honest review-gate status.",
        "notClaimed": ["independent review approval", "final requirements-quality PASS", "completion", "release",
                        "deployment", "coverage", "causal independence", "flake exclusion"],
    }
    (BUNDLE / "manifest-validation.json").write_text(json.dumps(outcome, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"result": result, "checksExecuted": len(checks),
                      "checksPassed": outcome["checksPassed"],
                      "failed": [c["check"] for c in checks if c["result"] != "PASS"]}, indent=1))
    return 0 if result == "PASS" else 1

if __name__ == "__main__":
    sys.exit(main())
