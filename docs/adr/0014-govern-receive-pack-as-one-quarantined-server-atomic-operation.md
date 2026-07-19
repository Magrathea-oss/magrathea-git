# ADR 0014 — Govern receive-pack as one quarantined server-atomic operation

## Status
Accepted

Architecture state: Accepted target / partially implementation-informed. [REQ-PUSH-001](../../src/test/resources/features/push-authorization-and-protected-default-branch.feature) is `@implemented-not-e2e-validated` for the exact one-command in-process slice recorded below; it is not `implemented-and-validated`. REQ-PUSH-002 through REQ-PUSH-005 remain `@not-implemented`.

The accepted target still includes physical pre-policy quarantine, server-mandatory complete-command-set atomicity, a universal Magrathea mutation fence with reconciliation, durable denial behavior, and the final single-handoff runtime boundary. The current slice does not implement or validate those parts, packaged-listener wiring, or final network end-to-end push operation.

## Context
A receive-pack request crosses several authorities. Namespace Catalog owns stable repository identity, current repository writability, and durable permissions. Repository Governance owns immutable profiles, bindings, policy decisions, and application audit. Hosted Git storage owns objects and refs. SSH Transport authenticates and admits a strictly parsed Git service request but must not become a second policy or mutation owner.

Evidence establishes related boundaries and the current implementation subset:

- [REQ-GOV-012](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) denies protected-main creation, fast-forward, force/non-fast-forward update, and deletion after resolving the current exact binding and profile. It durably audits denial and never invokes its separate mutation adapter. It does not validate an allowed raw mutation, physical object quarantine, SSH integration, or accepted audit.
- [REQ-SSH-SVC-002](../../src/test/resources/features/restricted-ssh-git-services.feature) admits exact `git-receive-pack` by authenticated principal and stable repository identity. Its separate acceptance assembly deliberately denies the proposed update and does not establish packaged runtime wiring or the governed accepted-push path.
- The current [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) wraps stock JGit receive-pack with typed pre-receive admission and post-receive completion. In the REQ-PUSH-001 assembly, stock JGit is the only mutation owner; application orchestration does not invoke a second ref adapter.
- The immutable [`magrathea:protected-main-via-pr` 1.0.0 profile](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.0.0.yaml) still contains exact deny for `main` but no allow for `feature/navigation`. The common compiler denies when no exact rule matches, so an unprotected branch is not implicitly allowed.
- Stock JGit receive-pack writes an incoming pack to the ordinary repository object database before pre-receive processing and makes a ref batch atomic only when the client negotiates Git's `atomic` capability. The current accepted slice retains those defaults: it has neither physical pre-policy quarantine nor evidence of server-mandatory all-or-none multi-command semantics.

The accepted target therefore remains broader than the implemented slice: one mutation owner and current policy authority now have evidence, while physical containment, mandatory complete-set atomicity, universal fencing/reconciliation, and denial lifecycle behavior remain open.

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

The REQ-PUSH-001 evidence exercises one command only. Stock JGit performs its exact expected-old SHA-1 update, but one-command acceptance cannot establish server-mandatory multi-command atomicity. The complete-set contract remains mandatory target architecture rather than a client option, and multi-command validation is not claimed by this scenario.

### Physical quarantine and JGit ownership

Create a fresh physical quarantine for each attempt before policy evaluation. Incoming objects and their received closure remain outside the ordinary hosted object database and are not advertised, fetchable, or visible through normal repository readers while the attempt is undecided. JGit-backed infrastructure parses and validates the pack and exposes only typed, bounded facts to application orchestration.

Discard quarantine on denial or pre-promotion failure. Promote objects only after the complete set is allowed, the accepted intent is durable, and the final execution-time permission, writable-state, binding, and profile checks succeed. Then use the same JGit-owned adapter for the one server-mandatory atomic expected-ID ref transaction and exact post-transaction verification.

The current implemented slice does not create that quarantine or perform accepted-only promotion. It sends the real descendant pack to stock JGit `ReceivePack`, which writes the pack into ordinary hosted object storage before the pre-receive policy decision. Denial cleanup and quarantine disposal are therefore not implemented or validated by REQ-PUSH-001.

JGit owns pack, object, graph, object-promotion, ref-locking, reftable, compare-and-set, command-result, and repository-resource mechanics. Application code owns authorization composition, policy evaluation, attempt identity, decision precedence, audit, intent, fencing, and reconciliation state. Application policy code does not reimplement Git storage mechanics, and JGit hooks do not decide application permission or profile policy.

Object promotion, the hosted ref transaction, and SQLite journal changes do not form one distributed transaction. A failed final compare-and-set may leave promoted but unreachable objects for audited retention and later cleanup; it must not leave a visible ref update or report acceptance.

### Durable audit, intent, fence, and reconciliation state

Generate a server-controlled attempt identifier and deterministic request fingerprint. For a denied set, persist terminal denied audit before releasing the denial response. If denial audit cannot be persisted, still reject the push, discard quarantine, expose only a sanitized retryable failure, and make no ref change.

For an allowed set, persist durable accepted intent and acquire the repository mutation fence before object promotion. The intent records the stable repository UUID, authenticated principal and server-derived SSH identity evidence, exact current permission and writable-state decisions, binding/profile identity and hash, invocation kind, complete ordered command set, expected and proposed SHA-1 IDs, policy decisions, and attempt fingerprint.

After promotion and the atomic ref transaction, verify every JGit command result and the complete resulting ref set. Only then persist terminal accepted completion/audit and release the fence. The accepted record includes the exact mechanical results and resulting IDs and must survive reopening the audit store.

The current slice implements only the accepted journal subset: [`SqliteAcceptedReceivePackAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteAcceptedReceivePackAuditStore.java) writes a file-backed SQLite `PENDING` accepted intent before JGit may update the ref, then records `ACCEPTED` completion only after typed JGit `OK` and exact post-state evidence. Both intent and completion survive close/reopen. It does not implement a universal mutation fence, request fingerprint, reconciliation state, denial audit, or denial cleanup behavior.

In the accepted target, an open or ambiguous accepted intent keeps the repository fenced against every Magrathea-mediated mutation until reconciliation establishes the exact outcome. Persist enough pre-state, intended post-state, command results, and observed reconciliation state to distinguish safe completion from ambiguity. Automatic startup/scheduled reconciliation, crash-window recovery, cleanup policy, and an operator runbook remain later work.

### SSH handoff and single mutation

For receive-pack, SSH Transport passes the authenticated principal, stable repository UUID, complete protocol input, and output streams to the governed attempt boundary and waits for one typed result. It maps that result to Git protocol command outcomes and sanitized messages.

SSH Transport never applies accepted refs before or after the governed attempt. The governed JGit quarantine/mutation adapter is the sole accepted object-promotion and ref-mutation owner. The target path must not both delegate an allowed set to that adapter and then let stock `ReceivePack` apply the same commands after a pre-receive hook. The existing denial-only REQ-SSH-SVC-002 hook remains valid evidence for service admission and fail-closed denial, but it is not the final accepted-push runtime boundary.

The current REQ-PUSH-001 slice uses a narrower in-process path through the production `LocalBareSshGitProtocolAdapter`: typed application admission precedes one stock-JGit mutation, and typed completion follows JGit result and post-state verification. No application mutation adapter is invoked, so the tested path has one mutation owner. It does not validate the final quarantine-owning handoff, a packaged listener, or network end-to-end operation.

### First sequential slice

Limit foundation plus REQ-PUSH-001 to one real accepted fast-forward of `refs/heads/feature/navigation` from commit A to commit B, where B is a real descendant of A. The accepted target's complete conformance criteria remain:

- route resolution to one real stable UUID;
- current durable direct `REPOSITORY_PUSH` and `GOVERNANCE_WRITABLE` state;
- the explicitly bound new same-family profile version with exact feature allow and main deny;
- exact SHA-1 A-to-B command evidence;
- physical quarantine before policy and accepted-only promotion;
- one server-mandatory atomic expected-ID JGit update with result `OK` and exact post-ref verification; and
- durable accepted intent and terminal accepted audit that survive store reopen.

The `@implemented-not-e2e-validated` slice now establishes the UUID-scoped durable grant and writable state; execution-time permission, binding revision/family/version/hash, immutable source/storage/compiler, and semantic-integrity revalidation; exact `1.1.0` deny-main/allow-feature policy with fail-closed no-match and preserved 1.0.0; a real A-to-descendant-B pack through the production protocol adapter; stock JGit as the only mutation owner with expected-old SHA-1 result `OK` and exact B post-state; and file-backed SQLite accepted intent/completion surviving close/reopen.

It does not establish the target's physical quarantine, accepted-only object promotion, server-mandatory multi-command atomicity, mutation fence/reconciliation, or denial lifecycle. It also does not claim REQ-PUSH-002 through REQ-PUSH-005, protected-main transport mappings, execution-time revocation behavior, stale-race behavior, arbitrary pack/object/timeout limits, interruption recovery, cleanup, production load suitability, packaged SSH listener wiring, deployment reachability, or end-to-end operation through a packaged server.

## Consequences
The implemented slice has one application admission and one stock-JGit mutation, so the tested path does not double-apply refs. Durable repository permission remains coarse and comprehensible, while exact immutable profile policy controls refs without a second branch-ACL model. Explicit no-match denial prevents accidental access expansion.

When the accepted target is fully implemented, physical quarantine prevents rejected received objects from entering ordinary hosted storage, and server-mandatory atomic expected-ID updates protect the complete command set independently of client capability negotiation. Stable UUID and explicit SHA-1 contracts already make the validated one-command authorization, audit, and result evidence unambiguous for R1.

Until that target is implemented, stock JGit places the received pack in ordinary object storage before policy, and a pending accepted intent does not universally fence other Magrathea mutations. The one-command result does not prove multi-command atomicity. The target custom staging boundary, denial behavior, fencing/reconciliation, pack limits, recovery policy, cleanup, operational alerts, and packaged runtime wiring remain explicit gaps.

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

- [Push requirements](../../src/test/resources/features/push-authorization-and-protected-default-branch.feature) and their [derived inventory](../../src/test/resources/features/README.md): 48 `@implemented-and-validated`, 1 `@implemented-not-e2e-validated`, 35 `@not-implemented`, and zero `needs-review` across 84 requirements.
- [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) persists and rereads the current direct UUID-scoped `REPOSITORY_PUSH` grant joined to current governance writability in file-backed SQLite.
- [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) rereads current permission/writability, binding revision/family/version/hash, and immutable profile source/storage/compiler/semantic integrity before persisting accepted intent and returning admission.
- [`protected-main-via-pr-1.1.0.yaml`](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml) contains exact `DENY main` and exact `ALLOW feature/navigation`. The [acceptance harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/AuthorizedFeaturePushAcceptanceHarness.java) loads that resource from the infrastructure dependency, publishes it into the scenario's private Governance Git, verifies fail-closed no-match, and verifies the separate 1.0.0 source and semantic identity remain preserved. This is not global catalog or production-bootstrap evidence.
- [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) is the production in-process protocol boundary used by the acceptance harness. Stock JGit receives the real pack, owns the sole expected-old ref mutation, and exposes typed command results followed by exact post-state verification.
- [`SqliteAcceptedReceivePackAuditStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteAcceptedReceivePackAuditStore.java) persists accepted intent and completion in file-backed SQLite; the acceptance harness closes, reopens, and reloads the exact accepted evidence.
- Current Surefire reports were inspected after the final implementation runs. `acceptance-tests/target/surefire-reports/TEST-works.magrathea.git.acceptance.ReqPush001AcceptanceTest.xml` contains the passing active REQ-PUSH-001 scenario, and the current report set contains no failure or error entries.

Recorded executable evidence:

- Meaningful RED: `mvn -pl acceptance-tests -am -Dtest=ReqPush001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` failed the one scenario at the explicitly absent governed lifecycle. Cucumber reported 12 steps: 8 passed, 1 failed, and 3 skipped, with zero undefined steps.
- Focused GREEN: the same Maven command passed 1 scenario and all 12 steps with zero failures/errors.
- `mvn -pl acceptance-tests -am -Dtest=ReqGov012AcceptanceTest,ReqSshSvc001AcceptanceTest,ReqSshSvc002AcceptanceTest,ReqSshSvc003AcceptanceTest,ReqSshSvc004AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test` passed the GOV012 plus SSH regression: 375 tests, zero failures/errors.
- `mvn -pl acceptance-tests -am -Dtest='*AcceptanceTest,!ReqPush001AcceptanceTest' -Dsurefire.failIfNoSpecifiedTests=false test` passed the pre-existing implemented-suite regression, with the dedicated REQ-PUSH runner covered separately: 3,302 tests, zero failures/errors.
- `mvn -pl namespace-catalog-reactive-infrastructure,repository-governance-reactive-infrastructure,ssh-transport-reactive-infrastructure,acceptance-tests -am verify` passed the affected reactor: 3,377 tests, zero failures/errors.
- `mvn verify` passed the full reactor: 3,377 tests, zero failures/errors.
- Final post-documentation checkpoint: `./mvnw -B verify` passed all 26 reactor projects; acceptance Surefire reported 3,377 tests, 0 failures/errors, and 3,301 skipped; total reactor time 19.093 s.

This evidence supports only the implemented-not-e2e-validated subset. It does not support physical quarantine, universal mutation fencing/reconciliation, denial cleanup/audit behavior, server-mandatory multi-command atomicity, REQ-PUSH-002 through REQ-PUSH-005, a packaged listener, or final network end-to-end operation.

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
