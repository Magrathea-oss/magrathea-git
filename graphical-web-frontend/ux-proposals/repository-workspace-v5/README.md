# Repository Workspace V5 — review-only proposal

## Authorization boundary

- Baseline receipt: `docs/baseline-reqweb-v5-github-code-reference-receipt.md`
- Baseline ID: `BL-REQWEB-V5-GITHUB-CODE-REFERENCE-v1`
- Baseline SHA-256: `bbd2a988dfea066b4bfc59e634c3484065251745f4e3f0b3c7e06791a71fb14d`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Approved base commit: `53fe4ffc90cca19f86ed55b476fc205a13886c64`
- Approved base tree: `5ee9afad605dd07d6fa6479a95f03f24bd22dc25`
- Requirement: `REQ-WEB-003`, still **partial**
- Delivery status: **review-only design proposal; not production implementation**

The previously reviewed proposal remains unchanged historical evidence and is not a design source for this surface. Human visual approval is required before production implementation.

## Content-first composition

`index.html` is a static, dependency-free Code-view proposal. Its stack is deliberately shallow:

1. compact Magrathea global context;
2. one restrained repository identity line;
3. compact Code, Commits, and Pull requests navigation;
4. one stable repository toolbar directly touching content;
5. an integrated commit strip immediately touching the file rows;
6. a dominant file frame beside a narrow About and planned-summary sidebar.

The desktop browser probe enforces a `70%–78%` primary width and a `22%–30%` sidebar width. At `390x844`, primary content precedes the sidebar and the planned toolbar list is the only horizontal overflow region. Every rendered active target is at least `44x44` CSS pixels on the narrow viewport.

## Truth boundary

The rendered repository snapshot contains only:

- `manticore/magrathea/git`;
- canonical `refs/heads/main` and subordinate local label `main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- `pom.xml`, `project.md`, and `src`;
- two commits;
- pull request `#42`, `Document forge navigation`, `OPEN`.

Branches and tags, go-to-file, add-file, clone or code access, releases, packages or artifacts, contributors, and languages are number-free, visibly `Planned`, reasoned, and structurally inert. Refresh is classified as an available action placement, while the page states that the static artifact performs no operation.

## Deliverables

- `contract.json` — immutable authority, facts, viewports, geometry bounds, and scope contract.
- `index.html` and `styles.css` — desktop and original narrow proposal.
- `icons.svg` and `icon-inventory.json` — original flat sprite and exact provenance/usage inventory.
- `control-inventory.json` — exact control ownership, status, interaction, and rationale inventory.
- `REFERENCE-MAPPING.md` — reference-zone derivation, adaptation, omission, and planned-capacity decisions.
- `probe-layout.mjs` — browser geometry, accessibility-target, overflow, overlap, clipping, and capture probe.
- `validate-proposal.py` — static authority, content, inventory, capture, source, and Git-scope validator.
- `test_validate_proposal.py` — negative mutation and Git lifecycle self-tests.
- `screenshot-inventory.json` — capture hashes, dimensions, and objective geometry.
- `captures/repository-code-desktop-1440x900.png`.
- `captures/repository-code-mobile-390x844.png`.
- `VALIDATION.md` — recorded RED/GREEN evidence and open human decisions.

No collection surface was added: repository identity is already entered compactly, and another collection page would add no evidence for the requested Code hierarchy.

## Validation

Run from the repository root:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v5/probe-layout.mjs
python3 graphical-web-frontend/ux-proposals/repository-workspace-v5/validate-proposal.py
python3 graphical-web-frontend/ux-proposals/repository-workspace-v5/test_validate_proposal.py
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v5/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v5/screenshot-inventory.json >/dev/null
```

The validator resolves the concrete reference from the workspace sibling used by the approved receipt. `REPOSITORY_WORKSPACE_V5_REFERENCE` may point to the same immutable source in another checkout; its bytes and dimensions must still match the contract.

Git validation checks the fixed approved-base commit and tree, requires that base to be an ancestor of current `HEAD`, and permits only this V5 prefix across both `base..HEAD` and staged, unstaged, or untracked worktree paths. It deliberately does not require `HEAD` equality.

## Exclusions

V5 changes no production source, earlier proposal, requirement artifact, architecture documentation, backend behavior, authorization, persistence, preview, or deployment. It does not approve missing capabilities or promote `REQ-WEB-003`.

## Open human decisions

1. Does the compact desktop density now match the intended content-first direction?
2. Is the reserved toolbar capacity sufficiently subordinate while still showing eventual ownership?
3. Should the eventual branches and tags experience use one context selector or separate labelled destinations?
4. Is the mobile planned-capacity strip acceptable as the only labelled overflow, or should fewer planned slots be visible before scrolling?
5. May this visual direction proceed to a separate production-implementation approval?
