# Alignment mapping — Repository Workspace V7

## Authority and comparison boundary

- Baseline: `BL-REQWEB-V7-COLUMN-ALIGNMENT-NO-REFRESH-v1`
- Baseline SHA-256: `00da5ec3edf3cfcc9fe796e8cba4c036693aed5fd95aacf71657f4624c34acda`
- Morphology parent: V6 commit `81e5b8a19c2a79bac0a973a27e4748b3c4a7a8d6`, tree `f79957ce5dbb85bffa22d2cc56003ec6ef5da126`
- V6 proposal subtree: `4d76c7df5e2766fe3749ced916fa5abe2450cfa4`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`

The reference supplies only familiar column ownership, row alignment, density, grouping, and adjacency. It does not supply branding, marks, icons, assets, repository content, wording, colors, or raster material. The reference raster is not shipped.

## Structural correction

| Concern | V6 historical form | V7 review form | Objective V7 evidence |
|---|---|---|---|
| Desktop grid establishment | Toolbar preceded the primary/sidebar grid and occupied the full workspace width. | `.workspace-grid` owns `.repository-primary` and `.repository-sidebar` before the toolbar is rendered. | Static topology validation and exact inventory selectors. |
| Toolbar ownership | Full workspace shell. | Direct child of `.repository-primary`, immediately above `.code-browser`. | Toolbar/file left and right deltas are `0px` at `1311x790` and `1440x900`. |
| Sidebar ownership | Began with the content grid after the toolbar. | Direct secondary-column child beside the complete primary column. | Sidebar/toolbar top delta is `0px` at both desktop viewports. |
| Right edge | Clone / Code was followed by another action in the full-width row. | Clone / Code is the final toolbar silhouette. | Clone / Code/file right-edge delta is `0px`; toolbar/sidebar intrusion is `0px`. |
| Silhouette row | Accepted compact shapes, but the row belonged to the wrong outer structure. | Six planned shapes share one desktop row. | Top spread `0px`; bottom spread `0px`. |
| Planned reasons | Concise and truthful, but inherited the rejected toolbar structure. | Reasons remain below their own silhouettes and share one baseline. | Reason-baseline spread `0px`; reasons outside primary `0`. |
| Removed surface | Rendered active action with a sprite symbol, control record, geometry category, and mobile target. | No rendered element, symbol, inventory record, geometry category, interaction, slot, spacer, or reserved gap. | Exact DOM, sprite, control, icon, geometry, capture, and mutation validation. |

## Desktop geometry

At both desktop viewports, the bounded page width is `1080px` and the established grid is:

```text
primary 808px | gap 28px | sidebar 244px
```

The toolbar occupies the `808px` primary width. Its internal sequence is:

1. branch selector;
2. Branches destination;
3. Tags destination;
4. Go to file field silhouette;
5. Add file dropdown silhouette;
6. Clone / Code dropdown silhouette.

All visible surfaces are `31px` high. One-pixel control borders, `6px` radii, `6–8px` horizontal padding, `13px` sentence-case labels, and `8px` designated adjacent-group gaps retain the V6 grammar. The toolbar is immediately adjacent to the file frame. The file frame retains a `47px` commit row, three `37px` file rows, one-pixel frame edges, and `6px` top radii.

## Widget mapping and truth

| Familiar category | V7 treatment | Availability | Truth boundary |
|---|---|---|---|
| Current branch selector | Compact selector silhouette with original branch and chevron symbols | Planned and inert | Shows captured local label `main`; visible reason `No selection`. |
| Branch destination | Lightweight destination | Planned and inert | No count; visible reason `Absent`. |
| Tag destination | Lightweight destination | Planned and inert | No count; visible reason `Absent`. |
| Go-to-file field | One-pixel input-like silhouette | Planned and inert | Visible reason `No browser`. |
| Add-file menu | Compact split dropdown silhouette | Planned and inert | Visible reason `No write`. |
| Clone or code-access menu | Muted-primary split dropdown silhouette ending the toolbar | Planned and inert | Visible reason `No clone`; no access is fabricated. |
| Commit context | Integrated first row of the file frame | Factual | Only commit `91a23c964cfa832e77e648598177706663ded758`. |
| File entries | Compact navigation rows | Available local navigation | Only `pom.xml`, `project.md`, and `src`; no history column. |
| Activity links | Flat links below root entries | Available local navigation | Only two commits and pull request `#42`, `Document forge navigation`, `OPEN`. |
| About summary | Unboxed secondary-column section | Factual | Only approved route and canonical ref. |
| Reserved summaries | Unboxed sections | Planned and inert | Visible nonnumeric reasons; no totals or data values. |
| Unsupported metrics, divergence, sync, mutation, and access actions | Omitted | Not evidenced | No unsupported fact or capability is rendered. |

## Mobile adaptation

At `390x844`, the primary content precedes the sidebar in source and visual order. The branch selector remains first. The remaining planned controls stay in desktop order inside the single labelled `planned-toolbar-scroll` overflow. The label is `Planned controls · swipe horizontally`. There is no second overflow, no page overflow, and no empty action column. Available navigation targets are at least `44x44px`; desktop file rows adapt to `44px` and the wrapped commit row to `63px`.

Desktop-only same-row and sidebar-top measurements are intentionally not applied after the responsive stack.

## Original-expression and scope safeguards

- `icons.svg` contains only original Magrathea geometric line work inherited from V6; the superseded action symbol is absent.
- Product identity, exact repository facts, palette, typography, responsive composition, and explanatory language remain Magrathea-specific.
- No vendor mark, vendor icon set, source raster, source repository text, source color set, or source data is copied.
- Flat surfaces exclude gradients, gloss, shadows, filters, dashed borders, thick outlines, uppercase transformation, and positive tracking.
- Only `graphical-web-frontend/ux-proposals/repository-workspace-v7/**` is authorized.
- V4, V5, V6, production, requirements, architecture documentation, backend, preview, and deployment remain unchanged.
