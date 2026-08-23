# Initial-requirements change receipt — local labels and capability depth

- Baseline ID: `BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1`
- Supersedes the manual acceptance status of: `BL-REQWEB-FORGE-UX-V3-APPROVAL-v1`
- Requirement: `REQ-WEB-003`
- Recorded: 2026-08-23
- Status: approved correction scope; requirement reopened as partial

## Bounded user input

> i breadcrumb e i nomi repositoy sono sbagliati, non va concatenato il path nel nome successivo, per il resto manca ancora tutto

The user's manual product verdict supersedes the prior independent review for current acceptance. The prior review remains valid evidence against its then-approved V3 baseline, but it does not satisfy this new requirement change. REQ-WEB-003 must return to `partial` until the corrected labels are deployed, validated, and manually accepted.

## Semantic correction

Canonical identity and UI labels are different concerns:

- canonical route: `manticore/magrathea/git`;
- group-local labels: `manticore`, then `magrathea`;
- repository-local name: `git`;
- expected breadcrumb: `Groups / manticore / magrathea / git`.

The full canonical route remains authoritative for data identity, authorization context, deep-link restoration, diagnostics, and accessible disambiguation. It must not be repeated as the visible label of each successive breadcrumb or as the repository's local name.

### Acceptance criteria

1. Every breadcrumb displays only that resource's local segment.
2. No breadcrumb label contains the already displayed ancestor prefix.
3. Group headings and cards display the local group slug; a full route may appear separately as secondary context when useful.
4. Repository headings and cards display the local repository name. The owning namespace appears separately and remains navigable.
5. Accessible naming may combine local name and parent context for disambiguation, but visible labels remain local.
6. Stable GroupId/RepositoryId hash routes and HAL resource links remain unchanged.
7. Back, Forward, reload, direct-open, physical pointer, and keyboard navigation preserve the same canonical identities while restoring local labels.
8. Desktop and narrow layouts do not replace local labels with concatenated path text.

## Capability-depth correction

The seven V3 `Planned` widgets are honest gap disclosure, not implemented forge functionality. They must not be counted as completed capability:

- clone/access;
- branches and tags;
- contributors/membership;
- Releases;
- external Jenkins-like checks;
- external Nexus-like artifacts;
- governance/settings.

The broader complete-forge gap analysis likewise remains a planning artifact. Current real functionality is bounded to the implemented namespace, repository browsing, commit history, pull-request read journey, management forms, Git transport, governance engine, and other separately evidenced requirements. The product must not be described as a complete forge merely because missing widgets are visible and labelled Planned.

## Sequencing

- Immediate slice: correct local labels and repository-name presentation without changing canonical identity.
- Subsequent capability slices: replace planned widgets with real behavior only after each receives an approved Gherkin requirement, architecture/security admission, real backend relation, meaningful RED, production implementation, and end-to-end evidence.
- Recommended first repository-workspace capability slice for user review: clone/access plus branch/tag discovery, because these are foundational to ordinary repository use. Membership/visibility remains a cross-cutting admission dependency and must be settled before broader collaboration claims.

## Exclusions

- Treating a concatenated canonical path as a local display name.
- Removing stable IDs or canonical paths from backend contracts.
- Activating a planned widget with a hardcoded response or derived URL not advertised by the backend.
- Claiming complete GitHub/GitLab parity.

## Completion gate for the immediate correction

1. Gherkin reflects local-label semantics and honest partial status.
2. A browser RED proves the deployed breadcrumb and repository-name concatenation defect.
3. Production uses local labels while retaining canonical IDs/routes.
4. Cucumber and trusted physical browser journeys pass at desktop and narrow sizes.
5. Live screenshots show `Groups / manticore / magrathea / git` and repository name `git` without repeated prefixes.
6. ARC42/appendix inventory is reconciled.
7. Independent requirements-quality review returns PASS against this receipt.
8. Manual user acceptance remains required before claiming the corrected UX accepted.
