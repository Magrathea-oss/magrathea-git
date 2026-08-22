#!/usr/bin/env python3
"""Deterministic static validation for the review-only repository workspace V3."""

from __future__ import annotations

import hashlib
import json
import re
import sys
from html import unescape
from html.parser import HTMLParser
from pathlib import Path
from xml.etree import ElementTree as ET

BASE = Path(__file__).resolve().parent
REPOSITORY_ROOT = BASE.parents[2]
SEMANTIC_ICONS_ROOT = Path("/home/paperboy/workspace/projects/tools/semantic-icons")
BASELINE_PATH = REPOSITORY_ROOT / "docs/baseline-reqweb-forge-ux-widgets-icons-receipt.md"
EXPECTED_BASELINE_SHA256 = "55bffd427e957a7d69a5273f4e853aa5092e438dffbd66fe32857ea2fa919ecb"
EXPECTED_COMMIT = "91a23c964cfa832e77e648598177706663ded758"
VOID_ELEMENTS = {
    "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
    "meta", "param", "source", "track", "wbr",
}
REQUIRED_PLANNED = {
    "planned-clone-access",
    "planned-branches-tags",
    "planned-contributors-membership",
    "planned-releases",
    "planned-external-checks",
    "planned-external-artifacts",
    "planned-governance-settings",
}


class ValidationFailure(AssertionError):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValidationFailure(message)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


class ProposalHtmlParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.stack: list[tuple[str, bool]] = []
        self.ids: list[str] = []
        self.widgets: list[str] = []
        self.icons: list[str] = []
        self.images: list[dict[str, str]] = []
        self.references: list[tuple[str, str, str]] = []
        self.planned_actionables: list[str] = []
        self.errors: list[str] = []

    def handle_decl(self, decl: str) -> None:
        if decl.lower() != "doctype html":
            self.errors.append(f"unexpected declaration: {decl}")

    def handle_startendtag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        self._record(tag, attrs, push=False)

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        self._record(tag, attrs, push=tag not in VOID_ELEMENTS)

    def _record(
        self,
        tag: str,
        attrs: list[tuple[str, str | None]],
        *,
        push: bool,
    ) -> None:
        values = {name: value if value is not None else "" for name, value in attrs}
        if "id" in values:
            self.ids.append(values["id"])
        widget = values.get("data-widget-id")
        if widget:
            self.widgets.append(widget)
        icon = values.get("data-icon-id")
        if icon:
            self.icons.append(icon)
        if tag == "img":
            self.images.append(values)
        for attribute in ("href", "src"):
            if attribute in values:
                self.references.append((tag, attribute, values[attribute]))

        planned_here = bool(widget and widget.startswith("planned-"))
        inside_planned = planned_here or any(planned for _, planned in self.stack)
        if inside_planned and (
            tag in {"a", "button", "input", "select", "textarea"}
            or "href" in values
            or "tabindex" in values
            or any(name.lower().startswith("on") for name in values)
        ):
            self.planned_actionables.append(widget or tag)
        if push:
            self.stack.append((tag, inside_planned))

    def handle_endtag(self, tag: str) -> None:
        if not self.stack:
            self.errors.append(f"closing tag without opener: {tag}")
            return
        opened, _ = self.stack.pop()
        if opened != tag:
            self.errors.append(f"misnested HTML: opened {opened}, closed {tag}")

    def close(self) -> None:
        super().close()
        if self.stack:
            self.errors.append("unclosed HTML tags: " + ", ".join(tag for tag, _ in self.stack))


def validate_html(provenance_ids: set[str], inventory_ids: set[str]) -> None:
    path = BASE / "index.html"
    source = path.read_text(encoding="utf-8")
    require(source.lower().startswith("<!doctype html>"), "index.html must start with HTML5 doctype")
    parser = ProposalHtmlParser()
    parser.feed(source)
    parser.close()
    require(not parser.errors, "; ".join(parser.errors))
    require(len(parser.ids) == len(set(parser.ids)), "index.html contains duplicate IDs")
    require(len(parser.widgets) == len(set(parser.widgets)), "index.html contains duplicate widget IDs")
    require(set(parser.widgets) == inventory_ids, "DOM widget IDs must exactly match widget-inventory.json")
    require(set(parser.icons) == provenance_ids, "every provenance icon must be used and every used icon must be provenanced")
    require(not parser.planned_actionables, "planned widgets must contain no actionable descendants")
    require("<script" not in source.lower(), "review proposal must not contain runtime scripts")
    require("<svg" not in source.lower(), "index.html must reference canonical local SVG assets instead of inline SVG")
    require(not re.search(r"\son[a-z]+\s*=", source, re.IGNORECASE), "inline event handlers are forbidden")
    require("style=" not in source.lower(), "inline styles are forbidden")

    id_set = set(parser.ids)
    for tag, attribute, reference in parser.references:
        require(not re.match(r"^(?:https?:)?//", reference), f"external {attribute} is forbidden: {reference}")
        require(not reference.startswith("data:"), f"embedded data asset is forbidden: {reference[:30]}")
        if reference.startswith("#"):
            require(reference[1:] in id_set, f"unresolved local fragment: {reference}")
        elif tag in {"img", "link"} or reference.endswith(".json"):
            resolved = BASE / reference.removeprefix("./")
            require(resolved.is_file(), f"missing local reference: {reference}")

    for image in parser.images:
        require("alt" in image, f"image is missing alt: {image.get('src')}")
        require(image["alt"] == "", f"icons supplement visible labels and must use empty alt: {image.get('src')}")
        require(image.get("aria-hidden") == "true", f"decorative icon must be aria-hidden: {image.get('src')}")
        require(image.get("data-icon-id") in provenance_ids, f"image lacks valid icon provenance ID: {image.get('src')}")
        width = int(image.get("width", "0"))
        height = int(image.get("height", "0"))
        require(width > 0 and height > 0, f"image requires explicit dimensions: {image.get('src')}")
        if "/icons/semantic/" in f"/{image.get('src', '')}":
            require(width >= 32 and height >= 32, f"glossy semantic icon is below 32px: {image.get('src')}")

    aria_refs = re.findall(r"\saria-(?:labelledby|describedby)=\"([^\"]+)\"", source)
    for reference_group in aria_refs:
        for reference in reference_group.split():
            require(reference in id_set, f"unresolved ARIA reference: {reference}")

    row_markers = [source.index(f'data-source-position="{position}"') for position in range(1, 4)]
    require(row_markers == sorted(row_markers), "root entries must retain source order")
    names = [source.index(f">{name}<") for name in ("pom.xml", "project.md", "src")]
    require(names == sorted(names), "root entry names must be in source order")
    require(source.index('id="project-document"') > source.index("</table>"), "project document must follow the file list")

    visible_text = re.sub(r"\s+", " ", unescape(re.sub(r"<[^>]+>", " ", source))).strip()
    expected_project_text = re.sub(
        r"\s+",
        " ",
        """Magrathea Git forge
        Magrathea Git is a local-first Git forge with a GitHub/GitLab-familiar graphical web experience.
        Repositories are hosted as bare git repositories; the Namespace Catalog owns stable group and repository
        identity; a reactive WebFlux backend exposes HATEOAS HAL representations for browsing trees, commits,
        and pull requests. This repository (manticore/magrathea/git) is the forge's own project repository.""",
    ).strip()
    require(expected_project_text in visible_text, "project.md title/body must remain complete and exact")
    require(EXPECTED_COMMIT in visible_text, "full exact latest commit must be visible")
    require("Static review" in visible_text and "makes no backend calls" in visible_text, "review-only boundary must be visible")
    require("3 entries · complete level" in visible_text, "complete root-tree boundary must be visible")
    require("History is bounded and complete" in visible_text, "complete bounded-history semantics must be visible")


def relative_luminance(hex_color: str) -> float:
    channels = [int(hex_color[index:index + 2], 16) / 255 for index in (1, 3, 5)]
    linear = [channel / 12.92 if channel <= 0.04045 else ((channel + 0.055) / 1.055) ** 2.4 for channel in channels]
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]


def contrast_ratio(foreground: str, background: str) -> float:
    lighter, darker = sorted((relative_luminance(foreground), relative_luminance(background)), reverse=True)
    return (lighter + 0.05) / (darker + 0.05)


def validate_css() -> None:
    source = (BASE / "styles.css").read_text(encoding="utf-8")
    for token, value in (
        ("--canvas", "#eef3ef"),
        ("--surface-accent", "#e2f1ec"),
        ("--accent", "#0c776e"),
        ("--accent-strong", "#075f59"),
        ("--night", "#08282d"),
    ):
        require(re.search(rf"{re.escape(token)}\s*:\s*{re.escape(value)}\s*;", source), f"missing exact token {token}: {value}")
    require(source.count("{") == source.count("}"), "styles.css has unbalanced blocks")
    require("@media (max-width: 48rem)" in source, "mobile layout breakpoint is missing")
    require("min-height: 2.75rem" in source, "44px mobile target rule is missing")
    require(not re.search(r"url\(\s*['\"]?(?:https?:)?//", source), "external CSS assets are forbidden")
    require(".planned-item" in source and "cursor: default" in source, "planned surfaces must have inert presentation")
    require(".workspace-layout" in source and "grid-template-columns" in source, "desktop workspace layout is missing")
    require(
        re.search(r"\.section-tab--active\s*\{[^}]*background\s*:\s*var\(--surface-accent\)\s*;", source),
        "active tab must use the accent surface",
    )
    require(
        re.search(r"\.section-tab--active\s+\.section-tab__metric\s*\{[^}]*color\s*:\s*var\(--accent-strong\)\s*;", source),
        "active-tab microcopy must use the strong accent",
    )
    contrast_pairs = {
        "body ink on canvas": ("#10282b", "#eef3ef"),
        "soft ink on surface": ("#334e50", "#ffffff"),
        "muted small text on surface": ("#5d7272", "#ffffff"),
        "active link on surface": ("#075f59", "#ffffff"),
        "active-tab microcopy on active surface": ("#075f59", "#e2f1ec"),
        "night ink on night": ("#f2faf7", "#08282d"),
        "planned text on planned surface": ("#674915", "#f6f0e6"),
    }
    for label, (foreground, background) in contrast_pairs.items():
        ratio = contrast_ratio(foreground, background)
        require(ratio >= 4.5, f"insufficient text contrast for {label}: {ratio:.2f}:1")
    require(contrast_ratio("#ffbd4a", "#08282d") >= 3.0, "focus indicator contrast is below 3:1")


def validate_svg(path: Path, *, custom: bool) -> None:
    raw = path.read_text(encoding="utf-8")
    root = ET.fromstring(raw)
    svg_namespace = "{http://www.w3.org/2000/svg}"
    require(root.tag == f"{svg_namespace}svg", f"not an SVG root: {path}")
    require(root.get("viewBox") == "0 0 64 64", f"non-canonical SVG viewBox: {path}")
    forbidden_tags = {
        f"{svg_namespace}image",
        f"{svg_namespace}script",
        f"{svg_namespace}foreignObject",
    }
    require(not any(element.tag in forbidden_tags for element in root.iter()), f"forbidden SVG content: {path}")
    for element in root.iter():
        for attribute in element.attrib:
            require(not attribute.endswith("href"), f"SVG href is forbidden: {path}")
    if custom:
        require(root.find(f"{svg_namespace}title") is not None, f"custom SVG needs title metadata: {path}")
        require(root.find(f"{svg_namespace}desc") is not None, f"custom SVG needs desc metadata: {path}")
        folded = raw.lower()
        for vendor in ("github", "gitlab", "octocat", "invertocat", "tanuki", "jenkins", "nexus"):
            require(vendor not in folded, f"vendor identifier in custom SVG: {path}")


def validate_provenance(provenance: dict) -> set[str]:
    require(provenance.get("schemaVersion") == 1, "unsupported icon provenance schema")
    proposal = provenance.get("proposal", {})
    require(proposal.get("baselineSha256") == EXPECTED_BASELINE_SHA256, "provenance baseline hash mismatch")
    assets = provenance.get("assets")
    require(isinstance(assets, list) and assets, "icon provenance assets are missing")
    required_fields = {
        "semanticId", "source", "author", "exactSourcePath", "localPath",
        "sourceSha256", "localSha256", "assetStatus", "catalogStatus",
        "trademarkReviewRequired", "licenseStatus", "modifications", "intendedUiRoles",
    }
    ids: list[str] = []
    local_paths: list[str] = []
    for asset in assets:
        require(required_fields <= asset.keys(), f"incomplete icon provenance: {asset.get('semanticId')}")
        icon_id = asset["semanticId"]
        ids.append(icon_id)
        local_paths.append(asset["localPath"])
        local_path = BASE / asset["localPath"]
        require(local_path.is_file(), f"missing local icon: {asset['localPath']}")
        local_hash = sha256(local_path)
        require(local_hash == asset["localSha256"], f"local icon hash mismatch: {icon_id}")
        require(local_hash == asset["sourceSha256"], f"source/local hash mismatch: {icon_id}")
        require(asset["trademarkReviewRequired"] is False, f"trademark-reviewed icon is forbidden: {icon_id}")
        require(isinstance(asset["intendedUiRoles"], list) and asset["intendedUiRoles"], f"missing icon roles: {icon_id}")
        if asset["assetStatus"] == "copied":
            source_path = Path(asset["exactSourcePath"])
            require(source_path.is_file(), f"Semantic Icons source is missing: {source_path}")
            require(source_path.is_relative_to(SEMANTIC_ICONS_ROOT), f"copied icon source is outside Semantic Icons: {source_path}")
            require(sha256(source_path) == asset["sourceSha256"], f"Semantic Icons source hash mismatch: {icon_id}")
            require(source_path.read_bytes() == local_path.read_bytes(), f"Semantic Icons copy is not byte-for-byte: {icon_id}")
            manifest = json.loads((source_path.parent / "manifest.json").read_text(encoding="utf-8"))
            require(manifest.get("trademarkReviewRequired") is False, f"source manifest requires trademark review: {icon_id}")
            require(manifest.get("status") == "implemented", f"source catalog asset is not implemented: {icon_id}")
            require(asset["licenseStatus"] == "internal-review-only; upstream catalog currently unlicensed", f"incorrect unlicensed-catalog status: {icon_id}")
            require(asset["modifications"] == "none; copied byte-for-byte", f"copied asset modifications must be none: {icon_id}")
            validate_svg(local_path, custom=False)
        else:
            require(asset["assetStatus"] == "custom", f"unknown icon asset status: {icon_id}")
            require(asset["exactSourcePath"].endswith(asset["localPath"]), f"custom exact source path mismatch: {icon_id}")
            validate_svg(local_path, custom=True)

    require(len(ids) == len(set(ids)), "duplicate icon semantic IDs")
    require(len(local_paths) == len(set(local_paths)), "duplicate icon local paths")
    disk_icons = {
        str(path.relative_to(BASE)).replace("\\", "/")
        for path in (BASE / "icons").rglob("*.svg")
    }
    require(set(local_paths) == disk_icons, "every local SVG must have exactly one provenance entry")
    return set(ids)


def validate_inventory(inventory: dict, provenance_ids: set[str]) -> set[str]:
    require(inventory.get("schemaVersion") == 1, "unsupported widget inventory schema")
    proposal = inventory.get("proposal", {})
    require(proposal.get("baselineSha256") == EXPECTED_BASELINE_SHA256, "inventory baseline hash mismatch")
    snapshot = inventory.get("snapshot", {})
    require(snapshot.get("repository") == "manticore/magrathea/git", "snapshot repository mismatch")
    require(snapshot.get("ref") == "main", "snapshot ref mismatch")
    require(snapshot.get("latestCommit") == EXPECTED_COMMIT, "snapshot commit mismatch")
    require(snapshot.get("rootTree") == {
        "returnedEntries": 3,
        "entriesInSourceOrder": ["pom.xml", "project.md", "src"],
        "scope": "one root tree level",
        "complete": True,
    }, "root tree boundary mismatch")
    require(snapshot.get("history", {}).get("returnedCommits") == 2, "history count mismatch")
    require(snapshot.get("history", {}).get("complete") is True, "history must be explicitly complete")
    require(snapshot.get("pullRequests", {}).get("returnedOpenIds") == ["42"], "open pull-request snapshot mismatch")

    widgets = inventory.get("widgets")
    require(isinstance(widgets, list) and widgets, "widget inventory is empty")
    required_fields = {"widgetId", "classification", "source", "interactionState", "iconId", "rationale"}
    ids: list[str] = []
    planned: set[str] = set()
    classifications = {"live": 0, "derived-live": 0, "planned": 0}
    for widget in widgets:
        require(required_fields <= widget.keys(), f"incomplete widget inventory item: {widget.get('widgetId')}")
        widget_id = widget["widgetId"]
        ids.append(widget_id)
        classification = widget["classification"]
        require(classification in classifications, f"invalid widget classification: {widget_id}")
        classifications[classification] += 1
        require(widget["iconId"] in provenance_ids, f"widget icon lacks provenance: {widget_id}")
        require(isinstance(widget["source"], dict) and widget["source"], f"widget source is missing: {widget_id}")
        require(widget["rationale"].strip(), f"widget rationale is missing: {widget_id}")
        if classification == "planned":
            planned.add(widget_id)
            require("missingRelation" in widget["source"], f"planned widget needs an explicit missing relation: {widget_id}")
            require(widget["interactionState"].startswith("non-interactive;"), f"planned widget must be explicitly non-interactive: {widget_id}")
        else:
            require("endpoint" in widget["source"], f"live widget needs an endpoint/representation source: {widget_id}")
    require(len(ids) == len(set(ids)), "duplicate widget IDs")
    require(planned == REQUIRED_PLANNED, "required planned widget boundary mismatch")
    require(classifications == {"live": 8, "derived-live": 4, "planned": 7}, f"unexpected widget matrix: {classifications}")
    return set(ids)


def main() -> int:
    try:
        require(BASELINE_PATH.is_file(), f"baseline receipt is missing: {BASELINE_PATH}")
        require(sha256(BASELINE_PATH) == EXPECTED_BASELINE_SHA256, "baseline receipt SHA-256 mismatch")
        provenance = json.loads((BASE / "icon-provenance.json").read_text(encoding="utf-8"))
        inventory = json.loads((BASE / "widget-inventory.json").read_text(encoding="utf-8"))
        provenance_ids = validate_provenance(provenance)
        inventory_ids = validate_inventory(inventory, provenance_ids)
        validate_html(provenance_ids, inventory_ids)
        validate_css()
    except (ValidationFailure, ET.ParseError, json.JSONDecodeError, OSError, ValueError) as failure:
        print(f"FAIL: {failure}", file=sys.stderr)
        return 1

    copied = sum(asset["assetStatus"] == "copied" for asset in provenance["assets"])
    custom = sum(asset["assetStatus"] == "custom" for asset in provenance["assets"])
    matrix = {kind: 0 for kind in ("live", "derived-live", "planned")}
    for widget in inventory["widgets"]:
        matrix[widget["classification"]] += 1
    print(f"PASS HTML/CSS/JSON/SVG/provenance validation")
    print(f"PASS baseline SHA-256 {EXPECTED_BASELINE_SHA256}")
    print(f"PASS Semantic Icons source comparison: {copied} byte-for-byte copies")
    print(f"PASS custom icon validation: {custom} canonical 64x64 SVGs")
    print(f"PASS widget matrix: {matrix['live']} live, {matrix['derived-live']} derived-live, {matrix['planned']} planned")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
