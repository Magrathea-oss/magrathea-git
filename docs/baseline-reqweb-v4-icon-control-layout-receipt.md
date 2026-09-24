# Approved-change receipt — repository workspace V4 icon and control layout

- Receipt ID: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Parent visual baseline: `BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1`
- Supporting visual evidence: `BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-27
- Status: approved for a review-only V4 proposal; production implementation is not yet approved

## Bounded user feedback and authorization

> vedo dei miglioramenti però le icone glossy stonano e non si comprendono, inoltre i controlli non sono ancora disposti correttamente, alcune funzionalità mancano ancora ma lo spazio dei tasti non c'è neanche
>
> ok procediù

English interpretation: the current visual result has improved, but glossy icons clash with the interface and are not understandable; controls remain incorrectly arranged; missing capabilities do not even have appropriately reserved control space. The user authorizes the next design iteration.

This feedback is a failed human visual-acceptance result for the current `REQ-WEB-003` presentation. It does not invalidate the technically validated no-login preview boundary, and it does not change the declared `@partial` requirement status.

## Approved review-only proposal scope

Create a V4 repository-workspace proposal under `graphical-web-frontend/ux-proposals/repository-workspace-v4/**`. The proposal must not modify production frontend source, backend behavior, Gherkin, deployment, or the current `.161` preview.

### Icon language

- Remove glossy, beveled, dimensional, framed, and gradient-heavy icons from the proposed workspace.
- Use an original flat outline or restrained solid icon language that fits the existing Magrathea palette.
- Keep a consistent stroke weight and registered `16`, `20`, and `24` pixel sizes.
- Pair every nontrivial action icon with a visible text label. An accessible name alone does not repair an unclear visible control.
- Do not use color or icon shape as the sole status signal.
- Do not copy vendor marks, proprietary assets, or trade dress.
- Semantic Icons ownership authorization remains recorded, but the rejected glossy visual treatment must not be retained merely because reuse is licensed.

### Control hierarchy and reserved capacity

- Establish a stable repository action band near the repository identity and workspace navigation rather than scattering repeated controls inside content panels.
- Separate navigation controls, current-state selectors, primary actions, secondary actions, and status summaries visually and semantically.
- Keep currently implemented Code, Commits, Pull requests, repository collection, refresh, history, file, and pull-request destinations truthful and recognizable.
- Reserve deliberate control slots for admitted future capability families such as clone/access, branch and tag selection or management, contributors/membership, issues, CI/CD, releases, artifacts, and governance/settings.
- Every missing capability remains visibly labelled `Planned`, number-free, inert, and reasoned. A reserved slot is layout capacity, not implementation evidence and not an enabled button.
- Do not hide missing functions in an unrelated sidebar runway when their eventual control belongs in repository navigation or the action band.
- Keep About and factual repository summaries distinct from controls.
- On group and repository-collection surfaces, place real creation affordances in a compact contextual action area instead of a large disconnected creation panel.

### Responsive behavior

- At `1440x900`, preserve a clear primary work area, contextual action zone, and secondary factual sidebar without unused or competing control bands.
- At `390x844`, preserve readable labels, visible focus, at least `44x44` touch targets for active controls, and a deliberate overflow/wrapping strategy for reserved action slots.
- Do not truncate action meaning to unexplained icons on narrow screens.
- Planned slots may move into a clearly labelled compact roadmap/overflow region on narrow screens, but must remain discoverable and noninteractive.

### Truthful proposal data

Use the captured real visual-preview facts where values are shown:

- repository route `manticore/magrathea/git`;
- repository ID `19603148-a46d-45fc-90dd-6ca40ac254cf` only where technical identity is needed;
- ref `refs/heads/main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- root entries `pom.xml`, `project.md`, and `src`;
- two bounded commits;
- open pull request `#42`, `Document forge navigation`, status `OPEN`.

Do not invent rows, totals, users, capabilities, checks, releases, artifacts, branches, tags, or permissions. Planned capabilities carry no fabricated values.

## Proposal acceptance gates

The review-only proposal must provide:

1. desktop `1440x900` and narrow `390x844` captures of the repository Code surface;
2. at least one group or repository-collection capture showing the corrected contextual action placement;
3. a documented flat-icon grammar and exact icon inventory;
4. an explicit control inventory classifying each item as navigation, state, active action, secondary action, factual summary, or planned inert slot;
5. automated rejection of gradients, glossy filters, unclear icon-only actions, active planned controls, fabricated planned numbers, overflow, overlap, and sub-44-pixel mobile active targets;
6. original Magrathea branding and palette tokens `#eef3ef`, `#0c776e`, and `#08282d`;
7. no production, Gherkin, backend, documentation-status, or deployment change;
8. explicit human review before any production implementation delegation.

## Exclusions

This approval does not:

- approve V4 for production;
- implement any currently missing capability;
- promote `REQ-WEB-003` or `REQ-WEB-020`;
- resume deferred security work;
- change the no-login preview proxy or backend authentication;
- resolve Semantic Icons public-package SPDX metadata;
- alter ADR-0017, legacy authority, route-keyed grants, or any persistence boundary.
