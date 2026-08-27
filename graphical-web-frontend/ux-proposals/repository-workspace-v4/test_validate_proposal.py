#!/usr/bin/env python3
"""Narrow negative and lifecycle checks for the Repository Workspace V4 validator."""

from __future__ import annotations

import copy
import importlib.util
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

VALIDATOR_PATH = Path(__file__).with_name("validate-proposal.py")
MODULE_NAME = "repository_workspace_v4_validator"
SPEC = importlib.util.spec_from_file_location(MODULE_NAME, VALIDATOR_PATH)
if SPEC is None or SPEC.loader is None:
    raise RuntimeError(f"Unable to load validator from {VALIDATOR_PATH}")
validator = importlib.util.module_from_spec(SPEC)
sys.modules[MODULE_NAME] = validator
SPEC.loader.exec_module(validator)


class GitBoundaryTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temporary_directory = tempfile.TemporaryDirectory(prefix="repository-workspace-v4-validator-")
        self.repository = Path(self.temporary_directory.name)
        self.proposal_prefix = "graphical-web-frontend/ux-proposals/repository-workspace-v4/"
        self.run_git("init", "--quiet", "--initial-branch=main")
        self.run_git("config", "user.name", "V4 Validator Test")
        self.run_git("config", "user.email", "v4-validator@example.invalid")

        (self.repository / "base-marker.txt").write_text("approved base\n", encoding="utf-8")
        self.run_git("add", "base-marker.txt")
        self.commit("approved base")
        self.approved_base = self.git_output("rev-parse", "HEAD")
        self.approved_tree = self.git_output("rev-parse", "HEAD^{tree}")

        proposal = self.repository / self.proposal_prefix
        proposal.mkdir(parents=True)
        (proposal / "artifact.txt").write_text("review-only proposal\n", encoding="utf-8")
        self.run_git("add", self.proposal_prefix)
        self.commit("proposal delivery")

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
        self.assertEqual(
            result.returncode,
            0,
            msg=f"git {' '.join(arguments)} failed: {result.stderr.strip()}",
        )
        return result

    def git_output(self, *arguments: str) -> str:
        return self.run_git(*arguments).stdout.strip()

    def commit(self, message: str) -> None:
        self.run_git("commit", "--quiet", "-m", message)

    def validate(self) -> validator.RepositoryBoundary:
        return validator.validate_git_boundary(
            self.repository,
            self.approved_base,
            self.approved_tree,
            self.proposal_prefix,
        )

    def test_clean_committed_and_future_v4_only_heads_are_valid(self) -> None:
        initial = self.validate()
        self.assertEqual(initial.worktree_state, "clean-committed-delivery")
        self.assertEqual(initial.worktree_paths, ())

        proposal = self.repository / self.proposal_prefix
        (proposal / "validator-note.txt").write_text("in progress\n", encoding="utf-8")
        in_progress = self.validate()
        self.assertEqual(in_progress.worktree_state, "in-progress-v4-only-worktree")
        self.assertEqual(in_progress.worktree_paths, (f"{self.proposal_prefix}validator-note.txt",))

        self.run_git("add", self.proposal_prefix)
        self.commit("future validator refinement")
        future = self.validate()
        self.assertEqual(future.worktree_state, "clean-committed-delivery")
        self.assertNotEqual(future.head, initial.head)

    def test_wrong_approved_tree_is_rejected(self) -> None:
        with self.assertRaisesRegex(validator.ValidationFailure, "approved base tree mismatch"):
            validator.validate_git_boundary(
                self.repository,
                self.approved_base,
                "0" * 40,
                self.proposal_prefix,
            )

    def test_non_ancestor_base_is_rejected(self) -> None:
        self.run_git("switch", "--quiet", "--orphan", "unrelated")
        (self.repository / "unrelated.txt").write_text("unrelated history\n", encoding="utf-8")
        self.run_git("add", "unrelated.txt")
        self.commit("unrelated root")
        unrelated_commit = self.git_output("rev-parse", "HEAD")
        unrelated_tree = self.git_output("rev-parse", "HEAD^{tree}")
        self.run_git("switch", "--quiet", "main")

        with self.assertRaisesRegex(validator.ValidationFailure, "is not an ancestor"):
            validator.validate_git_boundary(
                self.repository,
                unrelated_commit,
                unrelated_tree,
                self.proposal_prefix,
            )

    def test_committed_scope_escape_is_rejected(self) -> None:
        (self.repository / "outside-proposal.txt").write_text("scope escape\n", encoding="utf-8")
        self.run_git("add", "outside-proposal.txt")
        self.commit("out-of-scope delivery")
        with self.assertRaisesRegex(validator.ValidationFailure, r"out-of-scope committed base\.\.HEAD path"):
            self.validate()

    def test_worktree_scope_escape_is_rejected(self) -> None:
        (self.repository / "outside-proposal.txt").write_text("scope escape\n", encoding="utf-8")
        with self.assertRaisesRegex(validator.ValidationFailure, "out-of-scope worktree path"):
            self.validate()


class ProposalContentNegativeTest(unittest.TestCase):
    def test_wrong_icon_receipt_hash_is_rejected(self) -> None:
        icon_inventory = copy.deepcopy(validator.load_json("icon-inventory.json"))
        icon_inventory["proposal"]["baselineSha256"] = "0" * 64
        with self.assertRaisesRegex(validator.ValidationFailure, "icon inventory proposal boundary mismatch"):
            validator.validate_icon_inventory(icon_inventory)

    def test_invalid_control_semantics_are_rejected(self) -> None:
        icon_inventory = validator.load_json("icon-inventory.json")
        control_inventory = copy.deepcopy(validator.load_json("control-inventory.json"))
        control_inventory["controls"][0]["classification"] = "unclassified-control"
        with self.assertRaisesRegex(validator.ValidationFailure, "unknown classification"):
            validator.validate_control_inventory(control_inventory, icon_inventory)


if __name__ == "__main__":
    unittest.main(verbosity=2)
