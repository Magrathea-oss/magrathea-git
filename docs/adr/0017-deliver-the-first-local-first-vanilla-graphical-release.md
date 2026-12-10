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
4. The administrator can navigate bounded group pages using breadcrumbs, immediate child groups, immediate child repositories, and current capability links.
5. The administrator can open a repository page whose tree, README, and bounded history are all anchored to one captured exact commit. The initial README presentation is escaped plain text.
6. A public key enrolled through the packaged offline operator boundary maps to that same immutable administrator UUID. A standard Git client can use the accepted restricted SSH service for the created repository under the existing fixed-`git` transport and platform-safety decisions.
7. Durable metadata, grants, idempotency results, hosted Git data, and recovery state survive process restart, and incomplete online repository creation is handled by forward reconciliation.
8. The complete real-browser journey passes against the production bundle, and the separately required external Git client journey passes against the production restricted SSH endpoint.

These conditions define the release claim. Individually implemented components do not.

[REQ-SSH-SVC-012](../reports/open-development-web-access.md#verify-the-rootless-container-bridge) verifies trusted HTTPS, stable SSH identity, retained creation results and native Git across rootless Podman container replacement in the development posture. [REQ-WEB-283](../reports/browser-catalog-bearer.md#sign-in-to-the-packaged-local-browser) verifies actual LOCAL sign-in, current-grant catalog creation, the native Git push, and exact-commit reopening after process restart. [REQ-WEB-284](../reports/browser-catalog-bearer.md#recover-an-interrupted-packaged-local-creation) verifies controlled hosted storage failure in the same LOCAL workflow. After process replacement, startup completes the exact pending creation before the browser replays the original command and native Git publishes a commit. The current packaged test also verifies bounded catalog navigation, one consistent Code snapshot when native Git moves the default branch during loading, literal README rendering, and omitted Code Review navigation for the new VANILLA repository. The first graphical release remains planned pending the full historical source set, deployment qualification and other release checks. [Packaged snapshot verification](../reports/browser-catalog-bearer.md#keep-one-code-snapshot-while-native-git-advances).

[REQ-WEB-300](../reports/historical-graphical-cutover.md) runs the same packaged artifact through stopped restore, migration of both historical repository kinds, no-login browsing, LOCAL sign-in and another process restart. Native Git publishes to the same restored UUID and to a new VANILLA sibling. The second restart retains both histories, the exact creation result and the retained backup. This is integrated release evidence for the isolated fixture.

The same cutover story now runs in the rootless production image. The image supplies the stopped operator commands and each runtime generation. The restored copy is mounted into replacement containers, with trusted HTTPS for Chromium and a pinned SSH host identity for native Git. [Integrated image cutover evidence](../reports/historical-graphical-cutover.md#run-the-same-cutover-in-the-production-image).

The production image gives JGit a private container-local directory for measured filesystem attributes. The bridge journey verifies the generated file before and after container replacement while preserving the durable installation and native Git history. [JGit runtime evidence](../reports/open-development-web-access.md#record-jgit-filesystem-attributes).

The same `REQ-WEB-284` story runs on the rootless production image over trusted HTTPS and strict native SSH. It recovers the retained LOCAL creation and captured Code snapshot on an owner-only bind mount after replacing the interrupted container. The same image passes `REQ-SSH-SVC-012` in the no-login development posture. [LOCAL image and no-login bridge evidence](../reports/browser-catalog-bearer.md#recover-in-the-production-image-over-trusted-https-and-ssh).

An isolated rehearsal on the target Docker Engine verified seven historical hosted stores, three admissions with exact replay, and no-login and LOCAL HTTPS and SSH access for a new test repository. Historical grant checks matched the observed denial for the tested administrator on the populated historical repository. Release gates still include completing the remaining external imports and qualifying the live deployment. [Homelab cutover evidence](../reports/historical-graphical-cutover.md#rehearse-three-historical-installations-on-homelab-docker-engine) · [External source register](../reports/external-git-import-inventory.md#observe-the-live-llvm-ref-map).

The target Docker Engine also passed an isolated interrupted LOCAL creation probe. After `SIGKILL`, the replacement completed the exact retained command before Chromium retried. The replay returned the original receipt and native Git verified two commits published to the recovered UUID. [Homelab recovery evidence](../reports/browser-catalog-bearer.md#verify-interrupted-local-creation-on-homelab-docker-engine).

The earlier OCI candidate used the exact packaged executable for the historical cutover, LOCAL creation recovery, and restricted native Git bridge suites. On a copy of the homelab import rehearsal, it verified the same LOCAL and SSH principal, both historical histories, a new authorized VANILLA creation and exact replay, and the retained captured commit after replacement. [LOCAL candidate evidence](../reports/historical-graphical-cutover.md#qualify-the-current-local-candidate-on-copied-historical-data).

The updated offline candidate reran the historical cutover, LOCAL creation recovery and restricted Git bridge scenarios. Its checksummed archive restored the verified image configuration, layer hashes and executable in a clean local rootless Podman store. [Updated candidate evidence](../reports/historical-graphical-cutover.md#package-the-keyboard-verified-candidate).

The catalog pagination candidate passed the current packaged LOCAL browser, interrupted creation, historical cutover and restricted Git checks. The same image opened 151 archives on an isolated homelab volume and followed the bounded catalog continuation. That trial included the exact recovery of archive 004 and archive 150's detached HEAD with zero named refs and verified complete history. Docker also verified the stopped replacement configuration with a separate volume. [Current candidate evidence](../reports/historical-graphical-cutover.md#qualify-the-catalog-pagination-candidate-against-the-release-checks) · [Detached archive trial](../reports/external-git-import-inventory.md#rehearse-archive-150-with-its-original-detached-head).

The hosted shallow candidate repeats the 151-archive trial with archive 150's original shallow Git store. Protocol v0 and v2 preserve its exact detached HEAD, zero named refs, one-commit boundary and original objects. [Hosted shallow candidate](../reports/historical-graphical-cutover.md#qualify-the-hosted-shallow-archive-candidate).

The same candidate served all 153 archive entries on an isolated installation after reconstructing the original unborn Git state of 097 and 147. A separate snapshot recovery verifies 147's missing objects under the same shallow boundary without adding named refs. [Original-source matrix](../reports/external-git-import-inventory.md#rehearse-all-153-archives-with-the-original-unborn-references) · [Archived snapshot recovery](../reports/external-git-import-inventory.md#complete-the-archived-snapshots-without-adding-named-references).

The pre-activation audit confirmed 150 catalog UUIDs and located three vacant names under existing Groups. On 2026-12-02 the homelab activated the working volume and passed the full 153-archive gate, LOCAL browser qualification and native Git SSH checks. The previous installation remains available offline for recovery. [Catalog preflight](../reports/external-git-import-inventory.md#verify-catalog-destinations-before-live-publication) · [Live publication](../reports/stopped-installation-restore.md#activate-the-verified-working-volume).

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

An exactly provisioned legacy repository can await creation of its web namespace. With no matching stable parent, the Namespace Catalog detail port emits no projection. Inherited permissions require an existing stable parent and direct repository grants retain their meaning. An authoritative repository with a missing parent, ambiguous matches or inconsistent provisioning evidence still fails through the integrity boundary. Native SSH continues to use the existing repository identity and its current direct grants. [REQ-WEB-286 evidence](../reports/open-development-web-access.md#open-an-offline-repository-after-creating-its-web-namespace).

New subgroups and online VANILLA creation share the stable parent/name reservation. The subgroup transaction also retains its route-keyed compatibility entry. Stopped-service provisioning resolves the legacy parent route to check stable occupancy before claiming the name. [REQ-WEB-281 verifies the no-login installation and native Git path](../reports/open-development-web-access.md#browse-an-offline-provisioned-repository).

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
| Group and repository catalog rows, including stable IDs, parent IDs, kind, route data, and lifecycle state | Aggregate/current-state repository in SQLite.                                                                                     |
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

The overall migration of legacy path-keyed namespace data is **partial and forward-only**. The packaged stopped command migrates an existing path-keyed Group-grant authority when each scope already has an exact stable Group ID. The stopped backup-and-restore rehearsal verifies this scoped migration, retained committed WAL, and the former hosted layout across a separate executable process. The packaged legacy Group command can also assign missing UUIDs, retain exact parent links, reserve Group sibling names and convert existing grants in one transaction. The executable tests verify stopped restore, stable Group identity on retry, and native clone and push to the original hosted repository. The stopped historical repository command verifies kind and readiness for a selected UUID and records the exact admission without creating an online WAL receipt. Packaged evidence covers a retained VANILLA repository and a verified governed repository. A stopped read-only inventory checks bounded UUID pages against the same catalog and external authorities. Full historical-data inventory execution and admission remain planned. [Historical repository admission](../reports/historical-repository-admission.md) · [Stopped restore evidence](../reports/stopped-installation-restore.md) · [Packaged Group migration](../reports/legacy-group-migration.md).

External Git sources have a separate operator preflight for staged native bundles. It records advertised refs and direct object IDs, transfer size, format and header prerequisites. Standalone payload verification indexes the staged bundle in a disposable native Git repository, verifies the advertised refs together and their direct objects, and reports its exact SHA-256 in UTF-8. A packaged no-login rehearsal transfers a verified external bundle through native one-ref SSH pushes, resumes after restart and verifies the original symbolic default and reachable Git objects in a fresh clone. The full external source-set execution remains release work. [External Git bundle inventory](../reports/external-git-import-inventory.md).

The VANILLA transfer planner compares a verified bundle digest with the native destination advertisement. It lists missing refs with exact OIDs and blocks on divergent or unexpected refs. The no-login rehearsal uses this plan to resume native expected-absent pushes after restart. [Native transfer planning](../reports/external-git-import-inventory.md#plan-the-remaining-native-refs).

The operator transfer runner applies that plan with a native Git client and obtains a fresh native ref observation before reporting completion. The no-login rehearsal interrupts the second push, resumes the remaining exact refs after restart, and blocks a separate divergent destination before receive-pack. [Native transfer execution](../reports/external-git-import-inventory.md#run-the-native-transfer).

A native push deadline aborts the local command group and gives the operator a specific timeout diagnostic. Git owns the publication outcome. On retry the runner obtains fresh native refs, preserves exact matching refs, and publishes only the missing refs. [Timeout and restart evidence](../reports/external-git-import-inventory.md#resume-after-a-native-push-timeout).

The SSH address appends one transport suffix to the exact Namespace Catalog route. A VANILLA repository named `upstream-objects.git` is advertised as `upstream-objects.git.git`. SSH Transport removes one suffix when it parses the incoming Git command and resolves the preserved catalog route before authorizing the stable repository identity. [Packaged native Git evidence](../reports/repository-first-push.md#keep-suffixed-repository-names-distinct-over-ssh).

At the runtime storage boundary, the listener checks ownership and node type over the shared installation tree and verifies owner-only permissions after the request. On Unix it repairs entries with a different exact mode, including unexpected special permission bits. [Packaged Git and filesystem evidence](../reports/repository-first-push.md#repair-only-drifted-ssh-runtime-permissions).

The startup validation and runtime repair consume the full filesystem walk incrementally. A constrained JVM exercises the production layout with 196,608 private files, exact mode repair, and symbolic-link refusal. [Constrained JVM evidence](../reports/repository-first-push.md#validate-a-large-ssh-installation-with-bounded-heap).

An ordered manifest preflights all selected destinations before publishing any ref and rechecks each destination at execution. On the updated candidate, the isolated sixteen-repository rehearsal resumed from native refs after an interruption and passed an independent Git ref and object comparison. The actual source set expanded to 153 archives. On 2026-11-30, 142 had reached their recorded completion states on the homelab, including 34 with a symbolic default limitation and three empty stores. Exact recovery staged the original six refs and verified reachable Git objects for archive 004. [Candidate manifest evidence](../reports/external-git-import-inventory.md#recheck-native-import-on-the-v01-candidate) · [Live import evidence](../reports/external-git-import-inventory.md#observe-the-live-llvm-ref-map) · [Archive 004 recovery](../reports/external-git-import-inventory.md#recover-the-exact-git-source-for-archive-004).

The read-only gate verifies stable catalog identities, creation receipts, native Git metadata and referenced objects for all 153 archives. The no-login development installation passed it first. The candidate passed it before and after the live homelab switch. [Publication gate evidence](../reports/external-git-import-inventory.md#verify-publication-of-the-complete-archive-collection).

The operator can inspect the same manifest without entering the apply phase. The read-only projection reports the observed Git ref state and exact default selection, preserves the prefix on a late conflict, and leaves every destination untouched. [Read-only manifest inspection](../reports/external-git-import-inventory.md#inspect-a-manifest-without-publishing).

The packaged source capture preserves the exact native direct refs, immediate symbolic HEAD target and resolved object ID with the verified bundle digest. It compares source observations before publication and refuses a changed source, a competing target or an output under native metadata. [Native source capture](../reports/external-git-import-inventory.md#capture-a-native-git-source).

The homelab captured two historical hosted repositories with the packaged command. Each private archive passed a separate native mirror restoration with exact refs, reachable objects and symbolic HEAD. The external source inventory and destination mapping remain actionable. [Historical archive evidence](../reports/external-git-import-inventory.md#archive-the-populated-historical-git-stores-on-the-homelab).

The two historical archives also passed the native manifest journey on a fresh isolated Docker Engine destination. The operational rehearsal completed only the missing second source after a replacement and performed a zero-push replay after the next replacement. It checked both exact commits in Chromium and both reachable object sets with independent native Git. [Homelab import evidence](../reports/external-git-import-inventory.md#rehearse-importing-the-two-historical-archives-on-docker-engine).

The workstation runner can restore a captured born symbolic branch for a single transfer or a manifest entry. It binds the capture to the verified bundle and the stable VANILLA detail to the advertised SSH address before publication. Git Repository owns the exact default-branch command. The workstation checks the updated symbolic HEAD and direct refs over native SSH. [Captured default restoration](../reports/external-git-import-inventory.md#restore-the-captured-default).

In LOCAL the runner reads a current bearer on stdin and follows the same
settings contract at one explicitly selected origin. Namespace Catalog
reserves current READ and direct PUSH through the Git effect under the
stable UUID. The enrolled SSH key and the native Git state still drive ref
publication and replay. [LOCAL default restoration](../reports/external-git-import-inventory.md#restore-the-captured-default-in-local).

The current candidate verified that LOCAL procedure with both historical
archives on a fresh rootless bridge installation. Both preserved Git object
sets and pinned browser revisions survived replacement and zero-push replay.
[Historical LOCAL import](../reports/external-git-import-inventory.md#rehearse-the-historical-archives-in-local-on-the-release-candidate).

The production image is an opt-in destination for the standalone transfer and sixteen-repository manifest stories. The workstation retains its own source bundle and native staging, follows the admitted settings link over trusted HTTPS, and publishes through the image's restricted SSH listener. [Rootless image import evidence](../reports/external-git-import-inventory.md#run-the-native-imports-against-the-rootless-image).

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
- atomic cross-kind sibling reservation under concurrent group/repository attempts without invented fallback naming ([REQ-WEB-301 packaged contention evidence](../reports/catalog-sibling-contention.md));
- UUID-key exact-result replay, conflicting-fingerprint rejection, UUID-only provisioning, direct creator grants, `READY`, `RECOVERY_REQUIRED`, restart, crash points, and forward reconciliation through real file-backed SQLite and bare Git storage;
- zero profile, binding, Governance Git, policy, conformance, or governance-projection calls for every vanilla creation, read, UI, and SSH journey, plus regression evidence that governed repositories retain their exact frozen behavior and fail-closed authority rules;
- bounded one-level group representations with breadcrumbs, immediate children, current capability links, concealment, and no recursive tree;
- one captured exact commit shared by tree, escaped plain-text README, and bounded history even when a ref moves concurrently;
- anonymous login-only discovery, stateless LOCAL bearer admission, memory-only browser token handling, no credential cookie or browser persistence, and login again after reload;
- offline key enrollment/output mapped to the same immutable LOCAL administrator UUID and restricted SSH Git using current stable-UUID direct grants ([REQ-WEB-287 packaged development evidence](../reports/open-development-web-access.md#enroll-the-local-administrators-ssh-key-before-the-first-push));
- a production-built SPA served by the packaged application on the API origin, with no development-server, mock-service, or hardcoded-result dependency;
- forward-only migration from representative legacy path-keyed databases, including restart, collision refusal, preserved governed identities, and backup/restore rehearsal; and
- affected frontend, Maven reactor, security, packaging, restart, and external Git regression checks with current artifacts and exact commands recorded.

### Hard release checks

**A real-browser end-to-end test against the packaged production bundle is a hard check for any v0.1 release claim.** It must exercise anonymous login-only discovery, LOCAL login, memory-only bearer use, root and nested group creation, online vanilla repository creation, bounded group navigation, exact-snapshot repository browsing, escaped plain-text README presentation, absent Governance/Policy/pull-request links, and credential loss followed by login after page reload. Browser automation against a development server, mocked API, component mount, or static screenshot does not satisfy this check.

A separate external standard-Git end-to-end test must use an offline-enrolled key for the same immutable administrator UUID and cross the production restricted SSH listener to the online-created UUID-backed repository. Persistence/restart and a controlled creation-recovery scenario must also pass against the release artifact.

Only when those hard checks and all requirement-owned implementation, migration, security, packaging, and regression checks are current may release evidence say `implemented-and-validated` and identify a release artifact. Until then, the honest states are `partial`, `implemented-not-e2e-validated`, `planned`, or `not-implemented` at their exact boundaries.

## Related Requirements

The following current living-documentation sources are related baselines, not complete evidence for this ADR. They require kind-specific and v0.1 synchronization before implementation claims:

- [Opening the exact Git source of the About excerpt](../reports/repository-profile-source.md)
- [Opening a project document heading at its captured Git commit](../reports/repository-profile-source.md#open-a-project-document-heading-at-its-git-commit)
- [Opening an oversized project document as Raw at its captured Git commit](../reports/repository-profile-source.md#open-an-oversized-project-document-as-raw)
- [Read-only language distribution from the captured default branch](../reports/repository-languages.md)
- [Current repository statistics in the development Code overview](../reports/repository-statistics.md)
- [Catalog creation instant, retry, restart and historical upgrade](../reports/repository-creation-date.md)
- [Dated hosted Git file sizes under current repository READ](../reports/hosted-repository-storage.md)
- [Authorized, paged Code Review reads through the development web](../reports/pull-request-read-boundary.md)
- [Read a PR conversation under its individual view grant](../reports/pull-request-conversation.md)
- [Same-repository review opening and recorded-commit comparison](../reports/review-opening.md)
- [PR aggregate identity and transactional comment admission](../reports/pull-request-comment-admission.md)
- [Legacy VANILLA admission under a stable parent, including refusal and retry](../reports/legacy-repository-parent-admission.md)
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

The development delivery now includes commenting on an added or removed line of the recorded pull-request diff. Desktop and mobile Chromium cover the real browser flow and stable coordinates after both branch tips move. [Delivery evidence](../reports/inline-review-comments.md).

In the development review workspace each recorded line comment now supports a discussion with paged replies, resolution and reopening. [Discussion delivery evidence](../reports/review-discussions.md).

## Commit-bound review evidence

Code Review filters approvals and checks against the proposed commits before the existing protected merge decision. The open development UI exposes those observations. A web merge action and external check ingestion remain planned. [Behavior and verification](../reports/review-evidence.md).

The explicitly acknowledged development web uses the catalog kind to bypass Governance Git for vanilla reviews. For an existing governed review it can read the declaration for the target from a verified, pinned authority. Mutation policy, strategy selection and hosted Git operations retain their own execution boundaries. [Development review requirements](../reports/review-merge-requirements.md).

## Individual file downloads in the development browser

The plain-text preview remains bounded at 4 KiB. Full and resumed attachments cross the same authorized Git read boundary, with a 32 MiB streaming ceiling. Web Experience uses the immutable blob identity for range negotiation. Raw and expanded source lines keep their 1 MiB UTF-8 bound. [Original download evidence](../reports/repository-file-download.md), [attachment resumption](../reports/repository-file-download-resume.md).

## Source line selection

Web Experience owns the one-based line selector in the canonical file location. The selected numbers refer to text read at a repository UUID, Git commit and path. The browser can change the selection over loaded bytes. Opening the link resolves access through the existing browsing application. Git continues to own the file and its historical coordinates. [Implementation evidence](../reports/repository-file-lines.md).

## Directory navigation

A Web Experience directory link carries the repository UUID, commit and Git path. Opening the link uses the stable browsing application to obtain current access and verify the returned path and immediate entries. The browser retains the original commit for parent and child links. Selecting another revision explicitly preserves the path and reloads it from Git. [Behavior and bounds](../reports/repository-directories.md).

A directory continuation identifies a position inside one captured Git tree. The stateless protocol binds the position to the repository UUID, commit, path and configured page size. Web Experience copies it into the browser link and obtains each window through the same application boundary. [Pagination evidence](../reports/repository-directories.md).

## File search

The Git Repository browsing application owns the captured commit, criteria validation and result bounds. The stateless read uses the current repository grant and scans the selected tree on the hosted read scheduler. Web Experience owns the form, statuses and canonical links to file previews. [File finder evidence](../reports/repository-file-finder.md).

Web Experience retains the submitted term and captures the current route for an explicit retry. The application applies the same grant check and bounds on every attempt. The browser drops superseded results and presents a denial without filenames. [Search recovery evidence](../reports/repository-file-finder.md#recover-a-failed-search).

## Expandable file tree

Web Experience owns the expanded branches and keyboard focus in the file tree. The canonical location carries the repository UUID and commit. Root and child pages follow the advertised tree relation using the same stable, authorized Git read boundary. [File tree evidence](../reports/repository-file-tree.md).

A transient failure offers a local retry of the root or child window using its existing cursor. A read denial from the application clears all expanded branches and cancels their pending requests. [Window recovery evidence](../reports/repository-file-tree.md#recover-a-failed-window).

## Raw file view

The Git Repository application admits original bytes under the existing file-size bound and a strict UTF-8 text check. Web Experience serves the exact bytes as a sandboxed plain-text response. The no-login shell opens the response natively. The authenticated shell uses the existing in-memory bearer to fetch it and inserts the decoded text into the page. [Raw file evidence](../reports/repository-raw-files.md).

## Source archive formats

The captured Git commit and optional directory identify the source. Stable Repository Browsing rechecks current catalog permission before its hosted read port supplies ZIP or TAR.GZ. The application verifies the requested format alongside repository, commit and tree path. Both formats share ephemeral staging within the response scope. The browser exposes each action when the authorized tree and its corresponding relation agree. [Archive scope and evidence](../reports/repository-source-archives.md).

The archive adapter delegates export selection and content to bounded native Git in a private temporary bare repository. Only the authorized hosted object database is available to the command. The captured tree supplies the export attributes. The adapter matches emitted entries to the captured source tree and applies the existing portable-path, entry-type and size limits before staging the response. [Committed archive attributes](../reports/repository-source-archives.md#apply-the-captured-git-archive-attributes).

When native Git emits a directory for a recorded gitlink, the adapter verifies the exact path and requires an empty directory entry. Git supplies the export decision from the superproject tree and its captured attributes. [Submodule export evidence](../reports/repository-source-archives.md#export-recorded-submodules).

Archive resumption uses a strong validator of the actual compressed bytes. Authorized HEAD and GET requests rebuild their staging scope. The HTTP layer resolves preconditions and single byte ranges, and the hosted adapter reads the requested window from the staged response. [Archive resumption](../reports/repository-source-archives.md#resume-an-interrupted-archive).

An archive that fails to read a required Git object reports the same unavailable snapshot outcome as Code. The hosted adapter verifies the object reported by native Git. A successful native export retains its Git-selected members, including when an excluded file is unavailable. [Source archive recovery evidence](../reports/repository-source-archives.md#recover-an-archive-with-an-unavailable-git-object).

The adapter checks successful native archive diagnostics for missing committed attributes in the requested scope. It corroborates the exact path and object in the captured tree before rejecting the staged output. An attributes warning outside the scope leaves the existing archive behavior available. [Attribute input recovery](../reports/repository-source-archives.md#require-the-captured-archive-attributes).

`REQ-WEB-023` exercises the stable-parent creation contract below two subgroup levels. The scoped reservation admits namesakes in different groups. The recorded routes resolve to their separate Git repositories after restart. [Browser and Git evidence](../reports/open-development-web-access.md#verify-deep-repository-placement).

`REQ-WEB-298` verifies that Web Experience releases the pending key only after the READY response confirms the exact stable parent, name and repository link. Namespace Catalog admits replay through current creation authorization on the stable parent and its stored request fingerprint. [Browser and Git evidence](../reports/open-development-web-access.md#retain-the-key-until-a-creation-receipt-matches).

`REQ-WEB-299` keeps a pending no-login development submission in tab-scoped session storage and restores it through the currently advertised create relation. The stored data are the POST path, resource name and idempotency key. Authenticated shells retain the memory-only credential and request lifetime. [Browser and Git evidence](../reports/open-development-web-access.md#restore-an-unconfirmed-creation-after-reload).

## Repository read recovery

The Web Experience browser owns error copy, the retry action and focus. It recognizes matching HTTP status and problem type for ref conflict and storage unavailability. The retry repeats the current Code location through the same advertised read relation. Namespace Catalog supplies the current READ grant and Git Repository remains authoritative for the read outcome. [Repository read recovery](../reports/repository-read-recovery.md).

Git Repository distinguishes an unreadable object required by a file preview or directory read from an absent path at the captured commit. Web Experience maps the typed result to a safe uncached response and repeats the same authorized selection when the operator retries. [Git object recovery evidence](../reports/repository-read-recovery.md#recover-an-unavailable-git-snapshot-object).

Raw and file attachment reads carry the same unavailable Git object outcome. An attachment preflight can report it before sending file headers. When the object is available again, the browser retries the exact file selection using the ordinary authorization and range contracts. [Pinned file recovery evidence](../reports/repository-file-download-resume.md#recover-raw-and-download-when-a-git-blob-is-unavailable).

The Git Repository history readers report the same typed failure when a required parent, tree, rename input or resolved ref target is unavailable. Stable Repository Browsing admits each request by repository UUID under current Catalog READ. File history and Commits replace the affected window with a retry action and retain the captured selection. [History object recovery](../reports/repository-file-inspection-recovery.md#recover-history-with-an-unavailable-object).

The file history application query accepts optional first-parent traversal. The hosted reader follows the first Git parent and detects renames on that lineage. The browser preserves traversal, dates and cursor in the pinned address for reload and retry. [First-parent file history](../reports/repository-file-history.md#follow-the-first-parent).

Git Repository validates caller-selected comparison endpoints before reading the required graph, trees or selected parent. A required object failure stops the admitted Compare or Commit diff. The same outcome passes through the existing stable UUID and current READ contract for the exact commit patch attachment. A comparison with a literal path still reads the data required by that scope. [Diff object recovery](../reports/repository-patch-read-recovery.md#recover-a-diff-with-an-unavailable-git-object).

Filename and code search share the bounded walk of the selected commit tree. A required subtree failure stops the selected search. Only code search reads source blobs, so a missing source blob can leave its filename searchable. Stable Repository Browsing admits each retry by the same UUID under current READ. [Search object recovery](../reports/repository-file-finder.md#recover-a-search-with-an-unavailable-git-object).

Code search admits an optional literal file or directory path on the captured commit. Git Repository scopes the bounded walk and the application checks returned paths. Web Experience links from the selected file or directory and preserves the path in the browser address. [Scoped search verification](../reports/repository-file-finder.md#search-a-literal-git-path).

The code search query carries an optional whole-word mode. Git Repository applies fixed-string matching with native Git C-locale word boundaries inside the existing bounded UTF-8 walk. Web Experience advertises the mode and carries it across the captured query address. [Whole-word search evidence](../reports/repository-file-finder.md#search-git-whole-words).

Filename search uses the same optional literal path and bounded tree walk. Web Experience starts the finder at the open directory and offers an explicit link to widen the search at the same commit and term. The application verifies the returned scope and rejects paths outside it. [Scoped filename evidence](../reports/repository-file-finder.md#find-filenames-in-a-literal-directory).

Filename search exposes 50 ranked results per page where the bounded Git tree walk completes. Continuations retain the exact commit and query. A later page requires a complete ranking before the reader collects its bounded window. The first page can indicate partial coverage when the tree walk reaches its limit. [Filename paging evidence](../reports/repository-file-finder.md#page-through-ranked-filename-results).

History search validates the supplied commit before reading the required graph and any trees or blobs selected by native Git filters. Its bounded native reader checks recognized object diagnostics before accepting candidate commits. The shared metadata traversal also protects branch feeds from incomplete history within their requested window. [History search recovery](../reports/repository-commit-search.md#recover-a-history-search-with-an-unavailable-git-object).

Reference discovery distinguishes a recorded ref from its required Git objects. Branch activity requires readable commits for matching candidates before it orders the window. Missing required tag, peeled target or default branch objects fail the corresponding authorized snapshot and retain retry at the captured cursor. [Ref object recovery](../reports/repository-read-recovery.md#recover-an-inventory-with-an-unavailable-git-ref-object).

An unqualified Code tree read treats the unavailable commit already named by Git's symbolic default as a required object failure. When initial Code could not obtain a commit, the browser uses the next authorized ref discovery to capture a single commit for the root and history. The recovery respects current READ and the active browser location. [Initial Code recovery](../reports/repository-read-recovery.md#recover-code-after-a-default-commit-becomes-readable).

Web Experience carries the recovered commit into the Commits link and the return to exact Code. The original repository Code address continues to follow the symbolic default on a fresh open. A direct or reloaded revision address uses the stable repository UUID and current READ with the exact Git commit. [Captured history navigation](../reports/repository-read-recovery.md#follow-captured-history-from-recovered-code).

When revision discovery is retryable and unqualified Code obtains a readable root, Web Experience uses the commit captured by that authorized tree read for its history request and link. A failed root still allows an independent default history read. Retrying the selector updates its choices while preserving the tree-backed commit. [Code fallback evidence](../reports/repository-read-recovery.md#keep-code-and-history-on-one-commit-during-ref-failure).

Opening default Commits while Code has no captured commit supersedes the pending Code tree and any history still tied to that load. Web Experience accepts history for the standalone destination and ignores the superseded root. Returning to default Code reopens the existing authorized tree and history path. [Delayed Code read evidence](../reports/repository-read-recovery.md#leave-code-while-the-default-root-is-loading).

Web Experience projects heading links from the captured Markdown project document. The link carries the exact Git commit and source line. Git Repository owns the file bytes, and current repository READ governs fresh access. The browser keeps the literal preview and focuses only a heading present in that document. [Project document heading verification](../reports/repository-profile-source.md#open-a-project-document-heading-at-its-git-commit).

The Markdown file source view projects a paged heading outline from its admitted text. Each heading uses the existing pinned file line address and opens the corresponding source window. Markdown source positions are mapped to Git's LF-delimited lines. [Markdown source outline verification](../reports/repository-file-lines.md#follow-a-markdown-file-heading).

## Moved and copied line attribution

Git Repository verifies the complete pinned blame query after Namespace Catalog authorizes the repository UUID. The hosted adapter uses native Git to trace moved and copied lines in an isolated, bounded read. Web Experience preserves the choice in the file address and links to the resulting historical Git line. [Traced blame evidence](../reports/repository-file-blame.md#trace-moved-and-copied-lines).

The same query carries optional whitespace-insensitive attribution. The hosted adapter passes `-w` to native Git, and the browser displays the captured source text with the returned origins. [Whitespace attribution evidence](../reports/repository-file-blame.md#ignore-whitespace-in-blame).

The immutable blame query reuses Git Repository's `CommitTraversal` choice. The hosted adapter invokes native `git blame --first-parent` when selected, and the application compares traversal with the rest of the captured query before publishing the projection. [First-parent attribution evidence](../reports/repository-file-blame.md#follow-the-first-parent-in-blame).

The hosted blame adapter checks native diagnostics before returning attribution. It withholds incomplete results when a required history input could not be read, even if the subprocess exits successfully. The browser can retry the exact window and configured options. [Blame object recovery](../reports/repository-file-inspection-recovery.md#recover-blame-with-an-unavailable-object).

## Numbered revision comparisons

Git Repository projects numbered edits for one bounded window of the two authorized immutable trees. Web Experience owns the layout choice and derives source-line links from verified ordinary-file relations. Opening a line uses the existing exact file read under current Catalog READ. [Split comparison evidence](../reports/repository-revision-comparison.md#follow-a-line-from-split-compare).

Compare can also carry a literal file or directory as a bounded Git read selection. Git Repository applies it to the authorized trees before detecting renames and copies, paging the file list or producing the patch. Stable Repository Browsing checks the returned selection before publishing it. [Path-filtered comparison evidence](../reports/repository-revision-comparison.md#compare-a-file-or-folder).

Compare can ignore whitespace in its bounded numbered text edits and line counts. Stable Repository Browsing verifies the returned comparison option as part of the selection. The complete patch continues to use the exact Git changes so it can reconstruct the head tree. [Whitespace comparison evidence](../reports/repository-revision-comparison.md#ignore-whitespace-in-compare).

The Compare query also carries the selected display context. Git Repository uses the same three- and ten-line context values as commit detail and validates the returned comparison against the entire selection. The ordinary scoped patch continues to use the effective base and head when the expanded display reaches its own byte limit. [Expanded comparison evidence](../reports/repository-revision-comparison.md#read-more-context-in-a-pinned-revision-comparison).

Commit detail also supports a whitespace-insensitive view against its selected parent or the empty tree. Git Repository builds the displayed diff from the same selected changes and derives attachment admission from the exact diff. The parent selection and whitespace mode remain in the commit address. [Commit whitespace evidence](../reports/repository-commit-inspection.md#ignore-whitespace-in-a-commit).

Commit detail now exposes file pages for the selected parent or empty tree. Git Repository orders and groups the admitted changed paths before paging, and the application verifies the returned window. A complete attachment still requires its own path and byte admission. [Commit file paging evidence](../reports/repository-commit-inspection.md#page-through-changed-files-in-a-commit).

Commit detail also accepts a literal changed-path filter. Git Repository applies the filter to the observed paths and paired renames before slicing a page. The application verifies the returned filter and where supported the browser offers the complete attachment as **Download full diff**. [Commit file filter evidence](../reports/repository-commit-inspection.md#filter-changed-files-in-a-commit).

A complete commit attachment uses the entire captured parent-relative comparison within the existing tree and serialization bounds. The admitted attachment relation remains exact from each displayed page. Git Repository uses the same bounded serializer to check availability and to serve the download. [Complete commit attachment evidence](../reports/repository-commit-inspection.md#download-the-complete-diff-across-commit-file-pages).

Compare distinguishes copy detection on changed source paths from a bounded search that also includes unchanged base-tree entries. The hosted adapter verifies the exact source path, mode and object against the captured trees. The browser carries that selection through paging and reload. The existing regular patch represents the complete comparison. [Unchanged copy evidence](../reports/repository-revision-comparison.md#find-copies-from-unchanged-files).

Commit detail uses the same bounded Git copy detection, with its selected direct parent supplying source paths. Git Repository pairs candidates before literal filtering and pagination. Stable Repository Browsing verifies the requested copy mode, and the browser retains it in the commit address. The exact patch download uses the ordinary complete tree comparison. [Commit copy evidence](../reports/repository-commit-inspection.md#inspect-git-copies-at-a-selected-commit-parent).

Commit detail supports three or ten lines of unchanged text around an edit. Git Repository uses the chosen context when rendering the bounded unified and numbered diff from the same edits. Stable Repository Browsing verifies the returned selection. The address preserves the display choice and the download retains its exact commit and parent. [Commit context evidence](../reports/repository-commit-inspection.md#read-more-git-context-around-changes-in-the-selected-commit).

Git Repository derives committed binary diff classification for Commit and Compare from the selected head tree. The hosted adapter uses bounded native Git with an isolated attribute context. The existing line and patch projections apply that classification to the exact regular or executable paths, including additions and deletions. [Binary diff attribute evidence](../reports/repository-commit-inspection.md#respect-binary-diff-attributes).

## Directory entry history

Git Repository can enrich an authorized directory window with native last-change history at its exact commit. The observation belongs to that window. Namespace Catalog supplies current READ, and Web Experience turns the available Git commit IDs into the existing commit detail links. The tree remains usable when the bounded history observation is incomplete. [Directory entry history evidence](../reports/repository-directories.md#see-the-last-change-for-a-file-or-folder).

## Path-filtered commit search

The existing commit search application boundary verifies the literal path with the captured tip, filters and cursor after current Catalog READ. Git Repository selects the matching history with bounded native Git. Web Experience can begin that search from an authorized directory and present exact commit links. [Path history evidence](../reports/repository-commit-search.md#search-the-history-of-a-file-or-directory).

An exact excluded commit admits an optional native ancestry path in the same history query. The Git Repository adapter computes it from the two captured commit IDs, and both the query comparison and the cursor retain the option. [Git ancestry path evidence](../reports/repository-commit-search.md#follow-the-git-ancestry-path).

## Changed-text commit search

The stable search query may select a literal whose occurrence count changes. Git Repository runs native Git with `-S` at the captured tip under the existing read limits. The cursor binds the term with its path, traversal and other filters. Web Experience publishes only the verified commit window after Catalog READ for the same repository UUID. [Changed text evidence](../reports/repository-commit-search.md#find-when-literal-text-changed).

The query can instead carry one Git regular expression for changed lines. Git Repository validates the pattern and runs native Git with `-G` under the bounded read. The cursor binds the exact pattern, and the browser retains it when showing a typed syntax failure. [Changed-lines evidence](../reports/repository-commit-search.md#find-changes-by-added-or-removed-lines).

The exact-object change filter delegates to native Git `--find-object` under the same admission and bounded read. A submodule shortcut binds the captured superproject commit and recorded gitlink target in the search address. [Object history evidence](../reports/repository-commit-search.md#find-an-exact-git-object-in-history).

The file view supplies the blob ID recorded for its captured commit and path. The authorized preview-limit response carries the same identity so the shortcut remains available without reading the file content. The shortcut searches across paths, including earlier names recorded by Git. [File object history evidence](../reports/repository-commit-search.md#open-object-history-from-a-file).

## Branch and tag containment from a commit

An authorized commit detail advertises a separate read for its exact commit. Stable Repository Browsing obtains current Catalog READ for the same repository UUID. Git Repository selects matching direct local branches with native Git from a bounded ref snapshot, then verifies the observed generation. Web Experience links each branch to Code at the recorded tip. [Commit containment evidence](../reports/repository-commit-inspection.md#find-branches-that-contain-a-commit).

Commit detail also advertises containing tags. Git Repository recursively resolves captured tag targets and selects those whose commits contain the inspected commit with native Git. It confirms the observed reftable generation before publishing the bounded window. Each tag link opens its captured peeled commit. [Containing tag evidence](../reports/repository-commit-inspection.md#find-tags-that-contain-a-commit).

Each containing-ref read advertises adjacent pages when available. The continuation binds the repository UUID, inspected commit, ref namespace, page size and observed reftable generation. Each read checks current Catalog READ. A changed generation asks the browser to refresh from the first page. [Containment paging evidence](../reports/repository-commit-inspection.md#page-through-containing-refs).

## Exclusive commits in Compare

Git Repository derives the exclusive commit histories from the two pinned Git tips. The bounded comparison request records which side supplies the commit window. Selecting the base window keeps the ordered tip pair and effective file diff base. Current Catalog READ applies on every page. [Base commit evidence](../reports/repository-revision-comparison.md#page-through-base-only-commits).

## Explicit best common ancestor in Compare

Git Repository derives all best common ancestors from one bounded read of the two pinned tips. The comparison accepts an explicit ancestor only from that proved set. When there are multiple choices, the file comparison waits for an explicit selection and uses its exact tree. The ordered tips and their commit windows retain their original meaning. [Ancestor selection evidence](../reports/repository-revision-comparison.md#choose-a-best-common-ancestor).

## Combined merge diff

A merge view can request the complete bounded textual combined diff. Git Repository reads the exact merge and its ordered parents, then obtains native dense combined output using the captured Git attributes. Web Experience validates the relation and ordered parents against the inspected commit. The same stable application read boundary obtains current Catalog READ. [Combined merge evidence](../reports/repository-commit-inspection.md#inspect-a-combined-merge-diff).

Before formatting the combined diff, Git Repository uses the native combined path list to validate committed attributes along the selected paths. The hosted reader also corroborates recognized native object diagnostics. A required object failure stops the combined read and Web Experience retries that relation at the same selected merge. [Combined diff recovery](../reports/repository-commit-inspection.md#recover-a-combined-diff-with-an-unavailable-git-object).

## Recorded commit signature data

Git Repository owns the observation of signature presence in the bounded commit header. Web Experience displays the read fact as unverified at the exact authorized commit. Cryptographic verification and signing identity trust remain a separate product decision. [Commit signature evidence](../reports/repository-commit-inspection.md#see-recorded-commit-signature-data).

## Git author counts

Git Repository supplies a bounded native Git shortlog observation at the authorized stable repository UUID and selected commit. Repository Analytics adds the read time and coverage for presentation. Namespace Catalog continues to supply current READ for each observation. Git author names and project membership have distinct authorities. [Git author report evidence](../reports/repository-commit-authors.md).

Git Repository can also supply the recorded committer dates and mailmap names for that same window. Repository Analytics projects twelve UTC weeks through the selected commit's week, with counts for dates outside those weeks. The projection runs on demand without a persistent store. An unavailable dated observation leaves the authorized shortlog counts readable. [Weekly activity evidence](../reports/repository-commit-authors.md#compare-weekly-activity).

Git Repository supplies a typed unavailable snapshot outcome when required history, the author report's selected tree or its recorded mailmap cannot be read. The bounded native read checks for fallback mailmap output before exposing author groups. Web Experience uses the existing safe retry response, pinned to the original commit for authors and refreshing the current default for Statistics from the open Code view. [Required object evidence](../reports/repository-commit-authors.md#recover-analytics-with-an-unavailable-git-object).

## Repository Analytics destination

Web Experience composes the existing language and commit-author relations. A captured URL scopes activity by repository UUID and Git commit ID. A default URL resolves the current branch through authorized refs. The language query independently measures the current default branch. Git Repository and Repository Analytics retain the existing observation and projection responsibilities. In-place panel recovery preserves the other panel's interaction state. A current read denial conceals the destination. [Analytics evidence](../reports/repository-analytics.md).

Repository Analytics retains a bounded in-process projection for recently read language sources. A serial Bootstrap schedule checks the recorded reader's current access and the Git default ref. A changed ref triggers a new bounded measurement. Serving a warmed result still requires an authorized, matching Git inventory. The Analytics browser repeats only its Languages read and releases the timer and request on navigation. [Background refresh evidence](../reports/repository-analytics.md#automatic-language-freshness).

The Git Repository boundary reports a typed unavailable snapshot if the default language inventory needs an unreadable commit, tree, tracked blob or committed attribute. Repository Analytics projects only an admitted capture. The panel retries the default source while preserving the current Code or captured Analytics activity. [Required language input verification](../reports/repository-languages.md#recover-languages-with-an-unavailable-git-object).

## Recorded SSH push activity

Git Repository owns the bounded activity projection of verified SSH ref completions. Bootstrap translates one successful one-ref SSH completion with matching observed Git post-state into a projection record keyed by stable repository UUID and push attempt UUID. The separate SQLite file retains the latest 64 rows per repository. Git still owns mutation and read authority. The activity read repeats current catalog READ and supplies up to 16 rows under a repository-scoped continuation. The projection omits private principal and key data. An unavailable projection leaves the committed Git operation intact. [Recorded push activity evidence](../reports/repository-push-activity.md).

## Conditional branch creation

The acknowledged development web advertises branch creation in writable VANILLA repositories. Git Repository accepts an exact branch, tag, HEAD or full Git object ID. It resolves one commit on the admitted worker and publishes one absent branch in the native reftable. The returned start commit is immutable and the catalog maintains current READ and direct PUSH through publication. [Branch creation evidence](../reports/repository-branch-creation.md).

The same development admission covers deletion of an exact direct branch integrated into the symbolic default. Git proves ancestry within the hosted graph budget and conditionally deletes the ref in a transaction that also compares the captured default and symbolic HEAD. [Merged-branch deletion evidence](../reports/repository-merged-branch-deletion.md).

An existing ready GOVERNED repository in the acknowledged development web uses a separate admitted command. Catalog grants and the verified exact branch rule must allow the destination. Bootstrap reserves the current profile and grants during the same Git creation or merged deletion effect. [Governed branch evidence](../reports/repository-governed-branch-mutations.md).

The Git Repository application commits the exact branch transition and reserved profile provenance to an owner-only audit-evidence store before publication. It issues the existing success receipt once the observed Git outcome is durably recorded. An unconfirmed outcome stays pending until the recovery worker finds the attempt UUID and exact old and new IDs in the reflog of the same repository and ref. The reftable transaction records the witness along with the original write. Recovery only updates SQLite. [Branch audit evidence](../reports/repository-branch-audit.md), [branch recovery evidence](../reports/repository-branch-audit-recovery.md).

Repository Settings can redirect the symbolic default of a ready VANILLA repository with commits in single-operator development mode. Catalog reserves current READ and direct PUSH under the stable repository UUID. The existing and new direct tips and the existing HEAD target are checked in one native reftable batch. Git owns the setting. Governed defaults remain subject to a separate migration decision for profile rules and automation that name a branch. [Default branch settings evidence](../reports/repository-default-branch-setting.md).

A ready VANILLA repository can also set a new unborn default before the first commit. The same application boundary admits a captured symbolic HEAD and two absent branch refs. The Git transaction guards all three observations and redirects HEAD to the new name with no commit tip. Native empty clones and first publication use that name. [Unborn default evidence](../reports/repository-default-branch-setting.md#choose-the-first-branch-name).

When the first push creates a branch other than the default, Settings can adopt its exact verified commit. The same reftable update verifies symbolic HEAD, the absent original ref and the admitted target commit. The existing branch retains its tip. [Recover the default from a first push](../reports/repository-default-branch-setting.md#adopt-the-branch-from-the-first-push).

Repository Settings also presents existing verified branch rules for authorized governed repository readers. It uses the same bounded branch inventory as Branches and reports the direct push and pull request rules separately from current web merged-deletion availability. [Branch rules settings evidence](../reports/repository-branch-rules-settings.md).

## Conditional web file editing

The development web offers editing for tracked UTF-8 text at the current VANILLA default tip. The Git Repository application accepts a repository UUID, a full local branch, an expected parent commit, a literal path, text and a message. It reserves current Catalog READ and direct PUSH on the existing bounded write worker. The hosted adapter creates a single-parent commit and advances its branch only when Git still reports the same symbolic HEAD and expected tip. Web Experience presents the receipt at the pinned new revision and retains a rejected draft. [Web file editing evidence](../reports/repository-web-file-edit.md).

The same boundary accepts creation of an absent text path and confirmed removal of one tracked regular or executable file. Missing ancestors are Git trees created with the file. Deleting their last file prunes empty ancestors. The command preserves all other tree entries, checks the same symbolic default and expected tip, and publishes one commit. [File creation and deletion evidence](../reports/repository-web-file-lifecycle.md).

The VANILLA file preview can move a tracked regular or executable file to a distinct absent path in one commit. The application captures both literal paths, the stable repository UUID and the exact starting ref and commit. The hosted tree rewrite reuses the original blob ID and mode and removes the source entry before publishing one guarded ref transition. The audit evidence records both paths. [File move evidence](../reports/repository-web-file-lifecycle.md#move-a-tracked-file).

An empty Code view also offers the first file when an unfiltered ref snapshot shows an unborn default and complete empty branch and tag windows. The admitted command creates a root commit and establishes the exact default branch only if the captured symbolic HEAD is current and its target is still absent. This publishes native Git state under the existing Catalog reservation. [First web commit evidence](../reports/repository-web-first-commit.md).

The development web also accepts the exact bytes of one uploaded file, up to 1 MiB. The same application boundary admits a new path, a replacement of a regular or executable entry, or the first file on an unborn default. Native Git determines the old path and mode. Publication keeps the established symbolic HEAD and expected-tip or ref-absence guards. [Upload and replacement evidence](../reports/repository-web-file-upload.md).

The file editor can publish to an explicitly selected existing local branch at the displayed commit or create a named branch with the edited commit as its first tip. The application reserves current Catalog admission for the destination. Git compares the selected existing tip or atomically guards both the starting branch and new ref absence. A browser handoff to Code Review follows a successful new branch and preserves explicit review creation. [File destination evidence](../reports/repository-web-file-destinations.md).

The acknowledged development web also admits file changes in initialized GOVERNED repositories. Repository Governance verifies the active profile and evaluates the exact destination branch and literal file path. A new ref also requires the branch-level permission. Bootstrap holds the current Catalog reservation and the verified binding and profile through the Git write. Governed repository bootstrap remains owned by the profile bootstrap workflow. [Governed file editing evidence](../reports/repository-governed-web-files.md).

A GOVERNED file move evaluates the source and destination paths against the exact destination branch and the same verified profile. Creating a ref also requires the branch-level decision. The existing Bootstrap admission reservation holds the current Catalog grants and verified profile through the one Git publication. Audit evidence binds both paths to that policy. [Governed move evidence](../reports/repository-governed-web-files.md#move-a-governed-file).

A VANILLA file copy adds an absent tree entry at the exact destination with the source Git blob and mode. It uses the existing bounded publication and Catalog admission, and the private audit evidence records both paths under its attempt UUID. [Copy evidence](../reports/repository-web-file-lifecycle.md#copy-a-tracked-file).

An admitted VANILLA upload batch publishes one single-parent commit for a bounded list of distinct new paths. Git owns the blobs, tree and branch transition. The file audit stores the pending attempt and its ordered path manifest atomically before the guarded ref publication. [Batch evidence](../reports/repository-web-file-upload.md#upload-several-files-in-one-commit).

A GOVERNED file copy uses current Catalog READ and direct PUSH under the verified profile reservation. The added path is the affected write path. The profile checks it on the exact destination branch and checks branch creation when requested. [Governed copy evidence](../reports/repository-governed-web-files.md#copy-a-governed-file).

A GOVERNED upload batch submits its full destination manifest to the existing admission port. One verified profile must allow every literal path on the selected ref and allow branch creation when requested. The atomic file audit retains that binding with the manifest. [Governed batch evidence](../reports/repository-governed-web-files.md#upload-several-governed-files).

Git Repository owns the audit evidence for an admitted file publication. It durably records the exact proposed ref transition before publication and returns a commit receipt after recording the observed outcome. The hosted Git transaction carries the attempt UUID in the destination reflog. Bounded recovery can confirm an interrupted observation using that exact native witness. Catalog and Governance remain the authorities for admission. [File audit evidence](../reports/repository-web-file-audit.md).

## Split recorded review diff

The development review workspace can present recorded merge-base and source lines side by side. Layout is part of the browser address. Comment anchors and admission use the same Code Review contract in Unified and Split. [Split review evidence](../reports/recorded-review-file-pages.md#annotate-a-split-recorded-diff).

## Recorded review patch totals

The development review workspace offers on-demand totals from the complete patch for the recorded opening pair. Code Review checks the same current grants as the attachment and receives the totals from Git Repository. [Recorded patch totals evidence](../reports/recorded-review-patch.md#read-the-recorded-patch-totals).

## Merged pull request browsing

The development web can browse and search the recorded merged lifecycle separately. Code Review supplies the authorized rows under current Catalog READ, collection access and individual view grants. [Merged collection evidence](../reports/closed-pull-requests.md#find-only-merged-pull-requests).

## Complete patch line totals in Compare

Git Repository derives text additions and deletions from the exact downloadable patch for the authorized commit pair and optional literal scope. Each comparison page carries those same totals when the complete patch is available. [Patch line totals evidence](../reports/repository-revision-comparison.md#read-the-complete-patch-line-totals).

## Abbreviated commit IDs in Code

The authorized Code revision selector can resolve a hexadecimal Git object prefix within the repository’s object database. Git Repository checks uniqueness across object kinds and verifies that the sole object is a direct commit. The browser stores the full commit ID in the Code address, so later changes to the object set leave the pinned address usable while the commit remains readable. [Commit lookup evidence](../reports/repository-commit-hash-navigation.md#resolve-an-abbreviated-commit-id).

## Git integration filters in Branches

Git Repository classifies an exact captured branch tip by ancestry from the captured symbolic default, using the semantics of Git’s merged and unmerged ref queries. The authorized projection intersects the name and activity filters before paging and binds its continuation to the same default and ordered ref capture. A missing commit or exceeded work limit withholds the filtered window. [Branch integration evidence](../reports/repository-branch-inventory.md#filter-branches-by-integration).

## Clone with an unborn default after a non-default push

An online ready VANILLA repository can accept a push to another branch before the default exists. Git owns the symbolic target. SSH Transport advertises it for protocol-v2 ref discovery while JGit serves the published refs and their objects. [REQ-SSH-SVC-011 verifies native clone and restart behavior](../reports/repository-first-push.md#clone-a-repository-with-an-unborn-default-and-published-refs).

## Git version order in Tags

Git Repository orders the captured tag namespace with the hosted repository’s native descending version order. The read checks the native names and direct object IDs against its bounded ref capture. The tag continuation binds the selected order and ordered matching generation under current repository READ. [Tag version evidence](../reports/repository-tag-inventory.md#sort-tags-by-git-version).

The tag inventory may select an exact Git object with native `--points-at`. A request can combine that criterion with Git commit reachability. Both captured inputs and the matching ref generation bind the continuation. [Native Git and browser evidence](../reports/repository-tag-inventory.md#find-tags-at-an-exact-git-object).

## Conditional tag mutations

The acknowledged development web offers lightweight tags in ready VANILLA repositories. The Git Repository application delegates a bounded write through Bootstrap to the current catalog READ and direct PUSH reservation. Git publishes one absent ref at the full verified commit. The current Git object and ref remain the authoritative result. The development scope keeps governed writes on their existing policy boundary. [Tag creation evidence](../reports/repository-tag-creation.md).

Unsigned annotated creation uses the same reservation and expected-absent ref update. The Git adapter persists the immutable UTF-8 tag object before publishing its ID. The acknowledged local principal supplies the tagger name, and the runtime supplies the local service address and UTC time. The receipt carries both the direct tag object and its commit. Cryptographic signing remains separate roadmap work. [Annotated tag evidence](../reports/repository-annotated-tag-creation.md).

The same admission protects conditional deletion of a direct tag. The row confirmation carries the full object ID of the ref, including the tag object ID of an annotated tag. The expected-old update removes only that ref. The browser refreshes the inventory after a stale confirmation and lets the operator inspect the current target. [Tag deletion evidence](../reports/repository-tag-deletion.md).

Each admitted web tag write commits an audit intent with the stable principal and repository, full ref and expected and proposed direct object IDs. After the native Git compare-and-swap, the application records the observed terminal outcome before returning success or a known conflict. A failed terminal write leaves pending evidence for operator inspection and returns an unconfirmed result. Git still owns the actual objects and refs. [Tag audit evidence](../reports/repository-tag-audit.md).

The same acknowledged development installation offers a read-only audit disclosure in Tags. Its separate query rechecks current READ and direct PUSH for each bounded window, and the SQLite cursor belongs to the same stable repository UUID. The browser identifies pending outcomes and clears evidence before a new request or when the panel closes. [Audit inspection evidence](../reports/repository-tag-audit-inspection.md).

In a ready GOVERNED repository the web offers a separate command. Current Catalog READ and direct PUSH guard the Git operation. Repository Governance evaluates each exact tag ref against the verified profile and holds its binding and profile stable through publication. Git Repository reuses its exact expected-absent or expected-old mutation. The existing audit commits binding provenance with the intent. [Governed tag evidence](../reports/repository-governed-tag-mutations.md).

## Repository share links

The currently authorized catalog detail advertises the configured browser shell origin. Web Experience builds the repository link through the existing UUID route codec. It offers a snapshot link when the current Code, directory, file or commit read verifies the full Git commit for that displayed repository and selection. Both URLs reopen via ordinary current READ. See [repository share evidence](../reports/repository-share-links.md).

## Recorded review activity

Code Review owns the recorded opening, comment and terminal transition times. The repository Activity page follows the authorized Code Review relation. The application checks current catalog READ and collection access. Its SQLite adapter checks collection and individual VIEW grants in the same snapshot as the anchor and entries. The query projects the durable review state and comments. The first committed closure or merge completion records its time with the terminal status in the current-state repository. Merge completion writes its timestamp with the existing publication and audit evidence after Git confirms the ref update. Recovery records the completion time, and an older terminal row without a timestamp retains its opening and comments. Repository links and cursors carry stable IDs, and conversation reads check individual access again. [Review activity evidence](../reports/repository-review-activity.md).
