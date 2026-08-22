# Initial-requirements change receipt — forge widgets and semantic icons

- Baseline ID: `BL-REQWEB-FORGE-UX-WIDGETS-ICONS-v1`
- Parent baselines: `BL-REQWEB-FORGE-UX-STRUCTURE-v1`, `BL-REQWEB-FORGE-UX-MANUAL-FAILURE-v1`
- Requirement family: `REQ-WEB-003` visual and interaction refinement; additional forge capabilities remain candidate requirements until separately approved
- Recorded: 2026-08-22
- Status: approved design-exploration scope; widget inventory, visual proposal, implementation, and human acceptance pending

## Bounded user input

> vedo miglioramenti, ma siamo ancora lontani, mancano vari widget da inserire, comprensivi di icone. per le icone puoi aiutarti col progetto semantic icons per usare quelle che ci sono o crearne di customizzate

The user recognizes improvement in the V2 direction but does not accept it as a complete forge experience. The next review surface must include a deliberate widget system and semantic iconography rather than relying on labels and empty space.

## Design intent

Create a review-only V3 repository workspace that demonstrates a coherent widget hierarchy before any corresponding production-layout deployment. Widgets must be classified by truthful data availability:

- `live`: backed by an advertised, authorized current API or repository response;
- `derived-live`: calculated deterministically from a bounded response whose completeness is disclosed;
- `planned`: capability or data is absent and the widget is visibly non-interactive;
- `excluded`: deliberately outside Magrathea's approved product boundary.

No planned or excluded widget may be styled as an active destination. No visual mockup may be cited as production capability evidence.

## Initial widget inventory boundary

### Live or derived-live candidates

- repository identity and canonical namespace;
- current ref;
- latest commit and bounded commit history;
- file/directory tree and project description;
- open pull-request count and pull-request destination;
- repository collection and refresh actions;
- bounded repository summary facts whose source and completeness are explicit.

### Planned candidate widgets

These may be represented only as visibly planned/non-interactive review elements until separate requirements and backend evidence exist:

- branches and tags beyond the current selected ref;
- clone/access instructions until a public clone relation is advertised;
- contributors, membership, visibility, and permission summary;
- Releases and external Nexus-like artifacts;
- external Jenkins-like checks and integration status;
- issues, milestones, activity, notifications, stars, watch, forks, search, language analysis, and license detection;
- repository settings and governance surfaces not advertised by the current repository HAL representation.

The complete-forge gap analysis remains planning evidence, not authorization to claim these capabilities.

## Icon-system acceptance criteria

1. Every icon has one stable semantic meaning and supplements, never replaces, an accessible text label for actionable controls.
2. Widget, navigation, status, and file-kind icons remain distinguishable at their intended 16, 20, 24, 32, or 64 pixel size and at 200% zoom.
3. State is never communicated by icon or color alone; accessible names, roles, text, and focus treatment remain present.
4. Generic assets from `/home/paperboy/workspace/projects/tools/semantic-icons` may be reused internally when their manifest declares original generic artwork and no trademark review requirement.
5. Brand-identifying or trademark-reviewed Semantic Icons assets are excluded from Magrathea's public-facing proposal unless a separate provenance, license, trademark, and non-endorsement review explicitly admits them.
6. Custom Magrathea forge icons must use original geometry, the Semantic Icons 64×64 canonical viewBox and metadata discipline when intended for reusable catalog contribution, and a small-control derivative only when optical testing proves it works.
7. Every imported or custom asset has a machine-readable provenance entry with semantic ID, source path or author, source SHA-256, license/status, modification statement, and intended UI role.
8. No GitHub, GitLab, Octocat, Invertocat, Tanuki, or other vendor product mark, mascot, lockup, or copied protected trade dress is admitted.
9. Public packaging remains blocked for assets inherited from an unlicensed catalog until the owner selects a compatible license; internal review use is not represented as redistribution permission.

## V3 review expectations

- Retain the approved Magrathea tokens `#eef3ef`, `#0c776e`, and `#08282d`.
- Keep the flat, task-focused repository workspace direction while adding information density through meaningful widgets rather than nested dashboard cards.
- Demonstrate desktop and 390×844 responsive layouts.
- Include icons for repository identity, Code, Commits, Pull requests, ref/branch, files/directories, latest commit, About, repository status, and any planned widget shown.
- Keep live and planned widgets visually distinct without making planned capability presentation dominate the repository task surface.
- Validate icon provenance, accessible labels, focus, contrast, hit targets, overlap, and source order.
- Obtain explicit human visual approval before adapting production views or CSS to V3.

## Exclusions

- Implementing a missing backend solely to make a mockup control look active.
- Internal CI runner/orchestrator/execution functionality.
- Internal package, artifact, or container-registry functionality.
- Vendor branding or a pixel-identical vendor clone.
- Silent public redistribution of the currently unlicensed Semantic Icons catalog.

## Completion gate

This design change remains partial until:

1. a widget/status/source matrix is reviewable;
2. a provenance-bound icon inventory is reviewable;
3. desktop and mobile V3 visual proposals are presented;
4. the user explicitly approves the visual/widget direction;
5. approved behavior is authored or reconciled in Gherkin;
6. production implementation passes trusted pointer, keyboard, responsive, real-backend, and no-fake gates;
7. ARC42 and the requirements appendix are reconciled;
8. an independent requirements-quality review returns PASS for the approved revision.
