# Research baseline receipt — GitLab open-repository view gap

- Baseline ID: `BL-GITLAB-OPEN-REPOSITORY-GAP-v1`
- Recorded: 2026-08-23
- Requested by: product owner
- Starting revision: `044b7a2`
- Status: approved research scope; non-normative until candidate behavior is explicitly admitted into Gherkin

## Bounded user input

> comincio a vedere dei miglioramenti ma ci sono ancora dettagli che mancano, fai una ricerca sui requsiti di gitlab legati al repository e vedi cosa manca, soprattutto alla vista del repository aperto.

## Research question

Using current official GitLab documentation and attributable GitLab behavior as a reference, which repository-related capabilities and interaction details are expected around an opened repository/project, and which of them are missing, partial, misleading, or deliberately different in the live Magrathea Git experience?

## Scope

The research must prioritize the opened-repository journey and cover at least:

1. repository identity, namespace, description, topics, visibility, status and primary actions;
2. information architecture and navigation available from an opened repository;
3. clone/access, protocol disclosure and credential guidance;
4. branch, tag, ref and default-branch discovery and switching;
5. tree, blob, README, rich-document, source, raw, download and archive behavior;
6. commit recency, history, commit details, diff, compare, blame and contributor discovery;
7. file and branch creation/edit/upload/delete affordances where authorized;
8. merge-request, issue, release, check/status, artifact and deployment summaries or links that belong on or immediately adjacent to the repository overview;
9. project metadata, statistics, languages, storage, activity and discoverability;
10. fork, star, watch/notification and sharing affordances where they affect repository use;
11. repository settings, governance, protected refs, access, lifecycle, import/export/mirror and operational status reached from the open view;
12. loading, empty, unavailable, unauthorized, archived, read-only, corrupt, large/truncated and degraded states;
13. keyboard, responsive and accessible semantics for the primary repository tasks.

## Evidence boundary

- Prefer current official GitLab documentation. Record retrieval date and URL; capture immutable source packets where possible.
- GitLab is a requirements and interaction reference, not Magrathea's domain model, branding, exact visual design, edition entitlement, or mandatory parity contract.
- Compare against real behavior at revision `044b7a2` and the live `.161` SPA, not proposal HTML or labels alone.
- A route, tab, icon, hardcoded count, screenshot, DTO, or inert `Planned` widget is not implementation evidence.
- Distinguish `implemented-and-validated`, `partial`, `planned/inert`, `absent`, `deliberate-difference`, `blocked-by-decision`, and `external-integration`.
- Retain stable Magrathea UUID identity, HAL navigation, fixed SSH username `git`, original branding, and immutable v0.1 routes unless a separate decision changes them.
- Internal CI execution and internal package/artifact/container registries remain excluded. External Jenkins-like checks and Nexus-like artifact links remain integration candidates.

## Required output

Produce a source-backed inventory with one row per atomic capability or interaction detail. Each row must state:

- stable candidate key;
- GitLab source and reference behavior;
- user task or value;
- expected placement in/open adjacency to the repository view;
- current Magrathea evidence and honest status;
- exact missing contract rather than a visual-label-only gap;
- priority (`P0` admission/foundation, `P1` daily repository use, `P2` collaboration/discovery, `P3` advanced/enterprise);
- dependencies, security/architecture decisions, and deliberate differences.

The synthesis must additionally provide:

1. a concrete anatomy of an effective opened-repository page;
2. the top missing details visible immediately in the current live screenshot;
3. a smallest coherent delivery sequence that replaces inert surfaces with real backend-advertised behavior;
4. capabilities that should not be placed on the primary repository view;
5. unresolved human decisions and typed stops;
6. candidate Story-BDD requirement families, without writing or silently approving Gherkin.

## Completion gate

- Current official GitLab sources are captured and cited.
- Existing Magrathea requirements, code, HAL relations and live evidence are reconciled.
- The inventory is atomic, deduplicated and prioritised.
- Missing capability is not confused with missing decoration.
- Documentation clearly remains non-normative.
- Independent requirements-quality review checks conformance to this receipt before the research is reported complete.
