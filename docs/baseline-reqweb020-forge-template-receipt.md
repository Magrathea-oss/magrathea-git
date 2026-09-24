# Initial requirements baseline receipt — graphical forge template

- **Baseline ID:** `BL-REQWEB020-FORGE-TEMPLATE-v1`
- **Requirement:** `REQ-WEB-020`
- **Branch:** `javaspec-reqweb005`
- **Starting revision:** `19c4961`
- **Workflow:** `bdd-java`
- **Behavior classification:** Story BDD / user-facing frontend behavior
- **Status at baseline:** `@not-implemented` in `src/test/resources/features/vanilla-graphical-web.feature`; an illustrative live-data preview exists but is not requirement-complete.

## Bounded verbatim user intent

> serve che realizzi un template grafico sulla baase delle funzionalità di gitlab e github e che sia graficamente accattivamente come o meglio di jvmspec.github.io

> per le icone puoi usare il progetto semantic-icons in questo workspace se serve

## Approved scope

Create an original Magrathea Git graphical forge template that uses familiar GitHub/GitLab information architecture without copying their branding or trade dress. The result must reach the visual quality bar demonstrated by `https://jvmspec.github.io/` while remaining an application interface rather than a marketing-site clone.

The slice may update the vanilla JavaScript SPA shell, group and repository presentation, local design tokens, responsive layout, accessibility presentation, and frontend tests. It may use generic original assets from `/home/paperboy/workspace/projects/tools/semantic-icons` with retained provenance; brand-identifying icons must not be copied.

## Acceptance criteria

- **AC-UI-01 — Original forge shell:** Present an original Magrathea-branded application shell with global navigation, search, contextual navigation, and a clear content hierarchy informed by mature Git forges.
- **AC-UI-02 — Visual quality:** Provide deliberate typography, spacing, color, depth, interaction states, empty/loading/offline states, and responsive composition at desktop and mobile widths. The result must be materially more polished than the baseline screenshot and use `jvmspec.github.io` as a quality reference, not as a copied layout.
- **AC-UI-03 — Live truth:** Render available groups, immediate child groups, and repository summaries from the existing HAL-backed frontend state. Do not replace live behavior with hardcoded production data.
- **AC-UI-04 — Honest capability status:** Git forge capabilities that are not backed by implemented behavior (for example issues, merge requests, CI/CD, activity, stars, or settings) may appear only as visibly disabled or `Planned` template affordances and must not be presented as working.
- **AC-UI-05 — Icon provenance:** Use local, generic semantic icons only when useful. Preserve source/provenance information and avoid unreviewed vendor or product marks.
- **AC-UI-06 — Accessible interaction:** Keep semantic landmarks, visible keyboard focus, readable contrast, button/link semantics, and responsive behavior without a frontend framework.
- **AC-UI-07 — Existing security boundaries:** Keep the login UI excluded from this preview, keep bearer handling in memory only, preserve same-origin API access, and do not add browser persistence.
- **AC-UI-08 — Validation:** Frontend tests, production build, and bounded browser validation must pass. Desktop and mobile screenshots must show useful content rather than a blank shell.

## Quality constraints

- Vanilla JavaScript and CSS; no frontend framework.
- English-only generated UI text, code comments, and project artifacts.
- Original Magrathea branding; no GitHub/GitLab logo, name, proprietary asset, or copied trade dress.
- Preserve one-level namespace navigation and HAL link following.
- Avoid fake completion and production hardcoded state.
- Maintain the current worktree boundary: `/home/paperboy/workspace/projects/magrathea/git-clean` only.

## Explicit exclusions

- Implementing issue tracking, merge requests, pull requests, CI/CD, stars, notifications, administration, or repository-detail authorization.
- Adding a login form to the preview.
- Changing backend authorization, persistence, domain behavior, or REST contracts.
- Claiming `REQ-WEB-020` is complete solely because the template renders.

## Approved change history

1. The user requested a visually compelling forge template based on GitHub/GitLab functionality and benchmarked against JavaSpec's presentation quality.
2. The user explicitly permitted optional reuse of the workspace `semantic-icons` project.

## Baseline evidence

Executed before production changes:

```text
cd graphical-web-frontend && npm test
PASS — 7 test files, 20 tests

cd graphical-web-frontend && npm run build
PASS — Vite production build

./mvnw -q -DskipTests test-compile
PASS
```
