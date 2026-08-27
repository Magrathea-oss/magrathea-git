#!/usr/bin/env python3
"""Negative mutation and Git lifecycle self-tests for the Repository Workspace V5 validator."""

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
MODULE_NAME = "repository_workspace_v5_validator"
SPEC = importlib.util.spec_from_file_location(MODULE_NAME, VALIDATOR_PATH)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Unable to load validator from {VALIDATOR_PATH}")
validator = importlib.util.module_from_spec(SPEC)
sys.modules[MODULE_NAME] = validator
SPEC.loader.exec_module(validator)


class AuthorityNegativeTest(unittest.TestCase):
    def setUp(self) -> None:
        self.contract = validator.load_json("contract.json")

    def test_wrong_baseline_hash_in_contract_is_rejected(self) -> None:
        mutated = copy.deepcopy(self.contract)
        mutated["authority"]["baseline"]["sha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "authority mismatch"):
            validator.validate_contract(mutated)

    def test_wrong_reference_hash_in_contract_is_rejected(self) -> None:
        mutated = copy.deepcopy(self.contract)
        mutated["authority"]["reference"]["sha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "authority mismatch"):
            validator.validate_contract(mutated)

    def test_changed_baseline_receipt_bytes_are_rejected(self) -> None:
        with tempfile.TemporaryDirectory(prefix="repository-workspace-v5-authority-") as directory:
            baseline = Path(directory) / "baseline.md"
            baseline.write_text(validator.EXPECTED_BASELINE_ID + "\nchanged\n", encoding="utf-8")
            with self.assertRaisesRegex(validator.ValidationFailure, "baseline receipt SHA-256 mismatch"):
                validator.validate_authority(
                    self.contract,
                    baseline_path=baseline,
                    reference_path=validator.REFERENCE_PATH,
                )

    def test_changed_reference_bytes_are_rejected(self) -> None:
        with tempfile.TemporaryDirectory(prefix="repository-workspace-v5-reference-") as directory:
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

    def test_vendor_mark_in_rendered_html_is_rejected(self) -> None:
        mutated = self.html.replace("</body>", "<p>GitHub</p></body>")
        with self.assertRaisesRegex(validator.ValidationFailure, "vendor/reference token"):
            self.validate(html=mutated)

    def test_rendered_reference_asset_is_rejected(self) -> None:
        mutated = self.html.replace("</body>", '<img src="./reference.png" alt="reference" /></body>')
        with self.assertRaisesRegex(validator.ValidationFailure, "image/media assets"):
            self.validate(html=mutated)

    def test_gradient_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "gradients are forbidden"):
            self.validate(css=self.css + "\nbody { background: linear-gradient(red, blue); }\n")

    def test_shadow_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "shadows are forbidden"):
            self.validate(css=self.css + "\nbody { box-shadow: 0 0 1px black; }\n")

    def test_hero_layout_token_is_rejected(self) -> None:
        mutated = self.html.replace('class="repository-identity page-width"', 'class="repository-hero page-width"')
        with self.assertRaisesRegex(validator.ValidationFailure, "hero/dashboard"):
            self.validate(html=mutated)

    def test_dashboard_layout_token_is_rejected(self) -> None:
        mutated = self.html.replace('class="content-grid"', 'class="repository-dashboard"')
        with self.assertRaisesRegex(validator.ValidationFailure, "hero/dashboard"):
            self.validate(html=mutated)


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

    def test_interactive_planned_slot_is_rejected(self) -> None:
        marker = 'data-control-id="planned-branches-tags"'
        mutated = self.html.replace(marker, marker + ' tabindex="0"', 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "non-action classification"):
            self.validate_html(mutated)

    def test_numeric_planned_slot_is_rejected(self) -> None:
        mutated = self.html.replace("Selection interface absent", "Selection interface absent 7", 1)
        with self.assertRaisesRegex(validator.ValidationFailure, "contains a number"):
            self.validate_html(mutated)

    def test_icon_only_action_is_rejected(self) -> None:
        mutated = self.html.replace(
            "<span data-visible-label>Refresh</span>",
            "<span>Refresh</span>",
            1,
        )
        with self.assertRaisesRegex(validator.ValidationFailure, "icon-only"):
            self.validate_html(mutated)

    def test_detached_commit_strip_is_rejected(self) -> None:
        mutated = self.html.replace(
            '<div\n              class="commit-strip"',
            '<div class="detached-wrapper"></div>\n            <div\n              class="commit-strip"',
            1,
        )
        with self.assertRaisesRegex(validator.ValidationFailure, "integrated immediately"):
            self.validate_html(mutated)

    def test_fabricated_repository_route_is_rejected(self) -> None:
        mutated = self.html.replace(
            'data-fact-value="manticore/magrathea/git"',
            'data-fact-value="fabricated/route"',
            1,
        )
        parser = self.validate_html(mutated)
        with self.assertRaisesRegex(validator.ValidationFailure, "wrong fact value"):
            validator.validate_facts(parser)

    def test_fabricated_object_id_is_rejected(self) -> None:
        mutated = self.html.replace(
            validator.EXPECTED_COMMIT,
            "0" * 40,
        )
        with self.assertRaises(validator.ValidationFailure):
            parser = self.validate_html(mutated)
            validator.validate_facts(parser)


class InventoryNegativeTest(unittest.TestCase):
    def test_control_reference_hash_drift_is_rejected(self) -> None:
        icons = validator.validate_icon_inventory(validator.load_json("icon-inventory.json"))
        controls = copy.deepcopy(validator.load_json("control-inventory.json"))
        controls["proposal"]["referenceSha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "proposal authority mismatch"):
            validator.validate_control_inventory(controls, icons)

    def test_planned_inventory_interaction_is_rejected(self) -> None:
        icons = validator.validate_icon_inventory(validator.load_json("icon-inventory.json"))
        controls = copy.deepcopy(validator.load_json("control-inventory.json"))
        planned = next(item for item in controls["controls"] if item["classification"] == "planned-inert-slot")
        planned["interaction"] = "click"
        with self.assertRaisesRegex(validator.ValidationFailure, "non-action interaction"):
            validator.validate_control_inventory(controls, icons)

    def test_capture_ratio_outside_bounds_is_rejected(self) -> None:
        contract = validator.load_json("contract.json")
        inventory = copy.deepcopy(validator.load_json("screenshot-inventory.json"))
        inventory["captures"][0]["metrics"]["fileWidthRatio"] = 0.5
        with self.assertRaisesRegex(validator.ValidationFailure, "primary width ratio outside bounds"):
            validator.validate_screenshot_inventory(inventory, contract)

    def test_mobile_target_below_minimum_is_rejected(self) -> None:
        contract = validator.load_json("contract.json")
        inventory = copy.deepcopy(validator.load_json("screenshot-inventory.json"))
        inventory["captures"][1]["metrics"]["minimumActiveTargetHeightPx"] = 43
        with self.assertRaisesRegex(validator.ValidationFailure, "mobile active target below minimum"):
            validator.validate_screenshot_inventory(inventory, contract)

    def test_capture_hash_drift_is_rejected(self) -> None:
        contract = validator.load_json("contract.json")
        inventory = copy.deepcopy(validator.load_json("screenshot-inventory.json"))
        inventory["captures"][0]["sha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "hash mismatch"):
            validator.validate_screenshot_inventory(inventory, contract)


class GitBoundaryTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory(prefix="repository-workspace-v5-git-")
        self.repository = Path(self.temporary_directory.name)
        self.prefix = validator.PROPOSAL_PREFIX
        self.run_git("init", "--quiet", "--initial-branch=main")
        self.run_git("config", "user.name", "V5 Validator Test")
        self.run_git("config", "user.email", "v5-validator@example.invalid")
        (self.repository / "base-marker.txt").write_text("approved base\n", encoding="utf-8")
        self.run_git("add", "base-marker.txt")
        self.commit("approved base")
        self.base = self.git_output("rev-parse", "HEAD")
        self.tree = self.git_output("rev-parse", "HEAD^{tree}")
        proposal = self.repository / self.prefix
        proposal.mkdir(parents=True)
        (proposal / "artifact.txt").write_text("review-only proposal\n", encoding="utf-8")
        self.run_git("add", self.prefix)
        self.commit("V5 proposal")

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
        return validator.validate_git_boundary(self.repository, self.base, self.tree, self.prefix)

    def test_committed_and_future_v5_only_heads_are_valid(self) -> None:
        initial = self.validate()
        self.assertEqual(initial.state, "clean-committed-delivery")
        self.assertNotEqual(initial.head, self.base)

        proposal = self.repository / self.prefix
        (proposal / "future.txt").write_text("future V5 refinement\n", encoding="utf-8")
        worktree = self.validate()
        self.assertEqual(worktree.state, "in-progress-v5-only-worktree")

        self.run_git("add", self.prefix)
        self.commit("future V5 refinement")
        future = self.validate()
        self.assertEqual(future.state, "clean-committed-delivery")
        self.assertNotEqual(future.head, initial.head)

    def test_wrong_base_tree_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "approved base tree mismatch"):
            validator.validate_git_boundary(self.repository, self.base, "0" * 40, self.prefix)

    def test_non_ancestor_base_is_rejected(self) -> None:
        self.run_git("switch", "--quiet", "--orphan", "unrelated")
        (self.repository / "unrelated.txt").write_text("unrelated\n", encoding="utf-8")
        self.run_git("add", "unrelated.txt")
        self.commit("unrelated root")
        unrelated = self.git_output("rev-parse", "HEAD")
        unrelated_tree = self.git_output("rev-parse", "HEAD^{tree}")
        self.run_git("switch", "--quiet", "main")
        with self.assertRaisesRegex(validator.ValidationFailure, "is not an ancestor"):
            validator.validate_git_boundary(self.repository, unrelated, unrelated_tree, self.prefix)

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


if __name__ == "__main__":
    unittest.main(verbosity=2)
