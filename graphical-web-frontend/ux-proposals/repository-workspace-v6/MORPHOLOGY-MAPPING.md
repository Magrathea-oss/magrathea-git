# Morphology mapping — Repository Workspace V6

## Authority and comparison boundary

- Baseline: `BL-REQWEB-V6-WIDGET-MORPHOLOGY-v1`
- Baseline SHA-256: `fd2fc1314540223a3013300f8b22116cff9a0baab7f3535b3915c2b7f9709e40`
- Positional parent: V5 commit `427e5cb6511f8c5cc05b6d90cf91e80956ee8ff2`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`

V6 retains V5's accepted content-first ownership and order, but does not retain V5's rejected widget forms. The concrete reference supplies familiar functional categories, density, grouping, and adjacency. It does not supply branding, marks, icons, assets, repository content, wording, colors, or raster material. The reference raster is not shipped.

## Widget-by-widget mapping

| Applicable reference morphology | V6 category and treatment | Availability | Truth or adaptation reason |
|---|---|---|---|
| Current branch selector | `branch-selector`: a `31px` selector silhouette with branch icon, `main`, and a chevron | Planned and inert | `main` is captured truth; selection is unavailable, so `Planned · No selection` sits outside the primary label. |
| Branch destination | `lightweight-destination`: unfilled `31px` destination geometry | Planned and inert | The destination is absent; no branch count is shown. |
| Tag destination | `lightweight-destination`: unfilled `31px` destination geometry | Planned and inert | The destination is absent; no tag count is shown. |
| Go-to-file field | `input-like`: neutral one-pixel frame, search icon, `6px` radius | Planned and inert | Browser relation is unavailable, so `Planned · No browser` is visible outside the field label. |
| Add-file menu | `dropdown-button`: compact neutral control with original add-file icon and one-pixel chevron segment | Planned and inert | Mutation is unavailable, so `Planned · No write` is visible outside the button label. |
| Clone or code-access menu | `primary-dropdown-button`: compact muted-primary silhouette with original clone icon and one-pixel chevron segment | Planned and inert | Clone access is unavailable, so `Planned · No clone` is visible outside the primary label. Muted treatment prevents a false enabled state. |
| Primary repository action | `compact-button`: `31px` active primary silhouette | Available placement | Refresh is the only available toolbar action. The static proposal still performs no operation. |
| Commit context attached to files | `commit-header`: integrated `47px` first row inside the file frame | Factual | Shows only commit `91a23c964cfa832e77e648598177706663ded758`. |
| File-list frame | One-pixel neutral frame with `6px` corners and subtle row separators | Factual / available navigation | The frame owns the commit row and three captured root entries without a detached gap. |
| Repeated file entries | `file-row`: `37px` desktop rows with small original flat file or folder icons | Available navigation | Shows only `pom.xml`, `project.md`, and `src`. No author, message, age, or other history column is fabricated. |
| Bounded activity shortcuts | Flat activity links below root entries | Available navigation | Shows only two commits and pull request `#42`, `Document forge navigation`, `OPEN`. |
| About summary | `unboxed-summary`: ordinary heading, compact facts, and a one-pixel separator | Factual | Repeats only the approved route and canonical ref in a visually separate sidebar. |
| Releases summary | `unboxed-summary` section | Planned and inert | Release relation unavailable; no total or status is invented. |
| Packages or artifacts summary | `unboxed-summary` section | Planned and inert | Package relation unavailable; no total or package data is invented. |
| Contributors summary | `unboxed-summary` section | Planned and inert | Contributor relation unavailable; no people or totals are invented. |
| Languages summary | `unboxed-summary` section | Planned and inert | Language data unavailable; no shares or language values are invented. |
| Divergence, fork, sync, or contribution notice | Omitted | Not evidenced | No approved fact supports this strip or its controls. |
| Stars, watchers, forks, settings, releases, packages, and other numeric metrics | Omitted | Not evidenced | No value or available relation is approved. |

## Geometry comparison

At both desktop captures, every toolbar surface is `31px` high with `12–14px` sentence-case system text. Bordered controls use one-pixel borders, `6px` radii, and `6–8px` horizontal padding. The two designated adjacent groups use `8px` gaps. The file header is `47px`; every desktop file row is `37px`; file-frame borders are one pixel; top radii are `6px`; the main/sidebar gap is `28px`.

The dominant file frame occupies `0.7681` of the combined column width, while the unboxed sidebar occupies `0.2319`. The sidebar has no enclosing border, background, radius, or shadow. Toolbar-to-content and commit-to-row gaps are both `0px`.

## Mobile adaptation

The `390x844` layout preserves `31px` visible toolbar silhouettes while the available Refresh target and all available navigation targets remain at least `44x44px`. The labelled `planned-toolbar-scroll` is the only horizontal overflow. The sidebar follows the primary frame with no page overflow, overlap, clipping, or attached panel.

## Original-expression safeguards

- `icons.svg` contains original Magrathea geometric line work; V6 adds original tag and chevron symbols.
- The product name, repository facts, palette, typography, responsive layout, and explanatory language are Magrathea-specific.
- No reference mark, source icon set, asset, raster, repository text, color set, or data is copied.
- Flat surfaces exclude gradients, gloss, shadows, filters, dashed borders, thick outlines, uppercase transformation, and positive tracking.
