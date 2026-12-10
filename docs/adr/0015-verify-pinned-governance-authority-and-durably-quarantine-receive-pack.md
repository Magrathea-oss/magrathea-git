# ADR 0015 — Verify pinned Governance Git authority and durably quarantine receive-pack

## Status
Accepted

Architecture state: Implementation-informed. [REQ-GOV-020](../../src/test/resources/features/governance-git-operational-boundaries.feature) is now `@partial` through the bounded production in-process receive-pack slice described below. The current inventory remains 48 `implemented-and-validated`, 5 `implemented-not-e2e-validated`, 1 `partial`, and 30 `not-implemented` across 84 requirements.

## Context
Governance Git is the authority for immutable published profile versions and repository binding revisions under [ADR 0009](0009-persist-repository-governance-in-private-local-git.md). Disposable projections and caches are not authority. [ADR 0014](0014-govern-receive-pack-as-one-quarantined-server-atomic-operation.md) places final execution-time governance immediately before accepted intent, object promotion, and hosted-ref mutation, while incoming objects remain in a physical per-attempt quarantine.

at the clean revision, the available reads do not form one repository-scoped verified-authority operation:

- `LocalBareGovernanceGitStore` resolves the Governance Git ref again while reading individual records and creates a missing bare store during read-oriented calls.
- Its current-binding read selects the greatest decoded revision but does not prove canonical, unique, contiguous repository history or reject conflicting records that claim the same greatest logical revision.
- `ExecuteGovernedReceivePackUseCase` separately resolves a binding and profile. It checks useful profile representation and semantic invariants, but it does not prove that all authority bytes came from one pinned Governance Git commit.
- `RebuildGovernanceProjectionsUseCase` checks storage/compiler compatibility, binding contiguity and uniqueness, profile/binding agreement, and a semantic hash derived from persisted normalized fields. It is a whole-store projection-rebuild boundary, not a receive-pack guard; it neither pins all reads to one commit nor creates durable quarantine state.
- No dedicated durable repository-scoped quarantine fence exists. The Namespace Catalog write-state constraint admits only `GOVERNANCE_BOOTSTRAP_PENDING` and `GOVERNANCE_WRITABLE`, and ordinary policy-denial evidence assumes a verified profile identity that authority corruption cannot honestly provide.

A corruption denial without durable state would allow a later attempt after a process restart or after authority bytes happen to become readable. Conversely, changing Namespace Catalog bootstrap state would conflate repository provisioning with governance-integrity quarantine.

The first honest Story-BDD increment is therefore one representative production in-process SSH receive-pack slice. It is not universal REQ-GOV-020 coverage.

## Decision

### Pinned verified-guard

Introduce a repository-scoped verified-authority operation for receive-pack admission. It opens an already existing private Governance Git store without provisioning, resolves the authority ref exactly once, pins that existing commit and tree, and performs every binding, source, and manifest read against that pinned commit. A missing store, ref, commit, tree, or referenced object is an integrity failure; a read must never create or initialize missing authority.

Run this operation in `ExecuteGovernedReceivePackUseCase` after current repository permission and writability checks but immediately before any accepted intent, ordinary policy evaluation that would write a policy denial, object promotion, accepted completion, or hosted-ref mutation. Blocking Git, filesystem, compiler, and SQLite work remains behind explicit bounded schedulers.

For the requested stable repository UUID, the operation must verify all of the following before it returns trusted policy authority:

1. Every relevant binding record is strictly decoded, round-trips to its canonical representation, occupies its one canonical repository/revision location, and agrees with the requested repository UUID.
2. Logical binding revisions are positive, unique, and contiguous from revision 1. There is exactly one record at the greatest logical two records claiming the same greatest repository revision are ambiguous even if one would otherwise sort first.
3. The greatest binding names one exact family, version, and semantic hash. The verifier reads that exact profile source and manifest from the same pinned it does not resolve `latest`, another version, or a second commit.
4. The manifest itself is canonical and its family/version identity agrees with its canonical location and the binding. Its storage schema and compiler identity are explicitly supported by the running verifier.
5. The exact source is strictly recompiled through the public compiler. The resulting family, version, and complete normalized semantic fields agree with both the source identity and every persisted normalized field. Missing, additional, or changed persisted normalized fields fail verification.
6. The semantic hash is recomputed from the strictly derived normalized semantics. It agrees with the persisted manifest hash, the binding hash, and the compiled policy snapshot. Agreement among only the persisted normalized fields, manifest, and binding is insufficient when strict recompilation derives different semantics.

Only the verified result may provide the binding and compiled policy used for this receive-pack attempt. A disposable projection, cache, caller-supplied accepted context, alternate profile, moving `latest`, or platform invariants alone cannot satisfy or bypass this check.

The first Story slice exercises real Governance Git corruption rather than stubs or exception labels:

- the exact bound source tree entry references a missing Git object
- the source has changed policy semantics while the old semantic hash is retained
- the exact manifest declares an unsupported storage schema; and
- two conflicting binding records claim the same greatest logical revision for the repository.

These cases map to stable typed integrity categories. Internal exception text, raw authority bytes, filesystem locations, ref layout, and profile details are not tenant diagnostics.

### Dedicated durable quarantine overlay

Persist governance-integrity quarantine in a dedicated repository-scoped SQLite overlay rather than adding `QUARANTINED` to Namespace Catalog bootstrap/writability state. The overlay is an admission fence for this receive-pack path and does not move profile or binding authority out of Governance Git.

When the pinned verifier reports an integrity failure, one SQLite transaction must:

- activate or preserve the repository's `QUARANTINED` overlay; and
- persist bounded typed operator evidence containing only a server-controlled attempt identifier, stable repository UUID, stable integrity category and verification stage, pinned Governance Git commit object ID when one was resolved, and occurrence timing.

The evidence must not fabricate a trusted profile family, version, semantic hash, or binding revision. It must not be written as ordinary policy denial, accepted intent, or accepted completion. Repeated detection is idempotent for the active fence and remains bounded by an explicit evidence-retention policy rather than storing corrupt source, manifests, stack traces, or unbounded exception text.

The transaction commits before application control returns the classified denial. A failure to persist that transaction still fails the current receive-pack closed and permits no promotion or ref mutation, but recovery from quarantine-store or evidence-store failure is outside this slice.

A committed fence survives SQLite close/reopen and process reconstruction. Restoring the missing object or original authority bytes does not clear it. Clearance requires a separately authorized repair and pinned reverification operation; its authorization, workflow, evidence, and recovery are outside this ADR's first slice.

A receive-pack attempt encountering either an existing fence or a new verification failure returns only the generic Git rejection `ref update rejected`. It exposes no private authority detail to the tenant, creates no accepted intent or completion, creates no ordinary policy-denial audit, promotes no incoming object, and changes no hosted ref. The physical receive-pack quarantine is removed through the existing denial cleanup path, without an erasure or garbage-collection claim.

### Deliberately bounded effect

This decision's first implementation slice fences only production in-process receive-pack for the affected repository. It does not claim a universal application mutation fence or multi-process exclusion. All other Magrathea mutation paths, startup paths, and repair paths remain outside this fence until separately designed and validated.

The slice does not include packaged-listener or network end-to-end validation, startup fan-out, repair or clearance, audit/quarantine-store failure recovery, multi-process claims, universal mutation admission, accepted-promotion recovery, or broader reconciliation. Hosted Git object and ref visibility remains unchanged on the four corruption denials.

[REQ-GOV-019](../../src/test/resources/features/governance-git-operational-boundaries.feature) is `@partial` through separate development verification of private-store isolation across the catalog, web, Code Review and native SSH. Webhook, import, and mirror isolation await those integrations. [Development verification](../reports/development-review-sample.md#governance-git-isolation).

## Consequences

Receive-pack cannot authorize from a mixture of Governance Git commits or silently provision empty authority. Strict source recompilation and identity/hash agreement prevent a self-consistent but corrupt persisted projection from becoming authority. Ambiguous logical heads fail closed instead of relying on path or iteration order.

The dedicated SQLite overlay preserves the distinction between Namespace Catalog provisioning state and governance-integrity quarantine. Operators receive stable, bounded evidence while tenants receive no private-store detail. Availability is intentionally reduced: repairing authority bytes alone does not restore receive-pack until a separately authorized reverification clears the fence.

The decision adds a cross-store boundary but does not claim a transaction across SQLite, Governance Git, physical receive-pack quarantine, hosted objects, and hosted refs. For the denied slice, the authority-verification failure precedes accepted intent, promotion, and ref mutation, and the SQLite transaction makes only the fence and operator evidence atomic with each other.

Because other mutation and lifecycle paths do not yet consume this overlay, they remain explicit safety gaps. A GREEN receive-pack slice would justify only `@partial` for REQ-GOV-020.

## Alternatives Considered

- Reuse the disposable projection or compiled cache as authority: rejected because it can remain allowing after Governance Git corruption and is explicitly rebuildable.
- Fall back to another profile, `latest`, or platform invariants alone: rejected because it changes the repository's exact authoritative policy under failure.
- Resolve binding and profile through separate moving-head reads: rejected because records from different commits can produce an authority state that never existed atomically.
- Create an empty Governance Git store when a read finds none: rejected because an authority read must not mutate storage or turn missing authority into a valid empty state.
- Select the greatest decodable binding and ignore duplicate greatest revisions: rejected because ordering cannot resolve conflicting logical authority.
- Trust persisted normalized fields and their retained hash without strict source recompilation: rejected because jointly altered or stale persisted fields can be internally consistent while disagreeing with source semantics.
- Add `QUARANTINED` to Namespace Catalog write state: rejected for this slice because bootstrap/writability state and governance-integrity quarantine have different authority, lifecycle, evidence, and clearance semantics.
- Record the failure as an ordinary policy denial: rejected because policy-denial evidence requires a verified binding/profile identity and corruption provides none.
- Clear quarantine automatically when authority bytes become readable: rejected because readability alone does not establish authorized repair, complete reverification, or operator acknowledgement.
- Claim every mutation path is fenced by the first overlay consumer: rejected because only the production in-process receive-pack boundary is in scope.

## Evidence

Decision basis checked on 2026-07-20 at the clean revision: 
- [REQ-GOV-020](../../src/test/resources/features/governance-git-operational-boundaries.feature) defines four fail-closed integrity examples and is now `@partial`.
- [`LocalBareGovernanceGitStore`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareGovernanceGitStore.java) contains the current moving-ref reads, greatest-binding selection, and read-time store provisioning described in Context.
- [`RebuildGovernanceProjectionsUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/RebuildGovernanceProjectionsUseCase.java) contains useful whole-authority compatibility, normalized-field hash, binding-history, and identity checks but is not the pinned receive-pack check.
- [`ExecuteGovernedReceivePackUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteGovernedReceivePackUseCase.java) currently performs separate binding/profile resolution and writes accepted intent or ordinary policy denial; it has no durable integrity-quarantine port.
- [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) constrains current catalog write state to bootstrap-pending or governance-writable, supporting a separate overlay rather than a bootstrap-state change.
- [`LocalBareSshGitProtocolAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/LocalBareSshGitProtocolAdapter.java) supplies the existing production in-process physical quarantine, generic receive-pack rejection, accepted-only promotion boundary, and denial cleanup reused by the planned Story slice.
- REQ-GOV-020 verified authority precondition (internal)
- REQ-GOV-020 durable quarantine fence (internal)

No production behavior, RED/GREEN result, semantic validation, packaged runtime evidence, or network end-to-end evidence exists for this ADR at this checkpoint.

## Related Requirements

- [REQ-GOV-020](../../src/test/resources/features/governance-git-operational-boundaries.feature)
- [REQ-GOV-019](../../src/test/resources/features/governance-git-operational-boundaries.feature)

## Related ADRs

- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
- [ADR 0010](0010-use-durable-mutation-fence-for-recoverable-cross-store-migration.md)
- [ADR 0014](0014-govern-receive-pack-as-one-quarantined-server-atomic-operation.md)
