# ADR 0014 — Govern receive-pack as one quarantined server-atomic operation

## Status
Accepted

Architecture state: Accepted target / partially implementation-informed. [REQ-PUSH-001 through REQ-PUSH-003](../../src/test/resources/features/push-authorization-and-protected-default-branch.feature) are `@implemented-not-e2e-validated` for their exact one-command in-process slices recorded below; none is `implemented-and-validated`. REQ-PUSH-004 and REQ-PUSH-005 remain `@not-implemented`.

Physical pre-policy quarantine now has bounded evidence on the shared REQ-PUSH-001/002/003 path, together with accepted-only promotion for REQ-PUSH-001, durable revoked-permission denial for REQ-PUSH-002, and durable exact-policy denial for REQ-PUSH-003. The accepted target remains broader: it still requires server-mandatory complete-command-set atomicity, a universal Magrathea mutation fence with reconciliation, robust accepted-promotion failure handling, and the final packaged runtime boundary. The current evidence does not validate those parts, a packaged listener, or a network end-to-end push operation.

## Context
A receive-pack request crosses several authorities. Namespace Catalog owns stable repository identity, current repository writability, and durable permissions. Repository Governance owns immutable profiles, bindings, policy decisions, and application audit. Hosted Git storage owns objects and refs. SSH Transport authenticates and admits a strictly parsed Git service request but must not become a second policy or mutation owner.

Evidence establishes related boundaries and the current implementation subset:

- [REQ-GOV-012](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) owns the raw protected-main creation, fast-forward, force/non-fast-forward update, and deletion policy matrix. It denies each case after resolving the current exact binding and profile, durably audits denial, and never invokes its separate mutation adapter. It does not validate an allowed raw mutation, physical object quarantine, SSH integration, or accepted audit. REQ-PUSH-003 adds no second policy matrix; it is limited to one fast-forward denial through the production in-process protocol boundary.
- [REQ-SSH-SVC-002](../../src/test/resources/features/restricted-ssh-git-services.feature) admits exact `git-receive-pack` by authenticated principal and stable repository identity. Its separate acceptance assembly deliberately denies the proposed update and does not establish packaged runtime wiring or the governed accepted-push path.
- The current [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) creates a fresh bare quarantine before JGit receives the pack, invokes typed pre-receive governance, promotes accepted objects through JGit, delegates target-ref mechanics to JGit, and invokes typed post-receive completion. Application orchestration does not invoke a second target-ref adapter.
- The immutable [`magrathea:protected-main-via-pr` 1.0.0 profile](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.0.0.yaml) still contains exact deny for `main` but no allow for `feature/navigation`. The common compiler denies when no exact rule matches, so an unprotected branch is not implicitly allowed.
- Stock JGit receive-pack writes an incoming pack to its repository object database before pre-receive processing and makes a ref batch atomic only when the client negotiates Git's `atomic` capability. The current adapter changes the repository presented to `ReceivePack`: incoming objects are written to a per-attempt quarantine object database, target objects are available through read-only alternates, target refs remain delegated to the target JGit ref database, client `atomic` is not advertised, and command sets other than exactly one command are rejected.

The accepted target therefore remains broader than the implemented slices: bounded physical containment, one target-ref mechanics owner, current policy authority, accepted promotion, revoked-permission denial, and exact-policy denial now have evidence. Mandatory complete-set multi-command atomicity, universal fencing/reconciliation, accepted-promotion failure recovery, and packaged runtime operation remain open.

## Decision
Treat one complete receive-pack command set as one application-governed attempt. SSH frames the protocol and returns the attempt result; Repository Governance coordinates admission, policy, journal, and fencing; one Git Repository Service adapter uses JGit for all object and ref mechanics.

### Stable identity, permission, and exact policy

Resolve the canonical SSH repository route once to a stable repository UUID. After resolution, authorization, binding lookup, audit, quarantine, and hosted storage use the UUID; no route or filesystem path becomes authorization or storage identity.

Add durable, direct, repository-scoped `REPOSITORY_PUSH` permission. It answers whether the authenticated principal may push to the stable repository. It is not a branch ACL and carries no branch pattern or branch-specific grant. Branch and ref admissibility belongs exclusively to the exact active Repository Governance profile plus non-disableable platform safety rules.

Publish a new immutable version in the existing `magrathea:protected-main-via-pr` family through the common public DSL. Preserve version 1.0.0 byte-for-byte and semantically. The new version retains the protected-main bootstrap and pull-request declarations and contains both:

- exact `DENY` for branch `main`; and
- exact `ALLOW` for branch `feature/navigation`.

No-match remains fail-closed. No wildcard, `feature/*` primitive, implicit “unprotected means allowed” rule, profile mutation, or moving `latest` binding is introduced. The repository used by the first slice is explicitly bound to the new exact version and semantic hash through a new immutable same-family binding revision. The implemented acceptance path pins version `1.1.0` from [`protected-main-via-pr-1.1.0.yaml`](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml), publishes that exact resource into the scenario's private Governance Git through the common publication use case, and retains 1.0.0 unchanged. This establishes only that resource and acceptance-publication path; it does not establish global bundled-catalog visibility or production bootstrap selection. SemVer inference is not part of policy evaluation.

At command-set execution, under the repository mutation fence and immediately before promotion or ref mutation, re-read and require all of the following:

- the authenticated principal's current repository-scoped `REPOSITORY_PUSH` permission;
- current repository state `GOVERNANCE_WRITABLE`;
- the current authoritative binding revision, family, version, and semantic hash;
- the exact immutable profile, storage schema, compiler identity, and recomputed semantic hash; and
- the complete current Git facts required by platform safety and every policy decision.

An SSH service-start decision, caller-supplied accepted binding, cache entry, route, branch name, or earlier policy result cannot satisfy this execution-time check. Missing, changed, corrupt, ambiguous, or unverifiable authority fails closed.

### R1 identity and command-set semantics

R1 hosted repositories use stable UUID repository identities and SHA-1 object IDs. Receive commands admit exact 40-character lowercase hexadecimal SHA-1 IDs; absence is the exact all-zero SHA-1 ID. SHA-256 repository support requires a later object-format-aware contract and is not inferred here.

Validate and evaluate every command in the complete receive-pack set before admitting any ref effect. One denied or invalid command rejects the complete set. If admitted, apply the complete set through one expected-old-ID atomic reftable transaction even when the client did not request or negotiate Git's `atomic` capability. If storage cannot guarantee that transaction, fail closed; do not downgrade to per-command updates.

The REQ-PUSH-001 through REQ-PUSH-003 evidence each exercise one command only. The current quarantine-backed ref database deliberately reports no atomic-transaction capability to `ReceivePack`, and the adapter rejects any set whose size is not exactly one. JGit performs the accepted REQ-PUSH-001 expected-old SHA-1 target-ref update; REQ-PUSH-002 and REQ-PUSH-003 perform no target-ref update. These one-command slices cannot establish server-mandatory multi-command atomicity. The complete-set contract remains mandatory target architecture rather than a client option.

### Physical quarantine and JGit ownership

Create a fresh physical quarantine for each attempt before policy evaluation. Incoming objects and their received closure remain outside the ordinary hosted object database and are not advertised, fetchable, or visible through normal repository readers while the attempt is undecided. JGit-backed infrastructure parses and validates the pack and exposes only typed, bounded facts to application orchestration.

Discard quarantine on denial or pre-promotion failure. Promote objects only after the complete set is allowed, the accepted intent is durable, and the final execution-time permission, writable-state, binding, and profile checks succeed. Then use the same JGit-owned adapter for the one server-mandatory atomic expected-ID ref transaction and exact post-transaction verification.

The current shared REQ-PUSH-001/002/003 path creates a fresh physical bare quarantine before `ReceivePack` processes the real pack. [`QuarantinedReceivePackRepository`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/QuarantinedReceivePackRepository.java) exposes the quarantine object database, reads pre-existing target objects through an alternates file, and delegates ref authority to the target JGit ref database. Incoming commit B remains absent from ordinary target storage while governance is undecided.

For REQ-PUSH-001, durable accepted intent precedes JGit-backed traversal and promotion of the accepted reachable object closure, after which JGit performs the sole expected-old target-ref update. For REQ-PUSH-002 and REQ-PUSH-003, denied objects are never promoted and the quarantine is deleted after denial. The current evidence does not validate partial accepted-promotion failure, a promotion fence, reconciliation, or cleanup-failure recovery.

JGit owns pack, object, graph, object-promotion, ref-locking, reftable, compare-and-set, command-result, and repository-resource mechanics. Application code owns authorization composition, policy evaluation, attempt identity, decision precedence, audit, intent, fencing, and reconciliation state. Application policy code does not reimplement Git storage mechanics, and JGit hooks do not decide application permission or profile policy.

Object promotion, the hosted ref transaction, and SQLite journal changes do not form one distributed transaction. A failed final compare-and-set may leave promoted but unreachable objects for audited retention and later cleanup; it must not leave a visible ref update or report acceptance.

### Durable audit, intent, fence, and reconciliation state

Generate a server-controlled attempt identifier and deterministic request fingerprint. For a denied set, persist terminal denied audit before releasing the denial response. If denial audit cannot be persisted, still reject the push, discard quarantine, expose only a sanitized retryable failure, and make no ref change.

For the implemented REQ-PUSH-002 slice, receive-pack service is provisionally admitted while the durable direct UUID-scoped `REPOSITORY_PUSH` grant exists. A real incoming pack then remains isolated in its fresh physical per-attempt quarantine while that grant is durably revoked. At the execution boundary, [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) performs a fresh current permission query using the principal and stable repository UUID. Missing permission is recorded transactionally by [`SqliteReceivePackPermissionDenialAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteReceivePackPermissionDenialAuditStore.java) as sanitized `DENIED_PERMISSION` evidence before the use case returns denial and before binding/profile work. The adapter then releases only the generic `ref update rejected` result, creates no accepted intent, promotes no incoming object, performs no target-ref mutation, and deletes the quarantine. Reopened SQLite retains the exact denial evidence; ordinary visibility of pre-existing A and absent B, plus the complete target-ref snapshot, remain unchanged.

For the implemented REQ-PUSH-003 slice, current `REPOSITORY_PUSH`, `GOVERNANCE_WRITABLE`, binding revision 2, and immutable `magrathea:protected-main-via-pr` 1.1.0 source/storage/compiler/hash integrity are revalidated before exact `refs/heads/main` policy evaluation. [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) maps the resulting `Decision.DENY` / `GOV-POLICY-002` command evidence to the existing raw denial-audit port. [`SqliteRawReceivePackDenialAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteRawReceivePackDenialAuditStore.java) commits it transactionally before the application returns denial to JGit. JGit reports only the generic rejection; no accepted intent, promotion, completion, or ref mutation occurs, and the exact audit survives store reopen.

For an allowed set, persist durable accepted intent and acquire the repository mutation fence before object promotion. The intent records the stable repository UUID, authenticated principal and server-derived SSH identity evidence, exact current permission and writable-state decisions, binding/profile identity and hash, invocation kind, complete ordered command set, expected and proposed SHA-1 IDs, policy decisions, and attempt fingerprint.

After promotion and the atomic ref transaction, verify every JGit command result and the complete resulting ref set. Only then persist terminal accepted completion/audit and release the fence. The accepted record includes the exact mechanical results and resulting IDs and must survive reopening the audit store.

The current slices implement complementary journal subsets. [`SqliteAcceptedReceivePackAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteAcceptedReceivePackAuditStore.java) writes a file-backed SQLite `PENDING` accepted intent before REQ-PUSH-001 object promotion and target-ref update, then records `ACCEPTED` completion only after typed JGit `OK` and exact post-state evidence; intent and completion survive close/reopen. `SqliteReceivePackPermissionDenialAuditStore` commits the REQ-PUSH-002 denial header and exact proposed command rows in one SQLite transaction before denial. `SqliteRawReceivePackDenialAuditStore` commits the REQ-PUSH-003 raw command-level policy evidence in one SQLite transaction before denial. These slices do not implement a universal mutation fence, request fingerprint, or reconciliation state.

In the accepted target, an open or ambiguous accepted intent keeps the repository fenced against every Magrathea-mediated mutation until reconciliation establishes the exact outcome. Persist enough pre-state, intended post-state, command results, and observed reconciliation state to distinguish safe completion from ambiguity. Automatic startup/scheduled reconciliation, crash-window recovery, cleanup policy, and an operator runbook remain later work.

### SSH handoff and single mutation

For receive-pack, SSH Transport passes the authenticated principal, stable repository UUID, complete protocol input, and output streams to the governed attempt boundary and waits for one typed result. It maps that result to Git protocol command outcomes and sanitized messages.

SSH Transport never applies accepted refs before or after the governed attempt. The governed JGit quarantine/mutation adapter is the sole accepted object-promotion and ref-mutation owner. The target path must not both delegate an allowed set to that adapter and then let stock `ReceivePack` apply the same commands after a pre-receive hook. The existing denial-only REQ-SSH-SVC-002 hook remains valid evidence for service admission and fail-closed denial, but it is not the final accepted-push runtime boundary.

The current REQ-PUSH-001 through REQ-PUSH-003 slices use the production in-process `LocalBareSshGitProtocolAdapter`. The adapter owns the per-attempt quarantine and presents target-owned JGit ref authority to `ReceivePack`; typed application governance precedes any accepted promotion or ref mutation, and typed completion follows only an accepted JGit result and post-state verification. REQ-PUSH-002 proves that service admission can precede durable permission revocation and that fresh execution governance denies without a second mutation path. REQ-PUSH-003 proves one exact protected-main fast-forward denial through that same in-process boundary. This evidence does not establish a packaged listener, network end-to-end operation, or multi-command behavior.

### First sequential slice

Limit foundation plus REQ-PUSH-001 to one real accepted fast-forward of `refs/heads/feature/navigation` from commit A to commit B, where B is a real descendant of A. The accepted target's complete conformance criteria remain:

- route resolution to one real stable UUID;
- current durable direct `REPOSITORY_PUSH` and `GOVERNANCE_WRITABLE` state;
- the explicitly bound new same-family profile version with exact feature allow and main deny;
- exact SHA-1 A-to-B command evidence;
- physical quarantine before policy and accepted-only promotion;
- one server-mandatory atomic expected-ID JGit update with result `OK` and exact post-ref verification; and
- durable accepted intent and terminal accepted audit that survive store reopen.

The `@implemented-not-e2e-validated` REQ-PUSH-001 slice establishes the UUID-scoped durable grant and writable state; execution-time permission, binding revision/family/version/hash, immutable source/storage/compiler, and semantic-integrity revalidation; exact `1.1.0` deny-main/allow-feature policy with fail-closed no-match and preserved 1.0.0; a real A-to-descendant-B pack through the production protocol adapter's physical quarantine; accepted intent before JGit-backed object promotion; JGit-owned expected-old target-ref result `OK` and exact B post-state; deterministic quarantine deletion; and file-backed SQLite accepted intent/completion surviving close/reopen.

The `@implemented-not-e2e-validated` REQ-PUSH-002 slice establishes provisional service admission before durable `REPOSITORY_PUSH` revocation; one real B pack isolated in a fresh physical bare quarantine that reads target A through alternates; one fresh execution-time direct permission query by stable repository UUID; transactional sanitized `DENIED_PERMISSION` audit before denial; no accepted intent, target-object promotion, or target-ref mutation; unchanged complete refs and pre-existing ordinary visibility with B still absent; deterministic quarantine deletion; and denial-audit survival after store reopen.

These slices do not establish accepted-promotion failure handling or its fence/reconciliation, server-mandatory multi-command atomicity, protected-main transport mappings beyond the exact REQ-PUSH-003 case, stale-race behavior, arbitrary pack/object/timeout limits, interruption recovery, audit- or cleanup-failure alternatives, production load suitability, packaged SSH listener wiring, deployment reachability, or end-to-end operation through a packaged server. They do not claim REQ-PUSH-004 or REQ-PUSH-005.

### Implemented REQ-PUSH-003 bounded policy-denial slice

The `@implemented-not-e2e-validated` slice reuses this accepted receive-pack boundary and the existing raw policy-denial audit authority; it introduces no broader decision or second protected-main policy model. The scenario-private repository is bound at immutable binding revision 2 to exact `magrathea:protected-main-via-pr` version `1.1.0` and semantic hash `sha256:665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d`. Authenticated SSH principal `alice` retains current direct repository-scoped `REPOSITORY_PUSH` authorization and the repository remains `GOVERNANCE_WRITABLE`. In this bounded slice, the authenticated principal supplies both `actorId` and `principalId`; this fixture choice does not establish a universal identity-equivalence rule.

With `refs/heads/main` at real commit A, Alice sends one real A-to-descendant-B fast-forward command for exactly `refs/heads/main` through the production in-process [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java). Configuring symbolic `HEAD` to identify `refs/heads/main` is fixture-only default-branch setup; it is not authorization, policy, binding, or ref-mutation authority. The adapter creates the physical per-attempt quarantine before governance, and incoming B remains absent from ordinary hosted storage while execution freshly rereads Alice's current permission and writability by stable repository UUID and verifies immutable binding revision, family, version, source, storage/compiler representation, and recomputed semantic-hash integrity.

The exact profile evaluation for `main` returns `Decision.DENY`, diagnostic code `GOV-POLICY-002`, and diagnostic message `An exact deny rule matched the input facts.` [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) maps that result to [`RawReceivePackDenialAudit`](../../repository-governance-reactive-repository-application/src/main/java/works/magrathea/git/governance/repository/application/RawReceivePackDenialAudit.java) and awaits the existing [`PersistRawReceivePackDenialAuditPort`](../../repository-governance-reactive-repository-application/src/main/java/works/magrathea/git/governance/repository/application/PersistRawReceivePackDenialAuditPort.java). [`SqliteRawReceivePackDenialAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteRawReceivePackDenialAuditStore.java) transactionally commits the command-level evidence before application control returns denial to JGit. The protocol then exposes only `ng refs/heads/main ref update rejected`; the response and error stream disclose no diagnostic, profile identity, stable UUID, route, or filesystem path.

This denial creates no accepted intent, performs no object promotion, invokes no post-receive completion, and makes no ref mutation. After control returns, `refs/heads/main` remains exactly at A, ordinary visibility of pre-existing A and absent B is unchanged, the per-attempt quarantine is removed, and the exact policy-denial audit reloads after the SQLite store is reopened. REQ-GOV-012 remains the owner of the raw four-form creation, fast-forward, force/non-fast-forward update, and deletion matrix; REQ-PUSH-003 validates only this one production-adapter fast-forward integration case.

REQ-PUSH-003 does not include REQ-PUSH-004 force-update or deletion behavior, REQ-PUSH-005 stale-race behavior, server-mandatory multi-command atomicity, denial-audit-failure or quarantine-cleanup-failure alternatives, an accepted-promotion fence or reconciliation, accepted-promotion failure handling, or packaged-listener/network end-to-end operation.

## Consequences
The implemented slices have one application-governance boundary and one target JGit ref authority, so the tested path does not double-apply refs. Durable repository permission remains coarse and comprehensible, while exact immutable profile policy controls refs without a second branch-ACL model. Explicit no-match denial prevents accidental access expansion.

Physical quarantine now prevents undecided and denied objects in the tested one-command slices from entering ordinary hosted storage. REQ-PUSH-001 promotes only after accepted intent and governance; REQ-PUSH-002 retains no incoming object after revoked-permission denial; REQ-PUSH-003 retains no incoming object after exact-policy denial and durably preserves raw command-level evidence. Stable UUID and explicit SHA-1 contracts make the bounded authorization, audit, quarantine, and result evidence unambiguous for R1.

The one-command implementation still does not prove server-mandatory multi-command atomicity. A pending accepted intent does not universally fence other Magrathea mutations, and partial accepted promotion has no validated fence or reconciliation. Audit- and cleanup-failure alternatives, accepted-promotion failure handling, REQ-PUSH-004/005, pack limits, interruption recovery, operational alerts, packaged listener wiring, and network end-to-end operation remain explicit gaps.

## Alternatives Considered
- Add branch-scoped permissions: rejected because durable authorization grants repository push capability while immutable governance policy already owns exact branch/ref decisions.
- Mutate `magrathea:protected-main-via-pr` 1.0.0 or treat no-match as allow: rejected because published profiles are immutable and fail-closed evaluation is an accepted safety property.
- Depend on client-negotiated `atomic`: rejected because server all-or-none behavior must not vary with a client request.
- Allow stock JGit receive-pack to mutate after an application mutation adapter: rejected because it creates two mutation owners and risks double mutation.
- Use stock pre-receive after objects enter the ordinary object database: rejected because it does not provide the required physical pre-policy quarantine.
- Put pack/ref mechanics in application policy code: rejected because JGit and the Git Repository Service own object/ref mechanics while the application owns policy and audit.
- Write only a post-ref accepted audit: rejected because a crash after ref mutation could lose accepted evidence and permit later mutation without reconciliation.
- Claim one transaction across SQLite, objects, and refs: rejected because the selected stores do not share a transaction protocol.

## Evidence
Decision and implementation evidence checked on 2026-07-19:

- [Push requirements](../../src/test/resources/features/push-authorization-and-protected-default-branch.feature) and their [derived inventory](../../src/test/resources/features/README.md): 48 `@implemented-and-validated`, 3 `@implemented-not-e2e-validated`, 33 `@not-implemented`, and zero `needs-review` across 84 requirements. REQ-PUSH-003 is in the bounded middle category; REQ-PUSH-004 and REQ-PUSH-005 remain absent.
- [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) persists and rereads the current direct UUID-scoped `REPOSITORY_PUSH` grant joined to current governance writability in file-backed SQLite.
- [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) performs the current stable-UUID permission query first, then revalidates current writability, binding, and immutable-profile integrity. Missing permission is durably audited before denial. A non-allow exact-policy result is mapped to raw command-level evidence and the policy-denial persistence operation is awaited before denial returns; only an allowed set proceeds to accepted intent.
- [`protected-main-via-pr-1.1.0.yaml`](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml) contains exact `DENY main` and exact `ALLOW feature/navigation`. The scenario-private acceptance assemblies publish that exact resource, select immutable binding revision 2 and semantic hash `sha256:665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d`, revalidate source/storage/compiler/hash integrity, and preserve the separate 1.0.0 source and semantic identity. This is not global catalog or production-bootstrap evidence.
- [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) and [`QuarantinedReceivePackRepository`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/QuarantinedReceivePackRepository.java) form the production in-process protocol boundary used by all three push harnesses. A fresh physical bare quarantine receives the real pack, reads target objects as alternates, exposes target JGit ref authority without advertising client `atomic`, accepts only one command, promotes only accepted reachable objects through JGit, and deletes the attempt directory.
- [`SqliteAcceptedReceivePackAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteAcceptedReceivePackAuditStore.java) persists REQ-PUSH-001 accepted intent and completion. [`SqliteReceivePackPermissionDenialAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteReceivePackPermissionDenialAuditStore.java) transactionally persists the REQ-PUSH-002 `DENIED_PERMISSION` header and exact command rows. [`SqliteRawReceivePackDenialAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteRawReceivePackDenialAuditStore.java) transactionally persists the REQ-PUSH-003 exact raw command-level `Decision.DENY` / `GOV-POLICY-002` evidence. Each corresponding harness closes, reopens, and reloads its exact file-backed SQLite evidence.
- The [REQ-PUSH-002 acceptance harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/RevokedQuarantinedPushAcceptanceHarness.java) coordinates service admission, durable grant deletion, the held quarantine boundary, and the fresh execution query. It proves B absent from ordinary target storage before and after denial, A still ordinarily visible, the complete ref snapshot unchanged, no accepted intent or promotion, quarantine deletion, generic protocol rejection, and reopened sanitized denial evidence.
- The [REQ-PUSH-003 acceptance harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ProtectedMainQuarantinedPushAcceptanceHarness.java) sends one real A-to-descendant-B fast-forward of exact `refs/heads/main` through the production adapter. It verifies fresh current permission/writability and exact profile integrity, policy audit commit before generic JGit rejection, no response leakage, no accepted intent/promotion/completion/ref mutation, quarantine deletion, unchanged ordinary A/B visibility and refs, and exact audit reload after store reopen. REQ-GOV-012 remains the raw four-form matrix owner.
- Late-audit Surefire reports were inspected after the successful full verification. The REQ-PUSH-001, REQ-PUSH-002, and REQ-PUSH-003 XML reports each contain one passing active scenario with zero failures/errors; each runner reports 158 cases and 157 tag-filter skips.

Recorded executable evidence:

- REQ-PUSH-001 historical RED/GREEN evidence: `mvn -pl acceptance-tests -am -Dtest=ReqPush001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` first failed at the absent governed lifecycle and then passed its focused scenario.
- REQ-PUSH-002 historical RED/GREEN evidence: `mvn -pl acceptance-tests -am -Dtest=ReqPush002AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` first failed at the ordinary-storage leak assertion before the execution-time permission query and then passed its one active scenario, all 15 concrete Gherkin steps, and both scenario hooks with zero undefined steps or failures/errors.
- REQ-PUSH-003 RED/GREEN evidence: `mvn -pl acceptance-tests -am -Dtest=ReqPush003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` first ran one scenario / 19 steps and failed at `production governed receive-pack policy-denial audit boundary: expected <1> but was <0>`. The same command then passed one scenario / 19 steps with zero undefined steps or failures/errors.
- Late-audit shared-path regression: `mvn -pl acceptance-tests -am '-Dtest=ReqPush001AcceptanceTest,ReqPush002AcceptanceTest,ReqPush003AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test` passed 3 scenarios / 48 concrete Gherkin steps with zero failures/errors.
- `mvn -pl acceptance-tests -am '-Dtest=ReqGov012AcceptanceTest,ReqSshSvc*AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test` passed the REQ-GOV-012 plus SSH-service regression: 14 scenarios / 104 concrete Gherkin steps with zero failures/errors.
- `mvn -pl repository-governance-reactive-repository-application,repository-governance-reactive-application,repository-governance-reactive-infrastructure,ssh-transport-reactive-infrastructure,acceptance-tests -am verify` passed the affected reactor with zero failures/errors.
- Late-audit `mvn verify` passed all 26 reactor projects with zero failures/errors.

This evidence supports only the three `implemented-not-e2e-validated` one-command slices. It does not support an accepted-promotion fence or reconciliation, server-mandatory multi-command atomicity, audit- or cleanup-failure alternatives, REQ-PUSH-004 or REQ-PUSH-005, a packaged listener, or network end-to-end operation.

## Related Requirements
- [REQ-PUSH-001 through REQ-PUSH-005](../../src/test/resources/features/push-authorization-and-protected-default-branch.feature)
- [REQ-GOV-012](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature)
- [REQ-SSH-SVC-002](../../src/test/resources/features/restricted-ssh-git-services.feature)

## Related ADRs
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md)
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
- [ADR 0010](0010-use-durable-mutation-fence-for-recoverable-cross-store-migration.md)
