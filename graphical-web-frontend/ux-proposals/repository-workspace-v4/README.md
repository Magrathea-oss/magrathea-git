# Repository Workspace V4 — review-only proposal

## Authorization boundary

- Baseline: `BL-REQWEB-V4-ICON-CONTROL-LAYOUT-v1`
- Receipt SHA-256: `30bb96a97f8cfacd13bd0a25af140596107c1a34400d12bfbfd1761ffe65b90c`
- Clean base commit: `8894c36dab6032d982c61aba7dac29dd0624fd8a`
- Clean base tree: `ab80c486cee5852be7dd871fce65e0975cccbbec`
- Requirement: `REQ-WEB-003`, still **partial**
- Delivery status: **review-only design proposal; not production implementation**

Human visual approval is required before any production implementation delegation.

## Why V4 exists

The current production captures and the V3 proposal were inspected as contrast evidence only. They reveal three presentation problems called out by the failed human visual review:

1. dimensional, glossy, and framed icons compete with the restrained Magrathea interface and do not explain their actions;
2. repository identity, navigation, state, actions, summaries, and future capacity are mixed across unrelated panels;
3. future capability slots live in a detached runway, while collection creation occupies a large disconnected panel.

V4 does not copy either surface wholesale. It introduces an original flat icon sprite, a stable control deck, and a compact collection header action.

## Proposal surfaces

- [`index.html`](./index.html): repository Code surface.
- [`collection.html`](./collection.html): repository-collection surface with compact contextual creation placement.
- `captures/repository-code-desktop-1440x900.png`
- `captures/repository-code-mobile-390x844.png`
- `captures/repository-collection-desktop-1440x900.png`
- `captures/repository-collection-mobile-390x844.png`
- [`screenshot-inventory.json`](./screenshot-inventory.json): generated viewport and SHA-256 inventory.

The pages are static, local, dependency-free, and make no backend request.

## Control hierarchy

The repository surface uses three visibly separate layers:

1. **Repository identity** — the canonical route and the review boundary.
2. **Stable control deck** — available workspace navigation, current read-only state, available actions, and planned capacity in the function's eventual owning zone.
3. **Work area and factual sidebar** — captured root entries in the primary column; About, bounded history, and the open pull request in the secondary column.

The machine-readable [`control-inventory.json`](./control-inventory.json) classifies every marked item as `navigation`, `state`, `active-action`, `secondary-action`, `factual-summary`, or `planned-inert-slot`.

### Planned-capacity placement

| Planned family | Deliberate location | Why it belongs there |
|---|---|---|
| Contributors / membership | Workspace navigation · collaboration | It is a repository destination, not an About metric. |
| Issues | Workspace navigation · collaboration | It is a work destination parallel to pull requests. |
| CI/CD | Workspace navigation · delivery | Runs belong with repository delivery destinations. |
| Releases | Workspace navigation · delivery | Releases are a repository delivery destination. |
| Artifacts | Workspace navigation · delivery | Artifact access belongs beside delivery destinations. |
| Branches / tags | Action band beside current state | Selection or management would change repository context. |
| Clone / access | Repository action band | Access is a repository-level action, not sidebar evidence. |
| Settings / governance | Repository action band | Governance is repository-level administration, not content. |

Every planned slot is visibly labelled `Planned`, gives a number-free reason, and is a plain structural list item with no link, button, role, tabindex, or event handler.

At `390x844`, active controls wrap and retain visible labels with at least `44px` targets. Planned items stay in their owning zones and use a labelled horizontal roadmap. The roadmap is the only intentional horizontal overflow container; the page itself must never overflow.

## Truth boundary

The proposal renders only the approved captured facts:

- `manticore/magrathea/git`;
- canonical Git ref `refs/heads/main`;
- commit `91a23c964cfa832e77e648598177706663ded758`;
- root entries `pom.xml`, `project.md`, and `src`;
- two commits;
- pull request `#42`, `Document forge navigation`, `OPEN`.

The full value `refs/heads/main` is the authoritative captured Git ref. `main` is only its local label; the proposal does not substitute that local label for the canonical ref in visible state, inventories, or validation oracles.

It supplies no actor, additional repository, branch or tag total, check result, release, artifact, permission, or capability assertion. Planned slots contain no values.

## Flat icon language

[`ICON-GRAMMAR.md`](./ICON-GRAMMAR.md) defines the original `24`-unit geometry, consistent stroke, palette behavior, and `16`/`20`/`24` pixel registrations. [`icon-inventory.json`](./icon-inventory.json) provides exact symbol provenance and the `icons.svg` hash. No third-party or vendor artwork is used.

## Validation

From this directory's repository root:

```bash
node graphical-web-frontend/ux-proposals/repository-workspace-v4/probe-layout.mjs
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/validate-proposal.py
python3 graphical-web-frontend/ux-proposals/repository-workspace-v4/test_validate_proposal.py
xmllint --noout graphical-web-frontend/ux-proposals/repository-workspace-v4/icons.svg
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/icon-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/control-inventory.json >/dev/null
python3 -m json.tool graphical-web-frontend/ux-proposals/repository-workspace-v4/screenshot-inventory.json >/dev/null
```

The static validator rejects malformed markup/SVG, forbidden visual effects, unknown icon sizes, missing visible labels, active planned controls, numeric planned content, inventory drift, wrong captured facts, wrong palette tokens, missing captures, bad capture dimensions/hashes, absolute paths, and suspicious secrets.

The Chrome probe rejects page overflow, unintended overlap, blocked controls, clipped visible labels, missing focus treatment, sub-`44px` mobile active targets, planned interaction, absent planned reasons/status, missing labelled mobile roadmap overflow, and a canonical ref that is changed, shortened, hidden, or rendered outside its fact container. It regenerates the four review captures and their deterministic inventory.

The Git boundary treats `8894c36dab6032d982c61aba7dac29dd0624fd8a` and its exact tree as the approved pre-proposal base, not as the only valid delivery HEAD. The validator requires that base to be an ancestor of current `HEAD`, rejects any path outside this V4 directory in `base..HEAD` or the current staged, unstaged, and untracked worktree, and checks the actual proposal bytes currently on disk. The separate receipt is hash-verified directly and is not included in `base..HEAD` because it predates the approved base.

A clean V4-only committed revision reports `clean committed delivery`. A V4-only in-progress worktree may pass for pre-commit testing but reports `in-progress V4-only worktree` and is never described as clean. Future committed V4-only refinements remain valid without hardcoding a proposal delivery commit. Negative boundary and content checks are exercised by [`test_validate_proposal.py`](./test_validate_proposal.py); current evidence is recorded in [`VALIDATION.md`](./VALIDATION.md).

## Production exclusions

This proposal does not modify or approve:

- production frontend source or tests;
- V3 or earlier proposals;
- Gherkin, ARC42, ADRs, or requirement status;
- backend behavior, authorization, persistence, or API relations;
- frontend application orchestration or routes;
- preview build, proxy, deployment, or the current no-login preview;
- any missing repository capability.

## Remaining design questions for human review

1. When branch and tag relations eventually exist, should the reserved slot become one state selector or separate navigation and management destinations?
2. If creation is implemented, should “Create group or repository” remain a single contextual entry point or split only after a user chooses a type?
3. When planned destinations become real, which should stay in the first desktop navigation row and which should move to an explicitly labelled active overflow menu?

These questions do not imply that the corresponding behavior exists.
