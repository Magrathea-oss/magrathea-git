# Baseline receipt — BL-REQWEB-FORGE-UX-STRUCTURE-v1

Stable ID: `BL-REQWEB-FORGE-UX-STRUCTURE-v1`
Date: 2026-08-22
Owner: bdd-java-planner
Parent requirement: `REQ-WEB-003`
Preceding evidence: template-retention correction accepted at revision `ac0088f`; that evidence is insufficient for this new structural UX acceptance.

## User finding (verbatim, bounded)

> "non è cambiato nulla rispetto a prima ed è lontano da github, ci sono giusto i tasti che combaciano con le funzionalità ma la ux di github è n'altra cosa"

## Finding classification

The current deployed page remains a namespace-catalog dashboard rather than a repository-first forge experience. Matching capability labels, colors, working links, and route names does not establish familiar UX. The oversized marketing hero, separate Repository context and Advertised navigation cards, below-the-fold collaboration tabs, and secondary placement of the actual code surface make the information hierarchy materially different from a modern GitHub/GitLab repository experience.

`REQ-WEB-003` is therefore reopened and must be declared `@partial` until this baseline is satisfied, live browser evidence passes, a human visual review accepts the layout, and an independent requirements-quality reviewer returns PASS.

## Approved product boundary

- Keep the original Magrathea visual template and identity: components, colors, typography, spacing language, assets, product name, and copy remain original.
- Adopt familiar forge information hierarchy, density, navigation, and interaction conventions without copying vendor branding, proprietary assets, trade dress, or implementation details.
- Existing backend/HAL affordances remain authoritative. A control that is not backed by current behavior must be omitted or truthfully non-interactive.

## Acceptance criteria

- `AC-UX-1 — Repository-first hierarchy`: The repository page uses a compact repository header that identifies the canonical owner/path and current repository context. It must not begin with a large marketing hero or require a separate Repository context card to understand the repository.
- `AC-UX-2 — Primary collaboration navigation`: Code, Commits, and Pull requests navigation appears directly under the compact repository header and remains visible above the primary content at a 1440×900 viewport. Tabs preserve repository context and selected-state semantics.
- `AC-UX-3 — Code as the default working surface`: The default repository page places real code-browsing content above the fold: current ref/branch identity, latest commit summary, bounded file table/tree, and available repository actions. A README/project-description panel follows the file list when a readable candidate exists. Data comes from real tree/commit/file responses, not fixtures or hardcoded rows.
- `AC-UX-4 — Integrated actions, not an affordance inventory`: Working repository actions are integrated into the relevant header/toolbar/navigation context. The page must not expose a separate generic Advertised navigation card as its primary interaction model. Missing capabilities are omitted or rendered as clearly planned/non-interactive secondary navigation.
- `AC-UX-5 — Group-to-repository journey`: Group pages prioritize compact hierarchy breadcrumbs, immediate subgroup/repository lists, repository search/filter only when functional, and repository entry navigation. Creation is a secondary contextual action rather than the dominant page body.
- `AC-UX-6 — Context-preserving work`: Code, commit history, pull-request list, and pull-request detail preserve the compact repository header, primary navigation, canonical path, selected state, and a direct route back to code.
- `AC-UX-7 — Responsive and accessible interaction`: The structure supports keyboard activation, visible focus, semantic headings/navigation/tables or lists, truthful disabled states, and responsive layouts without hiding the primary workflow behind decorative content.
- `AC-UX-8 — Original Magrathea presentation`: The original Magrathea template tokens and branding remain unchanged. No GitHub/GitLab/Octocat/Tanuki mark or copied asset is used.
- `AC-UX-9 — Anti-fake visual evidence`: Browser E2E must assert structural geometry and interaction, not only labels: compact header height, collaboration navigation above the fold, code/file content visible at 1440×900, absence of the old hero/Advertised navigation composition, and working real-backend transitions. Human visual acceptance is mandatory before restoring `@implemented-and-validated`.

## Quality constraints

- Story BDD/browser E2E; no direct hand-written JUnit behavior test.
- Real deployed backend and HAL navigation; no Fetch stubs or hardcoded repository data.
- Existing REQ-WEB-001/002 and REQ-WEB-020 behavior must not regress.
- Preserve link-integrity checks, original branding checks, and `manticore/magrathea/git` visibility.
- Generated artifact text is English.
- No dataset work.

## Exclusions

- New backend capability merely to imitate a visual reference.
- Fake search, branch switching, star/fork/watch, issue, CI, or package controls.
- Vendor branding, copied assets, or pixel-for-pixel trade-dress reproduction.
- Completion based only on screenshots, labels, routes, DTOs, or status-code checks.

## Delivery sequence

1. Refresh REQ-WEB-003 Gherkin and mark it partial.
2. Establish a live browser RED against the current dashboard composition.
3. Implement the smallest coherent repository-first UX change through frontend agents.
4. Run unit/build/live browser verification and human visual review.
5. Refresh ARC42 and request an independent requirements-quality review.
