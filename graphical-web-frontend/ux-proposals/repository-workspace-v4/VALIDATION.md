# Repository Workspace V4 validation evidence

## Boundary and result

- Receipt: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Receipt SHA-256: `30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c`
- Approved pre-proposal base commit: `8894c36dab6032d982c61aba7dac29dd0624fd8a`
- Approved pre-proposal base tree: `ab80c486cee5852be7dd871fce65e0975cccbbec`
- Remediation starting HEAD: `49019ea3d43e1301a593109bc27700d2efa59652`
- Remediation starting HEAD tree: `9c6abc3b5117598cec3a25ede50e3a9524445f90`
- Result: **`V4-VAL-001` fixed and validated in the V4-only worktree; production is not approved; `REQ-WEB-003` remains partial**

The receipt predates and is already present in the approved base. Its exact bytes are therefore verified independently by SHA-256. Proposal scope begins at the approved base and covers the net `base..HEAD` delivery plus staged, unstaged, and untracked worktree paths.

## Meaningful RED — committed delivery rejected as its own base

The worktree was clean at HEAD `49019ea3d43e1301a593109bc27700d2efa59652`, tree `9c6abc3b5117598cec3a25ede50e3a9524445f90`, when the existing validator was run:

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
```

Result: exit `1` with:

```text
FAIL: proposal is not based on the approved clean commit
```

This is meaningful RED for `V4-VAL-001`: the actual committed proposal bytes passed the preceding content checks, but the final Git check incorrectly required current `HEAD` and its tree to equal the pre-proposal base. Every committed proposal revision was therefore invalid by construction.

## GREEN — reusable and truthful Git boundary

The validator now:

1. verifies the exact receipt SHA-256;
2. resolves the exact approved base commit and verifies its exact tree;
3. requires the approved base to be an ancestor of current `HEAD`;
4. checks every net path in `base..HEAD` with rename detection disabled so both sides of a cross-boundary rename remain visible;
5. separately checks staged, unstaged, and untracked worktree paths;
6. rejects every changed path outside `graphical-web-frontend/ux-proposals/repository-workspace-v4/**`;
7. applies whitespace checks to committed, staged, unstaged, and untracked changes;
8. validates the current on-disk HTML, CSS, SVG, inventories, captures, captured facts, icon/control semantics, documentation, private-path hygiene, and credential-like content; and
9. reports either `clean committed delivery` or `in-progress V4-only worktree` without hardcoding a delivery commit.

On the remediation worktree:

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
```

Result: PASS. The output identifies current HEAD `49019ea3d43e1301a593109bc27700d2efa59652`, confirms the approved base is its ancestor, reports the actual worktree as `in-progress V4-only worktree`, and explicitly does not call it clean.

## Boundary and invalid-content self-test

```bash
PYTHONPYCACHEPREFIX=/tmp/magrathea-v4-selftest-pycache \
  python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/test_validate_proposal.py
```

Result: `Ran 7 tests ... OK`.

The isolated temporary-repository cases prove that:

- a clean committed V4-only delivery passes;
- an in-progress V4-only worktree passes with the explicit in-progress state;
- a later committed V4-only HEAD also passes without changing the approved base oracle;
- a wrong approved base tree fails;
- an existing base that is not an ancestor of current HEAD fails;
- committed and untracked scope escapes fail; and
- invalid receipt binding or control classification content fails.

## Static, markup, and script validation

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/icons.svg
xmllint --html --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/index.html
xmllint --html --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/collection.html
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/screenshot-inventory.json >/dev/null
PYTHONPYCACHEPREFIX=/tmp/magrathea-v4-final-pycache \
  python3 -m py_compile \
  graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py \
  graphical-web-frontend/ux-proposals/repository-workspace-v4/test_validate_proposal.py
node --check graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
```

Result: PASS with no parser output and no generated repository cache.

## GREEN browser probe and unchanged captures

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
```

Result with Chrome `151.0.7922.108`:

- PASS `index.html` at `1440x900`: document `1440x1011`, twelve labelled active controls, eight inert planned slots.
- PASS `index.html` at `390x844`: document `390x1641`, twelve labelled active controls, eight inert planned slots.
- PASS `collection.html` at `1440x900`: document `1440x900`, five labelled active controls, no unrelated planned slots.
- PASS `collection.html` at `390x844`: document `390x950`, five labelled active controls, no unrelated planned slots.
- PASS both visible canonical-ref facts equal `refs/heads/main`; neither is shortened, hidden, clipped, outside its fact container, or outside the viewport.
- PASS no unintended page overflow, overlap, clipped labels, blocked controls, wrong palette/data, active planned slots, numeric planned content, or sub-`44px` mobile active target.

Capture hashes were recorded before and after the probe and remained byte-for-byte unchanged:

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-desktop-1440x900.png` | `5fb6c100794a1865f43f25964ad2eb4ed453dab3f73bc8e4571b74e682debf61` |
| `captures/repository-code-mobile-390x844.png` | `215b756b1c119e4ef31a78f31f58c8db62c6d730da905c3cf00468a87c1a1bf9` |
| `captures/repository-collection-desktop-1440x900.png` | `8ed2eb0bf6e8c36f9209d3e914fa44ffd498606aa688e4d4fdd150767898ea71` |
| `captures/repository-collection-mobile-390x844.png` | `f822a5ae3f9fbbd676667bb68071e8ae2ac91f202e26fbe2ee039ea145f3118d` |

The machine-readable authority remains [`screenshot-inventory.json`](./screenshot-inventory.json).

## Scope, hygiene, and expected post-commit behavior

- Only `README.md`, `VALIDATION.md`, `validate-proposal.py`, and new `test_validate_proposal.py` changed for this remediation, all under the V4 validation/documentation boundary.
- No proposal layout, captured fact, inventory, screenshot, production source, Gherkin, ARC42, backend, preview, or deployment artifact changed.
- No commit was created by `frontend-tester`.

After the planner commits these V4-only changes, the same validator command remains valid. The approved base stays fixed, the new commit may be any descendant whose `base..HEAD` paths remain V4-only, and a clean worktree will report `clean committed delivery` rather than the in-progress state.

`datasetRecordingRequested:false`
