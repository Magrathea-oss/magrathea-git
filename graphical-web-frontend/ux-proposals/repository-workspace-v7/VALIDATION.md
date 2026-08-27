# Repository Workspace V7 validation evidence

## Boundary

- Baseline: `BL-REQWEB-V7-COLUMN-ALIGNMENT-NO-REFRESH-v1`
- Baseline receipt SHA-256: `00da5ec3edf3cfcc9fe796e8cba4c036693aed5fd95aacf71657f4624c34acda`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted V6 parent commit: `81e5b8a19c2a79bac0a973a27e4748b3c4a7a8d6`
- Accepted V6 parent tree: `f79957ce5dbb85bffa22d2cc56003ec6ef5da126`
- Accepted V6 proposal subtree: `4d76c7df5e2766fe3749ced916fa5abe2450cfa4`
- Fixed approved base: `37184c11708eeed3d58d4190e2152ecb650184d5`
- Approved base tree: `0b35518f07525050f060d39c67a612e98551f58f`
- Scope: `graphical-web-frontend/ux-proposals/repository-workspace-v7/**` only
- Requirement status: `REQ-WEB-003` remains **partial**
- Delivery status: **review-only; human approval required**

## Meaningful RED

Before implementation, the V7 directory was absent. The explicit contract and validator checks produced:

```text
--- Meaningful RED: V7 contract presence ---
contract_presence_exit=1
--- Meaningful RED: V7 validator execution ---
python3: can't open file '.../repository-workspace-v7/validate-proposal.py': [Errno 2] No such file or directory
validator_execution_exit=2
```

The absent V7 contract and validator meant the approved alignment and control-removal behavior could not be bound or evaluated. No production behavior was changed to obtain RED.

## Browser GREEN

Command:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v7/probe-layout.mjs
```

Chrome `151.0.7922.108` ran at device scale factor `1`. The probe regenerated all three captures and passed viewport, alignment, morphology, topology, target, overlap, clipping, hit-center, overflow, asset, planned-state, and exact-fact assertions.

### Objective desktop alignment

| Measure | Reference viewport `1311x790` | Desktop `1440x900` | Contract |
|---|---:|---:|---|
| Toolbar bounds | `115.5–923.5px`, width `808px` | `180–988px`, width `808px` | Primary column only |
| File-frame bounds | `115.5–923.5px`, width `808px` | `180–988px`, width `808px` | Same primary column |
| Sidebar bounds | `951.5–1195.5px`, width `244px` | `1016–1260px`, width `244px` | Secondary column |
| Toolbar/file left-edge delta | `0px` | `0px` | At most `1px` |
| Toolbar/file right-edge delta | `0px` | `0px` | At most `1px` |
| Clone / Code/file right-edge delta | `0px` | `0px` | At most `1px` |
| Sidebar/toolbar top delta | `0px` | `0px` | At most `1px` |
| Toolbar intrusion into sidebar | `0px` | `0px` | `0px` |
| Silhouette top spread | `0px` | `0px` | At most `1px` |
| Silhouette bottom spread | `0px` | `0px` | At most `1px` |
| Planned-reason baseline spread | `0px` | `0px` | At most `1px` |
| Planned reasons outside primary | `0` | `0` | `0` |
| Main/sidebar gap | `28px` | `28px` | `20–32px` |
| Primary/sidebar width ratios | `0.7681 / 0.2319` | `0.7681 / 0.2319` | `0.72–0.78 / 0.22–0.28` |

The desktop toolbar top is `144px`; the file frame begins at `200px` with a `0px` toolbar-to-frame gap. The sidebar also begins at `144px`.

### Preserved morphology and mobile behavior

| Measure | `1311x790` | `1440x900` | `390x844` | Contract |
|---|---:|---:|---:|---|
| Visible toolbar silhouettes | all `31px` | all `31px` | all `31px` | Desktop `30–32px`; compact mobile form retained |
| Bordered-control edge | `1px` | `1px` | `1px` | `0.75–1.25px` |
| Control radius | `6px` | `6px` | `6px` | `4–8px` |
| Control label size | `13px` | `13px` | `13px` | `12–14px`, sentence case |
| Commit row | `47px` | `47px` | `63px` wrapped | Desktop `44–48px` |
| File rows | `37px` each | `37px` each | `44px` each | Desktop `36–40px`; mobile at least `44px` |
| Commit-to-file gap | `0px` | `0px` | `0px` | At most `1px` |
| Smallest available target | `74.45x37px` | `74.45x37px` | `106.28x44px` | Mobile dimensions at least `44px` |
| Page horizontal overflow | none | none | none | None |
| Labelled horizontal overflow | none | none | `planned-toolbar-scroll` only | Exactly one on mobile |
| Sidebar order | beside toolbar | beside toolbar | after primary | Responsive contract |

The exact toolbar order is branch selector, Branches, Tags, Go to file, Add file, Clone / Code. Clone / Code is the final silhouette. There is no rendered or inventoried action, icon, slot, spacer, category, interaction, or reserved trailing gap for the removed surface.

## Deterministic repeated probe evidence

The browser probe was executed `10` consecutive times after the final layout and probe changes. Every run exited `0`, regenerated the exact capture hashes below, and reported Chrome `151.0.7922.108`. Temporary `magrathea-workspace-v7-*` profile counts were `0` before and `0` after the repeated run.

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-reference-1311x790.png` | `bb69b85766bf6940f446adc819f11b85137e4e6f74dcab31d07e0a3250c74dfe` |
| `captures/repository-code-desktop-1440x900.png` | `4d29f4b2518ba186cc892e7c8540d729ee182d9d33df9484d157bf44b6d8b8f8` |
| `captures/repository-code-mobile-390x844.png` | `1ab9a8a5e8afcd1992b3d9fe307a662548af4eb5d80b1d86905856cb820b37f2` |

`screenshot-inventory.json` SHA-256 after the repeated run is `3713edb9688322d8bda086b5f5f6ecdd5f4bba513d7542648f3810a784be9036`.

## Chrome lifecycle GREEN

Command:

```bash
node --test graphical-web-frontend/ux-proposals/repository-workspace-v7/test-probe-lifecycle.mjs
```

All `8` focused tests passed. They cover transient and persistent `ENOTEMPTY`, initial-attempt-plus-retry bounds, `100ms`-unit linear backoff, immediate rejection of non-retryable failures, confirmed `SIGTERM` exit, `SIGKILL` escalation and wait ordering, withheld profile removal while exit is unconfirmed, already-stopped processes, and preservation of an earlier browser/assertion failure.

Production probe cleanup waits up to `1600ms` after `SIGTERM`, escalates to `SIGKILL`, waits another `1600ms`, and removes the profile only after exit confirmation. Retryable removal failures use five bounded retries with delays of `100ms`, `200ms`, `300ms`, `400ms`, and `500ms`.

## Static and negative GREEN

Commands:

```bash
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v7/validate-proposal.py
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v7/test_validate_proposal.py
```

The validator binds authority, reference bytes and dimensions, V6 parent commit/tree/subtree, fixed-base ancestry, V7-only Git scope, exact facts, original sprite, exact control/icon/geometry inventories, captures, alignment, morphology, removal, source hygiene, and artifact hashes.

All `77` negative mutation and Git lifecycle tests passed. They reject:

- wrong baseline, reference, parent, parent subtree, base, and tree evidence;
- changed baseline or reference bytes;
- a full-width desktop toolbar;
- toolbar spill into the sidebar;
- a sidebar that starts after the toolbar;
- staggered control tops, bottoms, or planned-reason baselines;
- toolbar/file edge drift and Clone / Code right-edge drift;
- planned reasons outside the primary column;
- a rendered button, sprite icon, or CSS slot for the removed surface;
- control, icon, or geometry inventory records for the removed surface;
- an empty trailing toolbar slot after Clone / Code;
- changed V6 control heights, borders, radii, padding, categories, gaps, commit row, file rows, frame, or sidebar treatment;
- planned interactivity, pointer styling, active styling, missing statuses, changed reasons, or numbers;
- fabricated routes, object IDs, root entries, or history columns;
- vendor marks, vendor icon names, reference repository data, copied raster/media, external assets, gradients, shadows, dashed cards, or uppercase tracking;
- overlap, clipping evidence, page overflow, extra mobile overflow, or undersized mobile navigation targets;
- non-ancestor base/parent histories, committed scope escape, or worktree scope escape.

The Git lifecycle test proves that V7-only future revisions remain valid without requiring `HEAD` equality.

## Parser, hygiene, hash, and scope GREEN

The following checks are part of the final verification sequence:

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v7/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/widget-geometry-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/screenshot-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v7/artifact-hashes.json >/dev/null
node --check graphical-web-frontend/ux-proposals/repository-workspace-v7/probe-layout.mjs
node --check graphical-web-frontend/ux-proposals/repository-workspace-v7/test-probe-lifecycle.mjs
git diff --check
git status --short
```

`artifact-hashes.json` binds every bounded file except its own self-referential hash. The validator also rejects private absolute paths, suspicious credential material, non-UTF-8 text, carriage returns, tabs, trailing whitespace, missing final newlines, unexpected files, and copied reference raster formats.

## Review boundary

This evidence establishes a deterministic review proposal, not production behavior or human aesthetic approval. V4, V5, V6, production, Gherkin, ARC42, backend, preview, and deployment are unchanged. `REQ-WEB-003` remains **partial**.
