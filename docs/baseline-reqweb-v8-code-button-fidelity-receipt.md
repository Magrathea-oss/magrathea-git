# Approved-change receipt — repository workspace V8 Code-button fidelity

- Receipt ID: `BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1`
- Parent authority: `BL-REQWEB-V7-COLUMN-ALIGNMENT-NO-REFRESH-v1`
- Parent proposal commit: `514be5b36f95187af71d2029fb08bee8f27e25db`
- Parent proposal tree: `136827d5e73ca055868e25c37f43c1e676c52721`
- Concrete reference source: `SRC-2026-08-27-015`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Reference dimensions: `1311x790`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-27
- Status: approved for a review-only V8 correction; production implementation is not approved

## Bounded user correction

> l'ultimo bottone va sistemato

The final toolbar control in V7 is visibly inconsistent with the concrete reference. V7's alignment and the removal of Refresh remain accepted, but the last control's label, icon, width, internal structure, and primary treatment are rejected.

## Required final-control correction

1. The final toolbar silhouette is labelled exactly `Code`, not `Clone / Code`.
2. It uses the original Magrathea `code` icon, followed by the visible label and a right-aligned chevron. It does not use a clone/copy icon.
3. At `1311x790` and `1440x900`, the visible surface is `96–98px` wide and `30–32px` high, with a one-pixel border and `6px` radius.
4. The surface uses the solid Magrathea primary token `#0c776e` with white icon, label, and chevron. It has no internal split divider.
5. Its right edge remains aligned with the file-frame right edge within one CSS pixel. Shrinking the final control must not introduce an empty trailing spacer or disturb the accepted V7 column, control-row, planned-reason, or sidebar alignment.
6. The immediately preceding Add file control retains an `8px` visual gap from the Code control. The reclaimed horizontal space belongs to the Go to file field rather than becoming a blank gap.
7. Because no graphical clone/code relation is advertised, the Code silhouette remains structurally inert: no link, button, tabindex, click handler, pointer cursor, hover/pressed behavior, or enabled interaction semantics. It remains visibly `Planned` with the concise visible reason `No link` outside the primary label.
8. Solid primary appearance is approved here as familiar control-shape fidelity, not capability-completion evidence. `REQ-WEB-003` remains partial, and the proposal must not claim clone/code behavior.
9. Refresh remains completely absent. All V7 morphology, exact-fact, responsive, original-asset, anti-fabrication, and scope boundaries remain in force.

## Required evidence

Create only `graphical-web-frontend/ux-proposals/repository-workspace-v8/**` with:

- captures at `1311x790`, `1440x900`, and `390x844`;
- control/icon/geometry inventories and a focused Code-button mapping;
- browser measurements for Code width, height, border, radius, color, foreground color, icon, label, chevron, missing divider, right-edge alignment, preceding gap, reclaimed Go to file width, inert semantics, visible status/reason, and mobile overflow;
- negative tests that reject `Clone / Code`, clone/copy icon use, muted or non-primary background, non-white foreground, split divider, wrong width/height/radius/border, trailing spacer, wrong gap, lost alignment, interactivity, missing `Planned`/`No link`, reintroduced Refresh, fabricated capability, and scope escape;
- explicit human approval before production work.

## Explicit exclusions

This approval does not authorize production changes, missing clone/code functionality, V4–V7 edits, Gherkin/ARC42/C4/ADR/backend/preview/deployment changes, deferred security work, vendor marks/assets/data, or requirement promotion.
