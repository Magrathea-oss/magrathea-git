# Approved-change receipt — repository workspace V7 column alignment and Refresh removal

- Receipt ID: `BL-REQWEB-V7-COLUMN-ALIGNMENT-NO-REFRESH-v1`
- Parent authority: `BL-REQWEB-V6-WIDGET-MORPHOLOGY-v1`
- Parent proposal commit: `81e5b8a19c2a79bac0a973a27e4748b3c4a7a8d6`
- Parent proposal tree: `f79957ce5dbb85bffa22d2cc56003ec6ef5da126`
- Concrete reference source: `SRC-2026-08-27-015`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Reference dimensions: `1311x790`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-27
- Status: approved for a review-only V7 correction; production implementation is not approved

## Bounded user correction

> vanno allineati, il pulsante refresh inoltre non c'èù

English interpretation: the widgets must be aligned to the reference's column and row structure, and the Refresh button must not exist in this surface.

V6 remains historical review evidence. Its measured widget morphology is accepted as the parent grammar, but its full-width toolbar and rendered Refresh action are rejected. This correction does not approve production or promote `REQ-WEB-003`.

## Required correction

1. Preserve V6's accepted common widget morphology: `31px` visible controls, one-pixel borders, `6px` radii, compact gaps, sentence-case labels, `47px` commit row, `37px` desktop file rows, original icons, and truthful inert `Planned` states.
2. Establish the desktop two-column grid before rendering the repository toolbar. The toolbar and file frame belong to the same primary column; the About/sidebar content belongs to the secondary column.
3. The toolbar's left edge and right edge must align with the file frame within one CSS pixel at both `1311x790` and `1440x900`.
4. The right edge of the Clone / Code silhouette must align with the file-frame right edge within one CSS pixel. No toolbar widget may extend above the sidebar column.
5. The sidebar must start beside the toolbar. Its top edge must align with the toolbar row's top edge within one CSS pixel on desktop. It must not begin only after the file frame starts.
6. All toolbar control silhouettes share one visual row. Their top and bottom edges must align within one CSS pixel; the left cluster and right cluster must not appear staggered.
7. Visible planned reasons may remain beneath their corresponding silhouettes, but each reason row must share a consistent baseline and must stay within the primary column. They must not push one control silhouette out of alignment.
8. Remove Refresh completely from the rendered proposal, control inventory, geometry inventory, interaction inventory, and icon usage. There must be no Refresh button, reserved Refresh slot, refresh icon, or empty spacer left in its place.
9. On narrow screens, retain the single labelled planned-control overflow, preserve the same widget order, and keep active navigation targets at least `44x44`. The sidebar still follows the primary content.
10. Preserve exact approved Magrathea facts and all anti-fabrication/original-asset boundaries from V6.

## Required evidence

Create only `graphical-web-frontend/ux-proposals/repository-workspace-v7/**` with:

- source, original icons, control/icon/geometry inventories, and alignment mapping;
- captures at `1311x790`, `1440x900`, and `390x844`;
- browser evidence for shared toolbar/file edges, Clone / Code/file right-edge alignment, sidebar/toolbar top alignment, common control top/bottom alignment, reason baselines, mobile targets, overflow, overlap, and clipping;
- validators and negative tests that reject a full-width toolbar, any toolbar spill into the sidebar column, a late-starting sidebar, staggered controls, misaligned reasons, any rendered/inventoried Refresh control or icon, an empty Refresh spacer, changed V6 widget morphology, false planned interaction, fabricated facts, and Git scope escape;
- explicit human review before production work.

## Explicit exclusions

This approval does not:

- approve V6 or V7 for production;
- authorize changing V4, V5, V6, production source, Gherkin, ARC42, C4, ADRs, backend behavior, preview transport, or deployment;
- implement missing toolbar capabilities;
- resume deferred security work;
- authorize vendor marks, Octicons, copied assets, reference repository data, or copied raster material;
- promote `REQ-WEB-003` or another requirement.
