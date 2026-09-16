# ADR 0017 — Deliver the first local-first vanilla graphical release

## Status

Accepted

Decision lifecycle status is **Accepted**. Implementation state is **partial**, and the first graphical release remains **planned**. Existing evidence covers bounded parts of LOCAL authentication, restricted vanilla Git over SSH, stable repository identity, and repository reads; it does not establish the complete online namespace, API, production SPA, migration, reconciliation, or browser journey decided here.

No release is claimed by this ADR. In particular, a route, DTO, enum, configuration entry, frontend shell, hardcoded response, passing component test, or existing non-browser acceptance slice is not evidence that the graphical release has shipped. A real-browser end-to-end result against the production bundle is a mandatory release check.

## Context

Magrathea Git has accepted architecture for a stateless LOCAL security mode, HAL and RFC 9457 HTTP boundaries, restricted SSH Git, stable hosted-repository identity, SQLite application metadata, bare Git object/ref authority, and optional governed repositories. It also has bounded implementation evidence for an ungoverned SSH repository and for core repository browsing. Those slices do not yet form one coherent graphical product release.

The first graphical release should provide a useful local-first path without waiting for completion of the broader multi-user, OIDC, pull-request, or Repository Governance experience. It must do so without treating a path as identity, weakening the governed-repository contracts, or presenting partial implementation as a release.

Two existing architecture-constraint statements need an explicit release interpretation:

- AC-T6 requires stable identity independent of namespace paths and refers to mutable slugs, but stable identity does not require v0.1 to expose rename or move behavior.
- AC-T14 says every repository selects an immutable governance profile before becoming writable, while the accepted vanilla SSH path deliberately performs no governance query.

This decision resolves those statements for v0.1 while retaining the governed architecture and every frozen governance identity.

## Decision

### Define one concrete first graphical release

The first graphical release is **v0.1: local-first vanilla graphical release**. It exists only when one production-packaged installation provides all of the following as one validated journey:

1. The installation runs in `LOCAL` mode with exactly its one immutable local-administrator UUID as the online principal.
2. The production bundle serves an original Magrathea Git single-page application and its HAL/RFC 9457 API from the same browser origin. The release does not depend on a frontend development server.
3. An anonymous API client discovers only the LOCAL login affordance. After login, the SPA can create a root group, nested subgroups, and a `VANILLA` repository through currently authorized API operations.
4. The administrator can navicheck bounded group pages using breadcrumbs, immediate child groups, immediate child repositories, and current capability links.
5. The administrator can open a repository page whose tree, README, and bounded history are all anchored to one captured exact commit. The initial README presentation is escaped plain text.
6. A public key enrolled through the packaged offline operator boundary maps to that same immutable administrator UUID. A standard Git client can use the accepted restricted SSH service for the created repository under the existing fixed-`git` transport and platform-safety decisions.
7. Durable metadata, grants, idempotency results, hosted Git data, and recovery state survive process restart, and incomplete online repository creation is handled by forward reconciliation.
8. The complete real-browser journey passes against the production bundle, and the separately required external Git client journey passes against the production restricted SSH endpoint.

These conditions define the release claim. Individually implemented components do not.

### Keep bounded-context ownership explicit

There is no Shared Kernel between contexts. Each downstream context translates an upstream Published Language through an anti-corruption layer (ACL).

| Direction                                                                                           | Ownership and collaboration                                                                                                                                                                                                                                                                                     |
| --------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Identity and Access, upstream → Namespace Catalog and creation orchestration, downstream            | Identity and Access owns the immutable LOCAL administrator UUID, credentials, accepted SSH-key mappings, and current grants. The downstream ACL receives only the authenticated principal identity and current typed authorization facts.                                                                       |
| Namespace Catalog, upstream → Web Experience, SSH Transport, and Git Repository Service, downstream | Namespace Catalog owns `GroupId`, stable repository identity, `RepositoryKind`, parent relationships, admitted slugs, shared sibling reservations, canonical routes, and catalog lifecycle state. Downstream ACLs consume stable identities and typed catalog facts; they do not reinterpret paths as identity. |
| Git Repository Service, upstream → repository-read and creation orchestration, downstream           | Git Repository Service owns UUID-addressed bare storage, Git objects, refs, exact-commit reads, and idempotent provisioning outcomes. Its published results contain typed facts rather than filesystem paths or JGit objects.                                                                                   |
| Application contracts, upstream → Web Experience and SSH adapters, downstream                       | Inbound adapters perform `extract -> delegate -> response`. They own HAL, RFC 9457, browser assets, or SSH framing, but no namespace, authorization, creation, Git, or governance rules.                                                                                                                        |
| Repository Governance, upstream → governed-repository orchestration and adapters, downstream        | Repository Governance retains all profile, binding, compiler, publication, conformance, and migration semantics for governed repositories. A `VANILLA` command is routed by its explicit kind to a separate no-governance use case and does not call this context.                                              |

### Make every group a stable aggregate root

A group is an aggregate root identified by a stable UUID-backed `GroupId`. `GroupId`, the admitted slug, and other validated scalar identities are pure value types; a Java `record` is the preferred shape for such values. `Group` is a final aggregate class with controlled creation and transition methods because it owns identity, parentage, direct-child namespace invariants, and lifecycle state rather than serving as a persistence DTO.

The group consistency and identity rules are:

- a root group has a `GroupId` and belongs to the installation root namespace scope;
- a subgroup has its own `GroupId` and an immutable parent `GroupId` in v0.1;
- each admitted slug is validated and bounded before aggregate creation;
- a group's canonical path is derived from its immutable ancestor slugs and its own slug;
- the canonical path is immutable routing and display data in v0.1, never aggregate identity, authorization identity, permission scope identity, or hosted-storage identity; and
- a path is resolved to `GroupId` or stable repository UUID before authorization or storage access.

The model permits arbitrary nesting: it has no business-defined fixed depth. That does not permit unbounded input, work, or response materialization. Slugs, resulting paths, commands, queries, and returned collections must have explicit validated bounds in synchronized executable requirements. This ADR deliberately selects no numeric slug, path, depth, or page bound.

A parent group's direct children use one shared sibling slug namespace. A child group and a repository cannot reserve the same admitted slug under the same stable parent scope. Namespace Catalog enforces that cross-kind uniqueness with one durable reservation in the same SQLite transaction that creates the corresponding catalog identity. The installation root uses the same rule for root groups. No silent normalization, renaming, or type-based fallback resolves a conflict.

Group rename, move, and delete are absent in v0.1. Therefore admitted group slugs, parent IDs, and derived paths are immutable for this release. **This stable-identity plus immutable-derived-path decision supersedes any implication in AC-T6 that v0.1 must implement mutable slugs, moves, or redirects.** Stable `GroupId` is retained so a later, separately accepted lifecycle can introduce such behavior without changing authorization identity.

### Make vanilla an explicit no-governance repository kind

Add the explicit closed domain kind `RepositoryKind.VANILLA`. A Java `enum` is appropriate because repository-kind routing is finite and must be exhaustive in v0.1. `VANILLA` is a positive, intentional no-governance mode, not `null`, a missing binding, a failed profile lookup, a corrupt governance record, a temporary bootstrap bypass, or a fallback from governed creation.

A catalog repository is an aggregate root identified by its existing stable repository UUID. Its v0.1 consistency boundary owns its immutable parent `GroupId`, admitted slug, immutable `RepositoryKind`, and current `READY` or `RECOVERY_REQUIRED` catalog state. It does not own Identity and Access grants or Git objects and refs. The creation application service is therefore a process manager across the parent group's sibling reservation, the repository catalog aggregate, Identity and Access grants, and Git Repository Service provisioning; those authorities do not become one cross-store aggregate.

For a `VANILLA` repository:

- no profile family, profile version, semantic hash, binding revision, lifetime family, Governance Git document, governance state, conformance query, policy query, or governance projection is created or read;
- direct current repository grants and non-disableable platform, transport, path, object/ref, and protocol safety rules still apply;
- the v0.1 SPA and API emit no Governance, Policy, or pull-request link; and
- v0.1 offers no conversion to or from a governed repository kind.

For a governed repository, the accepted contracts remain unchanged: deliberate exact profile selection, immutable version and semantic-hash binding, fail-closed authority verification, profile bootstrap, same-family upgrade rules, and the separately planned fenced family migration continue to apply.

**This decision scopes AC-T14's “every repository selects a profile” language to governed repositories. `RepositoryKind.VANILLA` is the approved exception and deliberately has no profile, binding, or governance query.** A missing or corrupt governed binding never reclassifies a repository as `VANILLA`.

This ADR does not rewrite, republish, reinterpret, migrate, or supersede any governance artifact. In particular:

- frozen v1 and v2 policy schemas, compilers, codecs, source bytes, published profile tuples, and semantic hashes remain immutable;
- the v3 target identities `magrathea.repository-governance.policy/v3`, `magrathea.repository-governance.compiler/v3`, and `magrathea:git-flow@2.0.0` retain the exact role and checks accepted by ADR 0016;
- private Governance Git remains authoritative only for governed profile versions and bindings under ADR 0009; and
- ADR 0010 remains the planned post-R1 governed-family migration decision and is not invoked by vanilla creation.

### Authenticate and authorize every online creation

Every protected online creation request validates the current LOCAL bearer token, resolves the immutable administrator UUID, and reauthorizes the command against current server state at execution time. A browser-held principal name, namespace path, prior page, cached link, or previously emitted capability is not authorization evidence.

- Root-group creation is administrator-only and is authorized against the installation root scope.
- Subgroup creation is authorized using the stable parent `GroupId`.
- Repository creation is authorized using the stable parent `GroupId`.
- An inbound canonical route may locate a parent, but the application command and authorization port use the resolved `GroupId`, not that route.
- Capability links are current advisory affordances. Following a link always repeats authentication, resolution, validation, and execution-time authorization.

### Create vanilla repositories through a durable forward-only protocol

Online vanilla repository creation accepts the immutable current principal UUID, stable parent `GroupId`, validated repository slug, explicit `RepositoryKind.VANILLA`, and a UUID idempotency key. The key is bound to the complete immutable request facts. The same key with different facts fails as a conflict without another effect.

The creation protocol is:

1. Reauthenticate and reauthorize the current principal, validate all domain values, and resolve the stable parent before any Git or filesystem work.
2. In one short SQLite transaction, atomically acquire the shared sibling slug reservation, allocate and persist the stable repository UUID in safe non-ready state `RECOVERY_REQUIRED`, grant the creator direct `REPOSITORY_READ` and `REPOSITORY_PUSH`, and append the application creation WAL/idempotency record. No Git or filesystem work occurs inside that transaction.
3. Provision or verify one compatible bare hosted repository using only the stable repository UUID as storage identity. The canonical path is not part of the storage location. Blocking Git and filesystem work runs on its explicit bounded scheduler.
4. In a later short SQLite transaction, record the exact successful result and advance to `READY` only after compatible hosted storage and required metadata and grants have been verified.
5. If provisioning or completion cannot be verified, retain `RECOVERY_REQUIRED`, the same repository UUID, slug reservation, grants, and operation record, and perform no compensating delete or identity replacement.
6. A startup and scheduled reconciler retries only the exact durable plan and advances it forward from `RECOVERY_REQUIRED` to the verified `READY` result. Ambiguity remains `RECOVERY_REQUIRED` for operator-visible handling; it is never represented as success.

A same-key, same-facts replay in `RECOVERY_REQUIRED` returns the same recorded recovery result for the same repository UUID and performs no duplicate effect. Once `READY` is recorded, every same-key, same-facts replay returns the exact recorded successful application result and performs no duplicate reservation, grant, repository, or Git effect. Concurrent different-key attempts for the same sibling slug are serialized by the SQLite reservation constraint; at most one can acquire it. SQLite busy or unavailable outcomes, fingerprint conflicts, invalid state, and authorization failure are typed and mapped safely through RFC 9457.

This protocol is a recoverable local saga. It does not claim a distributed transaction across SQLite and bare Git storage. The application WAL/idempotency rows are not domain events, the catalog is not rebuilt by replaying them, and this decision does not select event sourcing or a transactional outbox.

### Classify persistence and keep domain and reactive boundaries pure

| Durable or derived component                                                                               | Architectural role                                                                                                                |
| ---------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| Group and repository catalog rows, including stable IDs, parent IDs, kind, route data, and lifecycle state | Aggrecheck/current-state repository in SQLite.                                                                                     |
| Shared child-group/repository slug reservations                                                            | Current-state uniqueness and reservation records in SQLite, not an event stream.                                                  |
| Vanilla creation intents, idempotency facts, exact results, and reconciliation progress                    | WAL/idempotency store in SQLite.                                                                                                  |
| Current principal, SSH-key mapping, and direct repository grants                                           | Identity and Access current-state repositories in SQLite.                                                                         |
| Security and operation audit records where required                                                        | Append-only audit-evidence store; audit is not aggregate state or event sourcing.                                                 |
| Hosted bare repository objects and refs                                                                    | Git Repository Service authority, addressed by stable repository UUID; not application metadata and not an aggregate event store. |
| Group navigation and repository page models                                                                | Bounded on-demand or rebuildable projections, never identity or write authority.                                                  |
| Governance Git profiles and binding revisions                                                              | Existing governed-only immutable document store under ADR 0009; untouched and unqueried for `VANILLA`.                            |

Pure domain code owns `GroupId`, admitted slugs, `RepositoryKind`, aggregate invariants, state transitions, idempotency compatibility, and typed outcomes. It depends on neither Reactor, Jackson, HAL, RFC 9457, JDBC, SQLite, JGit, filesystem APIs, nor frontend types. Application ports translate pure values to persistence and Git collaborations. Infrastructure owns schema/serialization codecs and verifies lossless versioned translation. Web adapters alone map application results to HAL or problem representations.

One creation command naturally produces one result or one typed failure (`Mono`). One group-navigation request produces one bounded page containing breadcrumbs and immediate children. One repository-page request produces one immutable captured-commit read model. There is one subscription at the inbound boundary; production code does not internally `subscribe` or `block`, and it emits no partial mutable result. JDBC, JGit, filesystem, key, and other blocking or bounded-CPU work remains behind dedicated bounded schedulers, never on a WebFlux event-loop thread.

### Return bounded navigation and one exact repository snapshot

A group representation contains:

- breadcrumbs from the visible root to the current group;
- only the current group's immediate child groups and immediate repositories, in bounded materialized pages;
- stable identities and canonical routes for navigation and display; and
- only capability links that the current principal may presently attempt.

It never embeds an arbitrary-depth descendant tree. A client reaches deeper groups by following links one level at a time. Link omission does not replace server-side authorization.

A repository read resolves the canonical route to stable repository UUID, performs current `REPOSITORY_READ` authorization, and then captures one exact commit. Tree entries, README content, and bounded all-parent history for that page are read from that captured commit, not from a later value of `HEAD` or another mutable ref. Every result identifies the captured commit and states its bounded completeness where applicable.

The initial README is data, not active presentation: the API preserves it under the defined bounded text contract, and the SPA renders it as escaped plain text through a text node or equivalent safe primitive. It performs no Markdown rendering, HTML interpretation, script execution, remote asset loading, or raw `innerHTML` insertion.

### Keep the browser credential ephemeral and SSH identity consistent

The same-origin SPA obtains the short-lived LOCAL bearer token through the discovered login affordance and retains it only in JavaScript process memory. It sends the token only as the Authorization bearer credential for protected API requests. It writes no token to `localStorage`, `sessionStorage`, IndexedDB, cookies, URLs, service-worker caches, or any other durable browser/session store, and it receives no refresh token. Reloading or closing the page loses the credential and requires login again.

Besides the required HAL `self` link, anonymous `/api` discovery exposes only the login affordance needed to begin that flow. It does not disclose groups, repositories, administration operations, catalog state, or authenticated capability links.

The restricted SSH endpoint remains a separate protocol listener. It accepts only the fixed transport username `git` and an enrolled active public key. Every accepted v0.1 key maps to the same immutable LOCAL administrator UUID used by the SPA; the SSH username, key comment, login name, and canonical repository path are not authorization identity. Repository routes are resolved to stable repository UUID before current direct read or push authorization and UUID-only hosted storage access.

The packaged OS-local CLI is the v0.1 enrollment and safe-output boundary for that key mapping. Its exact syntax and output contract require executable requirements before implementation. There is no online key-management UI in v0.1.

### Treat exclusions as release scope, not architecture removal

The following are excluded from the v0.1 release claim:

| v0.1 exclusion                                                                                           | Architecture retained                                                                                                                                                                                                               |
| -------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| OIDC runtime and multi-user collaboration                                                                | ADR 0012's OIDC resource-server mode and the broader immutable-principal model remain accepted; they are not removed or deprecated. The v0.1 release configuration and browser journey use only `LOCAL` and its sole administrator. |
| Group rename, move, delete, and redirects                                                                | Stable `GroupId` and path-independent authorization are retained so a later decision can add lifecycle behavior and migration safely.                                                                                               |
| Governance, Policy, and pull-request links or operations for `VANILLA` repositories                      | Repository Governance, governed profile selection, Governance Git, Code Review, and governed pull-request architecture remain separate and unchanged. They are simply not vanilla capabilities or v0.1 graphical release checks.     |
| Graphical governed-repository creation or conversion between repository kinds                            | Existing governed behavior and frozen identities remain available to their owning architecture; this release neither removes them nor treats vanilla as a governed fallback.                                                        |
| SSH key-management UI                                                                                    | Offline packaged CLI enrollment/output remains the release boundary; future online management requires its own security behavior and evidence.                                                                                      |
| Markdown or HTML README rendering                                                                        | Exact captured-commit README access remains, rendered as escaped plain text initially.                                                                                                                                              |
| Durable browser token storage, browser/server session, cookie authentication, refresh, or silent renewal | Per-request stateless LOCAL bearer validation remains the accepted security boundary.                                                                                                                                               |
| A distributed transaction, event sourcing, or an event-replayed catalog                                  | SQLite current state plus a creation WAL/idempotency store and forward reconciliation remain the selected local protocol.                                                                                                           |
| An unbounded recursive group-tree response                                                               | Arbitrary-depth domain nesting remains supported through bounded one-level navigation.                                                                                                                                              |

## Consequences

The release has one understandable product path: one local administrator can authenticate, organize an arbitrary-depth namespace, create a deliberately ungoverned repository, browse one exact Git snapshot, and use standard restricted SSH Git. The scope is small enough to validate as a real packaged browser journey while still using stable identities and durable recovery semantics.

Stable `GroupId` and repository UUIDs prevent routes from becoming authorization or storage authority. The shared sibling reservation avoids ambiguous child links and future cross-kind collisions. Immutability of v0.1 group paths reduces lifecycle and redirect complexity, but operators cannot repair naming mistakes through an online rename, move, or delete operation.

Explicit `RepositoryKind.VANILLA` makes the absence of governance intentional and testable. It also requires strict separation: an accidental Governance Git lookup on a vanilla path is an architecture defect, while missing governed authority must continue to fail closed rather than degrade to vanilla behavior.

The creation protocol adds durable idempotency, recovery state, and reconciliation work. A storage failure can leave a visible `RECOVERY_REQUIRED` repository until forward recovery succeeds. This is preferable to duplicate identities, silent rollback, or a false cross-store atomicity claim.

Memory-only browser tokens reduce persistence risk but make page reloads require another login. Plain-text README rendering is safe and deterministic but intentionally less capable than Markdown. One-level group representations bound server and browser work but require clients to follow links for deeper navigation.

The release remains single-node and single-administrator. It does not establish multi-user authorization semantics, OIDC browser login, high availability, broader governed-push completion, or production readiness beyond the evidence checks explicitly passed for v0.1.

## Alternatives Considered

- Delay the first graphical release until the complete governed, pull-request, OIDC, and multi-user experience is ready: rejected because a coherent local vanilla path can deliver value without weakening or waiting for those separate architectures.
- Represent vanilla as a missing profile, `null` binding, classic profile, or failed governance lookup: rejected because each form conflates intentional no-governance behavior with governed authority failure or changes the meaning of an immutable profile.
- Apply AC-T14 literally to vanilla repositories: rejected because it contradicts the approved no-governance mode and would add profile, binding, bootstrap, and query behavior that vanilla deliberately excludes.
- Treat canonical group paths as aggregate, authorization, or storage identity: rejected because future lifecycle change, route ambiguity, and path handling would alter security and persistence identity.
- Require rename or move in v0.1 merely because stable identity permits it: rejected because identity independence is an enabling invariant, not a mandate to expose lifecycle operations in the first release.
- Give child groups and repositories separate sibling slug namespaces: rejected because the same visible route could then identify two different child kinds.
- Provision bare repositories from canonical paths: rejected because storage identity must remain stable and UUID-only.
- Hold SQLite open while provisioning Git storage or claim one cross-store transaction: rejected because JDBC and filesystem/Git authorities have no shared transaction and blocking Git work does not belong in a database transaction.
- Use event sourcing for creation recovery: rejected because aggregate current state plus a purpose-specific WAL/idempotency record and forward reconciler meet the local failure model without a domain event stream.
- Return a complete recursive namespace tree: rejected because arbitrary-depth materialization is unbounded and unnecessary for link-driven navigation.
- Persist the browser token or add a cookie session/refresh flow for convenience: rejected because it expands the first release's credential and session attack surface and conflicts with the accepted stateless LOCAL boundary.
- Render README Markdown or HTML initially: rejected because a safe, exact, escaped text presentation is sufficient for the first release and avoids an additional active-content boundary.
- Add an online SSH-key management screen: deferred because key lifecycle, disclosure, authorization, revocation, and recovery need a separate browser-security contract; the offline operator boundary is sufficient for v0.1.

## Migration

Migration of legacy path-keyed namespace data is **planned, forward-only, and not implemented by this ADR**. No current database is presumed safe merely because its paths are syntactically valid.

Before enabling online v0.1 writes, a versioned migration must:

1. Inventory and back up the SQLite database and verify that every legacy group path has one unambiguous parent and admitted slug. Invalid, ambiguous, or colliding data blocks migration for operator review; it is not silently normalized, renamed, moved, deleted, or converted.
2. Add nullable stable UUID group-ID and parent-group-ID storage alongside the legacy path-keyed shape. Assign and persist exactly one UUID to every legacy group. The UUID is never derived from the path and must remain unchanged on migration restart.
3. Backfill parent references, group-scoped permissions, repository parent references, and other group foreign keys to stable `GroupId` values. Canonical paths remain immutable routing/display data and must not remain the authorization key.
4. Add a shared sibling slug-reservation structure keyed by stable parent namespace scope plus admitted slug and identifying the child group or repository target. Backfill reservations for **both** existing child groups and repositories before admitting new writes.
5. Detect legacy cross-kind sibling collisions explicitly. A child group and repository with the same admitted slug under one parent block enforcement until an operator-approved remediation exists; the migration does not choose a winner.
6. Backfill repository kind only from unambiguous authoritative facts. An explicitly ungoverned legacy repository may become `VANILLA`; a repository with a valid governed binding remains governed. Missing, corrupt, or ambiguous governed authority never implies `VANILLA` and blocks migration for review.
7. Validate UUID uniqueness, parent integrity, acyclic ancestry, unchanged canonical paths, complete reservation coverage, cross-kind uniqueness, stable permission targets, repository-kind consistency, and governed profile/binding identity before making the new IDs and constraints mandatory.
8. Switch reads, authorization, creation, and hosted-storage collaboration to stable IDs, then enforce non-null, foreign-key, and shared-reservation constraints in a forward schema version. Retain only explicitly documented compatibility reads needed during the bounded rollout; new writes never return to path-keyed identity.

The migration is restartable and records its own bounded progress, but it is not an aggregate event stream. There is no automatic down-migration after new-ID writes begin. Recovery uses the verified pre-migration backup or continues forward under an operator runbook. Migration fixtures must prove that governed repository bindings, frozen profile identities and hashes, Git objects/refs, canonical routes, permissions, and vanilla repository UUIDs remain unchanged except for the new stable group references and reservations.

## Validation

### ADR and document validation

Document validation for this decision is separate from product validation. It must confirm that:

- `0017` is the next sequential ADR and the only new project artifact;
- the title, `Accepted` lifecycle status, and implementation/release non-claims are internally consistent;
- the required Context, Decision, Consequences, Alternatives Considered, Migration, and Validation sections are present;
- AC-T6 and AC-T14 are resolved explicitly without changing governed history;
- all relative Markdown links resolve, Markdown structure is parseable, and no forbidden ADR framing is present; and
- `git diff --check` reports no whitespace errors.

Checked on 2026-08-02: the repository's installed Prettier, a Python standard-library Markdown/relative-link checker, sequential-number and single-path checks, and the untracked-file equivalent of `git diff --check` all passed. The diff contains only this new ADR.

Passing these checks establishes only a coherent accepted decision record. It supplies no implementation, migration, browser, SSH, packaging, or release evidence.

### Future implementation checks

Implementation must begin from synchronized executable requirements and meaningful RED evidence. Story BDD is required for online creation, authorization, idempotent replay, concurrency, recovery, migration, API disclosure, same-origin browser behavior, SSH identity, production packaging, restart, and release journeys. Focused javaspec behavior is appropriate for pure `GroupId`, admitted-slug, shared-reservation, `RepositoryKind`, aggregate invariant, idempotency-compatibility, and state-transition rules. No purpose may be duplicated between the two modes.

At minimum, implementation evidence must demonstrate:

- stable UUID group creation and path-to-ID resolution before every authorization decision;
- root administrator authorization and stable-parent-`GroupId` subgroup/repository authorization, including execution-time revocation or stale-affordance denial;
- atomic cross-kind sibling reservation under concurrent group/repository attempts without invented fallback naming;
- UUID-key exact-result replay, conflicting-fingerprint rejection, UUID-only provisioning, direct creator grants, `READY`, `RECOVERY_REQUIRED`, restart, crash points, and forward reconciliation through real file-backed SQLite and bare Git storage;
- zero profile, binding, Governance Git, policy, conformance, or governance-projection calls for every vanilla creation, read, UI, and SSH journey, plus regression evidence that governed repositories retain their exact frozen behavior and fail-closed authority rules;
- bounded one-level group representations with breadcrumbs, immediate children, current capability links, concealment, and no recursive tree;
- one captured exact commit shared by tree, escaped plain-text README, and bounded history even when a ref moves concurrently;
- anonymous login-only discovery, stateless LOCAL bearer admission, memory-only browser token handling, no credential cookie or browser persistence, and login again after reload;
- offline key enrollment/output mapped to the same immutable LOCAL administrator UUID and restricted SSH Git using current stable-UUID direct grants;
- a production-built SPA served by the packaged application on the API origin, with no development-server, mock-service, or hardcoded-result dependency;
- forward-only migration from representative legacy path-keyed databases, including restart, collision refusal, preserved governed identities, and backup/restore rehearsal; and
- affected frontend, Maven reactor, security, packaging, restart, and external Git regression checks with current artifacts and exact commands recorded.

### Hard release checks

**A real-browser end-to-end test against the packaged production bundle is a hard check for any v0.1 release claim.** It must exercise anonymous login-only discovery, LOCAL login, memory-only bearer use, root and nested group creation, online vanilla repository creation, bounded group navigation, exact-snapshot repository browsing, escaped plain-text README presentation, absent Governance/Policy/pull-request links, and credential loss followed by login after page reload. Browser automation against a development server, mocked API, component mount, or static screenshot does not satisfy this check.

A separate external standard-Git end-to-end test must use an offline-enrolled key for the same immutable administrator UUID and cross the production restricted SSH listener to the online-created UUID-backed repository. Persistence/restart and a controlled creation-recovery scenario must also pass against the release artifact.

Only when those hard checks and all requirement-owned implementation, migration, security, packaging, and regression checks are current may release evidence say `implemented-and-validated` and identify a release artifact. Until then, the honest states are `partial`, `implemented-not-e2e-validated`, `planned`, or `not-implemented` at their exact boundaries.

## Related Requirements

The following current living-documentation sources are related baselines, not complete evidence for this ADR. They require kind-specific and v0.1 synchronization before implementation claims:

- [Nested groups and inherited permissions](../../src/test/resources/features/nested-groups-and-inherited-permissions.feature)
- [Repository creation and browsing](../../src/test/resources/features/repository-creation-and-browsing.feature)
- [Vanilla Git over restricted SSH](../../src/test/resources/features/vanilla-git-over-ssh.feature)
- [REST HAL API and safe problems](../../src/test/resources/features/rest-hal-api-and-safe-problems.feature)
- [Stateless LOCAL and OIDC security](../../src/test/resources/features/stateless-local-and-oidc-security.feature)
- [Original familiar web navigation](../../src/test/resources/features/github-familiar-original-web-navigation.feature)

## Related ADRs

- [ADR 0002 — Organize the initial system as co-deployed bounded contexts](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0003 — Isolate synchronous repository work from reactive orchestration](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004 — Separate metadata authority from Git object and ref authority](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005 — Restrict SSH to public-key Git service dispatch](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0006 — Embed a Java SSH endpoint](0006-embed-java-ssh-endpoint.md)
- [ADR 0007 — Apply pragmatic CQRS over one metadata store](0007-apply-pragmatic-cqrs-over-one-metadata-store.md)
- [ADR 0008 — Adopt declarative repository governance profiles](0008-evaluate-optional-repository-git-flow-governance.md)
- [ADR 0009 — Persist Repository Governance authority in a private local Git store](0009-persist-repository-governance-in-private-local-git.md)
- [ADR 0010 — Use a durable mutation fence for recoverable cross-store migration](0010-use-durable-mutation-fence-for-recoverable-cross-store-migration.md)
- [ADR 0011 — Adopt a strict WebFlux hypermedia and problem transport boundary](0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md)
- [ADR 0012 — Select one stateless LOCAL or OIDC security mode](0012-select-one-stateless-local-or-oidc-security-mode.md)
- [ADR 0013 — Enroll and recover the local administrator offline](0013-enroll-and-recover-the-local-administrator-offline.md)
- [ADR 0016 — Unify Repository Governance around a capability-complete, workflow-neutral policy model](0016-unify-repository-governance-around-a-capability-complete-workflow-neutral-policy-model.md)
