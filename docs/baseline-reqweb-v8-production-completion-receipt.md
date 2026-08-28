# Initial requirements baseline — V8 production completion

- Baseline ID: `BL-REQWEB-V8-PRODUCTION-COMPLETION-v1`
- Requirement: `REQ-WEB-003`
- Approved visual authority: `BL-REQWEB-V8-CODE-BUTTON-FIDELITY-v1`
- Approved proposal commit: `0fce20e6639b7e9c34964cafb3370530e2bc0aab`
- Approved proposal tree: `029168aff8eb4e134bdeb2980fb15cb224601eeb`
- Approved proposal review: independent `PASS`
- Concrete reference source: `SRC-2026-08-27-015`
- Concrete reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Concrete reference dimensions: `1311x790`
- Recorded: 2026-08-27
- Status: approved for production implementation and validation

## Initial user intent

> meglio, adesso procedi al completamento

English interpretation: the user accepts V8 as the visual and interaction-form authority and authorizes completion through production implementation, deployment to the isolated visual-preview environment, browser validation, documentation reconciliation, and final independent review.

This approval follows the explicit corrections that accepted V5 positioning, required familiar widget morphology, aligned the toolbar and sidebar columns, removed Refresh, and corrected the final Code control.

## Behavior classification

This is **Story BDD** behavior. It is user-facing visual, navigation, accessibility, responsive, integration, and operational-preview behavior whose executable Gherkin remains living documentation. It is not a pure-domain javaspec slice and produces no training dataset.

## Approved scope

### PROD-AC-01 — V8 production composition

The real repository Code workspace must use the approved V8 content-first composition rather than merely serving the proposal artifact:

- compact Magrathea product and repository context;
- Code, Commits, and Pull requests navigation;
- one primary-column repository toolbar;
- a file frame directly beneath that toolbar;
- a secondary unboxed sidebar beginning beside the toolbar;
- no dashboard, hero, card runway, glossy control tile, or full-width toolbar extending across the sidebar.

### PROD-AC-02 — Familiar widget morphology

At the approved desktop comparison sizes, production controls use the V8 functional grammar: approximately `31px` visible height, one-pixel borders, `6px` radii, compact gaps, sentence-case labels, a `47px` commit row, compact approximately `37px` file rows, and a `28px` main/sidebar gap. Browser rounding may vary by at most one CSS pixel from the approved bounded geometry.

The toolbar and file-frame edges align; the sidebar begins beside the toolbar; control silhouettes and planned-reason baselines align; no toolbar item intrudes into the sidebar.

### PROD-AC-03 — Truthful toolbar

The toolbar presents these eventual control forms in this order:

1. current local ref selector silhouette with canonical ref retained elsewhere in visible context;
2. Branches destination;
3. Tags destination;
4. Go to file input silhouette;
5. Add file dropdown silhouette;
6. final Code primary silhouette.

Unavailable controls remain structurally inert, visibly `Planned`, number-free, and paired with concise truthful missing-relation reasons. They are not links, buttons, focus targets, or handlers.

The final Code silhouette is the approved `97x31px` Magrathea-primary form with original code icon, exact label `Code`, white contents, right chevron, no divider, and visible `Planned · No link` disclosure. Its solid appearance is familiar form, not completion evidence.

Refresh is absent: no visible control, icon, inventory item, action, reserved slot, or empty spacer.

### PROD-AC-04 — Real repository facts

Production content continues to come from current authorization-filtered HAL responses backed by real SQLite catalog/pull-request records and JGit objects/refs. The frontend must not add fixture rows, synthetic totals, copied reference values, client-side Fetch replacements, or hardcoded repository facts.

For the approved preview repository, the rendered route, ref, commit, root entries, commit count, and pull request remain the real captured values already established by acceptance evidence. Visible labels remain local; UUID routes, HAL hrefs, canonical paths, refs, and authorization identity remain authoritative and separate.

### PROD-AC-05 — File frame and sidebar truth

The integrated commit row and file rows use live repository data. Unsupported per-file actors, messages, and timestamps remain absent. Available file, commit, pull-request, and repository navigation remains functional.

The sidebar is unboxed and uses ordinary headings and separators. Live About information may show only current real response content. Releases, packages/artifacts, contributors, and languages occupy their compact eventual positions only as reasoned, number-free, inert `Planned` disclosures while their relations or data are absent.

### PROD-AC-06 — Navigation, accessibility, and responsive behavior

The existing canonical UUID hash routes, direct-open, reload, Back/Forward, stale-response protection, local-label projection, pointer hit testing, and keyboard navigation remain intact. Active controls have visible labels, discernible accessible names/states, focus indicators, required contrast, and at least `44x44` targets on narrow layouts where applicable.

At `390x844`, primary content precedes the sidebar, labels remain visible, the planned-toolbar strip is the only labelled horizontal overflow, and the page has no overlap, clipping, or page-level horizontal overflow.

### PROD-AC-07 — Original identity and assets

Production preserves Magrathea tokens `#eef3ef`, `#0c776e`, and `#08282d`, original Magrathea naming, and original or already-authorized Semantic Icons. It does not ship the concrete reference raster, vendor marks, Octicons, copied repository data, or vendor branding.

### PROD-AC-08 — Isolated no-login visual preview

The production frontend build remains bearer-strict. The separate `build:visual-preview` composition remains test-only and excluded from normal static packaging. The browser carries no credential; only the preview proxy authenticates proxy-to-backend traffic. Credentials must not appear in HTML, JS/CSS, URLs, browser headers/storage, screenshots, reports, or committed artifacts.

### PROD-AC-09 — Completion evidence

Completion requires:

- updated Gherkin before production edits;
- meaningful RED against the current production UI;
- focused frontend GREEN and full frontend suite;
- production and visual-preview builds with content-hashed production assets;
- deployment only to the test preview on `pop@192.168.5.161`;
- trusted physical pointer and keyboard journeys at desktop and mobile sizes;
- direct-open, reload, Back/Forward, network, console, accessibility, geometry, real-data, and credential-isolation gates;
- affected Maven reactor verification;
- late ARC42/requirements-appendix reconciliation;
- a final independent requirements-quality `PASS` at the same revision.

`REQ-WEB-003` may be promoted only when all approved production behavior and evidence pass. Proposal conformance, route presence, static screenshots, or status-only checks are insufficient.

## Exclusions

This baseline does not authorize:

- new authentication, authorization, changed-principal, or changed-parent behavior;
- weakening LOCAL/OIDC security or repository authorization;
- fake backend capabilities, data, counts, commands, or links;
- backend persistence, aggregate, recovery, migration, SSH, or Git-protocol changes;
- copying vendor marks, assets, repository data, or branding;
- production anonymous access;
- deployment outside the isolated `.161:8083` visual-preview boundary;
- changing unrelated requirements or claiming completion before the final independent gate.
