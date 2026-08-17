# Baseline Receipt — BL-REQWEB-GHFAM-IA-v1 (hash-bound)

Status: `confirmed` — initial requirements baseline for the GitHub/GitLab-familiar web experience slice.

## Stable ID
`BL-REQWEB-GHFAM-IA-v1`

## Initial user intent (bounded verbatim)
> "manca il repository vero e proprio e cmq l'ux non è per niente simile a github/gitlab"
> "ma va cambiata anche la user experience, non sembra per niente un github/gitlab"

## Verified context
- REQ-WEB-020 (SPA management capability: create forms + HAL navigation + live reload) is `@implemented-and-validated` (independent reviewer PASS, baseline `BL-REQWEB020-SPA-UI-v1`). It is NOT re-opened by this slice.
- The missing GitHub/GitLab-familiar experience maps to `github-familiar-original-web-navigation.feature`, all `@not-implemented`:
  - REQ-WEB-001 — "Navigate from a nested group to repository code" (repository page: code, commits, pull requests).
  - REQ-WEB-002 — "Move between code and pull request work without losing repository context".
  - REQ-WEB-003 — "Present a familiar collaboration experience with an original Magrathea Git identity" (GitHub-like IA/UX, original branding, no GitHub marks).
- Backend today exposes only catalog REST: `GET /api/groups/{groupId}/repositories` (listing), `GET /api/repositories/{repositoryId}` (summary detail), POST creates. There is NO repository code/file-tree/commits/PR endpoint yet (REQ-WEB-001 needs a new git capability).

## Scope (THIS slice)
Deliver the GitHub/GitLab-familiar web experience with original Magrathea Git identity:
- REQ-WEB-003: GitHub-like information architecture and interaction patterns (header IA, breadcrumb navigation, repository page with familiar tabs/sections) with original Magrathea branding and no GitHub/Octocat/Invertocat marks; third-party assets licensed; no affiliation claim.
- REQ-WEB-001: repository page that identifies the full path and lets a collaborator navigate to code, commits, and pull requests (repository code/file view).
- REQ-WEB-002: preserve repository context when moving between code and pull-request work; return to repository code.

## Baseline evidence (executed before the next production slice)
```text
./mvnw -q test-compile            PASS (EXIT=0; includes Vite build + copy-dist)
git status                        clean (HEAD 4ec1165)
```
REQ-WEB-020 acceptance evidence pinned at HEAD `01d5bad` (npm 45/45, Vite build, test-compile, Cucumber 1/27 GREEN, management-run 32/32, browser 22/22) is retained and NOT weakened by this slice.

## Quality constraints
- Vanilla JS/CSS; no frontend framework.
- English-only UI text/comments/artifacts.
- Original Magrathea branding; no GitHub/GitLab logo, name, asset, or copied trade dress; a GitHub reference only inside an explicit migration/integration function, text-only.
- Preserve one-level namespace navigation and HAL link following; never construct a route where a link is advertised.
- Backend git/code work (JGit tree/blob/commits) runs behind dedicated bounded schedulers; never block event-loop threads (REQ-AUTH/REQ-WEB non-blocking rules).
- RED before GREEN; independent `requirements-quality-reviewer` PASS before promotion.
