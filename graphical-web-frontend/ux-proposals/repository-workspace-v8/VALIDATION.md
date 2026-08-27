# Repository Workspace V8 validation evidence

## Boundary

- Baseline: `BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1`
- Baseline receipt SHA-256: `977dc02bfd8c723f253069493123d730f592f07373621f0c30595955e87fbffe`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted V7 parent commit: `514be5b36f95187af71d2029fb08bee8f27e25db`
- Accepted V7 parent tree: `136827d5e73ca055868e25c37f43c1e676c52721`
- Accepted V7 proposal subtree: `5a55c151684e76a7e4ec66357a30d628868bb672`
- Fixed approved base: `b84a22febf50d57ee452c8f3ddc0b5d972577ab5`
- Approved base tree: `c7726410dee1ea02027ffec0abca39104fb9541d`
- Scope: `graphical-web-frontend/ux-proposals/repository-workspace-v8/**` only
- Requirement status: `REQ-WEB-003` remains **partial**
- Delivery status: **review-only; human approval required**

## Meaningful RED

Before implementation, the V8 directory was absent. The explicit contract and validator checks produced:

```text
RED-CHECK contract: exit=1 (expected nonzero: V8 contract absent)
RED-CHECK validator: python3: can't open file '.../repository-workspace-v8/validate-proposal.py': [Errno 2] No such file or directory
exit=2 (expected nonzero: V8 validator absent)
```

The absent V8 contract and validator meant the approved Code-control correction could not be bound or evaluated. No production behavior was changed to obtain RED.

## Browser GREEN

Command:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v8/probe-layout.mjs
```

Chrome `151.0.7922.108` ran at device scale factor `1`. The probe regenerated all three captures and passed viewport, Code geometry/color/content/semantics, alignment, morphology, topology, target, overlap, clipping, hit-center, overflow, asset, planned-state, and exact-fact assertions.

### Objective Code-control evidence

| Measure | `1311x790` | `1440x900` | `390x844` | Contract |
|---|---:|---:|---:|---|
| Visible surface | `97x31px` | `97x31px` | `97x31px` | Desktop `96–98x30–32px`; target `97x31px` |
| Border | `1px` solid | `1px` solid | `1px` solid | Exactly `1px` solid |
| Radius | `6px` | `6px` | `6px` | Exactly `6px` |
| Background | `rgb(12, 119, 110)` | `rgb(12, 119, 110)` | `rgb(12, 119, 110)` | Exactly `#0c776e` |
| Icon / label / chevron | white | white | white | Exactly white |
| Content | `code`, `Code`, `chevron` | same | same | Original code icon; exact label; right chevron |
| Chevron right inset | `9px` | `9px` | `9px` | Right aligned within `8px` padding and `1px` border |
| Split-divider count | `0` | `0` | `0` | None |
| Add file-to-Code gap | `8px` | `8px` | `8px` | Exactly `8px` |
| Go to file width | `199px` | `199px` | `154px` overflow form | Desktop parent `160px` plus reclaimed `39px` |
| Trailing spacer | `0px` | `0px` | `0px` | None |
| Code/file right-edge drift | `0px` | `0px` | not applied in overflow | At most `1px` on desktop |
| Visible external meta | `Planned` / `No link` | same | same | Single-line, no overlap, no clipping |

The Code silhouette is a `div` with `aria-disabled="true"` and `data-interaction="none"`. Browser and static evidence found no link, button, tabindex, role, `aria-pressed`, handler, interactive descendant, pointer cursor, or active-state behavior. Solid primary styling therefore remains shape fidelity rather than capability evidence.

### Preserved V7 alignment and morphology

| Measure | `1311x790` | `1440x900` | Contract |
|---|---:|---:|---|
| Toolbar bounds | `115.5–923.5px`, width `808px` | `180–988px`, width `808px` | Primary column only |
| File-frame bounds | `115.5–923.5px`, width `808px` | `180–988px`, width `808px` | Same primary column |
| Sidebar bounds | `951.5–1195.5px`, width `244px` | `1016–1260px`, width `244px` | Secondary column |
| Toolbar/file left-edge drift | `0px` | `0px` | At most `1px` |
| Toolbar/file right-edge drift | `0px` | `0px` | At most `1px` |
| Sidebar/toolbar top drift | `0px` | `0px` | At most `1px` |
| Toolbar intrusion into sidebar | `0px` | `0px` | `0px` |
| Silhouette top / bottom spread | `0px / 0px` | `0px / 0px` | At most `1px` |
| Planned-reason baseline spread | `0px` | `0px` | At most `1px` |
| Planned reasons outside primary | `0` | `0` | `0` |
| Main/sidebar gap | `28px` | `28px` | `20–32px`; target `28px` |
| Visible toolbar surfaces | all `31px` | all `31px` | `30–32px` |
| Commit row | `47px` | `47px` | `44–48px`; target `47px` |
| File rows | `37px` each | `37px` each | `36–40px`; target `37px` |

At `390x844`, the smallest available navigation target is `106.28x44px`, the sidebar follows primary content, `planned-toolbar-scroll` is the only horizontal overflow, and its single visible label is `Planned controls · swipe horizontally`. The page itself does not overflow.

Refresh is absent from rendered source, sprite, control inventory, icon inventory, geometry inventory, and runtime measurements.

## Deterministic repeated probe evidence

The browser probe was executed `10` consecutive times after final probe and layout changes. Every run exited `0`, regenerated the exact hashes below, and reported Chrome `151.0.7922.108`. Temporary `magrathea-workspace-v8-*` profile counts were `0` before and `0` after the repeated run.

| Capture | SHA-256 |
|---|---|
| `captures/repository-code-reference-1311x790.png` | `fb6ae2b1f94e5bb1548ef0626ca457fe340673a7731a98874e437af1d215fcbe` |
| `captures/repository-code-desktop-1440x900.png` | `cb4f3d054e27fcd1bcc7dafe3185f6010e5d82b79b7c9469074676dd3d9d6861` |
| `captures/repository-code-mobile-390x844.png` | `7086a2b72b7ca6c8666c242418ba01c88fddc622e8841ffc620a8bb893129833` |

`screenshot-inventory.json` SHA-256 after the repeated run is `d8011636598ec372a0e7078d175141c9da6846beef098dccf52b2517254ec4ce`.

## Chrome lifecycle GREEN

Command:

```bash
node --test graphical-web-frontend/ux-proposals/repository-workspace-v8/test-probe-lifecycle.mjs
```

All `8` focused tests pass. They cover transient and persistent `ENOTEMPTY`, initial-attempt-plus-retry bounds, `100ms`-unit linear backoff, immediate rejection of non-retryable failures, confirmed `SIGTERM` exit, `SIGKILL` escalation and wait ordering, withheld profile removal while exit is unconfirmed, already-stopped processes, and preservation of an earlier browser/assertion failure.

Production probe cleanup waits up to `1600ms` after `SIGTERM`, escalates to `SIGKILL`, waits another `1600ms`, and removes the profile only after exit confirmation. Retryable removal failures use five bounded retries with delays of `100ms`, `200ms`, `300ms`, `400ms`, and `500ms`.

## Static and negative GREEN

Commands:

```bash
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v8/validate-proposal.py
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v8/test_validate_proposal.py
```

The validator binds the V8 authority, reference bytes and dimensions, V7 parent commit/tree/subtree, fixed-base ancestry, V8-only Git scope, exact facts, original V7 icon geometry, exact inventories, captures, Code fidelity and inert semantics, preserved alignment/morphology, Refresh removal, source hygiene, and artifact hashes.

All `125` negative mutation and Git lifecycle tests pass. They reject:

- wrong baseline, reference, V7 parent, parent subtree, fixed base, and tree evidence;
- changed baseline or reference bytes;
- `Clone / Code`, clone/copy icon use, or altered original Magrathea code geometry;
- a non-`#0c776e` background, non-white foreground, wrong border color, or non-solid primary treatment;
- a split divider, wrong Code width/height/border/radius, or a non-right-aligned chevron;
- a non-`8px` Add file-to-Code gap, trailing spacer, or failure to assign the reclaimed `39px` to Go to file;
- Code/file, toolbar/file, row, reason, silhouette, or sidebar alignment drift;
- Code links, buttons, tabindex, active roles, pressed state, handlers, interactive descendants, pointer styling, hover/focus/active styling, or changed `data-interaction`;
- missing, changed, wrapped, clipped, internal, or overlapping `Planned` / `No link` meta;
- reintroduced Refresh control, icon, inventory record, geometry slot, or spacer;
- changed control categories, exact facts, object IDs, root entries, or fabricated history;
- vendor marks, vendor icon names, reference data, copied raster/media, external assets, gradients, shadows, dashed cards, uppercase tracking, or changed original assets;
- overlap, clipping, page overflow, extra mobile overflow, or undersized mobile navigation targets;
- non-ancestor base/parent histories, committed scope escape, or worktree scope escape.

The Git lifecycle test proves V8-only future revisions remain valid without requiring `HEAD` equality.

## Parser, hygiene, hash, and scope GREEN

The final verification sequence includes:

```bash
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v8/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/widget-geometry-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/screenshot-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v8/artifact-hashes.json >/dev/null
node --check graphical-web-frontend/ux-proposals/repository-workspace-v8/probe-layout.mjs
node --check graphical-web-frontend/ux-proposals/repository-workspace-v8/test-probe-lifecycle.mjs
git diff --check
git status --short
```

`artifact-hashes.json` binds every bounded file except its own self-referential hash. The validator also rejects private absolute paths, suspicious credential material, non-UTF-8 text, carriage returns, tabs, trailing whitespace, missing final newlines, unexpected files, and copied reference raster formats.

Git evidence binds V7-to-fixed-base-to-current ancestry, verifies the V7 proposal subtree, and rejects all paths outside V8 across the committed range and current worktree. It does not require current `HEAD` equality. No commit was created.

## Review boundary

This evidence establishes a deterministic review proposal, not production behavior or human aesthetic approval. V4–V7, production, Gherkin, ARC42, backend, preview, and deployment are unchanged. `REQ-WEB-003` remains **partial**.
