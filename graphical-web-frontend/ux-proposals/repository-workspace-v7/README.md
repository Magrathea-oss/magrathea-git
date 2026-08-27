# Repository Workspace V7 — review-only proposal

## Authorization boundary

- Baseline receipt: `docs/baseline-reqweb-v7-column-alignment-no-refresh-receipt.md`
- Baseline ID: `BL-REQWEB-V7-COLUMN-ALIGNMENT-NO-REFRESH-v1`
- Baseline SHA-256: `00da5ec3edf3cfcc9fe796e8cba4c036693aed5fd95aacf71657f4624c34acda`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted morphology parent: V6 commit `81e5b8a19c2a79bac0a973a27e4748b3c4a7a8d6`, tree `f79957ce5dbb85bffa22d2cc56003ec6ef5da126`
- Fixed approved base: `37184c11708eeed3d58d4190e2152ecb650184d5`, tree `0b35518f07525050f060d39c67a612e98551f58f`
- Requirement: `REQ-WEB-003`, still **partial**
- Delivery status: **review-only design proposal; not production implementation**

V7 applies the bounded correction that repository controls must follow the reference column and row structure and that the superseded toolbar action must not exist. Human visual approval remains required before any production work.

## Alignment summary

On desktop, the two-column grid is established before the toolbar. The toolbar and file frame are direct children of the `808px` primary column. The unboxed `244px` sidebar is the secondary column, separated by `28px`, and begins beside the toolbar. At both desktop capture widths:

- toolbar/file left-edge delta: `0px`;
- toolbar/file right-edge delta: `0px`;
- Clone / Code/file right-edge delta: `0px`;
- sidebar/toolbar top delta: `0px`;
- toolbar intrusion into the sidebar: `0px`;
- silhouette top and bottom spreads: `0px`;
- planned-reason baseline spread: `0px`;
- planned reasons outside the primary column: `0`.

The toolbar ends with Clone / Code. There is no rendered action, icon, slot, spacer, control record, icon record, geometry category, or interaction record for the removed surface.

## Preserved V6 grammar and truth

The proposal retains `31px` visible control silhouettes, one-pixel borders, `6px` radii, compact sentence-case labels, `47px` desktop commit row, `37px` desktop file rows, `28px` main/sidebar gap, original Magrathea icon work, and visibly reasoned number-free inert `Planned` states.

Rendered repository facts remain exactly:

- `manticore/magrathea/git`;
- canonical `refs/heads/main` and local label `main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- `pom.xml`, `project.md`, and `src`;
- two commits;
- pull request `#42`, `Document forge navigation`, `OPEN`.

At `390x844`, the sidebar follows the primary content, available navigation targets are at least `44x44px`, the planned controls retain desktop order, and `planned-toolbar-scroll` is the only labelled horizontal overflow. The page itself does not overflow.

## Deliverables

- `contract.json` — authority, exact facts, viewports, preserved morphology, desktop alignment, removal, mobile, and scope contracts.
- `index.html` and `styles.css` — dependency-free static proposal source.
- `icons.svg` and `icon-inventory.json` — original Magrathea sprite and exact usage/provenance inventory.
- `control-inventory.json` — exact control classification, label, icon, interaction, location, and reason inventory.
- `widget-geometry-inventory.json` — morphology, category, alignment, file-frame, sidebar, and mobile geometry contracts.
- `ALIGNMENT-MAPPING.md` — reference, V6, V7, mobile, truth, and original-expression mapping.
- `probe-layout.mjs` — Chrome capture and objective alignment, morphology, accessibility, overlap, clipping, overflow, truth, and lifecycle probe.
- `test-probe-lifecycle.mjs` — deterministic Chrome shutdown and bounded profile-removal retry tests.
- `validate-proposal.py` — deterministic authority, source, inventory, capture, hash, and Git-boundary validator.
- `test_validate_proposal.py` — negative mutation and Git lifecycle tests.
- `screenshot-inventory.json` — Chrome provenance, capture hashes, and objective per-viewport measurements.
- `artifact-hashes.json` — SHA-256 inventory for every bounded deliverable except itself.
- captures at `1311x790`, `1440x900`, and `390x844`.
- `VALIDATION.md` — RED/GREEN evidence and review boundary.

## Validation

Run from the repository root:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v7/probe-layout.mjs
node --test graphical-web-frontend/ux-proposals/repository-workspace-v7/test-probe-lifecycle.mjs
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v7/validate-proposal.py
PYTHONDONTWRITEBYTECODE=1 python3 graphical-web-frontend/ux-proposals/repository-workspace-v7/test_validate_proposal.py
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v7/icons.svg
```

The browser probe retains V6's deterministic cleanup lifecycle: bounded `SIGTERM` and `SIGKILL` waits, confirmed process exit before profile removal, five bounded retries with linear backoff for retryable removal failures, and preservation of an earlier browser/assertion failure.

Git validation binds the V6 parent object and subtree, verifies the ancestry chain from V6 parent to fixed base to the current delivery revision, and permits only the V7 prefix across `base..HEAD` plus staged, unstaged, and untracked paths. It deliberately does not require `HEAD` equality.

## Exclusions

V7 changes no V4, V5, V6, production frontend, Gherkin, ARC42, C4, ADR, backend, authorization, persistence, preview, or deployment artifact. It implements no planned capability and does not promote `REQ-WEB-003`.

## Human review questions

1. Does the primary toolbar now align with the file frame as one coherent column?
2. Does the sidebar visibly begin beside the toolbar rather than after it?
3. Do all six planned silhouettes and their reason rows read as aligned without appearing enabled?
4. Is the complete absence of the superseded action and its former space correct?
5. If approved, should a separate authorization permit production implementation?
