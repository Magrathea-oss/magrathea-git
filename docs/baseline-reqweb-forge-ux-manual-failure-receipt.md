# Initial-requirements change receipt — forge UX manual failure

- Baseline ID: `BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1`
- Parent baseline: `BL-REQWEB-FORGE-UX-STRUCTURE-v1`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-22
- Status: approved correction scope; implementation and human acceptance pending

## Bounded user input

> a parte il fatto che nessun link funziona, a me non sembra essere cambiato nulla

This manual verdict overrides the earlier automated interpretation of the deployed experience. REQ-WEB-003 remains partial. No previous selector, synthetic-click, or screenshot-count result constitutes user acceptance.

## Verified RED boundary

A fresh Chrome profile tested the deployed application through trusted physical pointer coordinates rather than `HTMLElement.click()`. The current result is 34 passing and 5 failing actions:

1. The `Groups` breadcrumb loads a synthesized `/api/groups/repositories` endpoint and receives HTTP 404.
2. The repository-level `Groups` breadcrumb has the same HTTP 404 failure.
3. The advertised Pull requests tab receives HTTP 403 for the seeded repository.
4. Repository collection navigation loses the canonical `manticore/magrathea` title and displays only `magrathea`.
5. The same repository collection defect occurs at the narrow viewport.

The browser URL remains `/app/index.html` through every successful navigation. Content replacement without route/history feedback contributes directly to the perception that nothing changed. The earlier 42-check live harness is insufficient because it activates many controls through synthetic DOM clicks and does not fail on every console/network error.

## Acceptance criteria

### AC-PTR — truthful physical interaction

- Every visible active navigation control must be exercised with a trusted physical pointer click at its hit-tested coordinates.
- The actionable element must be visible, unobscured, and the actual hit-test target or an ancestor of it.
- A click passes only when it reaches the intended semantic destination without a related HTTP 4xx/5xx response or console error.
- Planned or unavailable capabilities must not look or behave like active links.

### AC-ROUTE — perceivable, recoverable navigation

- Group, subgroup, repository, Code, Commits, Pull requests, commit, file, and pull-request destinations must have distinct browser locations.
- Back, forward, reload, and direct opening of a copied location must restore the same authenticated destination.
- Route state must preserve canonical namespace and repository identity.
- A static `/app/index.html` address for all destinations is not accepted as complete forge navigation.

### AC-LINK — destination correctness

- Root `Groups` navigation resolves to the group collection and never synthesizes `/api/groups/repositories`.
- Repository collection navigation preserves the complete canonical parent path.
- An advertised Pull requests tab must be authorized and usable for the seeded repository. Otherwise the active relation/tab must not be advertised.
- Repository, breadcrumb, file, commit, and pull-request navigation must retain context and provide an operable return path.

### AC-VISUAL — materially different repository work surface

- The repository destination must read as a task-focused code workspace rather than the previous catalog/dashboard template with renamed buttons.
- Repository identity, route-aware navigation, current ref, latest commit, file table, and project description must form the dominant visual hierarchy.
- Generic planned-capability grids and unrelated repository-creation controls must not occupy the repository work surface.
- Existing Magrathea colors, typography, assets, and branding remain authoritative; vendor marks and trade-dress copying remain forbidden.
- Human visual approval remains mandatory and cannot be inferred from automated geometry checks.

### AC-DEPLOY — observable release identity

- Each changed production bundle must have a new content-derived asset URL; a deployed bearer or other mutation must not reuse an existing hashed filename.
- The test deployment must prevent stale index selection and expose the selected bundle identity for diagnosis.

## Quality constraints

- Use real HAL, application, SQLite, and JGit behavior; no Fetch stubs or fabricated repository data.
- Preserve keyboard operation, focus visibility, responsive non-overlap, and meaningful loading/error feedback.
- Do not claim completion from labels, route declarations, synthetic clicks, screenshots, or status-only probes.
- Story BDD uses the existing Gherkin feature as the single executable source.

## Exclusions

- GitHub/GitLab branding, copied assets, and pixel-identical trade dress.
- Unsupported controls presented as functional.
- Internal CI execution and internal package/artifact/container registry implementations.
- Security-mode expansion beyond the approved LOCAL/OIDC boundary.

## Completion gate

Completion requires all of the following at one pinned revision and deployed bundle:

1. fresh Cucumber acceptance evidence;
2. trusted physical-pointer and keyboard browser journeys with no related network/console failures;
3. back/forward/reload/deep-link evidence;
4. responsive and accessibility regression evidence;
5. explicit human visual approval;
6. late ARC42/Gherkin reconciliation;
7. an independent `requirements-quality-reviewer` PASS against this receipt and its parent baseline.
