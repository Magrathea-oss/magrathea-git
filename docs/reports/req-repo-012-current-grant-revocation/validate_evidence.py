#!/usr/bin/env python3
"""Validate the immutable REQ-REPO-012 evidence bundle."""

from __future__ import annotations

import hashlib
import json
import re
from pathlib import Path

REPORT_ROOT = Path(__file__).resolve().parent
PROJECT_ROOT = REPORT_ROOT.parents[2]
MANIFEST = REPORT_ROOT / "manifest.json"
BASELINE = PROJECT_ROOT / "docs/baseline-repository-reconciliation-current-grant-revocation-receipt.md"
FEATURE = PROJECT_ROOT / "src/test/resources/features/repository-creation-and-browsing.feature"
EXPECTED_BASELINE_SHA256 = "89fa44b1cad86b4cbbb203d5d7c211804828a650e70df955f3b827f0a885f72a"
EXPECTED_FEATURE_SHA256 = "d8e9791b35076e14600de423534c21c3c5982952a78ad2d47a0a26b60e794237"
EXPECTED_BLOCK_SHA256 = "eba90a2956a2a8dba6416f088392be946d1c0279e672cf57ffe1be08fccdb0d6"
TAG_LINE = "  @REQ-REPO-012 @functional-requirement @non-functional-requirement @not-implemented"
NEXT_TAG = "\n  @REQ-REPO-007 "
PRIVATE_PATTERNS = (
    re.compile(rb"/home/"),
    re.compile(rb"/Users/"),
    re.compile(rb"\$argon2(?:id|i|d)\$"),
    re.compile(rb"-----BEGIN [A-Z ]*PRIVATE KEY-----"),
    re.compile(rb"Bearer [A-Za-z0-9._~-]{16,}"),
)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"FAIL {message}")


def source_step_count(block: str) -> int:
    prefixes = ("Given ", "When ", "Then ", "And ", "But ")
    return sum(1 for line in block.splitlines() if line.lstrip().startswith(prefixes))


def main() -> None:
    require(MANIFEST.is_file(), "manifest.json is absent")
    manifest_bytes = MANIFEST.read_bytes()
    manifest = json.loads(manifest_bytes)
    require(manifest.get("schemaVersion") == 1, "manifest schema version changed")
    require(manifest.get("requirementId") == "REQ-REPO-012", "manifest requirement changed")

    entries = manifest.get("entries")
    require(isinstance(entries, list) and entries, "manifest entries are absent")
    paths = [entry.get("path") for entry in entries]
    require(paths == sorted(paths) and len(paths) == len(set(paths)),
            "manifest entry paths are not unique and sorted")

    for entry in entries:
        relative = entry["path"]
        require("/" not in relative and relative not in {"manifest.json", "validation.log"},
                f"invalid manifest entry path: {relative}")
        path = REPORT_ROOT / relative
        require(path.is_file() and not path.is_symlink(), f"entry is absent or symbolic: {relative}")
        data = path.read_bytes()
        require(sha256(data) == entry["sha256"], f"entry SHA-256 changed: {relative}")
        require(len(data) == entry["bytes"], f"entry byte count changed: {relative}")
        require(data.count(b"\n") == entry["lines"], f"entry line count changed: {relative}")
        if relative != "validate_evidence.py":
            for pattern in PRIVATE_PATTERNS:
                require(pattern.search(data) is None, f"private material found in {relative}")

    baseline = BASELINE.read_bytes()
    feature = FEATURE.read_bytes()
    require(sha256(baseline) == EXPECTED_BASELINE_SHA256, "baseline receipt changed")
    require(sha256(feature) == EXPECTED_FEATURE_SHA256, "feature source changed")
    feature_text = feature.decode("utf-8")
    start = feature_text.index(TAG_LINE)
    end = feature_text.index(NEXT_TAG, start)
    block = feature_text[start:end + 1]
    require(sha256(block.encode("utf-8")) == EXPECTED_BLOCK_SHA256,
            "REQ-REPO-012 scenario block changed")
    require(source_step_count(block) == 49, "REQ-REPO-012 source-step count changed")
    require(feature_text.count("@REQ-REPO-012") == 1,
            "REQ-REPO-012 requirement tag is not unique")

    red = json.loads((REPORT_ROOT / "red-receipt.json").read_bytes())
    green = json.loads((REPORT_ROOT / "green-receipt.json").read_bytes())
    require(red.get("result") == "EXPECTED_RED_CONFIRMED" and red.get("fullyBound") is True,
            "meaningful RED receipt changed")
    require(red.get("cucumber", {}).get("undefined") == 0,
            "RED is not fully bound")
    require(green.get("result") == "PASS", "GREEN receipt changed")
    require(green.get("declaredFeatureStatus") == "not-implemented"
            and green.get("statusPromotionPerformed") is False,
            "feature status boundary changed")
    require(green.get("focused", {}).get("undefined") == 0,
            "GREEN is not fully bound")
    require(green.get("fullReactor", {}).get("result") == "PASS"
            and green.get("fullReactor", {}).get("failures") == 0
            and green.get("fullReactor", {}).get("errors") == 0,
            "full-reactor evidence changed")
    require(green.get("datasetRecordingRequested") is False
            and green.get("datasetWriterStatus") == "NOT_APPLICABLE_STORY_DRIVEN",
            "story-driven dataset boundary changed")

    print(
        "PASS REQ-REPO-012 evidence: "
        f"entries={len(entries)} manifestSha256={sha256(manifest_bytes)} "
        f"scenarioBlockSha256={EXPECTED_BLOCK_SHA256}"
    )


if __name__ == "__main__":
    main()
