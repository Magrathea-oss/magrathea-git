# Baseline receipt — BL-REQWEB-GHFAM-VISUAL-v1

Stable ID: `BL-REQWEB-GHFAM-VISUAL-v1`
Date: 2026-08-20
Owner: bdd-java-planner
Parent baseline: `BL-REQWEB-GHFAM-IA-v1` (REQ-WEB-001/002/003, promoted `@implemented-and-validated` at revision `f585ae3`).

## Initial user intent (verbatim, bounded)

> "i repository si vedono ma non ci assomiglia per niente a github e gitlab, inoltre molti link sono rotti."

## Requirement refinement

REQ-WEB-003 (familiar collaboration IA + original Magrathea identity) is reopened for VISUAL resemblance. The promoted IA chrome (breadcrumbs, repository tab nav, header) does not visually evoke GitHub/GitLab because the visual system is a custom green/teal "Magrathea Git" theme (style.css `--canvas:#eef3ef`, `--accent:#0c776e`, etc.). The user expects the deployed SPA to LOOK familiar like GitHub/GitLab while retaining original Magrathea branding (no vendor marks/logos; evoke, do not copy).

## Acceptance criteria (new)

- AC-VIS-1: The repository page visually evokes a GitHub/GitLab-familiar forge: light surface, familiar repo header/tab bar layout, file-browser breadcrumb, commit-list and pull-request styling, blue/neutral link palette — without copying any GitHub/GitLab logo, octocat/tanuki, or trademark mark (REQ-WEB-003 no-vendor-marks preserved).
- AC-LINK-1: No rendered element that looks like a link is inert/broken. Planned nav items (Explore, Search, Issues, Merge requests, CI/CD, Activity, Stars, Notifications, Administration, Settings) must either become functional affordances or be clearly non-interactive (no misleading link styling). Every clickable `a[href]` in the served surface must resolve to a working route or a truthful inert/empty state.
- AC-LINK-2: Live browser E2E must verify link integrity: clicking each primary nav/tab/entity/file/PR affordance reaches a rendered state (not a dead click).

## Quality constraints / exclusions

- No visible GitHub/GitLab/Octocat/Tanuki marks outside an explicit migration/integration function. Original Magrathea identity only.
- REQ-WEB-001/002 remain `@implemented-and-validated`; only REQ-WEB-003 visual/link refinement is in scope for this baseline.
- Do not re-open REQ-WEB-020 (accepted).
- Deployment on machine .161 (proxy 8083 `/app/index.html`, backend 8082) is the validation target.
- No dataset work (frontend trajectories are never javaspec training material).

## Approved scope

- `graphical-web-frontend` visual system (`style.css`) + header/shell + repository-page presentation (`views/repositories.js`, `views/groups.js`, `views/shell-components.js`, `index.html`) to evoke GitHub/GitLab-familiar forge.
- Link-integrity fix for planned/inert nav items and any broken rendered affordances.
- Rebuild + redeploy on .161, live browser E2E revalidation, independent reviewer PASS.

## Exclusions

- Manticore category visibility request (add magrathea-git to visible "manticore/magrathea/git" category): OUT OF SCOPE — no `manticore` reference exists in this repository; it is a separate tool/config not owned by the `bdd-java`/magrathea-git workflow. Flagged for user clarification.

## Evidence bound

- Current served surface: `http://192.168.5.161:8083/app/index.html` (new dist `index-S9yiGzW1.js`, custom green/teal theme).
- Live report: `graphical-web-frontend/test-results/req-web-001-003-browser-e2e/live-browser-validation-report.json` (19 checks, `implemented-and-validated`).
- This baseline supersedes the visual-resemblance acceptance of REQ-WEB-003 only; it does not alter REQ-WEB-001/002/REQ-AUTH-006.
