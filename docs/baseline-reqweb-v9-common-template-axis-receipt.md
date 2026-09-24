# Initial requirements baseline — V9 common repository-template axis

- Baseline ID: `BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1`
- Requirement: `REQ-WEB-003`
- Supersedes only the alignment evidence of: `BL-REQWEB-V8-PRODUCTION-COMPLETION-v1`
- Preserves V8 content, control morphology, behavior, data, security, and truth-state contracts
- Concrete reference source: `SRC-2026-08-27-015`
- Concrete reference SHA-256: `96cd42be10649d10ff486ed197930fe41d0d50a61aa19029ed2ed3d18d8e6d6a`
- Recorded: 2026-08-28
- Status: approved corrective scope; implementation absent

## Initial user intent

> template è disallineato

English interpretation: the deployed repository template is visually misaligned and must not be treated as complete merely because its internal primary/sidebar grid passes its previous geometry checks.

The statement is bounded verbatim above. It is authoritative human visual feedback and reopens the alignment part of `REQ-WEB-003`.

## Confirmed current defect

A fresh trusted Chrome 151 diagnostic reproduced the deployed V8 surface byte-for-byte and confirmed that deployment drift is not the cause.

At `1440x900`:

- breadcrumb, repository identity/context, and repository tabs use the axis `72–1368`;
- the repository workspace uses the axis `180–1260`;
- the outer repository chrome is therefore `216px` wider than the workspace;
- the Code tab begins `108px` left of the toolbar;
- the current-ref context ends `100px` right of the sidebar.

At `1311x790`, where the vertical scrollbar leaves a `1296px` CSS viewport:

- outer repository chrome uses the axis `24–1272`;
- the repository workspace uses the axis `108–1188`;
- the two template levels therefore drift by `84px` on each side.

The current internal `808px / 28px / 244px` workspace remains internally aligned. That narrower check did not validate the surrounding template.

The diagnosed cause is two independent centered widths: the global shell uses `--content-width: 84rem`, while `.workspace-grid` independently uses `1080px`.

## Behavior classification

This is **Story BDD** behavior. It is user-facing visual, responsive, accessibility, navigation, and deployed-preview behavior with living-documentation value. It is not a pure-domain javaspec slice and produces no training dataset.

## Corrective acceptance criteria

### ALIGN-AC-01 — One desktop repository-template axis

At the approved `1311x790` and `1440x900` desktop comparison viewports, the repository Code destination uses one centered, bounded `1080px` content axis for all of these surfaces:

1. product/header inner content when the repository destination is active;
2. canonical breadcrumb/context bar;
3. repository identity and its owning-namespace/current-ref context;
4. Code, Commits, and Pull requests tabs;
5. repository toolbar, commit/file frame, README content, and unboxed sidebar workspace.

The left and right bounding edges of each listed surface differ from the common axis by no more than one CSS pixel. No title, context control, tab, toolbar item, file frame, README surface, or sidebar extends beyond that axis.

On the current Chrome evidence platform this yields:

| physical viewport | CSS viewport condition | expected common axis |
|---|---|---|
| `1440x900` | no vertical-scrollbar width reduction | `180–1260` |
| `1311x790` | `1296px` CSS client width after the `15px` vertical scrollbar | `108–1188` |

The normative rule is centered `1080px` content using the browser's actual CSS client width; the numeric coordinates above are evidence-platform expectations, not a hardcoded viewport workaround.

### ALIGN-AC-02 — Preserve the accepted V8 internal grid

The common-axis correction preserves:

- `808px` primary column;
- `28px` main/sidebar gap;
- `244px` sidebar;
- aligned toolbar, file-frame, and README edges;
- sidebar top aligned with the toolbar;
- `199px` Go to file silhouette;
- `8px` Add file/Code gap;
- exact inert `97x31px` primary Code silhouette;
- approximately `31px` controls, `47px` commit row, and `37px` file rows.

Browser rounding may differ by no more than one CSS pixel.

### ALIGN-AC-03 — Responsive shared axis

Below the bounded desktop width, the same surfaces use one shared fluid inline axis and remain in normal document flow. At `390x844`:

- repository context, identity, tabs, primary content, and sidebar share the same available page gutters;
- primary content precedes the sidebar;
- no page-level horizontal overflow, overlap, or clipped visible label occurs;
- the explicitly labelled planned-toolbar strip remains the only permitted horizontal overflow region;
- available targets remain at least `44x44` CSS pixels.

### ALIGN-AC-04 — Executable regression detection

The canonical `REQ-WEB-003` Gherkin scenario and browser assertions must compare the actual bounding rectangles of every ALIGN-AC-01 surface. A check limited to toolbar/file/sidebar internal alignment is insufficient.

The current deployed V8 implementation must produce a meaningful RED before production CSS or DOM behavior changes. Screenshot presence, static source matching, and independent checks of two unrelated centered widths do not satisfy this criterion.

### ALIGN-AC-05 — Preserve real behavior and truth states

The correction changes alignment only. It preserves:

- current authorization-filtered HAL, SQLite, JGit, commit, file, pull-request, and canonical UUID/ref facts;
- physical pointer and keyboard navigation, Back/Forward, reload, direct-open, and stale-response protection;
- six ordered, number-free, inert `Planned` toolbar forms and four reasoned unboxed sidebar disclosures;
- complete absence of Refresh;
- original Magrathea identity, tokens, and authorized assets;
- production bearer strictness and the credential-isolated test-only preview boundary.

It must not introduce fixtures, fabricated rows/counts/capabilities, client-side Fetch replacements, new links or handlers for unavailable controls, or copied vendor branding/assets/data.

### ALIGN-AC-06 — Completion evidence

Completion requires:

- `REQ-WEB-003` declared `@partial` while the defect is open;
- refreshed Gherkin before production edits;
- a meaningful browser geometry RED on the current implementation;
- focused and full frontend GREEN;
- production and visual-preview build verification;
- deployment only to the isolated `.161:8083` preview;
- fresh trusted `1311x790`, `1440x900`, and `390x844` pointer, keyboard, history, network, console, credential-isolation, clipping, and geometry evidence;
- affected Maven reactor verification;
- late requirements/ARC42 reconciliation;
- a final independent requirements-quality `PASS` at the same revision.

Previous V8 screenshots, internal-grid checks, green suites, and the prior status promotion do not override the new human rejection.

## Quality constraints

- Use original English text in project artifacts.
- Preserve familiar functional morphology without copying protected trade dress.
- Prefer one coherent layout responsibility rather than compensating offsets, viewport-specific transforms, or duplicated magic numbers.
- Keep the repository adapter and frontend data boundaries unchanged.
- Maintain zero page-level horizontal overflow and deterministic evidence.
- Keep public Semantic Icons SPDX text truthfully `needs-review` until separately resolved.

## Exclusions

This correction does not authorize:

- new authentication, authorization, changed-principal, or changed-parent behavior;
- weakening LOCAL/OIDC security or repository authorization;
- backend, persistence, aggregate, migration, recovery, SSH, or Git-protocol changes;
- new repository capabilities or functional toolbar/sidebar implementations;
- changing the approved V8 content hierarchy or internal column morphology;
- copying vendor marks, assets, data, branding, or trade dress;
- anonymous production access or deployment outside `.161:8083`;
- promotion before fresh external evidence and independent review pass.
