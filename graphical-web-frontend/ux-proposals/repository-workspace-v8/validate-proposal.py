#!/usr/bin/env python3
"""Deterministic validation for the review-only Repository Workspace V8 proposal."""

from __future__ import annotations

import hashlib
import json
import os
import re
import struct
import subprocess
import sys
from dataclasses import dataclass, field
from html import unescape
from html.parser import HTMLParser
from pathlib import Path
from typing import Iterable
from xml.etree import ElementTree as ET

BASE = Path(__file__).resolve().parent
REPOSITORY_ROOT = BASE.parents[2]
BASELINE_PATH = REPOSITORY_ROOT / "docs" / "baseline-reqweb-v8-code-button-fidelity-receipt.md"
REFERENCE_PATH = Path(os.environ["REPOSITORY_WORKSPACE_V8_REFERENCE"]) if os.environ.get(
    "REPOSITORY_WORKSPACE_V8_REFERENCE"
) else REPOSITORY_ROOT.parents[2] / "WOTCModBuilds" / "github.jpg"

EXPECTED_BASELINE_ID = "BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1"
EXPECTED_BASELINE_SHA256 = "977dc02bfd8c723f253069493123d730f592f07373621f0c30595955e87fbffe"
EXPECTED_REFERENCE_ID = "SRC-2026-08-27-015"
EXPECTED_REFERENCE_SHA256 = "96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a"
EXPECTED_REFERENCE_DIMENSIONS = (1311, 790)
POSITIONAL_PARENT_COMMIT = "514be5b36f95187af71d2029fb08bee8f27e25db"
POSITIONAL_PARENT_TREE = "136827d5e73ca055868e25c37f43c1e676c52721"
POSITIONAL_PARENT_PROPOSAL_PATH = "graphical-web-frontend/ux-proposals/repository-workspace-v7"
POSITIONAL_PARENT_PROPOSAL_TREE = "5a55c151684e76a7e4ec66357a30d628868bb672"
APPROVED_BASE_COMMIT = "b84a22febf50d57ee452c8f3ddc0b5d972577ab5"
APPROVED_BASE_TREE = "c7726410dee1ea02027ffec0abca39104fb9541d"
PROPOSAL_PREFIX = "graphical-web-frontend/ux-proposals/repository-workspace-v8/"
EXPECTED_COMMIT = "91a23c964cfa832e77e648598177706663ded758"
EXPECTED_FACTS = {
    "repositoryRoute": "manticore/magrathea/git",
    "canonicalRef": "refs/heads/main",
    "localRef": "main",
    "commit": EXPECTED_COMMIT,
    "rootEntries": ["pom.xml", "project.md", "src"],
    "commitCount": 2,
    "pullRequest": {
        "number": 42,
        "title": "Document forge navigation",
        "status": "OPEN",
    },
}
EXPECTED_CAPTURE_CONTRACT = [
    {
        "page": "index.html",
        "name": "reference",
        "width": 1311,
        "height": 790,
        "path": "captures/repository-code-reference-1311x790.png",
    },
    {
        "page": "index.html",
        "name": "desktop",
        "width": 1440,
        "height": 900,
        "path": "captures/repository-code-desktop-1440x900.png",
    },
    {
        "page": "index.html",
        "name": "mobile",
        "width": 390,
        "height": 844,
        "path": "captures/repository-code-mobile-390x844.png",
    },
]
EXPECTED_MORPHOLOGY_CONTRACT = {
    "desktop": {
        "viewportNames": ["reference", "desktop"],
        "visibleControlHeightPx": {"target": 31, "minimum": 30, "maximum": 32},
        "borderedControlBorderPx": {"target": 1, "minimum": 0.75, "maximum": 1.25},
        "controlRadiusPx": {"target": 6, "minimum": 4, "maximum": 8},
        "controlHorizontalPaddingPx": {"minimum": 6, "maximum": 10},
        "controlFontSizePx": {"minimum": 12, "maximum": 14},
        "adjacentControlGapPx": {"target": 8, "minimum": 6, "maximum": 10},
        "commitRowHeightPx": {"target": 47, "minimum": 44, "maximum": 48},
        "fileRowHeightPx": {"target": 37, "minimum": 36, "maximum": 40},
        "fileFrameBorderPx": {"target": 1, "minimum": 0.75, "maximum": 1.25},
        "fileFrameTopRadiusPx": {"target": 6, "minimum": 4, "maximum": 8},
        "minimumMainSidebarGapPx": 20,
        "maximumMainSidebarGapPx": 32,
        "minimumPrimaryWidthRatio": 0.72,
        "maximumPrimaryWidthRatio": 0.78,
        "minimumSidebarWidthRatio": 0.22,
        "maximumSidebarWidthRatio": 0.28,
    },
    "adjacency": {
        "maximumToolbarToContentGapPx": 1,
        "maximumCommitToRowsGapPx": 1,
    },
    "mobile": {
        "minimumActiveTargetPx": 44,
        "onlyHorizontalOverflowRegion": "planned-toolbar-scroll",
        "overflowLabel": "Planned controls · swipe horizontally",
        "sidebarFollowsPrimaryContent": True,
    },
    "planned": {
        "toolbarControlIds": [
            "planned-branch-selector",
            "planned-branches-destination",
            "planned-tags-destination",
            "planned-go-to-file",
            "planned-add-file",
            "planned-code",
        ],
        "sidebarControlIds": [
            "planned-releases",
            "planned-packages-artifacts",
            "planned-contributors",
            "planned-languages",
        ],
        "numbersAllowed": False,
        "interaction": "none",
    },
}
EXPECTED_CODE_BUTTON_CONTRACT = {
    "controlId": "planned-code",
    "visibleLabel": "Code",
    "iconId": "code",
    "chevronIconId": "chevron",
    "contentOrder": ["code", "Code", "chevron"],
    "desktopWidthPx": {"target": 97, "minimum": 96, "maximum": 98},
    "visibleHeightPx": {"target": 31, "minimum": 30, "maximum": 32},
    "borderPx": 1,
    "radiusPx": 6,
    "backgroundHex": "#0c776e",
    "foregroundHex": "#ffffff",
    "splitDividerCount": 0,
    "rightEdgeMaximumDriftPx": 1,
    "precedingControlId": "planned-add-file",
    "precedingGapPx": 8,
    "reclaimedControlId": "planned-go-to-file",
    "parentGoToFileWidthPx": 160,
    "desktopGoToFileWidthPx": 199,
    "reclaimedWidthPx": 39,
    "trailingSpacerMaximumPx": 1,
    "interaction": "none",
    "allowedElement": "div",
    "ariaDisabled": "true",
    "forbiddenSemantics": ["link", "button", "tabindex", "handler", "pointer", "hover", "pressed"],
    "visibleStatus": "Planned",
    "visibleReason": "No link",
    "metaOutsidePrimaryLabel": True,
    "metaSingleLine": True,
    "metaOverlapAllowed": False,
    "shapeFidelityDoesNotPromoteRequirement": True,
}
EXPECTED_ALIGNMENT_CONTRACT = {
    "desktop": {
        "viewportNames": ["reference", "desktop"],
        "maximumEdgeDeltaPx": 1,
        "maximumSilhouetteSpreadPx": 1,
        "maximumReasonBaselineSpreadPx": 1,
        "maximumToolbarSidebarIntrusionPx": 0,
        "mainSidebarGapPx": {"target": 28, "minimum": 20, "maximum": 32},
    },
    "structure": {
        "gridSelector": ".workspace-grid",
        "primarySelector": ".repository-primary",
        "toolbarSelector": ".repository-toolbar",
        "fileFrameSelector": ".code-browser",
        "secondarySelector": ".repository-sidebar",
        "gridEstablishedBeforeToolbar": True,
        "toolbarAndFileSharePrimaryColumn": True,
        "sidebarStartsBesideToolbar": True,
        "toolbarLastControlId": "planned-code",
        "toolbarControlOrder": [
            "planned-branch-selector",
            "planned-branches-destination",
            "planned-tags-destination",
            "planned-go-to-file",
            "planned-add-file",
            "planned-code",
        ],
        "emptyToolbarSlotsAllowed": False,
    },
    "removedSurface": {
        "controlIds": ["refresh-repository-action"],
        "iconIds": ["refresh"],
        "slotTokens": ["refresh-slot", "refresh-spacer"],
        "renderedCount": 0,
        "inventoryCount": 0,
    },
}
EXPECTED_PLANNED_REASONS = {
    "planned-branch-selector": ("main", "No selection"),
    "planned-branches-destination": ("Branches", "Absent"),
    "planned-tags-destination": ("Tags", "Absent"),
    "planned-go-to-file": ("Go to file", "No browser"),
    "planned-add-file": ("Add file", "No write"),
    "planned-code": ("Code", "No link"),
    "planned-releases": ("Releases", "Release relation unavailable"),
    "planned-packages-artifacts": ("Packages / Artifacts", "Package relation unavailable"),
    "planned-contributors": ("Contributors", "Contributor relation unavailable"),
    "planned-languages": ("Languages", "Language data unavailable"),
}
EXPECTED_PLANNED_TOOLBAR = set(EXPECTED_MORPHOLOGY_CONTRACT["planned"]["toolbarControlIds"])
EXPECTED_PLANNED_SIDEBAR = set(EXPECTED_MORPHOLOGY_CONTRACT["planned"]["sidebarControlIds"])
EXPECTED_TOOLBAR_ORDER = [
    "planned-branch-selector",
    "planned-branches-destination",
    "planned-tags-destination",
    "planned-go-to-file",
    "planned-add-file",
    "planned-code",
]
EXPECTED_CONTROL_CATEGORIES = {
    "skip-to-files-navigation": "navigation-link",
    "brand-workspace-navigation": "navigation-link",
    "repository-collection-navigation": "navigation-link",
    "repository-identity-summary": "factual-summary",
    "code-navigation": "tab-link",
    "commits-navigation": "tab-link",
    "pull-requests-navigation": "tab-link",
    "planned-branch-selector": "branch-selector",
    "planned-branches-destination": "lightweight-destination",
    "planned-tags-destination": "lightweight-destination",
    "planned-go-to-file": "input-like",
    "planned-add-file": "dropdown-button",
    "planned-code": "primary-dropdown-button",
    "captured-commit-summary": "commit-header",
    "file-pom-navigation": "file-row",
    "file-project-navigation": "file-row",
    "directory-src-navigation": "file-row",
    "two-commits-navigation": "activity-link",
    "pull-request-forty-two-navigation": "activity-link",
    "about-repository-summary": "unboxed-summary",
    "planned-releases": "unboxed-summary",
    "planned-packages-artifacts": "unboxed-summary",
    "planned-contributors": "unboxed-summary",
    "planned-languages": "unboxed-summary",
}
EXPECTED_NAVIGATION_IDS = {
    "skip-to-files-navigation",
    "brand-workspace-navigation",
    "repository-collection-navigation",
    "code-navigation",
    "commits-navigation",
    "pull-requests-navigation",
    "file-pom-navigation",
    "file-project-navigation",
    "directory-src-navigation",
    "two-commits-navigation",
    "pull-request-forty-two-navigation",
}
EXPECTED_FACTUAL_IDS = {
    "repository-identity-summary",
    "captured-commit-summary",
    "about-repository-summary",
}
EXPECTED_PRIMARY_LABELS = {
    "skip-to-files-navigation": "Skip to repository files",
    "brand-workspace-navigation": "Magrathea",
    "repository-collection-navigation": "Repositories",
    "repository-identity-summary": "manticore/magrathea/git",
    "code-navigation": "Code",
    "commits-navigation": "Commits",
    "pull-requests-navigation": "Pull requests",
    "captured-commit-summary": "Captured commit",
    "file-pom-navigation": "pom.xml",
    "file-project-navigation": "project.md",
    "directory-src-navigation": "src",
    "two-commits-navigation": "Two commits",
    "pull-request-forty-two-navigation": "#42 Document forge navigation",
    "about-repository-summary": "About",
    **{key: value[0] for key, value in EXPECTED_PLANNED_REASONS.items()},
}
EXPECTED_ICON_SIZES = {
    "waypoint": [20],
    "collection": [16],
    "repository": [16, 20],
    "code": [16],
    "commit": [16],
    "pull-request": [16],
    "branch": [16],
    "tag": [16],
    "chevron": [16],
    "search": [16],
    "add-file": [16],
    "file": [16],
    "folder": [16],
    "release": [16],
    "artifact": [16],
    "contributors": [16],
    "languages": [16],
}
EXPECTED_GROUPS = {
    "branch-tag-destinations": ["planned-branches-destination", "planned-tags-destination"],
    "file-actions": ["planned-go-to-file", "planned-add-file", "planned-code"],
}
EXPECTED_SPLIT_BOUNDARIES = {"planned-add-file": 1}
ACTION_CLASSES = {"navigation"}
NONACTION_CLASSES = {"factual-summary", "planned-inert"}
ACTION_TAGS = {"a", "button", "input", "select", "textarea", "summary"}
VOID_ELEMENTS = {
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
    "meta", "param", "source", "track", "wbr",
}
EXPECTED_FILES = {
    "CODE-BUTTON-MAPPING.md",
    "README.md",
    "VALIDATION.md",
    "artifact-hashes.json",
    "contract.json",
    "control-inventory.json",
    "icon-inventory.json",
    "icons.svg",
    "index.html",
    "probe-layout.mjs",
    "screenshot-inventory.json",
    "styles.css",
    "test-probe-lifecycle.mjs",
    "test_validate_proposal.py",
    "validate-proposal.py",
    "widget-geometry-inventory.json",
    "captures/repository-code-reference-1311x790.png",
    "captures/repository-code-desktop-1440x900.png",
    "captures/repository-code-mobile-390x844.png",
}
TEXT_SUFFIXES = {".css", ".html", ".json", ".md", ".mjs", ".py", ".svg"}


class ValidationFailure(AssertionError):
    """A proposal acceptance invariant failed."""


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValidationFailure(message)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def normalized(value: str) -> str:
    return re.sub(r"\s+", " ", unescape(value)).strip()


def load_json(name: str, base: Path = BASE) -> dict:
    path = base / name
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as error:
        raise ValidationFailure(f"{name}: invalid JSON: {error}") from error
    require(isinstance(value, dict), f"{name}: top-level JSON value must be an object")
    return value


def png_dimensions(path: Path) -> tuple[int, int]:
    data = path.read_bytes()[:24]
    require(len(data) == 24 and data[:8] == b"\x89PNG\r\n\x1a\n", f"{path.name}: not a PNG")
    require(data[12:16] == b"IHDR", f"{path.name}: PNG has no leading IHDR")
    return struct.unpack(">II", data[16:24])


def jpeg_dimensions(path: Path) -> tuple[int, int]:
    data = path.read_bytes()
    require(data.startswith(b"\xff\xd8"), f"{path.name}: not a JPEG")
    index = 2
    while index + 4 <= len(data):
        while index < len(data) and data[index] == 0xFF:
            index += 1
        require(index < len(data), f"{path.name}: truncated JPEG marker")
        marker = data[index]
        index += 1
        if marker in {0xD8, 0xD9} or 0xD0 <= marker <= 0xD7:
            continue
        require(index + 2 <= len(data), f"{path.name}: truncated JPEG segment")
        length = int.from_bytes(data[index:index + 2], "big")
        require(length >= 2 and index + length <= len(data), f"{path.name}: invalid JPEG segment")
        if marker in {0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF}:
            require(length >= 7, f"{path.name}: invalid JPEG frame")
            height = int.from_bytes(data[index + 3:index + 5], "big")
            width = int.from_bytes(data[index + 5:index + 7], "big")
            return width, height
        index += length
    raise ValidationFailure(f"{path.name}: JPEG frame dimensions not found")


def between(value: float, minimum: float, maximum: float) -> bool:
    return minimum - 0.01 <= value <= maximum + 0.01


def all_edges_between(values: dict, minimum: float, maximum: float) -> bool:
    return set(values) == {"top", "right", "bottom", "left"} and all(
        isinstance(value, (int, float)) and between(value, minimum, maximum)
        for value in values.values()
    )


def all_radii_between(values: dict, minimum: float, maximum: float) -> bool:
    return set(values) == {"topLeft", "topRight", "bottomRight", "bottomLeft"} and all(
        isinstance(value, (int, float)) and between(value, minimum, maximum)
        for value in values.values()
    )


@dataclass
class HtmlNode:
    tag: str
    attrs: dict[str, str]
    parent: HtmlNode | None = None
    children: list[HtmlNode | str] = field(default_factory=list)

    def descendants(self, *, include_self: bool = False) -> Iterable[HtmlNode]:
        if include_self:
            yield self
        for child in self.children:
            if isinstance(child, HtmlNode):
                yield child
                yield from child.descendants()

    def classes(self) -> set[str]:
        return set(self.attrs.get("class", "").split())

    def ancestor_with_class(self, class_name: str) -> HtmlNode | None:
        current = self.parent
        while current is not None:
            if class_name in current.classes():
                return current
            current = current.parent
        return None


class StrictHtmlParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.root = HtmlNode("#document", {})
        self.stack = [self.root]
        self.errors: list[str] = []
        self.doctype_seen = False

    def handle_decl(self, declaration: str) -> None:
        if declaration.lower() == "doctype html":
            self.doctype_seen = True
        else:
            self.errors.append(f"unexpected declaration {declaration!r}")

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        self._append(tag, attrs, push=tag not in VOID_ELEMENTS)

    def handle_startendtag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        self._append(tag, attrs, push=False)

    def _append(self, tag: str, attrs: list[tuple[str, str | None]], *, push: bool) -> None:
        names = [name for name, _ in attrs]
        if len(names) != len(set(names)):
            self.errors.append(f"duplicate attribute on <{tag}>")
        node = HtmlNode(tag, {name: "" if value is None else value for name, value in attrs}, self.stack[-1])
        self.stack[-1].children.append(node)
        if push:
            self.stack.append(node)

    def handle_endtag(self, tag: str) -> None:
        if len(self.stack) == 1:
            self.errors.append(f"closing tag without opener </{tag}>")
            return
        opened = self.stack.pop()
        if opened.tag != tag:
            self.errors.append(f"misnested markup: opened <{opened.tag}> but closed </{tag}>")

    def handle_data(self, data: str) -> None:
        self.stack[-1].children.append(data)

    def close(self) -> None:
        super().close()
        if len(self.stack) > 1:
            self.errors.append("unclosed elements: " + ", ".join(node.tag for node in self.stack[1:]))


def parse_html_source(source: str, name: str = "index.html") -> StrictHtmlParser:
    require(source.startswith("<!doctype html>"), f"{name}: HTML5 doctype must be first")
    parser = StrictHtmlParser()
    parser.feed(source)
    parser.close()
    require(parser.doctype_seen, f"{name}: HTML5 doctype missing")
    require(not parser.errors, f"{name}: {'; '.join(parser.errors)}")
    return parser


def text_content(node: HtmlNode, *, visible_only: bool = False) -> str:
    if visible_only and (
        node.tag in {"head", "script", "style", "title"}
        or node.attrs.get("aria-hidden") == "true"
    ):
        return ""
    parts: list[str] = []
    for child in node.children:
        parts.append(child if isinstance(child, str) else text_content(child, visible_only=visible_only))
    return normalized(" ".join(parts))


def nodes_with_attr(parser: StrictHtmlParser, attribute: str) -> list[HtmlNode]:
    return [node for node in parser.root.descendants() if attribute in node.attrs]


def nodes_with_class(parser: StrictHtmlParser, class_name: str) -> list[HtmlNode]:
    return [node for node in parser.root.descendants() if class_name in node.classes()]


def element_children(node: HtmlNode) -> list[HtmlNode]:
    return [child for child in node.children if isinstance(child, HtmlNode)]


def is_actionable(node: HtmlNode) -> bool:
    return (
        node.tag in ACTION_TAGS
        or "tabindex" in node.attrs
        or node.attrs.get("contenteditable") == "true"
        or node.attrs.get("role") in {"button", "link", "menuitem", "tab"}
    )


def is_descendant_of(node: HtmlNode, ancestor: HtmlNode) -> bool:
    current = node.parent
    while current is not None:
        if current is ancestor:
            return True
        current = current.parent
    return False


def validate_contract(contract: dict) -> None:
    require(contract.get("schemaVersion") == 4, "contract: unsupported schema")
    require(contract.get("proposal") == {
        "name": "Repository Workspace V8",
        "status": "review-only",
        "requirement": {"id": "REQ-WEB-003", "status": "partial"},
    }, "contract: proposal boundary mismatch")
    require(contract.get("authority") == {
        "baseline": {
            "path": "docs/baseline-reqweb-v8-code-button-fidelity-receipt.md",
            "id": EXPECTED_BASELINE_ID,
            "sha256": EXPECTED_BASELINE_SHA256,
        },
        "reference": {
            "sourceId": EXPECTED_REFERENCE_ID,
            "sha256": EXPECTED_REFERENCE_SHA256,
            "width": EXPECTED_REFERENCE_DIMENSIONS[0],
            "height": EXPECTED_REFERENCE_DIMENSIONS[1],
        },
        "positionalParent": {
            "commit": POSITIONAL_PARENT_COMMIT,
            "tree": POSITIONAL_PARENT_TREE,
            "proposalPath": POSITIONAL_PARENT_PROPOSAL_PATH,
            "proposalTree": POSITIONAL_PARENT_PROPOSAL_TREE,
        },
        "approvedBase": {"commit": APPROVED_BASE_COMMIT, "tree": APPROVED_BASE_TREE},
    }, "contract: authority mismatch")
    require(contract.get("scope") == {
        "prefix": PROPOSAL_PREFIX,
        "productionImplementation": False,
        "humanApprovalRequired": True,
    }, "contract: scope mismatch")
    require(contract.get("facts") == EXPECTED_FACTS, "contract: captured facts mismatch")
    require(contract.get("captures") == EXPECTED_CAPTURE_CONTRACT, "contract: capture viewports mismatch")
    require(contract.get("codeButtonContract") == EXPECTED_CODE_BUTTON_CONTRACT,
            "contract: Code-button fidelity bounds mismatch")
    require(contract.get("morphologyContract") == EXPECTED_MORPHOLOGY_CONTRACT,
            "contract: morphology bounds mismatch")
    require(contract.get("alignmentContract") == EXPECTED_ALIGNMENT_CONTRACT,
            "contract: alignment and removal bounds mismatch")


def validate_authority(
    contract: dict,
    baseline_path: Path = BASELINE_PATH,
    reference_path: Path = REFERENCE_PATH,
) -> None:
    validate_contract(contract)
    require(baseline_path.is_file(), f"baseline receipt missing: {baseline_path}")
    require(sha256(baseline_path) == EXPECTED_BASELINE_SHA256, "baseline receipt SHA-256 mismatch")
    baseline_text = baseline_path.read_text(encoding="utf-8")
    require(EXPECTED_BASELINE_ID in baseline_text, "baseline receipt ID missing")
    require(POSITIONAL_PARENT_COMMIT in baseline_text, "baseline receipt V7 parent missing")
    require(reference_path.is_file(), f"concrete reference missing: {reference_path}")
    require(sha256(reference_path) == EXPECTED_REFERENCE_SHA256, "concrete reference SHA-256 mismatch")
    require(jpeg_dimensions(reference_path) == EXPECTED_REFERENCE_DIMENSIONS,
            "concrete reference dimensions mismatch")


def validate_rendered_sources(html_source: str, css_source: str, svg_source: str) -> None:
    combined = "\n".join((html_source, css_source, svg_source)).lower()
    vendor_tokens = (
        "github", "octicon", "ds4", "antirez", "deepseek", "rocm", "gguf", "cuda/mmq",
        "watch 0", "fork 0", "star 0",
    )
    for token in vendor_tokens:
        require(token not in combined, f"rendered source contains rejected vendor/reference token: {token}")
    require("refresh" not in combined,
            "rendered source contains the removed Refresh control, icon, slot, or spacer")
    require("clone / code" not in combined,
            "rendered source contains the rejected Clone / Code label")
    require("icon-clone" not in combined and 'data-icon-id="clone"' not in html_source.lower(),
            "rendered source contains the rejected clone/copy icon")
    require(not re.search(r"<(?:img|picture|canvas|iframe|video|object|embed)\b", html_source, re.I),
            "index.html: rendered or embedded image/media assets are forbidden")
    require("<script" not in html_source.lower(), "index.html: runtime script is forbidden")
    require(" style=" not in html_source.lower(), "index.html: inline style is forbidden")
    require(not re.search(r"\son[a-z]+\s*=", html_source, re.I),
            "index.html: inline event handler is forbidden")
    require(not re.search(r"(?:linear|radial|conic)-gradient\s*\(", css_source, re.I),
            "styles.css: gradients are forbidden")
    require(not re.search(r"(?:box|text)-shadow\s*:", css_source, re.I),
            "styles.css: shadows are forbidden")
    require(not re.search(r"(?:^|[;{])\s*(?:backdrop-)?filter\s*:", css_source, re.I | re.M),
            "styles.css: visual filters are forbidden")
    require(not re.search(r"border(?:-[a-z]+)?\s*:[^;{}]*\bdashed\b", css_source, re.I),
            "styles.css: V5-style dashed planned cards are forbidden")
    require(not re.search(r"text-transform\s*:\s*uppercase", css_source, re.I),
            "styles.css: uppercase transformation is forbidden")
    require(not re.search(r"letter-spacing\s*:", css_source, re.I),
            "styles.css: explicit letter tracking is forbidden")
    require("url(" not in css_source.lower(), "styles.css: external or embedded CSS assets are forbidden")
    require(":focus-visible" in css_source, "styles.css: visible keyboard focus treatment missing")
    for required_token in ("#eef3ef", "#0c776e", "#08282d"):
        require(required_token in css_source.lower(), f"styles.css: missing Magrathea token {required_token}")
    primary_rule = re.search(r"\.control-shape--primary\s*\{([^}]*)\}", css_source, re.I | re.S)
    require(primary_rule is not None, "styles.css: Code primary rule missing")
    primary_body = primary_rule.group(1).lower()
    require(re.search(r"\bcolor\s*:\s*#ffffff\s*;", primary_body) is not None
            and re.search(r"\bbackground\s*:\s*#0c776e\s*;", primary_body) is not None
            and re.search(r"\bborder-color\s*:\s*#0c776e\s*;", primary_body) is not None,
            "styles.css: Code surface must use exact #0c776e and #ffffff colors")
    require(re.search(r"grid-template-columns\s*:\s*minmax\(0,\s*1fr\)\s+112px\s+97px\s*;",
                      css_source, re.I) is not None,
            "styles.css: Code width and Go to file reclaimed-width grid changed")
    require(re.search(r"\.planned-control--code\s*\{[^}]*\bwidth\s*:\s*97px\s*;", css_source, re.I | re.S)
            is not None, "styles.css: Code width is not 97px")
    require(re.search(r"(?:planned-control--code|control-shape--primary)[^{,]*(?::hover|:active|:focus|\[aria-pressed)",
                      css_source, re.I) is None,
            "styles.css: inert Code silhouette has hover, pressed, or focus behavior")
    require(re.search(r"(?:planned-control--code|control-shape--primary)[^{]*\{[^}]*cursor\s*:\s*pointer",
                      css_source, re.I | re.S) is None,
            "styles.css: inert Code silhouette has a pointer cursor")
    for rejected_color in ("#f5f1e5", "#b7a36f", "#6b5220"):
        require(rejected_color not in css_source.lower(),
                f"styles.css: rejected V5 planned-card color {rejected_color}")
    parser = parse_html_source(html_source)
    rejected_layout_tokens = {"hero", "dashboard", "card", "tile", "roadmap", "statuspanel"}
    for node in parser.root.descendants():
        semantic_tokens: set[str] = set()
        for value in node.classes() | {node.attrs.get("id", "")}:
            semantic_tokens.update(part for part in re.split(r"[-_]", value) if part)
        require(not (semantic_tokens & rejected_layout_tokens),
                f"index.html: rejected card/dashboard presentation token on <{node.tag}>")
    overflow_labels = [node for node in nodes_with_class(parser, "planned-overflow-label")]
    require(len(overflow_labels) == 1
            and text_content(overflow_labels[0]) == "Planned controls · swipe horizontally",
            "index.html: exactly one planned overflow label is required")
    try:
        root = ET.fromstring(svg_source)
    except ET.ParseError as error:
        raise ValidationFailure(f"icons.svg: invalid XML: {error}") from error
    rejected_svg = {
        "linearGradient", "radialGradient", "filter", "mask", "pattern", "image",
        "foreignObject", "script", "style",
    }
    for element in root.iter():
        local = element.tag.rsplit("}", 1)[-1]
        require(local not in rejected_svg, f"icons.svg: rejected asset/effect element <{local}>")


def validate_references(parser: StrictHtmlParser, base: Path = BASE) -> None:
    ids = [node.attrs["id"] for node in nodes_with_attr(parser, "id")]
    require(len(ids) == len(set(ids)), "index.html: duplicate ID")
    id_set = set(ids)
    for node in parser.root.descendants():
        for attribute in ("href", "src"):
            value = node.attrs.get(attribute)
            if value is None:
                continue
            require(not re.match(r"^(?:https?:|file:|//|data:|javascript:)", value, re.I),
                    f"index.html: external or executable {attribute} forbidden: {value}")
            if node.tag == "use":
                require(re.fullmatch(r"\./icons\.svg#icon-[a-z-]+", value) is not None,
                        f"index.html: invalid sprite reference {value}")
            elif value.startswith("#"):
                require(value[1:] in id_set, f"index.html: unresolved fragment {value}")
            else:
                target, _, fragment = value.partition("#")
                require((base / target.removeprefix("./")).is_file(),
                        f"index.html: missing local asset {value}")
                require(not fragment, f"index.html: unsupported non-HTML asset fragment {value}")
        for attribute in ("aria-labelledby", "aria-describedby"):
            for reference in node.attrs.get(attribute, "").split():
                require(reference in id_set, f"index.html: unresolved {attribute} reference {reference}")


def validate_icon_inventory(icon_inventory: dict, base: Path = BASE) -> dict[str, dict]:
    require(icon_inventory.get("schemaVersion") == 4, "icon inventory: unsupported schema")
    require(icon_inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "positionalParentCommit": POSITIONAL_PARENT_COMMIT,
        "positionalParentTree": POSITIONAL_PARENT_TREE,
        "positionalParentProposalTree": POSITIONAL_PARENT_PROPOSAL_TREE,
        "approvedBaseCommit": APPROVED_BASE_COMMIT,
        "status": "review-only",
    }, "icon inventory: proposal authority mismatch")
    asset = icon_inventory.get("asset", {})
    require(asset == {
        "path": "icons.svg",
        "sha256": sha256(base / "icons.svg"),
        "parentAssetSha256": "69ac19e473289b6ad62b784653022e40cee7dfbb71b434b0eb1ebc51e300ecc4",
        "origin": "Original Magrathea geometric line work inherited from Repository Workspace V7",
        "derivedFrom": [
            "Repository Workspace V7 original Magrathea sprite with the unused clone symbol omitted"
        ],
        "codeSymbolPreservedByteForByte": True,
        "thirdPartyAssetsUsed": False,
        "vendorMarksUsed": False,
    }, "icon inventory: asset provenance or hash mismatch")
    require(icon_inventory.get("grammar") == {
        "coordinateGrid": "0 0 24 24",
        "registeredRenderSizesPx": [16, 20],
        "strokeWidth": 1.75,
        "strokeLineCap": "round",
        "strokeLineJoin": "round",
        "colorModel": "currentColor",
        "filledPlates": False,
        "gradients": False,
        "filters": False,
        "shadows": False,
    }, "icon inventory: flat grammar mismatch")
    icons = icon_inventory.get("icons")
    require(isinstance(icons, list) and icons, "icon inventory: no icons")
    records: dict[str, dict] = {}
    required_fields = {"semanticId", "symbolId", "purpose", "sizesUsedPx", "origin"}
    for item in icons:
        require(set(item) == required_fields, f"icon inventory: fields drift for {item.get('semanticId')}")
        semantic_id = item["semanticId"]
        require(semantic_id not in {"refresh", "clone"},
                "icon inventory: removed Refresh or rejected clone/copy icon is forbidden")
        require(re.fullmatch(r"[a-z][a-z-]*", semantic_id) is not None,
                f"icon inventory: invalid semantic ID {semantic_id}")
        require(semantic_id not in records, f"icon inventory: duplicate semantic ID {semantic_id}")
        require(item["symbolId"] == f"icon-{semantic_id}",
                f"icon inventory: symbol mismatch for {semantic_id}")
        require(item["origin"] in {"original-magrathea", "original-magrathea-v6"},
                f"icon inventory: non-original icon {semantic_id}")
        require(item["sizesUsedPx"] == EXPECTED_ICON_SIZES.get(semantic_id),
                f"icon inventory: size or icon drift for {semantic_id}")
        require(normalized(item["purpose"]), f"icon inventory: missing purpose for {semantic_id}")
        records[semantic_id] = item
    require(set(records) == set(EXPECTED_ICON_SIZES), "icon inventory: semantic set drift")

    svg_path = base / "icons.svg"
    try:
        root = ET.parse(svg_path).getroot()
    except ET.ParseError as error:
        raise ValidationFailure(f"icons.svg: invalid XML: {error}") from error
    require(root.tag.rsplit("}", 1)[-1] == "svg", "icons.svg: root must be svg")
    symbols = [element for element in list(root) if element.tag.rsplit("}", 1)[-1] == "symbol"]
    require(len(symbols) == len(list(root)), "icons.svg: root may contain only symbols")
    symbol_ids = [symbol.get("id") for symbol in symbols]
    require(len(symbol_ids) == len(set(symbol_ids)), "icons.svg: duplicate symbol ID")
    require(set(symbol_ids) == {item["symbolId"] for item in icons}, "icons.svg: symbol inventory drift")
    for symbol in symbols:
        require(symbol.get("viewBox") == "0 0 24 24", f"icons.svg: wrong viewBox for {symbol.get('id')}")
        require(symbol.get("fill") == "none", f"icons.svg: filled icon plate in {symbol.get('id')}")
        require(symbol.get("stroke") == "currentColor", f"icons.svg: fixed color in {symbol.get('id')}")
        require(symbol.get("stroke-width") == "1.75", f"icons.svg: stroke width drift in {symbol.get('id')}")
        require(symbol.get("stroke-linecap") == "round", f"icons.svg: line cap drift in {symbol.get('id')}")
        require(symbol.get("stroke-linejoin") == "round", f"icons.svg: line join drift in {symbol.get('id')}")

    parent_result = subprocess.run(
        ["git", "show", f"{POSITIONAL_PARENT_COMMIT}:{POSITIONAL_PARENT_PROPOSAL_PATH}/icons.svg"],
        cwd=REPOSITORY_ROOT,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=False,
    )
    require(parent_result.returncode == 0,
            "icons.svg: unable to read the bound V7 parent sprite")
    require(hashlib.sha256(parent_result.stdout).hexdigest() == asset["parentAssetSha256"],
            "icons.svg: V7 parent sprite hash mismatch")
    parent_root = ET.fromstring(parent_result.stdout)
    code_symbol_pattern = re.compile(
        rb'  <symbol id="icon-code"[^>]*>.*?^  </symbol>\n',
        re.MULTILINE | re.DOTALL,
    )
    parent_code_bytes = code_symbol_pattern.search(parent_result.stdout)
    current_code_bytes = code_symbol_pattern.search(svg_path.read_bytes())
    require(parent_code_bytes is not None and current_code_bytes is not None
            and current_code_bytes.group(0) == parent_code_bytes.group(0),
            "icons.svg: original V7 icon geometry changed for code symbol bytes")
    parent_symbols = {
        element.get("id"): ET.tostring(element, encoding="utf-8")
        for element in list(parent_root)
        if element.tag.rsplit("}", 1)[-1] == "symbol"
    }
    current_symbols = {element.get("id"): ET.tostring(element, encoding="utf-8") for element in symbols}
    require(set(current_symbols) == set(parent_symbols) - {"icon-clone"},
            "icons.svg: original V7 symbol set drift beyond omission of the clone icon")
    require(all(current_symbols[symbol_id] == parent_symbols[symbol_id] for symbol_id in current_symbols),
            "icons.svg: original V7 icon geometry changed")
    require(current_symbols["icon-code"] == parent_symbols["icon-code"],
            "icons.svg: original Magrathea code icon changed")
    return records


def validate_control_inventory(control_inventory: dict, icon_records: dict[str, dict]) -> dict[str, dict]:
    require(control_inventory.get("schemaVersion") == 4, "control inventory: unsupported schema")
    require(control_inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "positionalParentCommit": POSITIONAL_PARENT_COMMIT,
        "positionalParentTree": POSITIONAL_PARENT_TREE,
        "positionalParentProposalTree": POSITIONAL_PARENT_PROPOSAL_TREE,
        "approvedBaseCommit": APPROVED_BASE_COMMIT,
        "status": "review-only",
        "requirementStatus": "partial",
    }, "control inventory: proposal authority mismatch")
    require(set(control_inventory.get("classificationDefinitions", {})) == ACTION_CLASSES | NONACTION_CLASSES,
            "control inventory: classification definitions mismatch")
    require(control_inventory.get("snapshot") == EXPECTED_FACTS, "control inventory: snapshot mismatch")
    controls = control_inventory.get("controls")
    require(isinstance(controls, list) and controls, "control inventory: no controls")
    records: dict[str, dict] = {}
    required_fields = {
        "controlId", "page", "classification", "availability", "widgetCategory",
        "primaryLabel", "iconIds", "location", "interaction", "visibleReason",
    }
    for item in controls:
        require(set(item) == required_fields, f"control inventory: fields drift for {item.get('controlId')}")
        control_id = item["controlId"]
        require(control_id != "refresh-repository-action",
                "control inventory: removed Refresh control is forbidden")
        require(re.fullmatch(r"[a-z][a-z0-9-]*", control_id) is not None,
                f"control inventory: invalid ID {control_id}")
        require(control_id not in records, f"control inventory: duplicate ID {control_id}")
        require(item["page"] == "index.html", f"control inventory: wrong page for {control_id}")
        require(item["widgetCategory"] == EXPECTED_CONTROL_CATEGORIES.get(control_id),
                f"control inventory: widget category changed for {control_id}")
        require(item["primaryLabel"] == EXPECTED_PRIMARY_LABELS.get(control_id),
                f"control inventory: primary label changed for {control_id}")
        require(isinstance(item["iconIds"], list)
                and all(icon_id in icon_records for icon_id in item["iconIds"]),
                f"control inventory: unknown icon for {control_id}")
        require("clone" not in item["iconIds"],
                f"control inventory: rejected clone/copy icon for {control_id}")
        if control_id == "planned-code":
            require(item["iconIds"] == ["code", "chevron"],
                    "control inventory: Code must use the original code icon and right chevron")
        require(normalized(item["location"]), f"control inventory: empty location for {control_id}")
        if control_id in EXPECTED_PLANNED_REASONS:
            require(item["classification"] == "planned-inert" and item["availability"] == "planned",
                    f"control inventory: planned classification drift for {control_id}")
            require(item["interaction"] == "none", f"control inventory: planned interaction for {control_id}")
            require(item["visibleReason"] == EXPECTED_PLANNED_REASONS[control_id][1],
                    f"control inventory: planned reason drift for {control_id}")
        elif control_id in EXPECTED_NAVIGATION_IDS:
            require(item["classification"] == "navigation" and item["availability"] == "available",
                    f"control inventory: navigation classification drift for {control_id}")
            require(item["visibleReason"] is None and item["interaction"] != "none",
                    f"control inventory: navigation interaction drift for {control_id}")
        else:
            require(control_id in EXPECTED_FACTUAL_IDS, f"control inventory: unexpected control {control_id}")
            require(item["classification"] == "factual-summary" and item["availability"] == "factual",
                    f"control inventory: factual classification drift for {control_id}")
            require(item["interaction"] == "none" and item["visibleReason"] is None,
                    f"control inventory: factual interaction drift for {control_id}")
        records[control_id] = item
    require(set(records) == set(EXPECTED_CONTROL_CATEGORIES), "control inventory: control set drift")
    return records


def validate_widget_geometry_inventory(inventory: dict, control_records: dict[str, dict]) -> None:
    require(inventory.get("schemaVersion") == 4, "widget geometry inventory: unsupported schema")
    require(inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "positionalParentCommit": POSITIONAL_PARENT_COMMIT,
        "positionalParentTree": POSITIONAL_PARENT_TREE,
        "positionalParentProposalTree": POSITIONAL_PARENT_PROPOSAL_TREE,
        "approvedBaseCommit": APPROVED_BASE_COMMIT,
        "status": "review-only",
    }, "widget geometry inventory: proposal authority mismatch")
    desktop = inventory.get("desktopTargets", {})
    expected_desktop = EXPECTED_MORPHOLOGY_CONTRACT["desktop"]
    require(desktop == {
        "viewports": expected_desktop["viewportNames"],
        "visibleControlHeightPx": expected_desktop["visibleControlHeightPx"],
        "layoutBorderWidthPx": expected_desktop["borderedControlBorderPx"],
        "controlRadiusPx": expected_desktop["controlRadiusPx"],
        "horizontalPaddingPx": expected_desktop["controlHorizontalPaddingPx"],
        "fontSizePx": expected_desktop["controlFontSizePx"],
        "adjacentGapPx": expected_desktop["adjacentControlGapPx"],
        "commitRowHeightPx": expected_desktop["commitRowHeightPx"],
        "fileRowHeightPx": expected_desktop["fileRowHeightPx"],
        "fileFrameTopRadiusPx": expected_desktop["fileFrameTopRadiusPx"],
        "mainSidebarGapPx": {
            "target": 28,
            "minimum": expected_desktop["minimumMainSidebarGapPx"],
            "maximum": expected_desktop["maximumMainSidebarGapPx"],
        },
    }, "widget geometry inventory: desktop targets drift")
    require(inventory.get("codeButton") == {
        "controlId": "planned-code",
        "widthPx": 97,
        "heightPx": 31,
        "borderPx": 1,
        "radiusPx": 6,
        "horizontalPaddingPx": 8,
        "backgroundHex": "#0c776e",
        "foregroundHex": "#ffffff",
        "iconId": "code",
        "label": "Code",
        "chevronIconId": "chevron",
        "chevronAlignment": "right",
        "splitBoundary": False,
        "precedingControlId": "planned-add-file",
        "precedingGapPx": 8,
        "rightEdgeMaximumDriftPx": 1,
        "parentGoToFileWidthPx": 160,
        "goToFileWidthPx": 199,
        "reclaimedWidthPx": 39,
        "trailingSpacerMaximumPx": 1,
        "status": "Planned",
        "reason": "No link",
        "interaction": "none",
    }, "widget geometry inventory: Code-button geometry drift")
    categories = inventory.get("widgetCategories")
    require(isinstance(categories, list), "widget geometry inventory: categories missing")
    observed_categories: dict[str, list[str]] = {}
    for item in categories:
        require(set(item) in (
            {"category", "controlIds", "geometryRole"},
            {"category", "controlIds", "geometryRole", "surfaceContract"},
        ), f"widget geometry inventory: category fields drift for {item.get('category')}")
        category = item["category"]
        require(category not in observed_categories, f"widget geometry inventory: duplicate category {category}")
        observed_categories[category] = item["controlIds"]
        for control_id in item["controlIds"]:
            require(control_records[control_id]["widgetCategory"] == category,
                    f"widget geometry inventory: category/control mismatch for {control_id}")
        if item["geometryRole"] == "toolbar-control":
            surface = item.get("surfaceContract", {})
            require(surface.get("radiusPx") == 6, f"widget geometry inventory: radius drift for {category}")
            require(surface.get("horizontalPaddingPx") in {6, 8},
                    f"widget geometry inventory: padding drift for {category}")
            require(surface.get("borderPresentation") in {
                "neutral", "transparent-reserved", "solid-primary",
            }, f"widget geometry inventory: border presentation drift for {category}")
            expected_split = category == "dropdown-button"
            require(surface.get("splitBoundary") is expected_split,
                    f"widget geometry inventory: split-boundary drift for {category}")
    expected_by_category: dict[str, list[str]] = {}
    for control_id, category in EXPECTED_CONTROL_CATEGORIES.items():
        expected_by_category.setdefault(category, []).append(control_id)
    require(observed_categories == expected_by_category,
            "widget geometry inventory: exact category inventory drift")
    groups = inventory.get("geometryGroups")
    require(isinstance(groups, list) and len(groups) == 2, "widget geometry inventory: groups drift")
    require({item["groupId"]: item["memberControlIds"] for item in groups} == EXPECTED_GROUPS,
            "widget geometry inventory: group members drift")
    require(all(item.get("desktopGapPx") == 8 for item in groups),
            "widget geometry inventory: group gap drift")
    require(inventory.get("fileFrame") == {
        "frameSelector": ".code-browser",
        "commitSelector": ".commit-row",
        "rowsSelector": ".file-row",
        "borderPx": 1,
        "topRadiusPx": 6,
        "commitRowTargetPx": 47,
        "fileRowTargetPx": 37,
        "historyColumnSelector": ".file-row__history",
        "historyColumnCount": 0,
        "maximumCommitToRowsGapPx": 1,
    }, "widget geometry inventory: file-frame contract drift")
    require(inventory.get("sidebar") == {
        "selector": ".repository-sidebar",
        "attachedFrameAllowed": False,
        "enclosingBackgroundAllowed": False,
        "enclosingRadiusAllowed": False,
        "sectionSelector": ".sidebar-section",
        "sectionSeparatorPx": 1,
        "desktopGapTargetPx": 28,
    }, "widget geometry inventory: sidebar contract drift")
    require(inventory.get("surfaceTreatment") == {
        "gradients": False,
        "shadows": False,
        "filters": False,
        "dashedBorders": False,
        "uppercaseTransformation": False,
        "positiveLetterTracking": False,
        "thickOutlines": False,
    }, "widget geometry inventory: surface treatment drift")
    require(inventory.get("mobile") == {
        "viewport": "mobile",
        "minimumActiveTargetPx": 44,
        "visibleToolbarControlHeightRemainsPx": 31,
        "onlyHorizontalOverflowRegion": "planned-toolbar-scroll",
        "onlyOverflowLabel": "Planned controls · swipe horizontally",
        "sidebarFollowsPrimaryContent": True,
    }, "widget geometry inventory: mobile contract drift")
    require(inventory.get("desktopAlignment") == {
        **EXPECTED_ALIGNMENT_CONTRACT["desktop"],
        "gridSelector": ".workspace-grid",
        "primarySelector": ".repository-primary",
        "toolbarSelector": ".repository-toolbar",
        "fileFrameSelector": ".code-browser",
        "secondarySelector": ".repository-sidebar",
        "toolbarControlOrder": EXPECTED_TOOLBAR_ORDER,
        "toolbarLastControlId": "planned-code",
        "emptyToolbarSlotsAllowed": False,
    }, "widget geometry inventory: desktop alignment or removed-slot contract drift")


def validate_html(
    html_source: str,
    icon_records: dict[str, dict],
    control_records: dict[str, dict],
    base: Path = BASE,
) -> StrictHtmlParser:
    parser = parse_html_source(html_source)
    validate_references(parser, base)
    observed_controls: dict[str, HtmlNode] = {}
    observed_icon_sizes: dict[str, set[int]] = {semantic_id: set() for semantic_id in icon_records}

    actionables = [node for node in parser.root.descendants() if is_actionable(node)]
    for node in actionables:
        control_id = node.attrs.get("data-control-id")
        require(control_id, f"index.html: actionable <{node.tag}> lacks control ID")
        require(node.attrs.get("data-control-class") in ACTION_CLASSES,
                f"index.html: actionable {control_id} has non-action classification")
        labels = [candidate for candidate in node.descendants(include_self=True)
                  if "data-primary-label" in candidate.attrs]
        require(any(text_content(label, visible_only=True) for label in labels),
                f"index.html: icon-only or hidden-label action {control_id}")
        require("disabled" not in node.attrs and node.attrs.get("aria-disabled") != "true",
                f"index.html: available action {control_id} is disabled")

    for node in nodes_with_attr(parser, "data-control-id"):
        control_id = node.attrs["data-control-id"]
        require(control_id not in observed_controls, f"index.html: duplicate control ID {control_id}")
        classification = node.attrs.get("data-control-class")
        require(classification in ACTION_CLASSES | NONACTION_CLASSES,
                f"index.html: invalid classification for {control_id}")
        require(is_actionable(node) == (classification in ACTION_CLASSES),
                f"index.html: semantic interaction mismatch for {control_id}")
        require(node.attrs.get("data-widget-category") == EXPECTED_CONTROL_CATEGORIES.get(control_id),
                f"index.html: widget category changed for {control_id}")
        observed_controls[control_id] = node

    for svg in [node for node in parser.root.descendants() if node.tag == "svg"]:
        require("icon" in svg.classes(), "index.html: unregistered SVG wrapper")
        semantic_id = svg.attrs.get("data-icon-id", "")
        require(semantic_id in icon_records, f"index.html: unknown icon {semantic_id!r}")
        try:
            width = int(svg.attrs.get("width", "0"))
            height = int(svg.attrs.get("height", "0"))
            declared = int(svg.attrs.get("data-icon-size", "0"))
        except ValueError as error:
            raise ValidationFailure(f"index.html: invalid icon size for {semantic_id}") from error
        require(width == height == declared and declared in {16, 20},
                f"index.html: unregistered icon size for {semantic_id}")
        require(f"icon--{declared}" in svg.classes(), f"index.html: icon size class mismatch for {semantic_id}")
        require(svg.attrs.get("aria-hidden") == "true" and svg.attrs.get("focusable") == "false",
                f"index.html: decorative icon accessibility mismatch for {semantic_id}")
        children = element_children(svg)
        require(len(children) == 1 and children[0].tag == "use",
                f"index.html: icon {semantic_id} must contain one sprite use")
        require(children[0].attrs.get("href") == f"./icons.svg#icon-{semantic_id}",
                f"index.html: icon source mismatch for {semantic_id}")
        observed_icon_sizes[semantic_id].add(declared)

    require(set(observed_controls) == set(control_records), "index.html: DOM/control inventory drift")
    for control_id, record in control_records.items():
        node = observed_controls[control_id]
        require(node.attrs.get("data-control-class") == record["classification"],
                f"index.html: control classification mismatch for {control_id}")
        primary_labels = [candidate for candidate in node.descendants(include_self=True)
                          if "data-primary-label" in candidate.attrs]
        require(len(primary_labels) == 1, f"index.html: primary label count mismatch for {control_id}")
        require(text_content(primary_labels[0], visible_only=True) == record["primaryLabel"],
                f"index.html: primary label mismatch for {control_id}")
        icon_ids = [
            candidate.attrs["data-icon-id"]
            for candidate in node.descendants(include_self=True)
            if "data-icon-id" in candidate.attrs
        ]
        require(icon_ids == record["iconIds"], f"index.html: icon order mismatch for {control_id}")

    for semantic_id, record in icon_records.items():
        require(sorted(observed_icon_sizes[semantic_id]) == record["sizesUsedPx"],
                f"index.html: icon usage size drift for {semantic_id}")

    planned_nodes = nodes_with_attr(parser, "data-planned-location")
    require(len(planned_nodes) == len(EXPECTED_PLANNED_REASONS), "index.html: planned item count mismatch")
    toolbar_ids: set[str] = set()
    sidebar_ids: set[str] = set()
    for node in planned_nodes:
        control_id = node.attrs.get("data-control-id", "")
        require(node.attrs.get("data-control-class") == "planned-inert",
                f"index.html: planned classification mismatch for {control_id}")
        require(node.attrs.get("data-interaction") == "none",
                f"index.html: planned interaction mismatch for {control_id}")
        require(node.attrs.get("aria-disabled") == "true",
                f"index.html: planned item {control_id} lacks disabled state")
        require(not any(is_actionable(candidate) for candidate in node.descendants(include_self=True)),
                f"index.html: planned item {control_id} is interactive")
        visible = text_content(node, visible_only=True)
        require(not re.search(r"[#\d]", visible), f"index.html: planned item {control_id} contains a number")
        status_nodes = [
            candidate for candidate in node.descendants()
            if "planned-status" in candidate.classes()
            or (candidate.tag == "strong" and candidate.ancestor_with_class("control-meta") is not None)
        ]
        reason_nodes = [candidate for candidate in node.descendants() if "planned-reason" in candidate.classes()]
        primary_nodes = [candidate for candidate in node.descendants() if "data-primary-label" in candidate.attrs]
        require(len(status_nodes) == 1 and text_content(status_nodes[0]) == "Planned",
                f"index.html: planned status mismatch for {control_id}")
        require(len(reason_nodes) == 1
                and text_content(reason_nodes[0]) == EXPECTED_PLANNED_REASONS[control_id][1],
                f"index.html: planned reason mismatch for {control_id}")
        require(len(primary_nodes) == 1
                and text_content(primary_nodes[0]) == EXPECTED_PLANNED_REASONS[control_id][0],
                f"index.html: planned primary label mismatch for {control_id}")
        require(not is_descendant_of(reason_nodes[0], primary_nodes[0]),
                f"index.html: planned reason is inside primary label for {control_id}")
        location = node.attrs["data-planned-location"]
        if location == "toolbar":
            require(node.ancestor_with_class("repository-toolbar") is not None,
                    f"index.html: toolbar planned item detached: {control_id}")
            surfaces = [candidate for candidate in node.descendants() if "data-control-surface" in candidate.attrs]
            require(len(surfaces) == 1, f"index.html: planned toolbar silhouette mismatch for {control_id}")
            toolbar_ids.add(control_id)
        elif location == "sidebar":
            require(node.ancestor_with_class("repository-sidebar") is not None,
                    f"index.html: sidebar planned item detached: {control_id}")
            require(node.attrs.get("data-widget-category") == "unboxed-summary",
                    f"index.html: sidebar planned item became a framed control: {control_id}")
            sidebar_ids.add(control_id)
        else:
            raise ValidationFailure(f"index.html: unknown planned location for {control_id}")
    require(toolbar_ids == EXPECTED_PLANNED_TOOLBAR, "index.html: toolbar planned coverage mismatch")
    require(sidebar_ids == EXPECTED_PLANNED_SIDEBAR, "index.html: sidebar planned coverage mismatch")

    surfaces = nodes_with_attr(parser, "data-control-surface")
    surface_owners = [surface.parent.attrs.get("data-control-id", "") for surface in surfaces]
    require(surface_owners == EXPECTED_TOOLBAR_ORDER,
            "index.html: toolbar silhouette ownership or order mismatch")
    split_owners = []
    for split in nodes_with_attr(parser, "data-split-boundary"):
        current = split.parent
        while current is not None and "data-control-id" not in current.attrs:
            current = current.parent
        require(current is not None, "index.html: detached split boundary")
        split_owners.append(current.attrs["data-control-id"])
    require(split_owners == ["planned-add-file"],
            "index.html: Code must not contain an internal split divider")

    code_control = observed_controls["planned-code"]
    require(code_control.tag == "div", "index.html: Code must remain a noninteractive div")
    require(code_control.attrs.get("data-interaction") == "none"
            and code_control.attrs.get("aria-disabled") == "true",
            "index.html: Code inert semantics changed")
    require(not ({"tabindex", "role", "aria-pressed"} & set(code_control.attrs)),
            "index.html: Code acquired tabindex, role, or pressed semantics")
    code_surface = next(
        candidate for candidate in code_control.descendants()
        if "data-control-surface" in candidate.attrs
    )
    code_surface_children = element_children(code_surface)
    require(len(code_surface_children) == 3
            and code_surface_children[0].tag == "svg"
            and code_surface_children[0].attrs.get("data-icon-id") == "code"
            and code_surface_children[1].tag == "span"
            and "data-primary-label" in code_surface_children[1].attrs
            and text_content(code_surface_children[1]) == "Code"
            and code_surface_children[2].tag == "svg"
            and code_surface_children[2].attrs.get("data-icon-id") == "chevron"
            and "control-chevron" in code_surface_children[2].classes(),
            "index.html: Code content must be original code icon, exact label, and right-aligned chevron")
    code_status = next(
        candidate for candidate in code_control.descendants()
        if candidate.tag == "strong" and candidate.ancestor_with_class("control-meta") is not None
    )
    code_reason = next(
        candidate for candidate in code_control.descendants()
        if "planned-reason" in candidate.classes()
    )
    require(text_content(code_status) == "Planned" and text_content(code_reason) == "No link",
            "index.html: Code must visibly expose Planned and No link")
    require(not is_descendant_of(code_status, code_surface)
            and not is_descendant_of(code_reason, code_surface),
            "index.html: Code status and reason must remain outside the primary surface")

    toolbar = nodes_with_class(parser, "repository-toolbar")
    grid = nodes_with_class(parser, "workspace-grid")
    primary = nodes_with_class(parser, "repository-primary")
    code_browser = nodes_with_class(parser, "code-browser")
    sidebar = nodes_with_class(parser, "repository-sidebar")
    commit_row = nodes_with_class(parser, "commit-row")
    file_list = nodes_with_class(parser, "file-list")
    required_regions = (toolbar, grid, primary, code_browser, sidebar, commit_row, file_list)
    require(all(len(group) == 1 for group in required_regions),
            "index.html: required aligned regions must occur exactly once")
    require(primary[0].parent is grid[0] and sidebar[0].parent is grid[0],
            "index.html: desktop grid must own primary and sidebar columns before the toolbar")
    require(element_children(grid[0]) == [primary[0], sidebar[0]],
            "index.html: primary column must precede the secondary sidebar column")
    require(toolbar[0].parent is primary[0] and code_browser[0].parent is primary[0],
            "index.html: toolbar and file frame must share the primary column")
    require(element_children(primary[0]) == [toolbar[0], code_browser[0]],
            "index.html: toolbar must immediately precede the file frame in primary")
    toolbar_children = element_children(toolbar[0])
    require(len(toolbar_children) == 2
            and toolbar_children[0].attrs.get("data-control-id") == "planned-branch-selector"
            and "planned-toolbar-region" in toolbar_children[1].classes(),
            "index.html: toolbar contains an empty, late, or removed-control slot")
    layouts = nodes_with_class(parser, "planned-toolbar-layout")
    action_groups = nodes_with_class(parser, "toolbar-action-group")
    destination_groups = nodes_with_class(parser, "destination-group")
    require(len(layouts) == len(action_groups) == len(destination_groups) == 1,
            "index.html: toolbar group structure drift")
    require(element_children(layouts[0]) == [destination_groups[0], action_groups[0]],
            "index.html: toolbar groups changed order or acquired a spacer")
    require([node.attrs.get("data-control-id") for node in element_children(action_groups[0])] == [
        "planned-go-to-file", "planned-add-file", "planned-code",
    ], "index.html: Code must be the final toolbar silhouette without a reserved slot")
    code_children = element_children(code_browser[0])
    require(code_children[:2] == [commit_row[0], file_list[0]],
            "index.html: commit row must be integrated immediately above file rows")
    root_entries = [node.attrs["data-root-entry"] for node in nodes_with_attr(parser, "data-root-entry")]
    require(root_entries == EXPECTED_FACTS["rootEntries"], "index.html: root entries changed or reordered")
    file_items = element_children(file_list[0])
    require(len(file_items) == 3, "index.html: file row count mismatch")
    for item in file_items:
        rows = [node for node in item.descendants() if "file-row" in node.classes()]
        require(len(rows) == 1, "index.html: file row structure mismatch")
        children = element_children(rows[0])
        require(len(children) == 2 and children[0].tag == "svg" and children[1].tag == "span",
                "index.html: fabricated file-history column found")
    require(not nodes_with_class(parser, "file-row__history"),
            "index.html: fabricated file-history column found")
    require(not ({"card", "panel", "tile"} & sidebar[0].classes()),
            "index.html: sidebar became a framed card")
    return parser


def validate_facts(parser: StrictHtmlParser) -> None:
    expected_values = {
        "repository-route": EXPECTED_FACTS["repositoryRoute"],
        "ref": EXPECTED_FACTS["canonicalRef"],
        "local-ref": EXPECTED_FACTS["localRef"],
        "commit": EXPECTED_FACTS["commit"],
        "root-entry": None,
        "commit-count": str(EXPECTED_FACTS["commitCount"]),
        "pull-request-number": str(EXPECTED_FACTS["pullRequest"]["number"]),
        "pull-request-title": EXPECTED_FACTS["pullRequest"]["title"],
        "pull-request-status": EXPECTED_FACTS["pullRequest"]["status"],
    }
    observed: dict[str, list[tuple[str, str]]] = {}
    for node in nodes_with_attr(parser, "data-fact-key"):
        key = node.attrs["data-fact-key"]
        value = node.attrs.get("data-fact-value", "")
        observed.setdefault(key, []).append((value, text_content(node, visible_only=True)))
    require(set(observed) == set(expected_values), "index.html: fact marker set mismatch")
    for key, expected in expected_values.items():
        if key == "root-entry":
            require([value for value, _ in observed[key]] == EXPECTED_FACTS["rootEntries"],
                    "index.html: root-entry facts mismatch")
        else:
            require(observed[key] and {value for value, _ in observed[key]} == {expected},
                    f"index.html: wrong fact value for {key}")
    require({text for _, text in observed["ref"]} == {EXPECTED_FACTS["canonicalRef"]},
            "index.html: canonical ref must be fully visible")
    require({text for _, text in observed["local-ref"]} == {EXPECTED_FACTS["localRef"]},
            "index.html: local ref label mismatch")
    body = next(node for node in parser.root.descendants() if node.tag == "body")
    visible = text_content(body, visible_only=True)
    object_ids = set(re.findall(r"\b[0-9a-f]{40}\b", visible))
    require(object_ids == {EXPECTED_COMMIT}, "index.html: object ID facts changed")
    uuids = set(re.findall(r"\b[0-9a-f]{8}-[0-9a-f-]{27,}\b", visible, re.I))
    require(not uuids, "index.html: unnecessary technical repository ID rendered")
    require(not re.search(r"\b(?:stars?|watchers?|forks?|license|timestamps?|authors?)\b", visible, re.I),
            "index.html: unsupported repository metric or detail rendered")
    for required in (
        "Magrathea", "manticore/magrathea/git", "refs/heads/main", "main", EXPECTED_COMMIT,
        "pom.xml", "project.md", "src", "Two commits", "#42", "Document forge navigation", "OPEN",
    ):
        require(required in visible, f"index.html: required approved fact or identity not visible: {required}")


def validate_capture_metrics(capture: dict, expected: dict) -> None:
    name = capture.get("name", "unknown")
    require(set(capture) == {"page", "name", "width", "height", "path", "sha256", "metrics"},
            f"screenshot inventory: fields drift for {name}")
    require({key: capture[key] for key in ("page", "name", "width", "height", "path")} == expected,
            f"screenshot inventory: viewport contract mismatch for {name}")
    metrics = capture.get("metrics", {})
    required_metric_fields = {
        "documentWidthPx", "bodyWidthPx", "contentTopPx", "fileRowsTopPx",
        "toolbarToContentGapPx", "commitToRowsGapPx", "mainSidebarGapPx",
        "fileWidthRatio", "sidebarWidthRatio", "minimumActiveTargetWidthPx",
        "minimumActiveTargetHeightPx", "sidebarFollowsPrimaryContent",
        "horizontalOverflowRegions", "renderedOverflowLabelCount", "overflowLabel",
        "overlapCounts", "alignment", "toolbarWidgets", "codeButton", "geometryGroups", "fileFrame",
        "sidebarFrame", "plannedItems", "exactFactValues",
    }
    require(set(metrics) == required_metric_fields, f"screenshot inventory: metric fields drift for {name}")
    require(metrics["documentWidthPx"] <= capture["width"] and metrics["bodyWidthPx"] <= capture["width"],
            f"screenshot inventory: page overflow for {name}")
    require(metrics["toolbarToContentGapPx"] <= 1,
            f"screenshot inventory: detached toolbar for {name}")
    require(metrics["commitToRowsGapPx"] <= 1,
            f"screenshot inventory: detached commit row for {name}")
    overlap_counts = metrics["overlapCounts"]
    require(set(overlap_counts) == {
        "actions", "siblings", "toolbarWidgets", "blockedCenters", "clippedActionLabels",
        "clippedWidgetLabels", "viewportEscapes",
    } and all(value == 0 for value in overlap_counts.values()),
            f"screenshot inventory: overlap, clipping, blocking, or escape found for {name}")

    alignment = metrics["alignment"]
    require(set(alignment) == {
        "workspaceGridBounds", "primaryBounds", "toolbarBounds", "fileFrameBounds",
        "sidebarBounds", "toolbarFileLeftEdgeDeltaPx", "toolbarFileRightEdgeDeltaPx",
        "codeFileRightEdgeDeltaPx", "sidebarToolbarTopDeltaPx",
        "toolbarSidebarIntrusionPx", "silhouetteTopSpreadPx", "silhouetteBottomSpreadPx",
        "reasonBaselineSpreadPx", "reasonsOutsidePrimaryCount",
    }, f"screenshot inventory: alignment fields drift for {name}")
    for field in ("workspaceGridBounds", "primaryBounds", "toolbarBounds", "fileFrameBounds", "sidebarBounds"):
        require(set(alignment[field]) == {"top", "right", "bottom", "left", "width", "height"},
                f"screenshot inventory: alignment bounds drift for {field} in {name}")

    widgets = metrics["toolbarWidgets"]
    require(isinstance(widgets, list)
            and [item.get("controlId") for item in widgets] == EXPECTED_TOOLBAR_ORDER,
            f"screenshot inventory: toolbar widget order or removed Refresh drift for {name}")
    required_widget_fields = {
        "controlId", "widgetCategory", "visibleBounds", "targetBounds", "primaryLabel",
        "primaryLabelColor", "iconIds", "iconColors", "chevronRightInsetPx", "borderWidthsPx",
        "borderStyles", "borderColors", "radiiPx", "paddingPx", "fontSizePx",
        "letterSpacingPx", "textTransform", "splitBoundaryCount", "cursor",
        "foregroundColor", "backgroundColor",
    }
    for widget in widgets:
        control_id = widget["controlId"]
        require(set(widget) == required_widget_fields,
                f"screenshot inventory: widget fields drift for {control_id} in {name}")
        require(widget["widgetCategory"] == EXPECTED_CONTROL_CATEGORIES[control_id],
                f"screenshot inventory: changed widget category for {control_id} in {name}")
        require(widget["primaryLabel"] == EXPECTED_PRIMARY_LABELS[control_id],
                f"screenshot inventory: toolbar label drift for {control_id} in {name}")
        require(between(widget["visibleBounds"]["height"], 30, 32),
                f"screenshot inventory: control outside 30–32px for {control_id} in {name}")
        require(all_edges_between(widget["borderWidthsPx"], 0.75, 1.25),
                f"screenshot inventory: excessive control border for {control_id} in {name}")
        require(set(widget["borderStyles"].values()) == {"solid"},
                f"screenshot inventory: non-solid control border for {control_id} in {name}")
        require(all_radii_between(widget["radiiPx"], 4, 8),
                f"screenshot inventory: excessive control radius for {control_id} in {name}")
        padding = widget["paddingPx"]
        require(set(padding) == {"left", "right"}
                and all(between(value, 6, 10) for value in padding.values()),
                f"screenshot inventory: excessive control padding for {control_id} in {name}")
        require(between(widget["fontSizePx"], 12, 14),
                f"screenshot inventory: control font size drift for {control_id} in {name}")
        require(widget["letterSpacingPx"] <= 0.1 and widget["textTransform"] == "none",
                f"screenshot inventory: uppercase tracking for {control_id} in {name}")
        require(widget["splitBoundaryCount"] == EXPECTED_SPLIT_BOUNDARIES.get(control_id, 0),
                f"screenshot inventory: split boundary drift for {control_id} in {name}")
        require(widget["cursor"] != "pointer",
                f"screenshot inventory: planned pointer cursor for {control_id} in {name}")
        if control_id == "planned-code":
            require(widget["iconIds"] == ["code", "chevron"],
                    f"screenshot inventory: Code icon or chevron drift for {name}")
            require(widget["backgroundColor"] == "rgb(12, 119, 110)"
                    and widget["foregroundColor"] == "rgb(255, 255, 255)"
                    and widget["primaryLabelColor"] == "rgb(255, 255, 255)"
                    and widget["iconColors"] == ["rgb(255, 255, 255)", "rgb(255, 255, 255)"],
                    f"screenshot inventory: Code primary/foreground color drift for {name}")
            require(between(widget["visibleBounds"]["width"], 96, 98)
                    and widget["splitBoundaryCount"] == 0
                    and between(widget["chevronRightInsetPx"], 8.75, 9.25),
                    f"screenshot inventory: Code width, divider, or chevron alignment drift for {name}")
        else:
            require(widget["backgroundColor"] != "rgb(12, 119, 110)",
                    f"screenshot inventory: non-Code planned control falsely uses primary styling in {name}")

    code = metrics["codeButton"]
    required_code_fields = {
        "controlId", "tagName", "dataInteraction", "ariaDisabled", "ariaPressed", "role",
        "tabIndexAttribute", "interactiveDescendantCount", "inlineEventCount", "cursor",
        "visibleBounds", "targetBounds", "iconIds", "primaryLabel", "status", "reason",
        "foregroundColor", "primaryLabelColor", "iconColors", "backgroundColor",
        "borderWidthsPx", "borderStyles", "borderColors", "radiiPx", "splitBoundaryCount",
        "chevronRightInsetPx", "addFileGapPx", "goToFileWidthPx", "reclaimedWidthPx",
        "trailingSpacerPx", "fileRightEdgeDeltaPx", "metaSingleLine", "metaOverlap",
        "metaOverflowPx", "metaInsidePrimaryLabel", "statusBounds", "reasonBounds",
    }
    require(set(code) == required_code_fields,
            f"screenshot inventory: Code metric fields drift for {name}")
    require(code["controlId"] == "planned-code" and code["tagName"] == "div"
            and code["dataInteraction"] == "none" and code["ariaDisabled"] == "true"
            and code["ariaPressed"] is None and code["role"] is None
            and code["tabIndexAttribute"] is None,
            f"screenshot inventory: Code active semantics in {name}")
    require(code["interactiveDescendantCount"] == 0 and code["inlineEventCount"] == 0
            and code["cursor"] != "pointer",
            f"screenshot inventory: Code interactivity in {name}")
    require(code["iconIds"] == ["code", "chevron"] and code["primaryLabel"] == "Code",
            f"screenshot inventory: Code label/icon contract drift for {name}")
    require(code["status"] == "Planned" and code["reason"] == "No link"
            and code["metaSingleLine"] is True and code["metaOverlap"] is False
            and code["metaOverflowPx"] <= 0.01 and code["metaInsidePrimaryLabel"] is False,
            f"screenshot inventory: missing or misaligned Planned/No link meta for {name}")
    require(between(code["visibleBounds"]["width"], 96, 98)
            and between(code["visibleBounds"]["height"], 30, 32),
            f"screenshot inventory: Code geometry outside 96–98x30–32px for {name}")
    require(all_edges_between(code["borderWidthsPx"], 1, 1)
            and set(code["borderStyles"].values()) == {"solid"}
            and all_radii_between(code["radiiPx"], 6, 6),
            f"screenshot inventory: Code border or radius drift for {name}")
    require(code["backgroundColor"] == "rgb(12, 119, 110)"
            and code["foregroundColor"] == "rgb(255, 255, 255)"
            and code["primaryLabelColor"] == "rgb(255, 255, 255)"
            and code["iconColors"] == ["rgb(255, 255, 255)", "rgb(255, 255, 255)"],
            f"screenshot inventory: Code exact color drift for {name}")
    require(set(code["borderColors"].values()) == {"rgb(12, 119, 110)"}
            and code["splitBoundaryCount"] == 0,
            f"screenshot inventory: Code border color or divider drift for {name}")
    require(between(code["chevronRightInsetPx"], 8.75, 9.25)
            and abs(code["addFileGapPx"] - 8) <= 0.01
            and code["trailingSpacerPx"] <= 0.01,
            f"screenshot inventory: Code chevron, 8px gap, or trailing spacer drift for {name}")
    for bounds_name in ("visibleBounds", "targetBounds", "statusBounds", "reasonBounds"):
        require(set(code[bounds_name]) == {"top", "right", "bottom", "left", "width", "height"},
                f"screenshot inventory: Code {bounds_name} fields drift for {name}")

    groups = metrics["geometryGroups"]
    require(isinstance(groups, list) and len(groups) == 2,
            f"screenshot inventory: geometry group count drift for {name}")
    for group in groups:
        require(set(group) == {"groupId", "memberIds", "gapsPx"},
                f"screenshot inventory: geometry group fields drift for {name}")
        require(group["memberIds"] == EXPECTED_GROUPS.get(group["groupId"]),
                f"screenshot inventory: geometry group members drift for {name}")
        require(group["gapsPx"] and all(between(gap, 6, 10) for gap in group["gapsPx"]),
                f"screenshot inventory: excessive adjacent control gap for {name}")

    file_frame = metrics["fileFrame"]
    require(set(file_frame) == {
        "borderWidthsPx", "radiiPx", "backgroundColor", "boxShadow",
        "commitRowHeightPx", "fileRowHeightsPx", "historyColumnCount",
    }, f"screenshot inventory: file-frame fields drift for {name}")
    require(file_frame["boxShadow"] == "none" and file_frame["historyColumnCount"] == 0,
            f"screenshot inventory: dimensional frame or fabricated history for {name}")
    require(len(file_frame["fileRowHeightsPx"]) == 3,
            f"screenshot inventory: file row count drift for {name}")

    sidebar = metrics["sidebarFrame"]
    require(set(sidebar) == {"borderWidthsPx", "radiiPx", "backgroundColor", "boxShadow", "sections"},
            f"screenshot inventory: sidebar fields drift for {name}")
    require(all_edges_between(sidebar["borderWidthsPx"], 0, 0),
            f"screenshot inventory: framed sidebar card for {name}")
    require(all_radii_between(sidebar["radiiPx"], 0, 0),
            f"screenshot inventory: rounded sidebar panel for {name}")
    require(sidebar["backgroundColor"] == "rgba(0, 0, 0, 0)" and sidebar["boxShadow"] == "none",
            f"screenshot inventory: attached sidebar surface for {name}")
    expected_sections = [
        "about-repository-summary", "planned-releases", "planned-packages-artifacts",
        "planned-contributors", "planned-languages",
    ]
    require([item.get("id") for item in sidebar["sections"]] == expected_sections
            and all(between(item.get("separatorBottomPx", -1), 0.75, 1.25) for item in sidebar["sections"]),
            f"screenshot inventory: sidebar section/separator drift for {name}")

    planned_items = metrics["plannedItems"]
    require([item.get("controlId") for item in planned_items] == list(EXPECTED_PLANNED_REASONS),
            f"screenshot inventory: planned item order drift for {name}")
    for item in planned_items:
        control_id = item["controlId"]
        require(set(item) == {
            "controlId", "tagName", "location", "widgetCategory", "dataInteraction",
            "ariaDisabled", "ariaPressed", "role", "tabIndexAttribute", "primaryLabel",
            "status", "reason", "metaSingleLine", "metaOverlap", "metaOverflowPx",
            "metaInsidePrimaryLabel", "interactiveDescendantCount", "inlineEventCount", "cursor",
        }, f"screenshot inventory: planned fields drift for {control_id} in {name}")
        require(item["primaryLabel"] == EXPECTED_PLANNED_REASONS[control_id][0]
                and item["status"] == "Planned"
                and item["reason"] == EXPECTED_PLANNED_REASONS[control_id][1],
                f"screenshot inventory: planned truth drift for {control_id} in {name}")
        require(item["interactiveDescendantCount"] == 0 and item["inlineEventCount"] == 0,
                f"screenshot inventory: planned interactivity for {control_id} in {name}")
        require(item["dataInteraction"] == "none" and item["ariaDisabled"] == "true"
                and item["ariaPressed"] is None and item["role"] is None
                and item["tabIndexAttribute"] is None,
                f"screenshot inventory: planned active semantics for {control_id} in {name}")
        require(item["cursor"] != "pointer",
                f"screenshot inventory: planned pointer cursor for {control_id} in {name}")
        require(not re.search(r"[#\d]", " ".join((item["primaryLabel"], item["status"], item["reason"]))),
                f"screenshot inventory: planned number for {control_id} in {name}")

    require(metrics["exactFactValues"] == {
        "repository-route": ["manticore/magrathea/git", "manticore/magrathea/git"],
        "ref": ["refs/heads/main", "refs/heads/main"],
        "local-ref": ["main"],
        "commit": [EXPECTED_COMMIT],
        "root-entry": ["pom.xml", "project.md", "src"],
        "commit-count": ["2"],
        "pull-request-number": ["42"],
        "pull-request-title": ["Document forge navigation"],
        "pull-request-status": ["OPEN"],
    }, f"screenshot inventory: exact facts drift for {name}")

    if name == "mobile":
        require(metrics["minimumActiveTargetWidthPx"] >= 44
                and metrics["minimumActiveTargetHeightPx"] >= 44,
                "screenshot inventory: mobile active target below 44px")
        require(metrics["horizontalOverflowRegions"] == ["planned-toolbar-scroll"],
                "screenshot inventory: mobile planned overflow is not exclusive")
        require(metrics["renderedOverflowLabelCount"] == 1
                and metrics["overflowLabel"] == "Planned controls · swipe horizontally",
                "screenshot inventory: mobile overflow label mismatch")
        require(metrics["sidebarFollowsPrimaryContent"] is True,
                "screenshot inventory: mobile sidebar order mismatch")
        require(metrics["mainSidebarGapPx"] is None
                and metrics["fileWidthRatio"] is None and metrics["sidebarWidthRatio"] is None,
                "screenshot inventory: mobile desktop ratios should be absent")
        require(all(height >= 44 for height in file_frame["fileRowHeightsPx"]),
                "screenshot inventory: mobile file-row target below 44px")
        require(code["fileRightEdgeDeltaPx"] is None and code["goToFileWidthPx"] >= 154,
                "screenshot inventory: mobile Code/Go to file adaptation drift")
    else:
        require(alignment["toolbarFileLeftEdgeDeltaPx"] <= 1,
                f"screenshot inventory: toolbar/file left-edge drift for {name}")
        require(alignment["toolbarFileRightEdgeDeltaPx"] <= 1,
                f"screenshot inventory: full-width toolbar or file right-edge drift for {name}")
        require(alignment["codeFileRightEdgeDeltaPx"] <= 1
                and code["fileRightEdgeDeltaPx"] <= 1,
                f"screenshot inventory: Code right-edge drift for {name}")
        require(abs(code["visibleBounds"]["width"] - 97) <= 0.01
                and abs(code["goToFileWidthPx"] - 199) <= 0.01
                and abs(code["reclaimedWidthPx"] - 39) <= 0.01,
                f"screenshot inventory: Code width or Go to file reclaimed width drift for {name}")
        require(alignment["sidebarToolbarTopDeltaPx"] <= 1,
                f"screenshot inventory: late sidebar start for {name}")
        require(alignment["toolbarSidebarIntrusionPx"] <= 0.01,
                f"screenshot inventory: toolbar spill over sidebar for {name}")
        require(alignment["silhouetteTopSpreadPx"] <= 1
                and alignment["silhouetteBottomSpreadPx"] <= 1,
                f"screenshot inventory: staggered toolbar silhouettes for {name}")
        require(alignment["reasonBaselineSpreadPx"] <= 1,
                f"screenshot inventory: staggered planned reasons for {name}")
        require(alignment["reasonsOutsidePrimaryCount"] == 0,
                f"screenshot inventory: planned reason outside primary for {name}")
        require(alignment["toolbarBounds"]["width"] < alignment["workspaceGridBounds"]["width"],
                f"screenshot inventory: full-width toolbar for {name}")
        require(metrics["horizontalOverflowRegions"] == []
                and metrics["renderedOverflowLabelCount"] == 0
                and metrics["overflowLabel"] == "",
                f"screenshot inventory: unexpected desktop overflow for {name}")
        require(between(file_frame["commitRowHeightPx"], 44, 48),
                f"screenshot inventory: commit row outside 44–48px for {name}")
        require(all(between(height, 36, 40) for height in file_frame["fileRowHeightsPx"]),
                f"screenshot inventory: file row outside 36–40px for {name}")
        require(all_edges_between(file_frame["borderWidthsPx"], 0.75, 1.25),
                f"screenshot inventory: file-frame border drift for {name}")
        require(between(file_frame["radiiPx"]["topLeft"], 4, 8)
                and between(file_frame["radiiPx"]["topRight"], 4, 8),
                f"screenshot inventory: file-frame top radius drift for {name}")
        require(between(metrics["mainSidebarGapPx"], 20, 32),
                f"screenshot inventory: main/sidebar separation drift for {name}")
        require(between(metrics["fileWidthRatio"], 0.72, 0.78)
                and between(metrics["sidebarWidthRatio"], 0.22, 0.28),
                f"screenshot inventory: desktop column ratios drift for {name}")


def validate_screenshot_inventory(inventory: dict, contract: dict, base: Path = BASE) -> list[dict]:
    require(inventory.get("schemaVersion") == 4, "screenshot inventory: unsupported schema")
    require(inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "positionalParentCommit": POSITIONAL_PARENT_COMMIT,
        "positionalParentTree": POSITIONAL_PARENT_TREE,
        "positionalParentProposalTree": POSITIONAL_PARENT_PROPOSAL_TREE,
        "approvedBaseCommit": APPROVED_BASE_COMMIT,
        "status": "review-only",
    }, "screenshot inventory: proposal authority mismatch")
    browser = inventory.get("browser", {})
    require(set(browser) == {"engine", "version", "deviceScaleFactor"},
            "screenshot inventory: browser provenance fields mismatch")
    require(browser["engine"] == "Chrome" and normalized(str(browser["version"])),
            "screenshot inventory: browser provenance missing")
    require(browser["deviceScaleFactor"] == 1, "screenshot inventory: device scale mismatch")
    captures = inventory.get("captures")
    require(isinstance(captures, list) and len(captures) == 3,
            "screenshot inventory: capture count mismatch")
    expected_by_name = {item["name"]: item for item in contract["captures"]}
    require([item.get("name") for item in captures] == ["reference", "desktop", "mobile"],
            "screenshot inventory: capture order mismatch")
    for capture in captures:
        name = capture.get("name", "unknown")
        require(name in expected_by_name, f"screenshot inventory: unexpected capture {name}")
        validate_capture_metrics(capture, expected_by_name[name])
        path = base / capture["path"]
        require(path.is_file(), f"screenshot inventory: capture missing for {name}")
        require(png_dimensions(path) == (capture["width"], capture["height"]),
                f"screenshot inventory: PNG dimensions mismatch for {name}")
        require(capture["sha256"] == sha256(path), f"screenshot inventory: hash mismatch for {name}")
    return captures


@dataclass(frozen=True)
class RepositoryBoundary:
    head: str
    committed_paths: tuple[str, ...]
    worktree_paths: tuple[str, ...]
    state: str


def git_result(repository: Path, *arguments: str) -> subprocess.CompletedProcess[bytes]:
    return subprocess.run(
        ["git", *arguments],
        cwd=repository,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=False,
    )


def git_text(repository: Path, *arguments: str) -> str:
    result = git_result(repository, *arguments)
    require(result.returncode == 0,
            f"git {' '.join(arguments)} failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    return result.stdout.decode("utf-8").strip()


def git_paths(repository: Path, *arguments: str) -> tuple[str, ...]:
    result = git_result(repository, *arguments)
    require(result.returncode == 0,
            f"git {' '.join(arguments)} failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    return tuple(sorted({item.decode("utf-8") for item in result.stdout.split(b"\0") if item}))


def validate_git_boundary(
    repository: Path = REPOSITORY_ROOT,
    approved_base: str = APPROVED_BASE_COMMIT,
    approved_tree: str = APPROVED_BASE_TREE,
    positional_parent: str = POSITIONAL_PARENT_COMMIT,
    positional_parent_tree: str = POSITIONAL_PARENT_TREE,
    positional_parent_proposal_path: str = POSITIONAL_PARENT_PROPOSAL_PATH,
    positional_parent_proposal_tree: str = POSITIONAL_PARENT_PROPOSAL_TREE,
    proposal_prefix: str = PROPOSAL_PREFIX,
) -> RepositoryBoundary:
    require(git_text(repository, "rev-parse", f"{approved_base}^{{tree}}") == approved_tree,
            "approved base tree mismatch")
    require(git_text(repository, "rev-parse", f"{positional_parent}^{{tree}}") == positional_parent_tree,
            "V7 positional parent tree mismatch")
    require(git_text(repository, "rev-parse", f"{positional_parent}:{positional_parent_proposal_path}")
            == positional_parent_proposal_tree,
            "V7 positional proposal tree mismatch")
    parent_to_base = git_result(repository, "merge-base", "--is-ancestor", positional_parent, approved_base)
    require(parent_to_base.returncode == 0, "V7 positional parent is not an ancestor of approved base")
    ancestor = git_result(repository, "merge-base", "--is-ancestor", approved_base, "HEAD")
    require(ancestor.returncode == 0, f"approved base {approved_base} is not an ancestor of HEAD")
    head = git_text(repository, "rev-parse", "HEAD")
    committed = git_paths(repository, "diff", "--name-only", "-z", f"{approved_base}..HEAD", "--")
    staged = git_paths(repository, "diff", "--cached", "--name-only", "-z", "--")
    unstaged = git_paths(repository, "diff", "--name-only", "-z", "--")
    untracked = git_paths(repository, "ls-files", "--others", "--exclude-standard", "-z", "--")
    worktree = tuple(sorted(set(staged) | set(unstaged) | set(untracked)))
    for path in committed:
        require(path.startswith(proposal_prefix), f"out-of-scope committed base..HEAD path: {path}")
    for path in worktree:
        require(path.startswith(proposal_prefix), f"out-of-scope worktree path: {path}")
    state = "clean-committed-delivery" if not worktree else "in-progress-v8-only-worktree"
    return RepositoryBoundary(head, committed, worktree, state)


def validate_artifact_hashes(inventory: dict, base: Path = BASE) -> None:
    require(inventory.get("schemaVersion") == 1, "artifact hashes: unsupported schema")
    require(inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "status": "review-only",
    }, "artifact hashes: proposal authority mismatch")
    require(inventory.get("algorithm") == "SHA-256", "artifact hashes: algorithm mismatch")
    require(inventory.get("excludedFromSelfHash") == ["artifact-hashes.json"],
            "artifact hashes: self-exclusion mismatch")
    artifacts = inventory.get("artifacts")
    require(isinstance(artifacts, list), "artifact hashes: artifacts missing")
    paths = [item.get("path") for item in artifacts]
    expected_paths = sorted(EXPECTED_FILES - {"artifact-hashes.json"})
    require(paths == expected_paths, "artifact hashes: file coverage mismatch")
    for item in artifacts:
        require(set(item) == {"path", "sha256"}, f"artifact hashes: fields drift for {item.get('path')}")
        path = base / item["path"]
        require(path.is_file(), f"artifact hashes: missing file {item['path']}")
        require(re.fullmatch(r"[0-9a-f]{64}", item["sha256"]) is not None,
                f"artifact hashes: invalid digest for {item['path']}")
        require(item["sha256"] == sha256(path), f"artifact hashes: digest mismatch for {item['path']}")


def validate_source_hygiene(base: Path = BASE) -> None:
    files = {path.relative_to(base).as_posix() for path in base.rglob("*") if path.is_file()}
    require(files == EXPECTED_FILES, f"proposal file inventory mismatch: {sorted(files ^ EXPECTED_FILES)}")
    absolute_tokens = ["/" + "home" + "/", "/" + "Users" + "/", "file" + "://"]
    secret_patterns = [
        re.compile("AK" + "IA[0-9A-Z]{16}"),
        re.compile("gh" + "p_[A-Za-z0-9]{20,}"),
        re.compile("BEGIN " + "(?:RSA |EC |OPENSSH )?PRIVATE KEY"),
        re.compile("pass" + "word\\s*[:=]\\s*[^\\s]+", re.I),
    ]
    for path in sorted(base.rglob("*")):
        if not path.is_file() or path.suffix not in TEXT_SUFFIXES:
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except UnicodeDecodeError as error:
            raise ValidationFailure(f"{path.name}: text file is not UTF-8") from error
        relative = path.relative_to(base).as_posix()
        require(text.endswith("\n"), f"{relative}: missing final newline")
        require("\r" not in text, f"{relative}: CRLF line ending found")
        require("\t" not in text, f"{relative}: tab character found")
        for line_number, line in enumerate(text.splitlines(), start=1):
            require(line == line.rstrip(), f"{relative}:{line_number}: trailing whitespace")
        for token in absolute_tokens:
            require(token not in text, f"{relative}: private absolute path found")
        for pattern in secret_patterns:
            require(pattern.search(text) is None, f"{relative}: suspicious secret pattern found")
    require(not any(path.suffix.lower() in {".jpg", ".jpeg", ".gif", ".webp"} for path in base.rglob("*")),
            "proposal includes a copied reference or unsupported raster asset")


def validate_all() -> None:
    contract = load_json("contract.json")
    validate_authority(contract)
    html_source = (BASE / "index.html").read_text(encoding="utf-8")
    css_source = (BASE / "styles.css").read_text(encoding="utf-8")
    svg_source = (BASE / "icons.svg").read_text(encoding="utf-8")
    validate_rendered_sources(html_source, css_source, svg_source)
    icon_records = validate_icon_inventory(load_json("icon-inventory.json"))
    control_records = validate_control_inventory(load_json("control-inventory.json"), icon_records)
    validate_widget_geometry_inventory(load_json("widget-geometry-inventory.json"), control_records)
    parser = validate_html(html_source, icon_records, control_records)
    validate_facts(parser)
    captures = validate_screenshot_inventory(load_json("screenshot-inventory.json"), contract)
    validate_source_hygiene()
    validate_artifact_hashes(load_json("artifact-hashes.json"))
    boundary = validate_git_boundary()

    print("PASS authority: V8 baseline, concrete reference, clean base, and V7 positional parent are bound")
    print("PASS rendered source: original code icon, exact solid primary colors, no clone icon, no Refresh, and no vendor assets")
    print("PASS truth and semantics: exact facts; Code remains inert with visible Planned and No link")
    print("PASS topology: 97px final Code, reclaimed Go to file width, 8px gap, no trailing spacer, and preserved V7 alignment")
    for capture in captures:
        metrics = capture["metrics"]
        heights = [item["visibleBounds"]["height"] for item in metrics["toolbarWidgets"]]
        if capture["name"] == "mobile":
            print(
                "PASS mobile geometry: "
                f"controls={min(heights):.2f}–{max(heights):.2f}px, "
                f"minimumTarget={metrics['minimumActiveTargetWidthPx']:.2f}x"
                f"{metrics['minimumActiveTargetHeightPx']:.2f}px, "
                f"overflow={metrics['horizontalOverflowRegions']}"
            )
        else:
            frame = metrics["fileFrame"]
            alignment = metrics["alignment"]
            code = metrics["codeButton"]
            print(
                f"PASS {capture['name']} geometry: "
                f"code={code['visibleBounds']['width']:.2f}x{code['visibleBounds']['height']:.2f}px "
                f"{code['backgroundColor']}/{code['foregroundColor']}, "
                f"addGap={code['addFileGapPx']:.2f}px, goToFile={code['goToFileWidthPx']:.2f}px, "
                f"commit={frame['commitRowHeightPx']:.2f}px, rows={frame['fileRowHeightsPx']}, "
                f"gap={metrics['mainSidebarGapPx']:.2f}px, "
                f"edges={alignment['toolbarFileLeftEdgeDeltaPx']:.2f}/"
                f"{alignment['toolbarFileRightEdgeDeltaPx']:.2f}/"
                f"{alignment['codeFileRightEdgeDeltaPx']:.2f}px, "
                f"sidebarTop={alignment['sidebarToolbarTopDeltaPx']:.2f}px, "
                f"spreads={alignment['silhouetteTopSpreadPx']:.2f}/"
                f"{alignment['silhouetteBottomSpreadPx']:.2f}/"
                f"{alignment['reasonBaselineSpreadPx']:.2f}px"
            )
    print(f"PASS Git boundary: {boundary.state}; HEAD={boundary.head}; fixed-base ancestry; V8-only scope")
    print("PASS artifact hashes: every bounded deliverable except the self-hash inventory is bound")
    print("GREEN Repository Workspace V8 proposal validation passed")


if __name__ == "__main__":
    try:
        validate_all()
    except (ValidationFailure, OSError, UnicodeDecodeError, KeyError, TypeError, ValueError) as error:
        print(f"FAIL Repository Workspace V8 proposal validation: {error}", file=sys.stderr)
        raise SystemExit(1)
