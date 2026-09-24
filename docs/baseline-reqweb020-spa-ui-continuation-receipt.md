# Baseline Receipt — BL-REQWEB020-SPA-UI-v1 (hash-bound)

Status: `confirmed` — initial requirements baseline for the REQ-WEB-020 SPA management UI continuation slice.

## Stable ID
`BL-REQWEB020-SPA-UI-v1`

## Initial user intent (bounded verbatim)
> riprendi l'integrazione grafica con gruppi e sotto gruppi e verifica se nel wiki ci sono i requisiti integrativi di gruppi e sottogruppi presi da gitlab

## Verified wiki context
- The wiki contains GitLab group/subgroup DOMAIN RESEARCH and a capability inventory, but NO dedicated "requisiti integrativi" pages translating GitLab into executable requirements.
  - `analyses/magrathea-git-graphical-namespace-catalog-model.md` (SRC-2026-08-06) — domain model.
  - `analyses/gitlab-group-capability-inventory-for-magrathea-git.md` (SRC-2026-08-11) — 62 capability families, 42 MISSING; reference decision catalog.
  - Concept pages: gitlab-group-namespace-hierarchy, gitlab-inherited-group-access, gitlab-group-visibility, nested-repository-namespaces.
- Executable requirements for groups/subgroups live in the project Gherkin, not the wiki:
  - `vanilla-graphical-web.feature` REQ-WEB-010..029 + `nested-groups-and-inherited-permissions.feature` REQ-NS-001..003.

## Continuation scope (THIS slice)
Complete the graphical integration with groups and subgroups by delivering the REQ-WEB-020 SPA management capability:
- REQ-WEB-020 (`@not-implemented`, re-authored as a real SPA management capability): same-origin vanilla SPA renders create forms for a root group, a subgroup, and a repository; submits each to the live REST API via the advertised `create-root-group` / `create-subgroup` / `create-repository` HATEOAS affordances; after each create reloads the live listing showing the new item; truthful loading/empty/offline/truncated presentation; forge capabilities not backed by behavior visibly disabled/`Planned`; accessibility + responsive; memory-only bearer substitution with no login UI.

## Baseline evidence (executed before the next production slice)
```text
./mvnw -q test-compile            PASS (EXIT=0; includes Vite build + package:static)
cd graphical-web-frontend && npm test  PASS — 8 files, 38 tests
cd graphical-web-frontend && npm run build PASS — Vite production build
```
Frontend core create-* affordances (hal-client.js createRootGroup/createSubgroup/createRepository; router.js create actions + advertised create-* hrefs on state) are GREEN and committed as baseline at the pinned revision.

## Ownership and status
- Backend REST REQ-WEB-010..019, 021..029: `@implemented-and-validated` (input evidence, not the frontend capability).
- REQ-WEB-018 `@partial` (no dedicated acceptance suite) — explicit user-approved deferral, not claimed validated.
- REQ-WEB-020: `@not-implemented` until the SPA create forms, live HATEOAS submission, post-create live reload, and e2e/browser validation pass with a final independent review.

## Quality constraints
- Vanilla JS/CSS; no frontend framework.
- English-only UI text/comments/artifacts.
- Original Magrathea branding; no GitHub/GitLab logo, name, asset, or copied trade dress.
- Preserve one-level namespace navigation and HAL link following; never construct a route where a link is advertised.
- Memory-only test bearer substitution; no browser persistence; same-origin API; no login UI.
- Avoid fake completion and production hardcoded/sample-data fallback.

## Exclusions
- Membership/role/share persistence beyond the namespace-catalog — blocked by `DOMAIN_MODEL_INCONSISTENCY` (grant ownership Identity&Access vs Namespace Catalog) pending reconciliation.
- GitLab capability families from the inventory are NOT admitted without a human selection decision.
- Rename/move/delete/redirect of groups excluded by ADR-0017 v0.1.
- Governance-unification ADR-0016 work: QUARANTINED, out of scope.

## Explicit user-approved changes
1. REQ-WEB-004..009 disposition confirmed earlier: 004 dropped, 005/006 merged into 010..016, 007 deferred, 008 deferred, 009 dropped.
2. REQ-WEB-020 re-authored (gherkin-writer) as a real SPA management capability per user intent.
3. Docker build on .161: Node.js 22.14.0 pinned in build stage; hosted deploy `magrathea-git:0.1.0` on machine 161.

## Hash-bound evidence reference
- Feature contract: `src/test/resources/features/vanilla-graphical-web.feature` (REQ-WEB-010..029).
- Reviewed revision: worktree `/home/paperboy/workspace/projects/magrathea/git`, branch `javaspec-reqweb005`.
- This receipt's own content hash: recorded on creation (see git commit + SHA-256).
