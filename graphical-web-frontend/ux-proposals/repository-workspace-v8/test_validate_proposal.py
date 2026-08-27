#!/usr/bin/env python3
"""Negative mutation and Git lifecycle self-tests for the Repository Workspace V8 validator."""

from __future__ import annotations

import copy
import importlib.util
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.dont_write_bytecode = True
VALIDATOR_PATH = Path(__file__).with_name("validate-proposal.py")
MODULE_NAME = "repository_workspace_v8_validator"
SPEC = importlib.util.spec_from_file_location(MODULE_NAME, VALIDATOR_PATH)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Unable to load validator from {VALIDATOR_PATH}")
validator = importlib.util.module_from_spec(SPEC)
sys.modules[MODULE_NAME] = validator
SPEC.loader.exec_module(validator)


class AuthorityNegativeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.contract = validator.load_json("contract.json")

    def contract_failure(self, mutation, pattern: str = "authority mismatch") -> None:
        changed = copy.deepcopy(self.contract)
        mutation(changed)
        with self.assertRaisesRegex(validator.ValidationFailure, pattern):
            validator.validate_contract(changed)

    def test_wrong_baseline_hash_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["baseline"].update(sha256="0" * 64))

    def test_wrong_reference_hash_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["reference"].update(sha256="0" * 64))

    def test_wrong_approved_base_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["approvedBase"].update(commit="0" * 40))

    def test_wrong_approved_base_tree_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["approvedBase"].update(tree="0" * 40))

    def test_wrong_v7_parent_commit_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["positionalParent"].update(commit="0" * 40))

    def test_wrong_v7_parent_tree_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["positionalParent"].update(tree="0" * 40))

    def test_wrong_v7_proposal_tree_is_rejected(self) -> None:
        self.contract_failure(lambda value: value["authority"]["positionalParent"].update(proposalTree="0" * 40))

    def test_code_contract_label_drift_is_rejected(self) -> None:
        self.contract_failure(
            lambda value: value["codeButtonContract"].update(visibleLabel="Clone / Code"),
            "Code-button fidelity bounds mismatch",
        )

    def test_code_contract_primary_color_drift_is_rejected(self) -> None:
        self.contract_failure(
            lambda value: value["codeButtonContract"].update(backgroundHex="#0b6f67"),
            "Code-button fidelity bounds mismatch",
        )

    def test_code_contract_width_drift_is_rejected(self) -> None:
        self.contract_failure(
            lambda value: value["codeButtonContract"]["desktopWidthPx"].update(target=99),
            "Code-button fidelity bounds mismatch",
        )

    def test_changed_baseline_receipt_bytes_are_rejected(self) -> None:
        with tempfile.TemporaryDirectory(prefix="repository-workspace-v8-authority-") as directory:
            baseline = Path(directory) / "baseline.md"
            baseline.write_text(
                validator.EXPECTED_BASELINE_ID + "\n" + validator.POSITIONAL_PARENT_COMMIT + "\nchanged\n",
                encoding="utf-8",
            )
            with self.assertRaisesRegex(validator.ValidationFailure, "baseline receipt SHA-256 mismatch"):
                validator.validate_authority(
                    self.contract,
                    baseline_path=baseline,
                    reference_path=validator.REFERENCE_PATH,
                )

    def test_changed_reference_bytes_are_rejected(self) -> None:
        with tempfile.TemporaryDirectory(prefix="repository-workspace-v8-reference-") as directory:
            reference = Path(directory) / "reference.jpg"
            reference.write_bytes(b"\xff\xd8changed\xff\xd9")
            with self.assertRaisesRegex(validator.ValidationFailure, "concrete reference SHA-256 mismatch"):
                validator.validate_authority(
                    self.contract,
                    baseline_path=validator.BASELINE_PATH,
                    reference_path=reference,
                )


class RenderedSourceNegativeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.html = (validator.BASE / "index.html").read_text(encoding="utf-8")
        cls.css = (validator.BASE / "styles.css").read_text(encoding="utf-8")
        cls.svg = (validator.BASE / "icons.svg").read_text(encoding="utf-8")

    def validate(self, html: str | None = None, css: str | None = None, svg: str | None = None) -> None:
        validator.validate_rendered_sources(html or self.html, css or self.css, svg or self.svg)

    def test_v5_style_tan_dashed_planned_card_is_rejected(self) -> None:
        css = self.css + "\n.planned-card { background: #f5f1e5; border: 1px dashed #b7a36f; min-height: 60px; }\n"
        with self.assertRaisesRegex(validator.ValidationFailure, "dashed planned cards"):
            self.validate(css=css)

    def test_planned_card_semantics_are_rejected(self) -> None:
        html = self.html.replace('class="planned-control planned-control--branch"',
                                 'class="planned-control planned-card"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "card/dashboard"):
            self.validate(html=html)

    def test_vendor_mark_is_rejected(self) -> None:
        html = self.html.replace("</body>", "<p>GitHub</p></body>")
        with self.assertRaisesRegex(validator.ValidationFailure, "vendor/reference token"):
            self.validate(html=html)

    def test_vendor_icon_name_is_rejected(self) -> None:
        svg = self.svg.replace("</svg>", '<symbol id="octicon-copy"></symbol></svg>')
        with self.assertRaisesRegex(validator.ValidationFailure, "vendor/reference token"):
            self.validate(svg=svg)

    def test_reference_repository_data_is_rejected(self) -> None:
        html = self.html.replace("</body>", "<p>ds4 antirez rocm</p></body>")
        with self.assertRaisesRegex(validator.ValidationFailure, "vendor/reference token"):
            self.validate(html=html)

    def test_clone_slash_code_label_is_rejected(self) -> None:
        marker = "<span data-primary-label>Code</span>\n                      <svg class=\"icon icon--16 control-chevron\""
        self.assertIn(marker, self.html)
        html = self.html.replace(marker, marker.replace(">Code<", ">Clone / Code<"), 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "rejected Clone / Code label"):
            self.validate(html=html)

    def test_clone_icon_use_is_rejected(self) -> None:
        html = self.html.replace('data-icon-id="code"', 'data-icon-id="clone"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "rejected clone/copy icon"):
            self.validate(html=html)

    def test_non_exact_primary_background_is_rejected(self) -> None:
        css = self.css.replace("  background: #0c776e;", "  background: #0b6f67;", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "exact #0c776e"):
            self.validate(css=css)

    def test_non_white_primary_foreground_is_rejected(self) -> None:
        css = self.css.replace("  color: #ffffff;\n  background: #0c776e;",
                               "  color: #f4faf8;\n  background: #0c776e;", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "#ffffff"):
            self.validate(css=css)

    def test_code_hover_state_is_rejected(self) -> None:
        css = self.css + "\n.planned-control--code:hover { background: #0c776e; }\n"
        with self.assertRaisesRegex(validator.ValidationFailure, "hover, pressed, or focus behavior"):
            self.validate(css=css)

    def test_code_pointer_cursor_is_rejected(self) -> None:
        css = self.css + "\n.planned-control--code { cursor: pointer; }\n"
        with self.assertRaisesRegex(validator.ValidationFailure, "pointer cursor"):
            self.validate(css=css)

    def test_code_grid_width_drift_is_rejected(self) -> None:
        css = self.css.replace("minmax(0, 1fr) 112px 97px", "minmax(0, 1fr) 112px 99px", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "reclaimed-width grid changed"):
            self.validate(css=css)

    def test_code_declared_width_drift_is_rejected(self) -> None:
        css = self.css.replace(".planned-control--code {\n  width: 97px;",
                               ".planned-control--code {\n  width: 95px;", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "Code width is not 97px"):
            self.validate(css=css)

    def test_code_inline_handler_is_rejected(self) -> None:
        marker = 'data-control-id="planned-code"'
        html = self.html.replace(marker, marker + ' onclick="void 0"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "inline event handler"):
            self.validate(html=html)

    def test_rendered_refresh_button_is_rejected(self) -> None:
        html = self.html.replace("</body>", '<button type="button">Refresh</button></body>')
        with self.assertRaisesRegex(validator.ValidationFailure, "removed Refresh"):
            self.validate(html=html)

    def test_rendered_refresh_icon_is_rejected(self) -> None:
        svg = self.svg.replace(
            "</svg>",
            '<symbol id="icon-refresh" viewBox="0 0 24 24"></symbol></svg>',
        )
        with self.assertRaisesRegex(validator.ValidationFailure, "removed Refresh"):
            self.validate(svg=svg)

    def test_rendered_refresh_spacer_is_rejected(self) -> None:
        css = self.css + "\n.refresh-spacer { width: 88px; }\n"
        with self.assertRaisesRegex(validator.ValidationFailure, "removed Refresh"):
            self.validate(css=css)

    def test_rendered_reference_asset_is_rejected(self) -> None:
        html = self.html.replace("</body>", '<img src="./reference.png" alt="reference" /></body>')
        with self.assertRaisesRegex(validator.ValidationFailure, "image/media assets"):
            self.validate(html=html)

    def test_external_css_asset_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "CSS assets"):
            self.validate(css=self.css + "\nbody { background-image: url(reference.png); }\n")

    def test_gradient_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "gradients"):
            self.validate(css=self.css + "\nbody { background: linear-gradient(red, blue); }\n")

    def test_shadow_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "shadows"):
            self.validate(css=self.css + "\nbody { box-shadow: 0 1px 2px black; }\n")

    def test_uppercase_tracking_is_rejected(self) -> None:
        css = self.css + "\n.control-shape { text-transform: uppercase; letter-spacing: 0.08em; }\n"
        with self.assertRaisesRegex(validator.ValidationFailure, "uppercase transformation"):
            self.validate(css=css)


class DomAndTruthNegativeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.html = (validator.BASE / "index.html").read_text(encoding="utf-8")
        cls.icons = validator.validate_icon_inventory(validator.load_json("icon-inventory.json"))
        cls.controls = validator.validate_control_inventory(
            validator.load_json("control-inventory.json"),
            cls.icons,
        )

    def validate_html(self, source: str) -> validator.StrictHtmlParser:
        return validator.validate_html(source, self.icons, self.controls)

    def test_changed_widget_category_is_rejected(self) -> None:
        html = self.html.replace('data-widget-category="branch-selector"',
                                 'data-widget-category="status-tile"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "widget category changed"):
            self.validate_html(html)

    def test_interactive_planned_control_is_rejected(self) -> None:
        marker = 'data-control-id="planned-branch-selector"'
        html = self.html.replace(marker, marker + ' tabindex="0"', 1)
        with self.assertRaises(validator.ValidationFailure):
            self.validate_html(html)

    def test_numeric_planned_control_is_rejected(self) -> None:
        html = self.html.replace("No selection", "No selection 7", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "contains a number"):
            self.validate_html(html)

    def test_code_tabindex_is_rejected(self) -> None:
        marker = 'data-control-id="planned-code"'
        html = self.html.replace(marker, marker + ' tabindex="0"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "actionable planned-code has non-action classification"):
            self.validate_html(html)

    def test_code_button_role_is_rejected(self) -> None:
        marker = 'data-control-id="planned-code"'
        html = self.html.replace(marker, marker + ' role="button"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "actionable planned-code has non-action classification"):
            self.validate_html(html)

    def test_code_pressed_state_is_rejected(self) -> None:
        marker = 'data-control-id="planned-code"'
        html = self.html.replace(marker, marker + ' aria-pressed="false"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "pressed semantics"):
            self.validate_html(html)

    def test_code_data_interaction_is_rejected(self) -> None:
        start = self.html.index('data-control-id="planned-code"')
        prefix, suffix = self.html[:start], self.html[start:]
        html = prefix + suffix.replace('data-interaction="none"', 'data-interaction="clone"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "planned interaction mismatch"):
            self.validate_html(html)

    def test_code_label_drift_is_rejected(self) -> None:
        marker = "<span data-primary-label>Code</span>\n                      <svg class=\"icon icon--16 control-chevron\""
        html = self.html.replace(marker, marker.replace(">Code<", ">Clone / Code<"), 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "primary label mismatch"):
            self.validate_html(html)

    def test_code_icon_drift_is_rejected(self) -> None:
        start = self.html.index('data-control-id="planned-code"')
        prefix, suffix = self.html[:start], self.html[start:]
        suffix = suffix.replace('data-icon-id="code"', 'data-icon-id="file"', 1)
        suffix = suffix.replace('./icons.svg#icon-code', './icons.svg#icon-file', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "icon order mismatch"):
            self.validate_html(prefix + suffix)

    def test_code_split_divider_is_rejected(self) -> None:
        start = self.html.index('data-control-id="planned-code"')
        prefix, suffix = self.html[:start], self.html[start:]
        suffix = suffix.replace('class="icon icon--16 control-chevron"',
                                'class="icon icon--16 control-chevron" data-split-boundary', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "must not contain an internal split divider"):
            self.validate_html(prefix + suffix)

    def test_missing_code_planned_status_is_rejected(self) -> None:
        marker = '<small class="control-meta"><strong>Planned</strong><span id="planned-code-reason"'
        html = self.html.replace(marker, marker.replace("Planned", "Future"), 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "planned status mismatch"):
            self.validate_html(html)

    def test_missing_code_no_link_reason_is_rejected(self) -> None:
        html = self.html.replace('class="planned-reason">No link</span>',
                                 'class="planned-reason">No relation</span>', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "planned reason mismatch"):
            self.validate_html(html)

    def test_missing_planned_status_is_rejected(self) -> None:
        html = self.html.replace("<strong>Planned</strong>", "<strong>Future</strong>", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "planned status mismatch"):
            self.validate_html(html)

    def test_detached_commit_row_is_rejected(self) -> None:
        html = self.html.replace(
            '<div\n              class="commit-row"',
            '<div class="detached-wrapper"></div>\n            <div\n              class="commit-row"',
            1,
        )
        with self.assertRaisesRegex(validator.ValidationFailure, "integrated immediately"):
            self.validate_html(html)

    def test_framed_sidebar_card_is_rejected(self) -> None:
        html = self.html.replace('class="repository-sidebar"', 'class="repository-sidebar card"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "card/dashboard"):
            validator.validate_rendered_sources(
                html,
                (validator.BASE / "styles.css").read_text(encoding="utf-8"),
                (validator.BASE / "icons.svg").read_text(encoding="utf-8"),
            )

    def test_fabricated_history_column_is_rejected(self) -> None:
        html = self.html.replace(
            '<span data-primary-label data-fact-key="root-entry" data-fact-value="pom.xml">pom.xml</span>',
            '<span data-primary-label data-fact-key="root-entry" data-fact-value="pom.xml">pom.xml</span><span class="file-row__history">invented</span>',
            1,
        )
        with self.assertRaisesRegex(validator.ValidationFailure, "fabricated file-history"):
            self.validate_html(html)

    def test_fabricated_repository_route_is_rejected(self) -> None:
        html = self.html.replace(
            'data-fact-value="manticore/magrathea/git"',
            'data-fact-value="fabricated/route"',
            1,
        )
        parser = self.validate_html(html)
        with self.assertRaisesRegex(validator.ValidationFailure, "wrong fact value"):
            validator.validate_facts(parser)

    def test_fabricated_object_id_is_rejected(self) -> None:
        html = self.html.replace(validator.EXPECTED_COMMIT, "0" * 40)
        with self.assertRaises(validator.ValidationFailure):
            parser = self.validate_html(html)
            validator.validate_facts(parser)

    def test_empty_toolbar_slot_after_code_is_rejected(self) -> None:
        marker = "          </section>\n\n            </div>\n\n            <section id=\"repository-files\""
        replacement = (
            "          </section>\n\n"
            "              <span class=\"removed-control-spacer\"></span>\n"
            "            </div>\n\n"
            "            <section id=\"repository-files\""
        )
        self.assertIn(marker, self.html)
        html = self.html.replace(marker, replacement, 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "empty, late, or removed-control slot"):
            self.validate_html(html)


class InventoryNegativeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.icons = validator.validate_icon_inventory(validator.load_json("icon-inventory.json"))
        self.controls = validator.validate_control_inventory(
            validator.load_json("control-inventory.json"),
            self.icons,
        )

    def test_control_category_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        target = next(item for item in inventory["controls"] if item["controlId"] == "planned-go-to-file")
        target["widgetCategory"] = "button"
        with self.assertRaisesRegex(validator.ValidationFailure, "widget category changed"):
            validator.validate_control_inventory(inventory, self.icons)

    def test_control_parent_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        inventory["proposal"]["positionalParentCommit"] = "0" * 40
        with self.assertRaisesRegex(validator.ValidationFailure, "proposal authority mismatch"):
            validator.validate_control_inventory(inventory, self.icons)

    def test_geometry_category_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        target = next(item for item in inventory["widgetCategories"] if item["category"] == "input-like")
        target["category"] = "status-tile"
        with self.assertRaises(validator.ValidationFailure):
            validator.validate_widget_geometry_inventory(inventory, self.controls)

    def test_geometry_target_height_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        inventory["desktopTargets"]["visibleControlHeightPx"]["maximum"] = 40
        with self.assertRaisesRegex(validator.ValidationFailure, "desktop targets drift"):
            validator.validate_widget_geometry_inventory(inventory, self.controls)

    def test_code_control_clone_label_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        target = next(item for item in inventory["controls"] if item["controlId"] == "planned-code")
        target["primaryLabel"] = "Clone / Code"
        with self.assertRaisesRegex(validator.ValidationFailure, "primary label changed"):
            validator.validate_control_inventory(inventory, self.icons)

    def test_code_control_wrong_icon_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        target = next(item for item in inventory["controls"] if item["controlId"] == "planned-code")
        target["iconIds"] = ["file", "chevron"]
        with self.assertRaisesRegex(validator.ValidationFailure, "original code icon"):
            validator.validate_control_inventory(inventory, self.icons)

    def test_clone_icon_inventory_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("icon-inventory.json"))
        inventory["icons"].append({
            "semanticId": "clone",
            "symbolId": "icon-clone",
            "purpose": "Rejected clone icon",
            "sizesUsedPx": [16],
            "origin": "original-magrathea",
        })
        with self.assertRaisesRegex(validator.ValidationFailure, "rejected clone/copy icon"):
            validator.validate_icon_inventory(inventory)

    def test_changed_original_code_icon_geometry_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("icon-inventory.json"))
        source = (validator.BASE / "icons.svg").read_text(encoding="utf-8")
        changed = source.replace('d="m9 7-5 5 5 5', 'd="m8 7-4 5 4 5', 1)
        self.assertNotEqual(changed, source)
        with tempfile.TemporaryDirectory(prefix="repository-workspace-v8-icons-") as directory:
            temporary = Path(directory)
            sprite = temporary / "icons.svg"
            sprite.write_text(changed, encoding="utf-8")
            inventory["asset"]["sha256"] = validator.sha256(sprite)
            with self.assertRaisesRegex(validator.ValidationFailure, "original V7 icon geometry changed"):
                validator.validate_icon_inventory(inventory, temporary)

    def test_code_geometry_width_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        inventory["codeButton"]["widthPx"] = 99
        with self.assertRaisesRegex(validator.ValidationFailure, "Code-button geometry drift"):
            validator.validate_widget_geometry_inventory(inventory, self.controls)

    def test_code_geometry_gap_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        inventory["codeButton"]["precedingGapPx"] = 7
        with self.assertRaisesRegex(validator.ValidationFailure, "Code-button geometry drift"):
            validator.validate_widget_geometry_inventory(inventory, self.controls)

    def test_code_geometry_divider_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        inventory["codeButton"]["splitBoundary"] = True
        with self.assertRaisesRegex(validator.ValidationFailure, "Code-button geometry drift"):
            validator.validate_widget_geometry_inventory(inventory, self.controls)

    def test_refresh_control_inventory_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        inventory["controls"].append({
            "controlId": "refresh-repository-action",
            "page": "index.html",
            "classification": "navigation",
            "availability": "available",
            "widgetCategory": "compact-button",
            "primaryLabel": "Refresh",
            "iconIds": [],
            "location": "Removed toolbar slot",
            "interaction": "local prototype navigation",
            "visibleReason": None,
        })
        with self.assertRaisesRegex(validator.ValidationFailure, "removed Refresh control"):
            validator.validate_control_inventory(inventory, self.icons)

    def test_refresh_icon_inventory_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("icon-inventory.json"))
        inventory["icons"].append({
            "semanticId": "refresh",
            "symbolId": "icon-refresh",
            "purpose": "Removed action",
            "sizesUsedPx": [16],
            "origin": "original-magrathea",
        })
        with self.assertRaisesRegex(validator.ValidationFailure, "removed Refresh or rejected clone/copy icon"):
            validator.validate_icon_inventory(inventory)

    def test_refresh_geometry_slot_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("widget-geometry-inventory.json"))
        inventory["desktopAlignment"]["toolbarLastControlId"] = "refresh-repository-action"
        inventory["desktopAlignment"]["emptyToolbarSlotsAllowed"] = True
        with self.assertRaisesRegex(validator.ValidationFailure, "removed-slot contract drift"):
            validator.validate_widget_geometry_inventory(inventory, self.controls)


class CaptureMetricNegativeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.inventory = validator.load_json("screenshot-inventory.json")
        self.contract = validator.load_json("contract.json")
        self.expected = {item["name"]: item for item in self.contract["captures"]}

    def capture(self, name: str = "reference") -> dict:
        return copy.deepcopy(next(item for item in self.inventory["captures"] if item["name"] == name))

    def reject(self, capture: dict, pattern: str) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, pattern):
            validator.validate_capture_metrics(capture, self.expected[capture["name"]])

    @staticmethod
    def code(capture: dict) -> dict:
        return capture["metrics"]["codeButton"]

    def test_control_taller_than_32px_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarWidgets"][0]["visibleBounds"]["height"] = 33
        self.reject(capture, "outside 30–32px")

    def test_excessive_control_radius_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarWidgets"][0]["radiiPx"]["topLeft"] = 9
        self.reject(capture, "excessive control radius")

    def test_excessive_control_border_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarWidgets"][0]["borderWidthsPx"]["left"] = 2
        self.reject(capture, "excessive control border")

    def test_excessive_adjacent_gap_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["geometryGroups"][0]["gapsPx"][0] = 11
        self.reject(capture, "excessive adjacent control gap")

    def test_code_width_outside_96_to_98px_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["visibleBounds"]["width"] = 99
        self.reject(capture, "Code geometry outside 96–98x30–32px")

    def test_code_height_outside_30_to_32px_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["visibleBounds"]["height"] = 33
        self.reject(capture, "Code geometry outside 96–98x30–32px")

    def test_code_border_not_exactly_one_pixel_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["borderWidthsPx"]["left"] = 2
        self.reject(capture, "Code border or radius drift")

    def test_code_radius_not_exactly_six_pixels_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["radiiPx"]["topLeft"] = 5
        self.reject(capture, "Code border or radius drift")

    def test_code_background_not_exact_primary_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["backgroundColor"] = "rgb(11, 111, 103)"
        self.reject(capture, "Code exact color drift")

    def test_code_non_white_foreground_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["primaryLabelColor"] = "rgb(244, 250, 248)"
        self.reject(capture, "Code exact color drift")

    def test_code_non_primary_border_color_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["borderColors"]["left"] = "rgb(174, 191, 186)"
        self.reject(capture, "Code border color or divider drift")

    def test_code_internal_split_divider_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["splitBoundaryCount"] = 1
        self.reject(capture, "Code border color or divider drift")

    def test_code_chevron_not_right_aligned_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["chevronRightInsetPx"] = 12
        self.reject(capture, "Code chevron, 8px gap, or trailing spacer drift")

    def test_add_file_to_code_gap_not_eight_pixels_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["addFileGapPx"] = 7
        self.reject(capture, "Code chevron, 8px gap, or trailing spacer drift")

    def test_trailing_spacer_after_code_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["trailingSpacerPx"] = 1
        self.reject(capture, "Code chevron, 8px gap, or trailing spacer drift")

    def test_go_to_file_does_not_receive_reclaimed_width_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["goToFileWidthPx"] = 160
        self.code(capture)["reclaimedWidthPx"] = 0
        self.reject(capture, "Code width or Go to file reclaimed width drift")

    def test_code_wrong_icon_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["iconIds"] = ["clone", "chevron"]
        self.reject(capture, "Code label/icon contract drift")

    def test_code_missing_planned_status_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["status"] = "Future"
        self.reject(capture, "missing or misaligned Planned/No link meta")

    def test_code_missing_no_link_reason_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["reason"] = "No relation"
        self.reject(capture, "missing or misaligned Planned/No link meta")

    def test_code_wrapped_meta_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["metaSingleLine"] = False
        self.reject(capture, "missing or misaligned Planned/No link meta")

    def test_code_overlapping_meta_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["metaOverlap"] = True
        self.reject(capture, "missing or misaligned Planned/No link meta")

    def test_code_interactive_descendant_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["interactiveDescendantCount"] = 1
        self.reject(capture, "Code interactivity")

    def test_code_tabindex_metric_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["tabIndexAttribute"] = "0"
        self.reject(capture, "Code active semantics")

    def test_code_pressed_metric_is_rejected(self) -> None:
        capture = self.capture()
        self.code(capture)["ariaPressed"] = "false"
        self.reject(capture, "Code active semantics")

    def test_file_row_outside_36_to_40px_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["fileFrame"]["fileRowHeightsPx"][0] = 41
        self.reject(capture, "file row outside 36–40px")

    def test_commit_row_outside_44_to_48px_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["fileFrame"]["commitRowHeightPx"] = 49
        self.reject(capture, "commit row outside 44–48px")

    def test_detached_commit_row_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["commitToRowsGapPx"] = 2
        self.reject(capture, "detached commit row")

    def test_detached_toolbar_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarToContentGapPx"] = 2
        self.reject(capture, "detached toolbar")

    def test_framed_sidebar_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["sidebarFrame"]["borderWidthsPx"]["left"] = 1
        self.reject(capture, "framed sidebar card")

    def test_sidebar_enclosing_surface_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["sidebarFrame"]["backgroundColor"] = "rgb(255, 255, 255)"
        self.reject(capture, "attached sidebar surface")

    def test_uppercase_tracking_metric_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarWidgets"][0]["textTransform"] = "uppercase"
        capture["metrics"]["toolbarWidgets"][0]["letterSpacingPx"] = 1
        self.reject(capture, "uppercase tracking")

    def test_non_code_primary_styling_is_rejected(self) -> None:
        capture = self.capture()
        widgets = capture["metrics"]["toolbarWidgets"]
        planned = next(item for item in widgets if item["controlId"] == "planned-add-file")
        planned["backgroundColor"] = "rgb(12, 119, 110)"
        self.reject(capture, "non-Code planned control falsely uses primary styling")

    def test_false_planned_interactivity_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["plannedItems"][0]["interactiveDescendantCount"] = 1
        self.reject(capture, "planned interactivity")

    def test_numeric_planned_metric_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["plannedItems"][1]["reason"] = "Absent 7"
        self.reject(capture, "planned truth drift")

    def test_changed_widget_category_metric_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["toolbarWidgets"][0]["widgetCategory"] = "status-tile"
        self.reject(capture, "changed widget category")

    def test_overlap_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["overlapCounts"]["toolbarWidgets"] = 1
        self.reject(capture, "overlap")

    def test_page_overflow_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["documentWidthPx"] = capture["width"] + 1
        self.reject(capture, "page overflow")

    def test_desktop_horizontal_overflow_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["horizontalOverflowRegions"] = ["planned-toolbar-scroll"]
        self.reject(capture, "unexpected desktop overflow")

    def test_mobile_extra_overflow_is_rejected(self) -> None:
        capture = self.capture("mobile")
        capture["metrics"]["horizontalOverflowRegions"].append("body")
        self.reject(capture, "mobile planned overflow is not exclusive")

    def test_mobile_target_below_44px_is_rejected(self) -> None:
        capture = self.capture("mobile")
        capture["metrics"]["minimumActiveTargetHeightPx"] = 43
        self.reject(capture, "mobile active target below 44px")

    def test_full_width_toolbar_is_rejected(self) -> None:
        capture = self.capture()
        alignment = capture["metrics"]["alignment"]
        alignment["toolbarBounds"]["width"] = alignment["workspaceGridBounds"]["width"]
        self.reject(capture, "full-width toolbar")

    def test_toolbar_spill_over_sidebar_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["toolbarSidebarIntrusionPx"] = 2
        self.reject(capture, "toolbar spill over sidebar")

    def test_late_sidebar_start_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["sidebarToolbarTopDeltaPx"] = 56
        self.reject(capture, "late sidebar start")

    def test_staggered_toolbar_silhouettes_are_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["silhouetteTopSpreadPx"] = 2
        self.reject(capture, "staggered toolbar silhouettes")

    def test_staggered_planned_reasons_are_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["reasonBaselineSpreadPx"] = 2
        self.reject(capture, "staggered planned reasons")

    def test_code_edge_drift_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["codeFileRightEdgeDeltaPx"] = 2
        self.reject(capture, "Code right-edge drift")

    def test_toolbar_file_edge_drift_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["toolbarFileLeftEdgeDeltaPx"] = 2
        self.reject(capture, "toolbar/file left-edge drift")

    def test_planned_reason_outside_primary_is_rejected(self) -> None:
        capture = self.capture()
        capture["metrics"]["alignment"]["reasonsOutsidePrimaryCount"] = 1
        self.reject(capture, "planned reason outside primary")

    def test_capture_hash_drift_is_rejected(self) -> None:
        inventory = copy.deepcopy(self.inventory)
        inventory["captures"][0]["sha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "hash mismatch"):
            validator.validate_screenshot_inventory(inventory, self.contract)


class GitBoundaryTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory(prefix="repository-workspace-v8-git-")
        self.repository = Path(self.temporary_directory.name)
        self.prefix = validator.PROPOSAL_PREFIX
        self.parent_path = validator.POSITIONAL_PARENT_PROPOSAL_PATH
        self.run_git("init", "--quiet", "--initial-branch=main")
        self.run_git("config", "user.name", "V8 Validator Test")
        self.run_git("config", "user.email", "v8-validator@example.invalid")
        parent = self.repository / self.parent_path
        parent.mkdir(parents=True)
        (parent / "artifact.txt").write_text("V7 positional proposal\n", encoding="utf-8")
        self.run_git("add", self.parent_path)
        self.commit("V7 positional parent")
        self.parent = self.git_output("rev-parse", "HEAD")
        self.parent_tree = self.git_output("rev-parse", "HEAD^{tree}")
        self.parent_proposal_tree = self.git_output("rev-parse", f"HEAD:{self.parent_path}")

        (self.repository / "baseline.txt").write_text("V8 approved base\n", encoding="utf-8")
        self.run_git("add", "baseline.txt")
        self.commit("approved base")
        self.base = self.git_output("rev-parse", "HEAD")
        self.base_tree = self.git_output("rev-parse", "HEAD^{tree}")

        proposal = self.repository / self.prefix
        proposal.mkdir(parents=True)
        (proposal / "artifact.txt").write_text("review-only V8 proposal\n", encoding="utf-8")
        self.run_git("add", self.prefix)
        self.commit("V8 proposal")

    def tearDown(self) -> None:
        self.temporary_directory.cleanup()

    def run_git(self, *arguments: str) -> subprocess.CompletedProcess[str]:
        result = subprocess.run(
            ["git", *arguments],
            cwd=self.repository,
            text=True,
            encoding="utf-8",
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            check=False,
        )
        self.assertEqual(result.returncode, 0, msg=result.stderr.strip())
        return result

    def git_output(self, *arguments: str) -> str:
        return self.run_git(*arguments).stdout.strip()

    def commit(self, message: str) -> None:
        self.run_git("commit", "--quiet", "-m", message)

    def validate(self) -> validator.RepositoryBoundary:
        return validator.validate_git_boundary(
            self.repository,
            self.base,
            self.base_tree,
            self.parent,
            self.parent_tree,
            self.parent_path,
            self.parent_proposal_tree,
            self.prefix,
        )

    def test_committed_and_future_v8_only_heads_are_valid_without_head_equality(self) -> None:
        initial = self.validate()
        self.assertEqual(initial.state, "clean-committed-delivery")
        self.assertNotEqual(initial.head, self.base)

        proposal = self.repository / self.prefix
        (proposal / "future.txt").write_text("future V8 refinement\n", encoding="utf-8")
        worktree = self.validate()
        self.assertEqual(worktree.state, "in-progress-v8-only-worktree")

        self.run_git("add", self.prefix)
        self.commit("future V8 refinement")
        future = self.validate()
        self.assertEqual(future.state, "clean-committed-delivery")
        self.assertNotEqual(future.head, initial.head)

    def test_wrong_base_tree_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "approved base tree mismatch"):
            validator.validate_git_boundary(
                self.repository, self.base, "0" * 40,
                self.parent, self.parent_tree, self.parent_path, self.parent_proposal_tree, self.prefix,
            )

    def test_wrong_v7_parent_tree_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "V7 positional parent tree mismatch"):
            validator.validate_git_boundary(
                self.repository, self.base, self.base_tree,
                self.parent, "0" * 40, self.parent_path, self.parent_proposal_tree, self.prefix,
            )

    def test_wrong_v7_proposal_tree_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "V7 positional proposal tree mismatch"):
            validator.validate_git_boundary(
                self.repository, self.base, self.base_tree,
                self.parent, self.parent_tree, self.parent_path, "0" * 40, self.prefix,
            )

    def test_non_ancestor_base_is_rejected(self) -> None:
        self.run_git("switch", "--quiet", "--orphan", "unrelated")
        (self.repository / "unrelated.txt").write_text("unrelated\n", encoding="utf-8")
        self.run_git("add", "unrelated.txt")
        self.commit("unrelated root")
        with self.assertRaisesRegex(validator.ValidationFailure, "is not an ancestor of HEAD"):
            self.validate()

    def test_non_ancestor_v7_parent_is_rejected(self) -> None:
        self.run_git("switch", "--quiet", "--orphan", "unrelated-parent")
        parent = self.repository / self.parent_path
        parent.mkdir(parents=True)
        (parent / "artifact.txt").write_text("unrelated V7 proposal\n", encoding="utf-8")
        self.run_git("add", self.parent_path)
        self.commit("unrelated V7 parent")
        unrelated_parent = self.git_output("rev-parse", "HEAD")
        unrelated_tree = self.git_output("rev-parse", "HEAD^{tree}")
        unrelated_proposal_tree = self.git_output("rev-parse", f"HEAD:{self.parent_path}")
        self.run_git("switch", "--quiet", "main")
        with self.assertRaisesRegex(validator.ValidationFailure, "V7 positional parent is not an ancestor of approved base"):
            validator.validate_git_boundary(
                self.repository, self.base, self.base_tree,
                unrelated_parent, unrelated_tree, self.parent_path, unrelated_proposal_tree, self.prefix,
            )

    def test_committed_scope_escape_is_rejected(self) -> None:
        (self.repository / "outside.txt").write_text("scope escape\n", encoding="utf-8")
        self.run_git("add", "outside.txt")
        self.commit("out-of-scope commit")
        with self.assertRaisesRegex(validator.ValidationFailure, "out-of-scope committed"):
            self.validate()

    def test_worktree_scope_escape_is_rejected(self) -> None:
        (self.repository / "outside.txt").write_text("scope escape\n", encoding="utf-8")
        with self.assertRaisesRegex(validator.ValidationFailure, "out-of-scope worktree"):
            self.validate()


class ArtifactHashNegativeTest(unittest.TestCase):
    def test_changed_artifact_hash_is_rejected(self) -> None:
        inventory = copy.deepcopy(validator.load_json("artifact-hashes.json"))
        inventory["artifacts"][0]["sha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "digest mismatch"):
            validator.validate_artifact_hashes(inventory)


if __name__ == "__main__":
    unittest.main(verbosity=2)
