# Repository Workspace V5 validation evidence

## Boundary

- Baseline: `BL-REQWEB-V5-GITHUB-CODE-REFERENCE-v1`
- Baseline receipt SHA-256: `bbd2a988dfea066b4bfc59e634c3484065251745f4e3f0b3c7e06791a71fb14d`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Fixed approved base: `53fe4ffc90cca19f86ed55b476fc205a13886c64`
- Approved base tree: `5ee9afad605dd07d6fa6479a95f03f24bd22dc25`
- Scope: `graphical-web-frontend/ux-proposals/repository-workspace-v5/**` only
- Requirement status: `REQ-WEB-003` remains **partial**
- Delivery status: **review-only; human approval required**

## Meaningful RED

Before implementation, this command proved that the V5 contract and validator were absent:

```bash
test ! -e graphical-web-frontend/ux-proposals/repository-workspace-v5/contract.json \
  && test ! -e graphical-web-frontend/ux-proposals/repository-workspace-v5/validate-proposal.py \
  && test -e graphical-web-frontend/ux-proposals/repository-workspace-v5/contract.json \
  && test -e graphical-web-frontend/ux-proposals/repository-workspace-v5/validate-proposal.py
```

Outcome: exit `1` after the two absence assertions passed. The V5 authority contract and validator did not exist, so the approved review behavior could not be validated.

## Browser and proportion GREEN

Command:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v5/probe-layout.mjs
```

Outcome: exit `0` with Chrome `151.0.7922.108` at device scale factor `1`.

### Objective geometry

| Measure | Desktop `1440x900` | Mobile `390x844` | Contract |
|---|---:|---:|---|
| Content top | `222.19px` | `311.97px` | Desktop at most `230px` |
| File rows top | `286.19px` | `385.56px` | Desktop at most `305px`; mobile at most `390px` |
| Identity height | `52px` | `52px` | Desktop at most `58px` |
| Workspace navigation height | `46px` | `50px` | Desktop at most `50px` |
| Toolbar height | `76.19px` | `157.97px` including labelled planned overflow | Desktop at most `84px` |
| Toolbar-to-content gap | `0px` | `0px` | At most `1px` |
| Commit-to-file-rows gap | `0px` | `0px` | At most `1px` |
| Primary width ratio | `0.75` | Stacked | `0.70–0.78` |
| Sidebar width ratio | `0.25` | Stacked below primary | `0.22–0.30` |
| Planned area / content work-area | `0.23` | `0.39` | At most `0.55` |
| Smallest active target | `80.70x44px` | `98.05x44px` | Mobile dimensions at least `44px` |
| Horizontal overflow regions | None | `planned-toolbar-scroll` only | No page overflow; planned toolbar only on mobile |

The browser probe also passed active-control overlap, sibling overlap, center hit testing, visible-label clipping, non-overflow viewport escape, flat-effect computation, icon sizing/source, exact facts, inert planned semantics, number-free planned text, visible planned reasons/status, primary-before-sidebar order, and page width bounds.

## Capture inventory

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-desktop-1440x900.png` | `11487b11230a763ec56a8d997dd3fc55a202c9a6def8f5a811dd3df4f6132f72` |
| `captures/repository-code-mobile-390x844.png` | `21064f7c36ed9bfc74cb45dc0e03811e571a51569850cd484e02a5acf915ae6a` |

`screenshot-inventory.json` binds those bytes to viewport dimensions and the measured geometry above.

## Static and negative GREEN

Commands:

```bash
python3 graphical-web-frontend/ux-proposals/repository-workspace-v5/validate-proposal.py
python3 graphical-web-frontend/ux-proposals/repository-workspace-v5/test_validate_proposal.py
```

The static validator verifies authority files, exact baseline/reference hashes and reference dimensions, original rendered sources, flat sprite provenance, exact inventories and facts, DOM ownership/adjacency, capture bytes and geometry, source hygiene, fixed approved-base ancestry, and V5-only `base..HEAD` plus worktree scope.

The negative suite mutates baseline/reference authority, source bytes, vendor marks, embedded media, gradients, shadows, hero/dashboard tokens, planned interactivity, planned numbers, visible labels, commit-strip adjacency, facts, inventory authority, capture ratios, mobile target size, capture hashes, Git ancestry/tree, and committed/worktree scope. It also proves that a future V5-only descendant of the approved base remains valid without requiring `HEAD` equality.

## Parser, path, secret, and whitespace GREEN

Commands:

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v5/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/screenshot-inventory.json >/dev/null
node --check graphical-web-frontend/ux-proposals/repository-workspace-v5/probe-layout.mjs
python3 - <<'PY'
import ast
from pathlib import Path
base = Path("graphical-web-frontend/ux-proposals/repository-workspace-v5")
for path in (base / "validate-proposal.py", base / "test_validate_proposal.py"):
    ast.parse(path.read_text(encoding="utf-8"))
print("Python parser checks passed")
PY
git diff --check
git status --short
```

The validator additionally rejects private absolute paths, suspicious credential material, non-UTF-8 text, carriage returns, tabs, trailing whitespace, missing final newlines, unexpected files, and copied raster reference formats. Final Git output is reported in the implementation handoff; no commit is created here.

## Reference mapping summary

- **Derived:** content-first hierarchy, compact identity, toolbar ownership, integrated commit context, dense file rows, and narrow sidebar proportion.
- **Adapted:** Magrathea brand expression, exact captured repository facts, original icons, active-surface placement, and a stacked narrow layout.
- **Omitted:** vendor marks/assets, source repository copy, per-file history, fork notice, numeric metrics, unsupported actions, collection dashboard, decorative blocks, and exact source geometry.
- **Planned:** branches/tags, go-to-file, add-file, clone/code in the toolbar; releases, packages/artifacts, contributors, and languages in the sidebar. Every item is compact, reasoned, number-free, visibly `Planned`, and inert.

## Open human decisions

1. Approve or reject the desktop density and three-quarter file-list emphasis.
2. Approve or reject the toolbar planned-capacity treatment as sufficiently subordinate.
3. Decide whether future branch/tag behavior should become one selector or separate destinations.
4. Approve or reject the mobile toolbar overflow as the sole narrow horizontal overflow.
5. If the direction is approved, explicitly authorize a separate production implementation; this proposal does not do so.
