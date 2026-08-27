# Code-button mapping — Repository Workspace V8

## Authority and comparison boundary

- Baseline: `BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1`
- Baseline SHA-256: `977dc02bfd8c723f253069493123d730f592f07373621f0c30595955e87fbffe`
- Alignment parent: V7 commit `514be5b36f95187af71d2029fb08bee8f27e25db`, tree `136827d5e73ca055868e25c37f43c1e676c52721`
- V7 proposal subtree: `5a55c151684e76a7e4ec66357a30d628868bb672`
- Fixed base: `b84a22febf50d57ee452c8f3ddc0b5d972577ab5`, tree `c7726410dee1ea02027ffec0abca39104fb9541d`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`

The reference supplies only the familiar functional form: code icon, Code label, right chevron, compact solid primary surface, and toolbar adjacency. It does not supply branding, vendor marks, source data, icon assets, colors, typography, or raster material. The reference raster is not shipped.

## Bounded V7-to-V8 correction

| Concern | V7 parent form | V8 review form | Objective V8 evidence |
|---|---|---|---|
| Visible label | `Clone / Code` | Exactly `Code` | DOM, control inventory, and browser primary-label measurement. |
| Leading icon | Original Magrathea clone/copy signifier | Original Magrathea `code` symbol | DOM icon order is `code`, `chevron`; V7 code-symbol geometry is unchanged. |
| Chevron | Wrapped by an internal split boundary | Direct final child with auto left margin | `9px` right inset, including border and padding. |
| Divider | One internal split divider | None | Split-boundary count `0`. |
| Surface | Muted primary | Solid `#0c776e` | Browser value `rgb(12, 119, 110)`. |
| Foreground | Muted dark foreground | White icon, label, and chevron | All measured values `rgb(255, 255, 255)`. |
| Width | `136px` | `97px` | Contract range `96–98px`; both desktop captures measure `97px`. |
| Height / edge / radius | `31px` / `1px` / `6px` | Preserved | Exact browser measurements at all three viewports. |
| Visible reason | `No clone` | `No link` | External single-line `Planned` / `No link`, no overlap or clipping. |
| Semantics | Planned and inert | Planned and inert | `div`, `aria-disabled=true`, `data-interaction=none`, no active semantics or behavior. |

Solid primary appearance is familiar shape fidelity. It is not completion evidence and does not change the `REQ-WEB-003` status from **partial**.

## Width reclamation and final-edge proof

The V7 file-action group was:

```text
Go to file 160px | 8px | Add file 112px | 8px | final control 136px
```

The V8 group is:

```text
Go to file 199px | 8px | Add file 112px | 8px | Code 97px
```

The group remains `424px` wide. The final-control reduction is `39px`, and the Go to file increase is the same `39px`. The Add file-to-Code gap is exactly `8px`. The action-group right edge, Code right edge, toolbar right edge, and file-frame right edge coincide on desktop, so trailing spacer width and right-edge drift are both `0px`.

## Code content and inert semantics

The primary surface has exactly three direct children in this order:

1. original Magrathea `code` icon;
2. visible label `Code`;
3. original Magrathea `chevron`, right aligned.

The surface is contained by `planned-code`, a noninteractive `div`. Static and runtime evidence reject links, buttons, tabindex, active roles, `aria-pressed`, inline handlers, interactive descendants, pointer cursors, and Code-specific hover, active, focus, or pressed selectors. The visible `Planned` status and `No link` reason are siblings of the primary surface rather than content inside its label.

## Preserved alignment and morphology

At both `1311x790` and `1440x900`:

```text
primary 808px | gap 28px | sidebar 244px
```

- toolbar/file left-edge drift: `0px`;
- toolbar/file right-edge drift: `0px`;
- Code/file right-edge drift: `0px`;
- sidebar/toolbar top drift: `0px`;
- toolbar/sidebar intrusion: `0px`;
- silhouette top and bottom spreads: `0px`;
- planned-reason baseline spread: `0px`;
- planned reasons outside primary: `0`;
- visible toolbar controls: `31px`;
- commit row: `47px`;
- file rows: `37px`;
- main/sidebar gap: `28px`.

Refresh has no DOM node, sprite symbol, control record, icon record, geometry category, CSS slot, interaction, or trailing space.

## Truth and original-expression safeguards

Rendered repository facts remain exactly:

- `manticore/magrathea/git`;
- canonical `refs/heads/main` and local `main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- `pom.xml`, `project.md`, and `src`;
- two commits;
- pull request `#42`, `Document forge navigation`, `OPEN`.

`icons.svg` retains every used V7 Magrathea symbol byte-for-byte at the XML-symbol level and omits the unused clone symbol. No third-party asset, vendor mark, source raster, external dependency, gradient, shadow, filter, or copied reference content is used.

## Mobile adaptation

At `390x844`, the primary content precedes the sidebar. The branch selector remains first, and the remaining planned controls retain desktop order inside the single labelled `planned-toolbar-scroll` region. The label is `Planned controls · swipe horizontally`. There is no page overflow or second overflow region. Available navigation targets are at least `44x44px`.

## Scope safeguards

Only `graphical-web-frontend/ux-proposals/repository-workspace-v8/**` is authorized. V4–V7, production, requirements, architecture documentation, backend, preview, and deployment remain unchanged. Git validation binds fixed ancestry without requiring `HEAD` equality and rejects committed, staged, unstaged, or untracked scope escape.
