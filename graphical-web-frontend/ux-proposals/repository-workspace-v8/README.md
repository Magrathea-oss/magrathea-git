# Repository Workspace V8 — review-only proposal

## Authorization boundary

- Baseline receipt: `docs/baseline-reqweb-v8-code-button-fidelity-receipt.md`
- Baseline ID: `BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1`
- Baseline SHA-256: `977dc02bfd8c723f253069493123d730f592f07373621f0c30595955e87fbffe`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted alignment parent: V7 commit `514be5b36f95187af71d2029fb08bee8f27e25db`, tree `136827d5e73ca055868e25c37f43c1e676c52721`
- V7 proposal subtree: `5a55c151684e76a7e4ec66357a30d628868bb672`
- Fixed approved base: `b84a22febf50d57ee452c8f3ddc0b5d972577ab5`, tree `c7726410dee1ea02027ffec0abca39104fb9541d`
- Requirement: `REQ-WEB-003`, still **partial**
- Delivery status: **review-only design proposal; not production implementation**

V8 applies only the approved final-control correction. V7 remains unchanged. Human visual approval is required before any production work.

## Code-control correction

At both desktop viewports, the final toolbar silhouette is exactly `97x31px`, has a `1px` solid border and `6px` radius, and uses solid `#0c776e` with white original Magrathea code icon, `Code` label, and right-aligned chevron. It has no internal split divider.

The Add file-to-Code gap is exactly `8px`. Reducing the parent V7 final control from `136px` to `97px` reclaims `39px`; the Go to file silhouette expands from `160px` to `199px`. No trailing slot or spacer is present. Code and file-frame right edges have `0px` drift in both desktop captures.

The solid surface is shape fidelity only. `planned-code` is a noninteractive `div` with `aria-disabled="true"` and `data-interaction="none"`; it has no link, button, tabindex, role, handler, pointer cursor, hover/pressed state, or interactive descendant. The visible external meta remains one line: `Planned` and `No link`.

## Preserved V7 evidence

At `1311x790` and `1440x900`:

- toolbar/file left- and right-edge drift: `0px`;
- Code/file right-edge drift: `0px`;
- sidebar/toolbar top drift: `0px`;
- toolbar intrusion into the sidebar: `0px`;
- silhouette top and bottom spreads: `0px`;
- planned-reason baseline spread: `0px`;
- main/sidebar gap: `28px`;
- all toolbar surfaces: `31px` high;
- commit row: `47px`;
- file rows: `37px` each.

Rendered facts remain exactly `manticore/magrathea/git`, `refs/heads/main`, local `main`, commit `91a23c964cfa832e77e648598177706663ded758`, root entries `pom.xml`, `project.md`, and `src`, two commits, and pull request `#42` / `Document forge navigation` / `OPEN`.

Refresh remains absent from the DOM, CSS, sprite, control inventory, icon inventory, geometry inventory, and probe evidence. The V7 original icon geometry is preserved; the final silhouette reuses the original `code` symbol and the unused clone symbol is omitted.

At `390x844`, the sidebar follows primary content, available navigation targets remain at least `44x44px`, planned controls retain desktop order, and `planned-toolbar-scroll` is the only labelled horizontal overflow.

## Deliverables

- `contract.json` — authority, Code fidelity, facts, morphology, alignment, mobile, and scope contracts.
- `index.html` and `styles.css` — dependency-free static proposal source.
- `icons.svg` and `icon-inventory.json` — original Magrathea sprite and provenance inventory.
- `control-inventory.json` — control labels, icons, semantics, locations, and visible reasons.
- `widget-geometry-inventory.json` — Code geometry and preserved toolbar/file/sidebar contracts.
- `CODE-BUTTON-MAPPING.md` — focused visual, structural, truth, and width-reclamation mapping.
- `probe-layout.mjs` — Chrome captures and objective geometry, color, semantics, alignment, overflow, and truth measurements.
- `test-probe-lifecycle.mjs` — deterministic Chrome shutdown and profile-removal retry tests.
- `validate-proposal.py` — authority, source, inventory, capture, hash, and Git-boundary validator.
- `test_validate_proposal.py` — negative mutation and Git lifecycle tests.
- `screenshot-inventory.json` — Chrome provenance, capture hashes, and per-viewport measurements.
- `artifact-hashes.json` — SHA-256 inventory for every bounded deliverable except itself.
- captures at `1311x790`, `1440x900`, and `390x844`.
- `VALIDATION.md` — RED/GREEN evidence and review boundary.

## Validation

Run from the repository root:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v8/probe-layout.mjs
node --test graphical-web-frontend/ux-proposals/repository-workspace-v8/test-probe-lifecycle.mjs
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v8/validate-proposal.py
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v8/test_validate_proposal.py
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v8/icons.svg
```

The browser lifecycle uses bounded `SIGTERM` and `SIGKILL` waits, confirms process exit before profile removal, retries retryable removal failures with bounded linear backoff, and preserves an earlier probe failure.

Git validation binds the V7 parent commit/tree/subtree and the fixed base, verifies V7-to-base-to-current ancestry, and permits only the V8 prefix across committed and worktree paths. It deliberately does not require `HEAD` equality.

## Exclusions

V8 changes no V4–V7 proposal, production frontend, Gherkin, ARC42, C4, ADR, backend, authorization, persistence, preview, or deployment artifact. It implements no clone or code-access behavior and does not promote `REQ-WEB-003`.

## Human review questions

1. Does the final silhouette match the familiar Code form without suggesting that it works?
2. Are the original code icon, exact `Code` label, right-aligned chevron, solid primary surface, and missing divider visually correct?
3. Does the wider Go to file silhouette use all reclaimed width without a blank trailing slot?
4. Do `Planned` and `No link` remain legible and aligned outside the primary label?
5. If approved, should a separate authorization permit production implementation?
