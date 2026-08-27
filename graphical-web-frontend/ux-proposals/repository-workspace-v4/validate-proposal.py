#!/usr/bin/env python3
"""Deterministic validation for the review-only Repository Workspace V4 proposal."""

from __future__ import annotations

import hashlib
import json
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
BASELINE_PATH = REPOSITORY_ROOT / "docs" / "baseline-reqweb-v4-icon-control-layout-receipt.md"
EXPECTED_BASELINE_ID = "BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1"
EXPECTED_BASELINE_SHA256 = "30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c"
APPROVED_BASE_COMMIT = "8894c36dab6032d982c61aba7dac29dd0624fd8a"
APPROVED_BASE_TREE = "ab80c486cee5852be7dd871fce65e0975cccbbec"
PROPOSAL_PREFIX = "graphical-web-frontend/ux-proposals/repository-workspace-v4/"
EXPECTED_CANONICAL_REF = "refs/heads/main"
EXPECTED_FACTS = {
    "repository-route": "manticore/magrathea/git",
    "ref": EXPECTED_CANONICAL_REF,
    "commit": "91a23c964cfa832e77e648598177706663ded758",
    "commit-count": "2",
    "pull-request-number": "42",
    "pull-request-title": "Document forge navigation",
    "pull-request-status": "OPEN",
}
EXPECTED_ROOT_ENTRIES = ["pom.xml", "project.md", "src"]
EXPECTED_PLANNED = {
    "planned-contributors",
    "planned-issues",
    "planned-cicd",
    "planned-releases",
    "planned-artifacts",
    "planned-branches-tags",
    "planned-clone-access",
    "planned-settings-governance",
}
EXPECTED_SYMBOLS = {
    "orbit": "icon-orbit",
    "collection": "icon-collection",
    "repository": "icon-repository",
    "code": "icon-code",
    "commit": "icon-commit",
    "pull-request": "icon-pull-request",
    "contributors": "icon-contributors",
    "issue": "icon-issue",
    "pipeline": "icon-pipeline",
    "release": "icon-release",
    "artifact": "icon-artifact",
    "branch": "icon-branch",
    "clone": "icon-clone",
    "settings": "icon-settings",
    "refresh": "icon-refresh",
    "file": "icon-file",
    "folder": "icon-folder",
    "add": "icon-add",
}
EXPECTED_CAPTURES = {
    ("index.html", "desktop", 1440, 900): "captures/repository-code-desktop-1440x900.png",
    ("index.html", "mobile", 390, 844): "captures/repository-code-mobile-390x844.png",
    ("collection.html", "desktop", 1440, 900): "captures/repository-collection-desktop-1440x900.png",
    ("collection.html", "mobile", 390, 844): "captures/repository-collection-mobile-390x844.png",
}
VOID_ELEMENTS = {
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
    "meta", "param", "source", "track", "wbr",
}
ACTION_TAGS = {"a", "button", "input", "select", "textarea", "summary"}
ACTION_CLASSES = {"navigation", "active-action", "secondary-action"}
NONACTION_CLASSES = {"state", "factual-summary", "planned-inert-slot"}
SVG_NS = "{http://www.w3.org/2000/svg}"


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


@dataclass(frozen=True)
class RepositoryBoundary:
    head: str
    head_tree: str
    committed_paths: tuple[str, ...]
    worktree_paths: tuple[str, ...]
    worktree_state: str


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

    def ancestor_has_class(self, class_name: str) -> bool:
        current = self.parent
        while current is not None:
            if class_name in current.classes():
                return True
            current = current.parent
        return False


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
        values = {name: "" if value is None else value for name, value in attrs}
        node = HtmlNode(tag, values, self.stack[-1])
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


def text_content(node: HtmlNode, *, visible_only: bool = False) -> str:
    if visible_only and (
        node.tag in {"head", "script", "style", "title"}
        or "visually-hidden" in node.classes()
        or node.attrs.get("aria-hidden") == "true"
    ):
        return ""
    pieces: list[str] = []
    for child in node.children:
        if isinstance(child, str):
            pieces.append(child)
        else:
            pieces.append(text_content(child, visible_only=visible_only))
    return normalized(" ".join(pieces))


def parse_html(path: Path) -> StrictHtmlParser:
    source = path.read_text(encoding="utf-8")
    require(source.startswith("<!doctype html>"), f"{path.name}: HTML5 doctype must be first")
    parser = StrictHtmlParser()
    parser.feed(source)
    parser.close()
    require(parser.doctype_seen, f"{path.name}: HTML5 doctype missing")
    require(not parser.errors, f"{path.name}: {'; '.join(parser.errors)}")
    return parser


def nodes_with_attr(parser: StrictHtmlParser, attribute: str) -> list[HtmlNode]:
    return [node for node in parser.root.descendants() if attribute in node.attrs]


def is_actionable(node: HtmlNode) -> bool:
    if node.tag in ACTION_TAGS:
        return True
    if "tabindex" in node.attrs or node.attrs.get("contenteditable") == "true":
        return True
    return node.attrs.get("role") in {"button", "link", "menuitem", "tab"}


def validate_references(path: Path, parser: StrictHtmlParser) -> None:
    ids = [node.attrs["id"] for node in nodes_with_attr(parser, "id")]
    require(len(ids) == len(set(ids)), f"{path.name}: duplicate HTML id")
    id_set = set(ids)
    for node in parser.root.descendants():
        for name in ("href", "src"):
            reference = node.attrs.get(name)
            if reference is None:
                continue
            require(not re.match(r"^(?:https?:|file:|//|data:|javascript:)", reference, re.I),
                    f"{path.name}: external or executable {name} forbidden: {reference}")
            if node.tag == "use":
                match = re.fullmatch(r"\./icons\.svg#(icon-[a-z-]+)", reference)
                require(match is not None, f"{path.name}: invalid sprite reference {reference}")
                continue
            if reference.startswith("#"):
                require(reference[1:] in id_set, f"{path.name}: unresolved local fragment {reference}")
                continue
            target_text, _, fragment = reference.partition("#")
            target = BASE / target_text.removeprefix("./")
            require(target.is_file(), f"{path.name}: missing local reference {reference}")
            if fragment and target.suffix == ".html":
                target_parser = parse_html(target)
                target_ids = {n.attrs["id"] for n in nodes_with_attr(target_parser, "id")}
                require(fragment in target_ids, f"{path.name}: unresolved cross-page fragment {reference}")

    for node in parser.root.descendants():
        for attribute in ("aria-labelledby", "aria-describedby"):
            values = node.attrs.get(attribute, "").split()
            for reference in values:
                require(reference in id_set, f"{path.name}: unresolved {attribute} reference {reference}")


def validate_html_pages(icon_inventory: dict, control_inventory: dict) -> dict[str, StrictHtmlParser]:
    pages = {name: parse_html(BASE / name) for name in ("index.html", "collection.html")}
    inventory_icons = {item["semanticId"]: item for item in icon_inventory["icons"]}
    inventory_controls = {item["controlId"]: item for item in control_inventory["controls"]}
    observed_control_nodes: dict[str, tuple[str, HtmlNode]] = {}
    observed_icon_sizes: dict[str, set[int]] = {icon_id: set() for icon_id in inventory_icons}

    for page_name, parser in pages.items():
        path = BASE / page_name
        source = path.read_text(encoding="utf-8")
        validate_references(path, parser)
        folded = source.lower()
        require("<script" not in folded, f"{page_name}: runtime scripts are forbidden")
        require(" style=" not in folded, f"{page_name}: inline style is forbidden")
        require(not re.search(r"\son[a-z]+\s*=", source, re.I), f"{page_name}: inline event handler is forbidden")
        require("gradient" not in folded and "gloss" not in folded and "bevel" not in folded,
                f"{page_name}: rejected visual-treatment language found in rendered markup")
        require(f'content="#08282d"' in source, f"{page_name}: theme color must use the Magrathea night token")

        actionables = [node for node in parser.root.descendants() if is_actionable(node)]
        for action in actionables:
            control_id = action.attrs.get("data-control-id")
            require(control_id, f"{page_name}: actionable <{action.tag}> lacks a control inventory marker")
            classification = action.attrs.get("data-control-class")
            require(classification in ACTION_CLASSES,
                    f"{page_name}: actionable {control_id} has invalid classification {classification}")
            label_nodes = [n for n in action.descendants(include_self=True) if "data-visible-label" in n.attrs]
            labels = [text_content(node, visible_only=True) for node in label_nodes]
            require(any(label for label in labels),
                    f"{page_name}: {control_id} relies on an icon or accessible name without visible action text")
            require(text_content(action, visible_only=True), f"{page_name}: {control_id} has no visible text")
            require("disabled" not in action.attrs, f"{page_name}: available action {control_id} is disabled")

        for svg in [node for node in parser.root.descendants() if node.tag == "svg"]:
            classes = svg.classes()
            require("icon" in classes, f"{page_name}: unregistered inline SVG wrapper")
            icon_id = svg.attrs.get("data-icon-id", "")
            require(icon_id in inventory_icons, f"{page_name}: unknown icon id {icon_id!r}")
            width = int(svg.attrs.get("width", "0"))
            height = int(svg.attrs.get("height", "0"))
            declared_size = int(svg.attrs.get("data-icon-size", "0"))
            require(width == height == declared_size and declared_size in {16, 20, 24},
                    f"{page_name}: {icon_id} must use a registered square size")
            require(f"icon--{declared_size}" in classes, f"{page_name}: {icon_id} size class mismatch")
            require(svg.attrs.get("aria-hidden") == "true" and svg.attrs.get("focusable") == "false",
                    f"{page_name}: decorative icon {icon_id} must be hidden from accessibility APIs")
            children = [child for child in svg.children if isinstance(child, HtmlNode)]
            require(len(children) == 1 and children[0].tag == "use",
                    f"{page_name}: icon wrapper {icon_id} may contain only one canonical sprite use")
            expected_href = f"./icons.svg#{inventory_icons[icon_id]['symbolId']}"
            require(children[0].attrs.get("href") == expected_href,
                    f"{page_name}: icon {icon_id} references the wrong symbol")
            observed_icon_sizes[icon_id].add(declared_size)

        for node in nodes_with_attr(parser, "data-control-id"):
            control_id = node.attrs["data-control-id"]
            require(control_id not in observed_control_nodes, f"duplicate proposal control id {control_id}")
            observed_control_nodes[control_id] = (page_name, node)
            classification = node.attrs.get("data-control-class")
            require(classification in ACTION_CLASSES | NONACTION_CLASSES,
                    f"{page_name}: invalid control classification on {control_id}")
            if classification in ACTION_CLASSES:
                require(is_actionable(node), f"{page_name}: active control {control_id} is not structurally actionable")
            else:
                require(not is_actionable(node), f"{page_name}: non-action control {control_id} is actionable")

        planned_nodes = nodes_with_attr(parser, "data-planned-slot")
        for planned in planned_nodes:
            control_id = planned.attrs.get("data-control-id", "")
            require(planned.tag == "li", f"{page_name}: planned slot {control_id} must be a structural list item")
            require(planned.attrs.get("data-control-class") == "planned-inert-slot",
                    f"{page_name}: planned slot {control_id} classification mismatch")
            require(planned.attrs.get("data-interaction") == "none",
                    f"{page_name}: planned slot {control_id} must declare no interaction")
            descendants = list(planned.descendants(include_self=True))
            require(not any(is_actionable(node) for node in descendants),
                    f"{page_name}: planned slot {control_id} contains active semantics")
            require(not any(any(name.startswith("on") for name in node.attrs) for node in descendants),
                    f"{page_name}: planned slot {control_id} contains an event handler")
            copy = text_content(planned, visible_only=True)
            require("Planned" in copy, f"{page_name}: planned slot {control_id} lacks visible Planned status")
            require(not re.search(r"[#\d]", copy), f"{page_name}: planned slot {control_id} contains a number")
            require(planned.ancestor_has_class("control-deck"),
                    f"{page_name}: planned slot {control_id} is outside the stable control deck")
            require(not planned.ancestor_has_class("facts-sidebar"),
                    f"{page_name}: planned slot {control_id} was moved into the factual sidebar")

    require(set(observed_control_nodes) == set(inventory_controls),
            "DOM controls must exactly match control-inventory.json")
    for control_id, record in inventory_controls.items():
        page_name, node = observed_control_nodes[control_id]
        require(record["page"] == page_name, f"control page mismatch: {control_id}")
        require(record["classification"] == node.attrs.get("data-control-class"),
                f"control classification mismatch: {control_id}")
        visible = text_content(node, visible_only=True)
        require(normalized(record["visibleLabel"]) in visible,
                f"control visible label mismatch: {control_id} ({visible!r})")
        descendant_icons = {
            descendant.attrs["data-icon-id"]
            for descendant in node.descendants(include_self=True)
            if "data-icon-id" in descendant.attrs
        }
        if record["iconId"] is None:
            require(not descendant_icons, f"control {control_id} unexpectedly contains an icon")
        else:
            require(record["iconId"] in descendant_icons, f"control icon mismatch: {control_id}")
        require(normalized(record["rationale"]), f"control rationale is missing: {control_id}")
        if record["classification"] == "planned-inert-slot":
            require(record["interaction"] == "none", f"planned inventory interaction must be none: {control_id}")
            require(normalized(record["rationale"]) in visible,
                    f"planned reason must be visibly rendered: {control_id}")

    require({record["controlId"] for record in control_inventory["controls"]
             if record["classification"] == "planned-inert-slot"} == EXPECTED_PLANNED,
            "planned control inventory does not cover the approved capability families")
    for icon_id, item in inventory_icons.items():
        require(observed_icon_sizes[icon_id] == set(item["sizesUsedPx"]),
                f"icon size usage drift for {icon_id}: {sorted(observed_icon_sizes[icon_id])}")

    index_parser = pages["index.html"]
    root_entries = [node.attrs["data-root-entry"] for node in nodes_with_attr(index_parser, "data-root-entry")]
    require(root_entries == EXPECTED_ROOT_ENTRIES, f"captured root entries changed: {root_entries}")
    collection_rows = [node for node in index_parser.root.descendants() if "repository-row" in node.classes()]
    require(not collection_rows, "repository collection cards must not be mixed into the Code work area")
    collection_parser = pages["collection.html"]
    repository_rows = [node for node in collection_parser.root.descendants() if "repository-row" in node.classes()]
    require(len(repository_rows) == 1, "collection proposal must render only the captured repository")
    return pages


def validate_facts(pages: dict[str, StrictHtmlParser], control_inventory: dict) -> None:
    observed: dict[str, list[str]] = {}
    for parser in pages.values():
        for node in nodes_with_attr(parser, "data-fact-key"):
            key = node.attrs["data-fact-key"]
            value = node.attrs.get("data-fact-value", "")
            observed.setdefault(key, []).append(value)
    allowed_keys = set(EXPECTED_FACTS) | {"root-entry"}
    require(set(observed) == allowed_keys, f"unexpected or missing fact keys: {sorted(observed)}")
    for key, expected in EXPECTED_FACTS.items():
        require(observed[key] and set(observed[key]) == {expected}, f"wrong captured fact for {key}: {observed[key]}")
    require(observed["root-entry"] == EXPECTED_ROOT_ENTRIES, "root-entry facts changed or left source order")

    visible_refs = [
        text_content(node, visible_only=True)
        for parser in pages.values()
        for node in nodes_with_attr(parser, "data-fact-key")
        if node.attrs["data-fact-key"] == "ref"
    ]
    require(visible_refs and set(visible_refs) == {EXPECTED_CANONICAL_REF},
            f"canonical ref must remain fully visible: {visible_refs}")

    snapshot = control_inventory.get("snapshot", {})
    require(snapshot == {
        "repositoryRoute": EXPECTED_FACTS["repository-route"],
        "ref": EXPECTED_FACTS["ref"],
        "commit": EXPECTED_FACTS["commit"],
        "rootEntries": EXPECTED_ROOT_ENTRIES,
        "commitCount": 2,
        "pullRequest": {
            "number": 42,
            "title": EXPECTED_FACTS["pull-request-title"],
            "status": EXPECTED_FACTS["pull-request-status"],
        },
    }, "control inventory snapshot differs from the receipt")

    for page_name, parser in pages.items():
        body = next(node for node in parser.root.descendants() if node.tag == "body")
        visible = text_content(body, visible_only=True)
        object_ids = set(re.findall(r"\b[0-9a-f]{40}\b", visible))
        require(object_ids <= {EXPECTED_FACTS["commit"]}, f"{page_name}: unapproved object ID rendered")
        require("19603148-a46d-45fc-90dd-6ca40ac254cf" not in visible,
                f"{page_name}: technical repository ID is unnecessary on this surface")
    index_visible = text_content(next(node for node in pages["index.html"].root.descendants() if node.tag == "body"), visible_only=True)
    for exact in ("#42", "Document forge navigation", "OPEN", "Two commits"):
        require(exact in index_visible, f"index.html: required captured fact is not visible: {exact}")


def validate_control_inventory(control_inventory: dict, icon_inventory: dict) -> None:
    require(control_inventory.get("schemaVersion") == 1, "unsupported control inventory schema")
    proposal = control_inventory.get("proposal", {})
    require(proposal == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "status": "review-only",
        "requirementStatus": "partial",
    }, "control inventory proposal boundary mismatch")
    definitions = control_inventory.get("classificationDefinitions", {})
    require(set(definitions) == ACTION_CLASSES | NONACTION_CLASSES,
            "control classification definitions are incomplete")
    controls = control_inventory.get("controls")
    require(isinstance(controls, list) and controls, "control inventory is empty")
    required_fields = {
        "controlId", "page", "classification", "visibleLabel", "iconId",
        "location", "interaction", "rationale",
    }
    ids: list[str] = []
    icon_ids = {item["semanticId"] for item in icon_inventory["icons"]}
    for control in controls:
        require(required_fields == set(control), f"control inventory fields drift: {control.get('controlId')}")
        ids.append(control["controlId"])
        require(control["page"] in {"index.html", "collection.html"}, f"unknown control page: {control['controlId']}")
        require(control["classification"] in ACTION_CLASSES | NONACTION_CLASSES,
                f"unknown classification: {control['controlId']}")
        require(control["iconId"] is None or control["iconId"] in icon_ids,
                f"unprovenanced control icon: {control['controlId']}")
        for field_name in ("visibleLabel", "location", "interaction", "rationale"):
            require(normalized(str(control[field_name])), f"empty {field_name}: {control['controlId']}")
    require(len(ids) == len(set(ids)), "duplicate control inventory IDs")


def validate_icon_inventory(icon_inventory: dict) -> None:
    require(icon_inventory.get("schemaVersion") == 1, "unsupported icon inventory schema")
    proposal = icon_inventory.get("proposal", {})
    require(proposal == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "status": "review-only",
    }, "icon inventory proposal boundary mismatch")
    grammar = icon_inventory.get("grammar", {})
    require(grammar == {
        "coordinateGrid": "0 0 24 24",
        "registeredRenderSizesPx": [16, 20, 24],
        "strokeWidth": 1.75,
        "strokeLineCap": "round",
        "strokeLineJoin": "round",
        "colorModel": "currentColor",
        "gradients": False,
        "filters": False,
        "shadows": False,
        "framingTiles": False,
    }, "flat icon grammar changed")
    asset = icon_inventory.get("assetFile", {})
    require(asset.get("path") == "icons.svg", "icon asset path changed")
    require(asset.get("sha256") == sha256(BASE / "icons.svg"), "icons.svg hash differs from provenance")
    require(asset.get("derivedFrom") == [], "V4 icons must not derive from another asset set")
    require(asset.get("thirdPartyAssetsUsed") is False, "third-party icon assets are forbidden")
    require(asset.get("vendorMarksUsed") is False, "vendor marks are forbidden")
    require("Original proposal-local" in asset.get("origin", ""), "original icon origin is not explicit")

    icons = icon_inventory.get("icons")
    require(isinstance(icons, list) and icons, "icon inventory is empty")
    required_fields = {"semanticId", "symbolId", "sizesUsedPx", "geometrySummary", "intendedRoles"}
    ids: list[str] = []
    symbols: list[str] = []
    for icon in icons:
        require(set(icon) == required_fields, f"icon inventory fields drift: {icon.get('semanticId')}")
        ids.append(icon["semanticId"])
        symbols.append(icon["symbolId"])
        require(icon["symbolId"] == EXPECTED_SYMBOLS.get(icon["semanticId"]),
                f"unexpected symbol mapping: {icon['semanticId']}")
        sizes = icon["sizesUsedPx"]
        require(isinstance(sizes, list) and sizes and set(sizes) <= {16, 20, 24},
                f"unregistered icon size: {icon['semanticId']}")
        require(normalized(icon["geometrySummary"]), f"missing icon geometry summary: {icon['semanticId']}")
        require(isinstance(icon["intendedRoles"], list) and icon["intendedRoles"],
                f"missing icon roles: {icon['semanticId']}")
    require(len(ids) == len(set(ids)) and len(symbols) == len(set(symbols)), "duplicate icon inventory entry")
    require(dict(zip(ids, symbols, strict=True)) == EXPECTED_SYMBOLS, "exact icon inventory changed")


def validate_svg() -> None:
    path = BASE / "icons.svg"
    raw = path.read_text(encoding="utf-8")
    root = ET.fromstring(raw)
    require(root.tag == f"{SVG_NS}svg", "icons.svg root element is invalid")
    require(root.find(f"{SVG_NS}title") is not None and root.find(f"{SVG_NS}desc") is not None,
            "icons.svg needs title and description provenance")
    forbidden_tags = {
        "linearGradient", "radialGradient", "filter", "feGaussianBlur", "feSpecularLighting",
        "mask", "pattern", "image", "foreignObject", "script", "style",
    }
    allowed_geometry = {"path", "circle", "ellipse", "rect"}
    for element in root.iter():
        local_name = element.tag.removeprefix(SVG_NS)
        require(local_name not in forbidden_tags, f"forbidden SVG effect/content: {local_name}")
        for attribute, value in element.attrib.items():
            require(not attribute.endswith("href"), "SVG-internal references are forbidden")
            require(attribute != "style", "inline SVG styles are forbidden")
            if attribute in {"fill", "stroke"}:
                require(value in {"none", "currentColor"}, f"noncanonical SVG color {value}")
    symbols = root.findall(f"{SVG_NS}symbol")
    symbol_ids = [symbol.get("id", "") for symbol in symbols]
    require(set(symbol_ids) == set(EXPECTED_SYMBOLS.values()) and len(symbol_ids) == len(set(symbol_ids)),
            "icons.svg symbols differ from exact inventory")
    for symbol in symbols:
        require(symbol.get("viewBox") == "0 0 24 24", f"noncanonical viewBox: {symbol.get('id')}")
        require(symbol.get("fill") == "none" and symbol.get("stroke") == "currentColor",
                f"flat outline defaults changed: {symbol.get('id')}")
        require(symbol.get("stroke-width") == "1.75", f"stroke width changed: {symbol.get('id')}")
        require(symbol.get("stroke-linecap") == "round" and symbol.get("stroke-linejoin") == "round",
                f"stroke joins changed: {symbol.get('id')}")
        geometry = list(symbol)
        require(geometry and all(item.tag.removeprefix(SVG_NS) in allowed_geometry for item in geometry),
                f"unknown SVG geometry in {symbol.get('id')}")
        for rect in symbol.findall(f"{SVG_NS}rect"):
            width = float(rect.get("width", "0"))
            height = float(rect.get("height", "0"))
            x = float(rect.get("x", "0"))
            y = float(rect.get("y", "0"))
            require(not (x <= 1 and y <= 1 and width >= 22 and height >= 22),
                    f"framing tile rejected in {symbol.get('id')}")
    folded = raw.lower()
    for term in ("gradient", "filter", "shadow", "gloss", "bevel"):
        require(term not in folded, f"rejected SVG treatment token: {term}")
    svg_files = sorted(path.name for path in BASE.glob("*.svg"))
    require(svg_files == ["icons.svg"], f"unprovenanced SVG asset found: {svg_files}")


def relative_luminance(color: str) -> float:
    channels = [int(color[index:index + 2], 16) / 255 for index in (1, 3, 5)]
    linear = [channel / 12.92 if channel <= 0.04045 else ((channel + 0.055) / 1.055) ** 2.4 for channel in channels]
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]


def contrast_ratio(foreground: str, background: str) -> float:
    lighter, darker = sorted((relative_luminance(foreground), relative_luminance(background)), reverse=True)
    return (lighter + 0.05) / (darker + 0.05)


def validate_css() -> None:
    source = (BASE / "styles.css").read_text(encoding="utf-8")
    required_tokens = {
        "--canvas": "#eef3ef",
        "--accent": "#0c776e",
        "--night": "#08282d",
        "--focus": "#cf6f00",
    }
    for token, value in required_tokens.items():
        require(re.search(rf"{re.escape(token)}\s*:\s*{re.escape(value)}\s*;", source),
                f"missing exact palette token {token}: {value}")
    require(source.count("{") == source.count("}"), "styles.css block delimiters are unbalanced")
    forbidden_patterns = {
        "gradient": r"(?:linear|radial|conic)-gradient\s*\(",
        "CSS filter": r"(?:^|[;{])\s*(?:backdrop-)?filter\s*:",
        "shadow": r"(?:box|text)-shadow\s*:",
        "background image": r"background-image\s*:",
        "external URL": r"url\(\s*['\"]?(?:https?:|//|data:)",
    }
    for label, pattern in forbidden_patterns.items():
        require(not re.search(pattern, source, re.I | re.M), f"forbidden {label} in styles.css")
    require("@media (max-width: 48rem)" in source, "mobile breakpoint is missing")
    require(":focus-visible" in source and "outline: 3px solid var(--focus)" in source,
            "visible keyboard focus treatment is missing")
    for size in (16, 20, 24):
        require(re.search(rf"\.icon--{size}\s*\{{[^}}]*width:\s*{size}px;[^}}]*height:\s*{size}px;", source, re.S),
                f"registered icon size class is missing: {size}")
    require(source.count("overflow-x: auto;") == 1,
            "only the labelled mobile planned-roadmap selector may create horizontal overflow")
    require(".mobile-roadmap-note" in source and "display: block" in source,
            "labelled mobile roadmap treatment is missing")
    require("min-height: 2.75rem" in source, "mobile target floor is not encoded")

    contrast_pairs = {
        "body ink on canvas": ("#132d31", "#eef3ef", 4.5),
        "soft ink on white": ("#385257", "#ffffff", 4.5),
        "muted ink on white": ("#5b7275", "#ffffff", 4.5),
        "active accent on white": ("#075e57", "#ffffff", 4.5),
        "planned text on planned surface": ("#5f4b1f", "#f3f1e9", 4.5),
        "white action text on accent": ("#ffffff", "#0c776e", 4.5),
        "focus on white": ("#cf6f00", "#ffffff", 3.0),
        "focus on canvas": ("#cf6f00", "#eef3ef", 3.0),
        "focus on night": ("#cf6f00", "#08282d", 3.0),
    }
    for label, (foreground, background, minimum) in contrast_pairs.items():
        ratio = contrast_ratio(foreground, background)
        require(ratio >= minimum, f"insufficient contrast for {label}: {ratio:.2f}:1")


def png_dimensions(path: Path) -> tuple[int, int]:
    with path.open("rb") as source:
        header = source.read(24)
    require(header[:8] == b"\x89PNG\r\n\x1a\n", f"capture is not a PNG: {path.name}")
    require(header[12:16] == b"IHDR", f"capture lacks PNG IHDR: {path.name}")
    return struct.unpack(">II", header[16:24])


def validate_captures() -> list[tuple[str, str]]:
    path = BASE / "screenshot-inventory.json"
    require(path.is_file(), "screenshot-inventory.json is missing; run probe-layout.mjs")
    inventory = json.loads(path.read_text(encoding="utf-8"))
    require(inventory.get("schemaVersion") == 1, "unsupported screenshot inventory schema")
    require(inventory.get("proposal") == {
        "baselineId": EXPECTED_BASELINE_ID,
        "baselineSha256": EXPECTED_BASELINE_SHA256,
        "status": "review-only",
    }, "screenshot inventory proposal boundary mismatch")
    captures = inventory.get("captures")
    require(isinstance(captures, list) and len(captures) == len(EXPECTED_CAPTURES),
            "screenshot inventory must contain exactly four captures")
    observed: dict[tuple[str, str, int, int], str] = {}
    hashes: list[tuple[str, str]] = []
    for capture in captures:
        required_fields = {"page", "name", "viewport", "path", "sha256", "bytes"}
        require(set(capture) == required_fields, f"screenshot inventory fields drift: {capture.get('name')}")
        viewport = capture["viewport"]
        require(set(viewport) == {"width", "height"}, f"capture viewport fields drift: {capture.get('name')}")
        key = (capture["page"], capture["name"], viewport["width"], viewport["height"])
        observed[key] = capture["path"]
        file_path = BASE / capture["path"]
        require(file_path.is_file(), f"missing capture: {capture['path']}")
        require(file_path.stat().st_size == capture["bytes"], f"capture byte count mismatch: {capture['path']}")
        actual_hash = sha256(file_path)
        require(actual_hash == capture["sha256"], f"capture hash mismatch: {capture['path']}")
        require(png_dimensions(file_path) == (viewport["width"], viewport["height"]),
                f"capture dimensions mismatch: {capture['path']}")
        hashes.append((capture["path"], actual_hash))
    require(observed == EXPECTED_CAPTURES, f"capture page/viewport inventory changed: {observed}")
    disk_captures = {
        str(candidate.relative_to(BASE)).replace("\\", "/")
        for candidate in (BASE / "captures").glob("*.png")
    }
    require(disk_captures == set(EXPECTED_CAPTURES.values()), "capture directory contains missing or extra PNGs")
    return hashes


def validate_docs() -> None:
    readme = (BASE / "README.md").read_text(encoding="utf-8")
    grammar = (BASE / "ICON-GRAMMAR.md").read_text(encoding="utf-8")
    evidence = (BASE / "VALIDATION.md").read_text(encoding="utf-8")
    for value in (
        EXPECTED_BASELINE_ID,
        EXPECTED_BASELINE_SHA256,
        APPROVED_BASE_COMMIT,
        APPROVED_BASE_TREE,
        "REQ-WEB-003",
    ):
        require(value in readme, f"README authorization boundary missing {value}")
    for exclusion in ("production frontend", "Gherkin", "ARC42", "backend", "deployment", "Human visual approval"):
        require(exclusion in readme, f"README production exclusion missing {exclusion}")
    require("16" in grammar and "20" in grammar and "24" in grammar, "icon grammar size registration is incomplete")
    require("No V3 icon geometry" in grammar and "third-party asset" in grammar,
            "icon grammar must state original provenance and third-party exclusion")
    require("Meaningful RED" in evidence and "datasetRecordingRequested:false" in evidence,
            "validation evidence must preserve RED and dataset boundary")
    require(
        "`main` is only its local label" in readme
        and "does not substitute that local label for the canonical ref" in readme,
        "README must distinguish the canonical ref from its local label",
    )
    required_files = {
        "README.md", "ICON-GRAMMAR.md", "VALIDATION.md", "index.html", "collection.html", "styles.css",
        "icons.svg", "icon-inventory.json", "control-inventory.json", "probe-layout.mjs",
        "validate-proposal.py", "test_validate_proposal.py", "screenshot-inventory.json",
    }
    missing = sorted(name for name in required_files if not (BASE / name).is_file())
    require(not missing, f"required proposal artifacts are missing: {missing}")


def validate_path_and_secret_hygiene() -> None:
    text_suffixes = {".md", ".html", ".css", ".svg", ".json", ".mjs", ".py"}
    payload_paths = sorted(
        path for path in BASE.rglob("*")
        if path.is_file() and path.suffix in text_suffixes
    )
    private_markers = ("/" + "home" + "/", "/" + "Users" + "/", "C:" + "\\")
    credential_pattern = re.compile(
        r"(?i)(?:api[_-]?key|access[_-]?token|client[_-]?secret|password)\s*[:=]\s*['\"][^'\"]{6,}"
    )
    for path in payload_paths:
        source = path.read_text(encoding="utf-8")
        require(not any(marker in source for marker in private_markers), f"private machine path in {path.name}")
        require(not credential_pattern.search(source), f"credential-like value in {path.name}")


def git_result(repository_root: Path, *arguments: str) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ["git", *arguments], cwd=repository_root, text=True, encoding="utf-8",
        errors="surrogateescape", stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False,
    )


def git_output(repository_root: Path, *arguments: str) -> str:
    result = git_result(repository_root, *arguments)
    require(result.returncode == 0, f"git {' '.join(arguments)} failed: {result.stderr.strip()}")
    return result.stdout.strip()


def git_paths(repository_root: Path, *arguments: str) -> tuple[str, ...]:
    result = git_result(repository_root, *arguments)
    require(result.returncode == 0, f"git {' '.join(arguments)} failed: {result.stderr.strip()}")
    require(not result.stdout or result.stdout.endswith("\0"),
            f"git {' '.join(arguments)} returned a malformed path stream")
    return tuple(path for path in result.stdout.split("\0") if path)


def require_proposal_scope(paths: Iterable[str], proposal_prefix: str, boundary: str) -> None:
    normalized_prefix = proposal_prefix.rstrip("/") + "/"
    for path in paths:
        require(path.startswith(normalized_prefix), f"out-of-scope {boundary} path: {path}")


def require_diff_check(repository_root: Path, label: str, *arguments: str) -> None:
    result = git_result(repository_root, "diff", "--check", *arguments)
    require(result.returncode == 0 and not result.stdout and not result.stderr,
            f"{label} diff check failed: {(result.stdout + result.stderr).strip()}")


def validate_untracked_whitespace(repository_root: Path, paths: Iterable[str]) -> None:
    for path in paths:
        result = git_result(repository_root, "diff", "--no-index", "--check", "--", "/dev/null", path)
        require(result.returncode in {0, 1} and not result.stdout and not result.stderr,
                f"untracked diff check failed for {path}: {(result.stdout + result.stderr).strip()}")


def validate_git_boundary(
    repository_root: Path,
    approved_base_commit: str,
    approved_base_tree: str,
    proposal_prefix: str,
) -> RepositoryBoundary:
    require(re.fullmatch(r"[0-9a-f]{40}", approved_base_commit) is not None,
            "approved base commit oracle must be an exact lowercase object ID")
    require(re.fullmatch(r"[0-9a-f]{40}", approved_base_tree) is not None,
            "approved base tree oracle must be an exact lowercase object ID")

    resolved_base = git_output(repository_root, "rev-parse", "--verify", f"{approved_base_commit}^{{commit}}")
    require(resolved_base == approved_base_commit, "approved base commit did not resolve exactly")
    actual_base_tree = git_output(repository_root, "rev-parse", "--verify", f"{approved_base_commit}^{{tree}}")
    require(actual_base_tree == approved_base_tree,
            f"approved base tree mismatch: expected {approved_base_tree}, observed {actual_base_tree}")

    head = git_output(repository_root, "rev-parse", "--verify", "HEAD^{commit}")
    head_tree = git_output(repository_root, "rev-parse", "--verify", "HEAD^{tree}")
    ancestry = git_result(repository_root, "merge-base", "--is-ancestor", approved_base_commit, head)
    if ancestry.returncode == 1:
        raise ValidationFailure(f"approved base {approved_base_commit} is not an ancestor of current HEAD {head}")
    require(ancestry.returncode == 0,
            f"git merge-base --is-ancestor failed: {ancestry.stderr.strip()}")

    committed_paths = git_paths(
        repository_root,
        "diff", "--name-only", "--no-renames", "-z", f"{approved_base_commit}..{head}", "--",
    )
    staged_paths = git_paths(
        repository_root,
        "diff", "--cached", "--name-only", "--no-renames", "-z", "--",
    )
    unstaged_paths = git_paths(
        repository_root,
        "diff", "--name-only", "--no-renames", "-z", "--",
    )
    untracked_paths = git_paths(
        repository_root,
        "ls-files", "--others", "--exclude-standard", "-z", "--",
    )
    worktree_paths = tuple(dict.fromkeys((*staged_paths, *unstaged_paths, *untracked_paths)))

    require_proposal_scope(committed_paths, proposal_prefix, "committed base..HEAD")
    require_proposal_scope(worktree_paths, proposal_prefix, "worktree")
    require_diff_check(repository_root, "committed base..HEAD", f"{approved_base_commit}..{head}", "--")
    require_diff_check(repository_root, "staged worktree", "--cached", "--")
    require_diff_check(repository_root, "unstaged worktree", "--")
    validate_untracked_whitespace(repository_root, untracked_paths)

    state = "clean-committed-delivery" if not worktree_paths else "in-progress-v4-only-worktree"
    return RepositoryBoundary(head, head_tree, committed_paths, worktree_paths, state)


def validate_repository_scope() -> RepositoryBoundary:
    return validate_git_boundary(
        REPOSITORY_ROOT,
        APPROVED_BASE_COMMIT,
        APPROVED_BASE_TREE,
        PROPOSAL_PREFIX,
    )


def load_json(name: str) -> dict:
    path = BASE / name
    require(path.is_file(), f"missing JSON artifact: {name}")
    value = json.loads(path.read_text(encoding="utf-8"))
    require(isinstance(value, dict), f"JSON root must be an object: {name}")
    return value


def main() -> int:
    try:
        require(BASELINE_PATH.is_file(), f"baseline receipt is missing: {BASELINE_PATH}")
        require(sha256(BASELINE_PATH) == EXPECTED_BASELINE_SHA256, "baseline receipt SHA-256 mismatch")
        icon_inventory = load_json("icon-inventory.json")
        control_inventory = load_json("control-inventory.json")
        validate_icon_inventory(icon_inventory)
        validate_control_inventory(control_inventory, icon_inventory)
        validate_svg()
        validate_css()
        pages = validate_html_pages(icon_inventory, control_inventory)
        validate_facts(pages, control_inventory)
        capture_hashes = validate_captures()
        validate_docs()
        validate_path_and_secret_hygiene()
        repository_boundary = validate_repository_scope()
    except (ValidationFailure, ET.ParseError, json.JSONDecodeError, OSError, ValueError) as failure:
        print(f"FAIL: {failure}", file=sys.stderr)
        return 1

    print("PASS exact baseline receipt hash and approved base commit/tree identity")
    print("PASS HTML markup: two static pages, visible action labels, exact control inventory")
    print(f"PASS flat SVG grammar and provenance: {len(EXPECTED_SYMBOLS)} original symbols at 16/20/24px")
    print(f"PASS planned capacity: {len(EXPECTED_PLANNED)} visibly Planned, reasoned, number-free, inert slots")
    print("PASS exact facts, Magrathea palette, contrast, production exclusions, and path/secret hygiene")
    print("PASS capture inventory:")
    for path, digest in capture_hashes:
        print(f"  {digest}  {path}")
    print(
        f"PASS approved base is an ancestor of current HEAD {repository_boundary.head} "
        f"(tree {repository_boundary.head_tree})"
    )
    if repository_boundary.worktree_state == "clean-committed-delivery":
        print("PASS repository boundary state: clean committed delivery")
    else:
        print(
            "PASS repository boundary state: in-progress V4-only worktree; "
            f"{len(repository_boundary.worktree_paths)} changed path(s); not reported as clean"
        )
    print(
        "PASS repository scope and whitespace checks: "
        f"{len(repository_boundary.committed_paths)} committed path(s), "
        f"{len(repository_boundary.worktree_paths)} worktree path(s)"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
