# Repository Workspace V6 — review-only proposal

## Authorization boundary

- Baseline receipt: `docs/baseline-reqweb-v6-widget-morphology-receipt.md`
- Baseline ID: `BL-REQWEB-V6-WIDGET-MORPHOLOGY-v1`
- Baseline SHA-256: `fd2fc1314540223a3013300f8b22116cff9a0baab7f3535b3915c2b7f9709e40`
- Concrete reference: `SRC-2026-08-27-015`, `1311x790`
- Reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Accepted positional parent: V5 commit `427e5cb6511f8c5cc05b6d90cf91e80956ee8ff2`, tree `1b955174b3fe8daed01bef86f6951eef13fd8e9b`
- Fixed approved base: `7ac5ff27353f70dbfb512b53f465e04d8fde5661`, tree `eec4a98e3b952d5399218d9d4e5d8d1db76c07cf`
- Requirement: `REQ-WEB-003`, still **partial**
- Delivery status: **review-only design proposal; not production implementation**

The user accepted V5's content-first positioning and rejected its bespoke widget forms. V6 therefore preserves ownership and order while replacing tall, dashed, tinted, multiline planned blocks with familiar compact functional silhouettes. Human visual approval remains required before any production work.

## Morphology summary

The proposal uses:

- `31px` desktop toolbar silhouettes;
- one-pixel neutral control and frame borders;
- `6px` control and file-frame radii;
- `8px` designated adjacent-control gaps;
- `13px` sentence-case system control labels;
- a branch-selector silhouette;
- lightweight Branches and Tags destinations;
- an input-like Go to file silhouette;
- compact Add file and muted-primary Clone / Code dropdown silhouettes;
- a compact truthful Refresh action;
- an integrated `47px` commit row and `37px` desktop file rows;
- a dominant framed file column beside a visually separate, unboxed sidebar.

Every unavailable capability is muted, visibly `Planned`, inert, number-free, and paired with a concise visible reason outside its primary label. At `390x844`, visible toolbar silhouettes stay compact while active targets remain at least `44x44px`; `planned-toolbar-scroll` is the only labelled horizontal overflow.

See `MORPHOLOGY-MAPPING.md` for the complete reference-to-V6 mapping and original-expression boundary.

## Truth boundary

The rendered snapshot contains only:

- `manticore/magrathea/git`;
- canonical `refs/heads/main` and local label `main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- `pom.xml`, `project.md`, and `src`;
- two commits;
- pull request `#42`, `Document forge navigation`, `OPEN`.

No missing history column, actor, message, timestamp, metric, total, language share, repository description, enabled mutation, or clone capability is fabricated.

## Deliverables

- `contract.json` — authority, facts, captures, morphology tolerances, and V6-only scope.
- `index.html` and `styles.css` — dependency-free static proposal source.
- `icons.svg` and `icon-inventory.json` — original flat sprite and exact provenance/usage inventory.
- `control-inventory.json` — exact control classification, category, label, icon, interaction, and reason inventory.
- `widget-geometry-inventory.json` — exact category, target, group, frame, sidebar, surface, and mobile geometry contracts.
- `MORPHOLOGY-MAPPING.md` — widget-by-widget comparison and adaptation notes.
- `probe-layout.mjs` — browser geometry, hit-target, topology, overlap, clipping, overflow, planned-state, exact-fact, and deterministic Chrome lifecycle probe.
- `test-probe-lifecycle.mjs` — focused shutdown and bounded profile-removal retry self-tests, with no product behavior.
- `validate-proposal.py` — deterministic authority, source, inventory, capture, hash, and Git-boundary validator.
- `test_validate_proposal.py` — negative mutation and Git lifecycle self-tests.
- `screenshot-inventory.json` — browser provenance, capture hashes, and objective per-viewport measurements.
- `artifact-hashes.json` — SHA-256 inventory for every bounded deliverable except itself.
- `captures/repository-code-reference-1311x790.png`.
- `captures/repository-code-desktop-1440x900.png`.
- `captures/repository-code-mobile-390x844.png`.
- `VALIDATION.md` — RED/GREEN evidence, objective geometry, hashes, comparison summary, and open decisions.

## Validation

Run from the repository root:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v6/probe-layout.mjs
node --test graphical-web-frontend/ux-proposals/repository-workspace-v6/test-probe-lifecycle.mjs
python3 graphical-web-frontend/ux-proposals/repository-workspace-v6/validate-proposal.py
python3 graphical-web-frontend/ux-proposals/repository-workspace-v6/test_validate_proposal.py
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v6/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/contract.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/widget-geometry-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/screenshot-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v6/artifact-hashes.json >/dev/null
```

The probe waits for Chrome exit after `SIGTERM`, escalates to `SIGKILL` only after a bounded timeout, waits again, and removes the temporary profile only after exit is confirmed. Retryable profile-removal failures use five bounded retries with `100ms` linear backoff; exhausted cleanup errors remain failures, and an earlier browser/assertion failure remains primary evidence.

The validator resolves the concrete reference from the workspace sibling admitted by the receipt. `REPOSITORY_WORKSPACE_V6_REFERENCE` may point to the same immutable source in another checkout; its bytes and dimensions must still match.

Git validation binds the V5 positional parent and proposal tree, verifies fixed approved-base ancestry, and permits only this V6 prefix across `base..HEAD` plus staged, unstaged, and untracked worktree paths. It deliberately does not require `HEAD` equality.

## Exclusions

V6 changes no V4, V5, production, Gherkin, ARC42, C4, ADR, backend, authorization, persistence, preview, or deployment artifact. It implements no planned capability and does not promote `REQ-WEB-003`.

## Open human decisions

1. Do the branch selector, lightweight destinations, input-like field, dropdowns, muted primary silhouette, and Refresh now match the expected familiar functional grammar?
2. Are the concise external `Planned` reasons readable without making unavailable controls appear enabled?
3. Is the `28px` visual separation between the dominant file frame and unboxed sidebar appropriate?
4. Is the mobile planned-control ordering acceptable within the sole labelled horizontal overflow?
5. If the morphology is approved, should a separate authorization permit production implementation?
