#!/usr/bin/env python3
"""Deterministic validation for the review-only Repository Workspace V5 proposal."""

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
BASELINE_PATH = REPOSITORY_ROOT / "docs" / "baseline-reqweb-v5-github-code-reference-receipt.md"
REFERENCE_PATH = Path(os.environ["REPOSITORY_WORKSPACE_V5_REFERENCE"]) if os.environ.get(
    "REPOSITORY_WORKSPACE_V5_REFERENCE"
) else REPOSITORY_ROOT.parents[2] / "WOTCModBuilds" / "github.jpg"

EXPECTED_BASELINE_ID = "BL-REQWEB-V5-GITHUB-CODE-REFERENCE-v1"
EXPECTED_BASELINE_SHA256 = "bbd2a988dfea066b4bfc59e634c3484065251745f4e3f0b3c7e06791a71fb14d"
EXPECTED_REFERENCE_ID = "SRC-2026-08-27-015"
EXPECTED_REFERENCE_SHA256 = "96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a"
EXPECTED_REFERENCE_DIMENSIONS = (1311, 790)
APPROVED_BASE_COMMIT = "53fe4ffc90cca19f86ed55b476fc205a13886c64"
APPROVED_BASE_TREE = "5ee9afad605dd07d6fa6479a95f03f24bd22dc25"
PROPOSAL_PREFIX = "graphical-web-frontend/ux-proposals/repository-workspace-v5/"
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
EXPECTED_LAYOUT_CONTRACT = {
    "desktop": {
        "maximumContentTopPx": 230,
        "maximumFileRowsTopPx": 305,
        "maximumIdentityHeightPx": 58,
        "maximumNavigationHeightPx": 50,
        "maximumToolbarHeightPx": 84,
        "minimumFileWidthRatio": 0.70,
        "maximumFileWidthRatio": 0.78,
        "minimumSidebarWidthRatio": 0.22,
        "maximumSidebarWidthRatio": 0.30,
    },
    "mobile": {
        "minimumActiveTargetPx": 44,
        "maximumFileRowsTopPx": 390,
        "sidebarFollowsPrimaryContent": True,
        "plannedToolbarIsOnlyHorizontalOverflow": True,
    },
    "adjacency": {
        "maximumToolbarToContentGapPx": 1,
        "maximumCommitToRowsGapPx": 1,
    },
    "plannedCapacity": {
        "toolbarSlotCount": 4,
        "sidebarSlotCount": 4,
        "maximumTotalAreaToPrimaryAreaRatio": 0.55,
        "numbersAllowed": False,
        "interaction": "none",
    },
}
EXPECTED_PLANNED_TOOLBAR = {
    "planned-branches-tags",
    "planned-go-to-file",
    "planned-add-file",
    "planned-clone-code",
}
EXPECTED_PLANNED_SIDEBAR = {
    "planned-releases",
    "planned-packages-artifacts",
    "planned-contributors",
    "planned-languages",
}
ACTION_CLASSES = {"navigation", "active-action"}
NONACTION_CLASSES = {"state", "factual-summary", "planned-inert-slot"}
ACTION_TAGS = {"a", "button", "input", "select", "textarea", "summary"}
VOID_ELEMENTS = {
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
    "meta", "param", "source", "track", "wbr",
}
EXPECTED_FILES = {
    "README.md",
    "REFERENCE-MAPPING.md",
    "VALIDATION.md",
    "contract.json",
    "control-inventory.json",
    "icon-inventory.json",
    "icons.svg",
    "index.html",
    "probe-layout.mjs",
    "screenshot-inventory.json",
    "styles.css",
    "test_validate_proposal.py",
    "validate-proposal.py",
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


def validate_contract(contract: dict) -> None:
    require(contract.get("schemaVersion") == 1, "contract: unsupported schema")
    require(contract.get("proposal") == {
        "name": "Repository Workspace V5",
        "status": "review-only",
        "requirement": {"id": "REQ-WEB-003", "status": "partial"},
    }, "contract: proposal boundary mismatch")
    require(contract.get("authority") == {
        "baseline": {
            "path": "docs/baseline-reqweb-v5-github-code-reference-receipt.md",
            "id": EXPECTED_BASELINE_ID,
            "sha256": EXPECTED_BASELINE_SHA256,
        },
        "reference": {
            "sourceId": EXPECTED_REFERENCE_ID,
            "sha256": EXPECTED_REFERENCE_SHA256,
            "width": EXPECTED_REFERENCE_DIMENSIONS[0],
            "height": EXPECTED_REFERENCE_DIMENSIONS[1],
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
    require(contract.get("layoutContract") == EXPECTED_LAYOUT_CONTRACT, "contract: layout bounds mismatch")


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
    require(not re.search(r"<(?:img|picture|canvas|iframe|video|object|embed)\b", html_source, re.I),
            "index.html: rendered or embedded image/media assets are forbidden")
    require("<script" not in html_source.lower(), "index.html: runtime script is forbidden")
    require(" style=" not in html_source.lower(), "index.html: inline style is forbidden")
    require(not re.search(r"\son[a-z]+\s*=", html_source, re.I), "index.html: inline event handler is forbidden")
    require(not re.search(r"(?:linear|radial|conic)-gradient\s*\(", css_source, re.I),
            "styles.css: gradients are forbidden")
    require(not re.search(r"(?:box|text)-shadow\s*:", css_source, re.I),
            "styles.css: shadows are forbidden")
    require(not re.search(r"(?:^|[;{])\s*(?:backdrop-)?filter\s*:", css_source, re.I | re.M),
            "styles.css: visual filters are forbidden")
    require("url(" not in css_source.lower(), "styles.css: external or embedded CSS assets are forbidden")
    require(":focus-visible" in css_source, "styles.css: visible keyboard focus treatment missing")
    parser = parse_html_source(html_source)
    rejected_layout_tokens = {"hero", "dashboard", "card", "tile", "widget", "runway"}
    for node in parser.root.descendants():
        semantic_tokens: set[str] = set()
        for value in node.classes() | {node.attrs.get("id", "")}:
            semantic_tokens.update(part for part in re.split(r"[-_]", value) if part)
        require(not (semantic_tokens & rejected_layout_tokens),
                f"index.html: rejected hero/dashboard presentation token on <{node.tag}>")
    try:
        root = ET.fromstring(svg_source)
    except ET.ParseError as error:
        raise ValidationFailure(f"icons.svg: invalid XML: {error}") from error
    rejected_svg = {"linearGradient", "radialGradient", "filter", "mask", "pattern", "image", "foreignObject", "script", "style"}
    for element in root.iter():
        local = element.tag.rsplit("}", 1)[-1]
        require(local not in rejected_svg, f"icons.svg: rejected asset/effect element <{local}>")


def validate_references(parser: StrictHtmlParser) -> None:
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
                require((BASE / target.removeprefix("./")).is_file(), f"index.html: missing local asset {value}")
                require(not fragment, f"index.html: unsupported non-HTML asset fragment {value}")
        for attribute in ("aria-labelledby", "aria-describedby"):
            for reference in node.attrs.get(attribute, "").split():
                require(reference in id_set, f"index.html: unresolved {attribute} reference {reference}")


def validate_icon_inventory(icon_inventory: dict, base: Path = BASE) -> dict[str, dict]:
    require(icon_inventory.get("schemaVersion") == 1, "icon inventory: unsupported schema")
    require(icon_inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "status": "review-only",
    }, "icon inventory: proposal authority mismatch")
    asset = icon_inventory.get("asset", {})
    require(asset == {
        "path": "icons.svg",
        "sha256": sha256(base / "icons.svg"),
        "origin": "Original proposal-local geometric line work",
        "derivedFrom": [],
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
        require(re.fullmatch(r"[a-z][a-z-]*", semantic_id) is not None,
                f"icon inventory: invalid semantic ID {semantic_id}")
        require(semantic_id not in records, f"icon inventory: duplicate semantic ID {semantic_id}")
        require(item["symbolId"] == f"icon-{semantic_id}", f"icon inventory: symbol mismatch for {semantic_id}")
        require(item["origin"] == "original", f"icon inventory: non-original icon {semantic_id}")
        require(item["sizesUsedPx"] and set(item["sizesUsedPx"]) <= {16, 20},
                f"icon inventory: unregistered size for {semantic_id}")
        require(normalized(item["purpose"]), f"icon inventory: missing purpose for {semantic_id}")
        records[semantic_id] = item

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
    return records


def validate_control_inventory(control_inventory: dict, icon_records: dict[str, dict]) -> dict[str, dict]:
    require(control_inventory.get("schemaVersion") == 1, "control inventory: unsupported schema")
    require(control_inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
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
        "controlId", "page", "classification", "visibleLabel", "iconId",
        "location", "interaction", "rationale",
    }
    for item in controls:
        require(set(item) == required_fields, f"control inventory: fields drift for {item.get('controlId')}")
        control_id = item["controlId"]
        require(re.fullmatch(r"[a-z][a-z0-9-]*", control_id) is not None,
                f"control inventory: invalid ID {control_id}")
        require(control_id not in records, f"control inventory: duplicate ID {control_id}")
        require(item["page"] == "index.html", f"control inventory: wrong page for {control_id}")
        require(item["classification"] in ACTION_CLASSES | NONACTION_CLASSES,
                f"control inventory: unknown classification for {control_id}")
        require(item["iconId"] is None or item["iconId"] in icon_records,
                f"control inventory: unknown icon for {control_id}")
        for field_name in ("visibleLabel", "location", "interaction", "rationale"):
            require(normalized(str(item[field_name])), f"control inventory: empty {field_name} for {control_id}")
        if item["classification"] in NONACTION_CLASSES:
            require(item["interaction"] == "none", f"control inventory: non-action interaction for {control_id}")
        records[control_id] = item
    planned_ids = {key for key, item in records.items() if item["classification"] == "planned-inert-slot"}
    require(planned_ids == EXPECTED_PLANNED_TOOLBAR | EXPECTED_PLANNED_SIDEBAR,
            "control inventory: planned capability coverage mismatch")
    return records


def validate_html(
    html_source: str,
    icon_records: dict[str, dict],
    control_records: dict[str, dict],
) -> StrictHtmlParser:
    parser = parse_html_source(html_source)
    validate_references(parser)
    observed_controls: dict[str, HtmlNode] = {}
    observed_icon_sizes: dict[str, set[int]] = {semantic_id: set() for semantic_id in icon_records}

    actionables = [node for node in parser.root.descendants() if is_actionable(node)]
    for node in actionables:
        control_id = node.attrs.get("data-control-id")
        require(control_id, f"index.html: actionable <{node.tag}> lacks control ID")
        require(node.attrs.get("data-control-class") in ACTION_CLASSES,
                f"index.html: actionable {control_id} has non-action classification")
        labels = [candidate for candidate in node.descendants(include_self=True)
                  if "data-visible-label" in candidate.attrs]
        require(any(text_content(label, visible_only=True) for label in labels),
                f"index.html: icon-only or hidden-label action {control_id}")
        require(text_content(node, visible_only=True), f"index.html: action {control_id} has no visible text")
        require("disabled" not in node.attrs, f"index.html: active action {control_id} is disabled")

    for node in nodes_with_attr(parser, "data-control-id"):
        control_id = node.attrs["data-control-id"]
        require(control_id not in observed_controls, f"index.html: duplicate control ID {control_id}")
        classification = node.attrs.get("data-control-class")
        require(classification in ACTION_CLASSES | NONACTION_CLASSES,
                f"index.html: invalid classification for {control_id}")
        require(is_actionable(node) == (classification in ACTION_CLASSES),
                f"index.html: semantic interaction mismatch for {control_id}")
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
        visible = text_content(node, visible_only=True)
        require(normalized(record["visibleLabel"]) in visible,
                f"index.html: visible label mismatch for {control_id}: {visible!r}")
        icon_ids = {
            candidate.attrs["data-icon-id"]
            for candidate in node.descendants(include_self=True)
            if "data-icon-id" in candidate.attrs
        }
        if record["iconId"] is None:
            require(not icon_ids, f"index.html: unexpected icon in {control_id}")
        else:
            require(record["iconId"] in icon_ids, f"index.html: icon mismatch for {control_id}")
        if record["classification"] == "planned-inert-slot":
            require(record["rationale"] in visible, f"index.html: planned reason mismatch for {control_id}")

    for semantic_id, record in icon_records.items():
        require(observed_icon_sizes[semantic_id] == set(record["sizesUsedPx"]),
                f"index.html: icon usage size drift for {semantic_id}")

    planned_nodes = nodes_with_attr(parser, "data-planned-slot")
    require(len(planned_nodes) == 8, "index.html: planned slot count mismatch")
    toolbar_ids: set[str] = set()
    sidebar_ids: set[str] = set()
    for node in planned_nodes:
        control_id = node.attrs.get("data-control-id", "")
        require(node.tag == "li", f"index.html: planned slot {control_id} must be a list item")
        require(node.attrs.get("data-control-class") == "planned-inert-slot",
                f"index.html: planned slot classification mismatch for {control_id}")
        require(node.attrs.get("data-interaction") == "none",
                f"index.html: planned slot interaction mismatch for {control_id}")
        require(not any(is_actionable(candidate) for candidate in node.descendants(include_self=True)),
                f"index.html: planned slot {control_id} is interactive")
        visible = text_content(node, visible_only=True)
        require("Planned" in visible, f"index.html: planned slot {control_id} lacks visible status")
        require(not re.search(r"[#\d]", visible), f"index.html: planned slot {control_id} contains a number")
        badges = [candidate for candidate in node.descendants() if "planned-badge" in candidate.classes()]
        reasons = [candidate for candidate in node.descendants() if "planned-reason" in candidate.classes()]
        require(len(badges) == 1 and text_content(badges[0]) == "Planned",
                f"index.html: planned slot {control_id} badge mismatch")
        require(len(reasons) == 1 and text_content(reasons[0]),
                f"index.html: planned slot {control_id} has no reason")
        location = node.attrs["data-planned-slot"]
        if location == "toolbar":
            require(node.ancestor_with_class("repository-toolbar") is not None,
                    f"index.html: toolbar planned slot detached: {control_id}")
            toolbar_ids.add(control_id)
        elif location == "sidebar":
            require(node.ancestor_with_class("repository-sidebar") is not None,
                    f"index.html: sidebar planned slot detached: {control_id}")
            sidebar_ids.add(control_id)
        else:
            raise ValidationFailure(f"index.html: unknown planned slot location for {control_id}")
    require(toolbar_ids == EXPECTED_PLANNED_TOOLBAR, "index.html: toolbar planned slots mismatch")
    require(sidebar_ids == EXPECTED_PLANNED_SIDEBAR, "index.html: sidebar planned slots mismatch")

    toolbar = nodes_with_class(parser, "repository-toolbar")
    content = nodes_with_class(parser, "content-grid")
    code_browser = nodes_with_class(parser, "code-browser")
    sidebar = nodes_with_class(parser, "repository-sidebar")
    commit_strip = nodes_with_class(parser, "commit-strip")
    file_list = nodes_with_class(parser, "file-list")
    require(all(len(group) == 1 for group in (toolbar, content, code_browser, sidebar, commit_strip, file_list)),
            "index.html: required content-first regions must occur exactly once")
    require(toolbar[0].parent is content[0].parent, "index.html: toolbar is detached from content")
    shell_children = element_children(toolbar[0].parent)
    require(shell_children.index(content[0]) == shell_children.index(toolbar[0]) + 1,
            "index.html: toolbar must immediately precede content")
    require(code_browser[0].parent is content[0] and sidebar[0].parent is content[0],
            "index.html: primary/sidebar ownership mismatch")
    content_children = element_children(content[0])
    require(content_children[:2] == [code_browser[0], sidebar[0]],
            "index.html: primary content must precede sidebar")
    code_children = element_children(code_browser[0])
    require(code_children[:2] == [commit_strip[0], file_list[0]],
            "index.html: commit strip must be integrated immediately above file rows")
    root_entries = [node.attrs["data-root-entry"] for node in nodes_with_attr(parser, "data-root-entry")]
    require(root_entries == EXPECTED_FACTS["rootEntries"], "index.html: root entries changed or reordered")
    require(len(element_children(file_list[0])) == 3, "index.html: file list row count mismatch")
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
        "manticore/magrathea/git", "refs/heads/main", "main", EXPECTED_COMMIT,
        "pom.xml", "project.md", "src", "Two commits", "#42", "Document forge navigation", "OPEN",
    ):
        require(required in visible, f"index.html: required approved fact not visible: {required}")


def validate_screenshot_inventory(inventory: dict, contract: dict, base: Path = BASE) -> list[dict]:
    require(inventory.get("schemaVersion") == 1, "screenshot inventory: unsupported schema")
    require(inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "referenceSourceId": EXPECTED_REFERENCE_ID,
        "referenceSha256": EXPECTED_REFERENCE_SHA256,
        "status": "review-only",
    }, "screenshot inventory: proposal authority mismatch")
    browser = inventory.get("browser", {})
    require(set(browser) == {"engine", "version", "deviceScaleFactor"},
            "screenshot inventory: browser provenance fields mismatch")
    require(browser["engine"] == "Chrome" and normalized(str(browser["version"])),
            "screenshot inventory: browser provenance missing")
    require(browser["deviceScaleFactor"] == 1, "screenshot inventory: device scale mismatch")
    captures = inventory.get("captures")
    require(isinstance(captures, list) and len(captures) == 2,
            "screenshot inventory: capture count mismatch")
    expected_by_name = {item["name"]: item for item in contract["captures"]}
    observed_names: set[str] = set()
    metrics_required = {
        "contentTopPx", "fileRowsTopPx", "identityHeightPx", "navigationHeightPx",
        "toolbarHeightPx", "toolbarToContentGapPx", "commitToRowsGapPx",
        "fileWidthRatio", "sidebarWidthRatio", "plannedToPrimaryAreaRatio",
        "minimumActiveTargetWidthPx", "minimumActiveTargetHeightPx",
        "documentWidthPx", "bodyWidthPx", "horizontalOverflowRegions",
        "sidebarFollowsPrimaryContent",
    }
    for capture in captures:
        require(set(capture) == {"page", "name", "width", "height", "path", "sha256", "metrics"},
                f"screenshot inventory: fields drift for {capture.get('name')}")
        name = capture["name"]
        require(name in expected_by_name and name not in observed_names,
                f"screenshot inventory: unexpected capture {name}")
        observed_names.add(name)
        expected = expected_by_name[name]
        require({key: capture[key] for key in ("page", "name", "width", "height", "path")} == expected,
                f"screenshot inventory: viewport contract mismatch for {name}")
        path = base / capture["path"]
        require(path.is_file(), f"screenshot inventory: capture missing for {name}")
        require(png_dimensions(path) == (capture["width"], capture["height"]),
                f"screenshot inventory: PNG dimensions mismatch for {name}")
        require(capture["sha256"] == sha256(path), f"screenshot inventory: hash mismatch for {name}")
        metrics = capture["metrics"]
        require(set(metrics) == metrics_required, f"screenshot inventory: metric fields drift for {name}")
        require(metrics["documentWidthPx"] <= capture["width"] and metrics["bodyWidthPx"] <= capture["width"],
                f"screenshot inventory: page overflow for {name}")
        require(metrics["toolbarToContentGapPx"] <= EXPECTED_LAYOUT_CONTRACT["adjacency"]["maximumToolbarToContentGapPx"],
                f"screenshot inventory: detached toolbar for {name}")
        require(metrics["commitToRowsGapPx"] <= EXPECTED_LAYOUT_CONTRACT["adjacency"]["maximumCommitToRowsGapPx"],
                f"screenshot inventory: detached commit strip for {name}")
        require(metrics["plannedToPrimaryAreaRatio"] <= EXPECTED_LAYOUT_CONTRACT["plannedCapacity"]["maximumTotalAreaToPrimaryAreaRatio"],
                f"screenshot inventory: planned capacity dominates for {name}")
        require(metrics["fileRowsTopPx"] <= EXPECTED_LAYOUT_CONTRACT[name]["maximumFileRowsTopPx"],
                f"screenshot inventory: file rows begin too low for {name}")
        if name == "desktop":
            bounds = EXPECTED_LAYOUT_CONTRACT["desktop"]
            require(metrics["contentTopPx"] <= bounds["maximumContentTopPx"],
                    "screenshot inventory: excessive desktop top stack")
            require(metrics["identityHeightPx"] <= bounds["maximumIdentityHeightPx"],
                    "screenshot inventory: desktop identity became a hero")
            require(metrics["navigationHeightPx"] <= bounds["maximumNavigationHeightPx"],
                    "screenshot inventory: desktop navigation too tall")
            require(metrics["toolbarHeightPx"] <= bounds["maximumToolbarHeightPx"],
                    "screenshot inventory: desktop toolbar too tall")
            require(bounds["minimumFileWidthRatio"] <= metrics["fileWidthRatio"] <= bounds["maximumFileWidthRatio"],
                    "screenshot inventory: desktop primary width ratio outside bounds")
            require(bounds["minimumSidebarWidthRatio"] <= metrics["sidebarWidthRatio"] <= bounds["maximumSidebarWidthRatio"],
                    "screenshot inventory: desktop sidebar width ratio outside bounds")
            require(metrics["horizontalOverflowRegions"] == [],
                    "screenshot inventory: desktop horizontal overflow found")
        else:
            target = EXPECTED_LAYOUT_CONTRACT["mobile"]["minimumActiveTargetPx"]
            require(metrics["minimumActiveTargetWidthPx"] >= target
                    and metrics["minimumActiveTargetHeightPx"] >= target,
                    "screenshot inventory: mobile active target below minimum")
            require(metrics["horizontalOverflowRegions"] == ["planned-toolbar-scroll"],
                    "screenshot inventory: mobile planned toolbar must be the only horizontal overflow")
            require(metrics["sidebarFollowsPrimaryContent"] is True,
                    "screenshot inventory: mobile sidebar must follow primary content")
            require(metrics["fileWidthRatio"] is None and metrics["sidebarWidthRatio"] is None,
                    "screenshot inventory: mobile two-column ratio should be absent")
    require(observed_names == set(expected_by_name), "screenshot inventory: missing capture")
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
    proposal_prefix: str = PROPOSAL_PREFIX,
) -> RepositoryBoundary:
    require(git_text(repository, "rev-parse", f"{approved_base}^{{tree}}") == approved_tree,
            "approved base tree mismatch")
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
    state = "clean-committed-delivery" if not worktree else "in-progress-v5-only-worktree"
    return RepositoryBoundary(head, committed, worktree, state)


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
    parser = validate_html(html_source, icon_records, control_records)
    validate_facts(parser)
    captures = validate_screenshot_inventory(load_json("screenshot-inventory.json"), contract)
    validate_source_hygiene()
    boundary = validate_git_boundary()

    print("PASS authority: baseline and concrete reference IDs, hashes, and dimensions")
    print("PASS rendered source: original flat assets; no vendor marks, media, dimensional effects, hero, or dashboard")
    print("PASS truth/control contract: exact facts, labelled actions, and reasoned inert planned capacity")
    print("PASS structure: stable adjacent toolbar, integrated commit strip, and primary-before-sidebar ordering")
    for capture in captures:
        metrics = capture["metrics"]
        if capture["name"] == "desktop":
            print(
                "PASS desktop geometry: "
                f"contentTop={metrics['contentTopPx']:.2f}px, rowsTop={metrics['fileRowsTopPx']:.2f}px, "
                f"primary={metrics['fileWidthRatio']:.4f}, sidebar={metrics['sidebarWidthRatio']:.4f}, "
                f"toolbarGap={metrics['toolbarToContentGapPx']:.2f}px, "
                f"commitGap={metrics['commitToRowsGapPx']:.2f}px"
            )
        else:
            print(
                "PASS mobile geometry: "
                f"rowsTop={metrics['fileRowsTopPx']:.2f}px, "
                f"minimumTarget={metrics['minimumActiveTargetWidthPx']:.2f}x"
                f"{metrics['minimumActiveTargetHeightPx']:.2f}px, "
                f"overflow={metrics['horizontalOverflowRegions']}"
            )
    print(f"PASS Git boundary: {boundary.state}; HEAD={boundary.head}; base ancestry verified; V5-only scope")
    print("GREEN Repository Workspace V5 proposal validation passed")


if __name__ == "__main__":
    try:
        validate_all()
    except (ValidationFailure, OSError, UnicodeDecodeError) as error:
        print(f"FAIL Repository Workspace V5 proposal validation: {error}", file=sys.stderr)
        raise SystemExit(1)
