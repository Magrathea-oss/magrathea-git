# Approved-change receipt — repository workspace V5 concrete Code-view reference

- Receipt ID: `BL-REQWEB-V5-GITHUB-CODE-REFERENCE-v1`
- Superseded proposal authority: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Concrete reference source: `SRC-2026-08-27-015`
- Reference file at capture: `/home/paperboy/workspace/WOTCModBuilds/github.jpg`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Reference dimensions: `1311x790`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-27
- Status: approved for a review-only V5 proposal; production implementation is not approved

## Bounded user correction

> su wotcmodbuild ho messo lo screenshot di github cosi vedi che è totalmente diversa dalla proposta v4 e anche le precedenti

English interpretation: the supplied GitHub screenshot is the concrete comparison authority and demonstrates that V4 and the earlier proposals have the wrong visual structure.

This is a human rejection of V4. V4's independent PASS established conformance to its own receipt, not aesthetic acceptance or fidelity to the user's intended reference. V4 remains historical review evidence and must not be implemented in production.

## Reference-derived visual hierarchy

The next review-only proposal must derive these structural properties from the supplied screenshot:

1. **Content-first density.** The repository file list is the dominant viewport object. Identity, controls, and summaries support it instead of becoming large cards or dashboard widgets.
2. **Compact repository identity.** Use one restrained repository identity line with visibility/context metadata where real data exists. Do not use a large identity hero.
3. **Stable repository toolbar.** Place current ref, branches/tags destinations, go-to-file, add-file, and clone/code access in a compact band directly above repository content, with left/right grouping that reflects their eventual ownership.
4. **Integrated commit context.** Place the captured commit summary inside the file-list frame immediately above file rows.
5. **Dense file rows.** Use a recognisable table/list with compact flat icons and clear columns. Do not fabricate per-file commit messages, authors, or timestamps that the current API does not provide.
6. **Narrow factual sidebar.** Keep About and other repository summaries in a narrow secondary column. Releases, artifacts/packages, contributors, and languages may occupy their eventual compact sidebar positions only as honest, reasoned, inert `Planned` states when current relations/data are absent.
7. **Small subordinate icons.** Icons are flat, neutral, and secondary to labels. No glossy plates, large icon cards, decorative frames, or unexplained icon-only controls.
8. **Reserved capacity without domination.** Missing actions get compact reserved positions where the real control would belong. They must not occupy a large roadmap row, detached runway, or visually compete with the file table.
9. **Original Magrathea expression.** Retain Magrathea branding, palette, typography choices, wording, and original icons. Derive information architecture, density, proportion, and relative placement without copying GitHub marks, Octicons, exact assets, exact pixel geometry, or trade dress.

## Truthful control mapping

The reference shows controls that Magrathea does not yet fully implement. The proposal must distinguish them:

- current ref `refs/heads/main`: factual state; a readable local label `main` may supplement but never replace the canonical ref;
- branch and tag discovery: backend read behavior exists under `REQ-WEB-030`, but selector/management UI remains absent; reserve compact UI capacity without totals;
- go-to-file: absent unless a current advertised relation and implemented browser behavior prove it; otherwise compact `Planned` placement;
- add-file: absent and `Planned`;
- clone/code access: absent from the graphical relation set and `Planned`;
- refresh, repository collection, Code, Commits, Pull requests, file browsing, and PR `#42`: existing available surfaces, shown truthfully;
- star/watch/fork, issues, CI/CD, releases, packages/artifacts, contributors, languages, and settings: no fabricated values or active controls; include only compact, reasoned `Planned` placement where needed to preserve the intended layout.

A `Planned` control is layout capacity, not a button: no link, button, tabindex, click handler, count, fake value, or enabled styling.

## Exact captured facts

Where values are shown, use only:

- route `manticore/magrathea/git`;
- repository ID `19603148-a46d-45fc-90dd-6ca40ac254cf` only where technical identity is necessary;
- canonical ref `refs/heads/main` and local label `main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- root entries `pom.xml`, `project.md`, and `src`;
- two bounded commits;
- pull request `#42`, title `Document forge navigation`, status `OPEN`.

Do not copy the reference repository name, fork state, commit count, branch/tag totals, user, timestamps, descriptions, languages, stars, watchers, forks, releases, packages, or contributor values.

## Review-only V5 deliverables

Create only `graphical-web-frontend/ux-proposals/repository-workspace-v5/**` with:

1. a desktop `1440x900` Code view showing the compact repository header, stable toolbar, integrated commit row, dominant file list, and narrow sidebar;
2. a narrow `390x844` Code view with original responsive adaptation, visible labels, and active targets at least `44x44`;
3. a desktop and narrow repository-collection view only if needed to show how repository identity is entered without restoring large card/dashboard layouts;
4. a source-to-proposal mapping that identifies which reference structures were derived, adapted, omitted, or represented as inert `Planned` capacity;
5. exact icon and control inventories;
6. automated checks for content-first proportions, compact toolbar placement, integrated commit context, dominant file table, narrow sidebar, flat icons, truthful data, inert planned controls, responsive bounds, and original-brand/trade-dress separation;
7. new captures and hashes;
8. explicit human approval before any production implementation.

## Explicit exclusions

This approval does not:

- approve V5 for production;
- modify V4 or erase its historical evidence;
- implement missing capabilities;
- resume deferred security work;
- change Gherkin, ARC42, C4, ADRs, backend behavior, persistence, authorization, preview proxy, or deployment;
- authorize copying GitHub trademarks, logos, Octicons, proprietary assets, exact text, exact visual geometry, or trade dress;
- promote `REQ-WEB-003` or `REQ-WEB-020`.
