# ADR 0010 — Use a durable mutation fence for recoverable cross-store migration

## Status
Accepted

Architecture state: Planned. This decision records the accepted semantic and planning contract for D40 / REQ-GOV-040. REQ-GOV-040 remains `@not-implemented`. There is no production-behavior, semantic-validation, recovery-test, or operational evidence for this decision.

## Context
Post-R1 repository-governance family migration may need to coordinate mutable lifecycle and intent state in SQLite, hosted Git objects and refs, and an immutable binding revision in Governance Git. Those authorities do not share a transaction. Atomic hosted-Git ref updates and a logical compare-and-set append in Governance Git cannot make SQLite, hosted Git, and Governance Git one atomic system.

An unfenced sequence could expose an intermediate repository to another Magrathea-mediated mutation. Moving the binding first could authorize behavior against refs that have not migrated. Moving refs first without durable intent and recovery could leave the repository under the old binding with a new topology. A best-effort rollback cannot safely erase an already authoritative binding revision or compensate over intervening writes.

REQ-GOV-040 therefore cannot mean instantaneous all-store atomicity under the selected storage architecture. It requires recoverable atomicity as observed by Magrathea-mediated users, with durable evidence and fail-closed recovery.

## Decision
Implement REQ-GOV-040 as a recoverable cross-store saga protected by a durable repository mutation fence.

A published migration edge pins the exact source and target profile families, versions, semantic hashes, compiler version, schema version, limit-set version, allowed exact ref and default-branch effects, and target conformance rule. It permits no graph rewrite, moving version, implicit activation at publication, arbitrary migration script, or external repository import. A migration request pins the expected binding revision, source and target hashes, complete repository snapshot token, semantic-diff hash and acknowledgement, actor, idempotency key, and operation fingerprint.

Execution follows this order:

1. Reauthorize at execution time, load complete current facts, validate the published edge and target conformance plan, and atomically persist a SQLite `PREPARED` intent with the repository mutation fence.
2. Stage any bounded Git objects required by the exact plan without advertising them or changing user-visible refs.
3. Apply every hosted-Git ref effect and an internal migration marker in one expected-object-ID atomic ref transaction.
4. Append the exact target binding revision to Governance Git by logical compare-and-set, retaining the immutable source and prior binding history and recording the actor, source, target, semantic diff, and effect plan.
5. Verify target conformance, persist SQLite `COMPLETED`, remove the internal marker, and release the fence.

The fence is mandatory admission state checked by every Magrathea-mediated mutation path. While an intent is open, mutations fail closed with `RECOVERY_REQUIRED`. Reads report migration or quarantine state honestly and do not represent an intermediate state as fully migrated. The internal marker is nonadvertised, non-user-writable, bound to the operation fingerprint and exact post-ref set, and used only for recovery evidence.

A startup and scheduled reconciler processes open intents idempotently:

- Before hosted-Git effects, it may cancel the exact intent and remove the fence.
- After hosted-Git effects but before the Governance Git binding append, it completes the preauthorized append only when the intent, marker, exact post-ref set, and target artifact all agree. Otherwise it applies the precomputed exact inverse expected-ID ref batch and marks the migration abandoned.
- If neither forward completion nor exact inverse compensation is safe, it retains the fence and places the repository in `QUARANTINED` state for operator action.
- After the target binding revision has been appended, it never silently restores or rewrites the old binding history. It completes the exact remaining steps when safe; otherwise it quarantines the repository and requires a separately authorized migration or remediation.

Authorization changes can prevent a new migration command but do not erase the system's duty to finish, compensate, or quarantine an exact previously authorized intent. Recovery preserves complete cross-store evidence. The reconciler requires bounded retries, alerts, tested crash points, inverse-plan validation, and an operator runbook. Blocking SQLite, Git, and filesystem work remains behind explicit bounded schedulers.

This decision does not claim a distributed transaction or atomicity across SQLite, hosted Git objects/refs, and Governance Git. It does not enable family migration in R1. Implementation begins only after the authoritative requirement is synchronized and meaningful RED behavior evidence exists.

## Consequences
Magrathea-mediated users cannot mutate a repository through an intermediate migration state. Exact expected IDs, the internal marker, immutable binding history, and durable intent make forward completion and compensation inspectable and bounded. Unsafe ambiguity fails closed in quarantine instead of silently selecting a profile or topology.

The design introduces availability and operational costs. A crashed migration can fence a repository until reconciliation or operator action. Every mutation path must honor the fence; one bypass would invalidate the guarantee. Reconciliation, marker protection, crash-point testing, alerts, storage backup coordination, and runbooks become required implementation work.

Git object insertion may precede a failed ref transaction and leave unreachable staged or promoted objects for audited cleanup. Hosted-Git atomic ref effects do not include Git-object insertion, SQLite state, or Governance Git history. Once the target binding is authoritative, automatic rollback to the old family is prohibited.

REQ-GOV-040 remains planned and `@not-implemented`. The current executable inventory is 45/84 `implemented-and-validated` and 39/84 not implemented, with zero `needs-review`; completion of the separate bounded Namespace Catalog Phase 1 SQLite trio changes only the integrated inventory and adds no implementation evidence for REQ-GOV-040.

## Alternatives Considered
- Claim atomicity across SQLite, hosted Git, and Governance Git: rejected because the selected authorities have no shared transaction or commit protocol.
- Move the binding before refs without a fence: rejected because new policy could become authoritative over an unmigrated topology.
- Update refs and append the binding with best-effort cleanup: rejected because a crash or concurrent mutation could make rollback unsafe or ambiguous.
- Automatically restore the old binding after target activation: rejected because Governance Git history is immutable and the target may already be authoritative.
- Co-locate tenant binding authority in hosted Git to imitate one transaction: rejected because it violates the accepted storage-authority boundaries and still would not include SQLite.
- Permit arbitrary scripts, graph rewrites, external imports, or moving targets: rejected because they are not bounded, deterministic migration edges.
- Leave an uncertain repository writable: rejected because continued mutation can destroy the evidence needed for safe completion or compensation.

## Evidence
Decision basis refreshed and checked on 2026-07-14:

- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md) accepts D40 as part of the wider ambiguity-resolution package while preserving the R1 prohibition on family switching.
- [REQ-GOV-040](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature) records post-R1 family migration and remains `@not-implemented`.
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-needs-review-ambiguity-audit-2026-07-14.md` identifies literal cross-store atomicity as incompatible with the selected architecture and recommends this fenced recoverable saga.

No implementation evidence exists. In particular, there is no validated durable fence, migration marker, reconciler, recovery/compensation flow, quarantine behavior, cross-store crash test, or operator runbook. Existing REQ-GOV-007 same-family binding activation and REQ-GOV-015/016 lifecycle journals do not implement or validate REQ-GOV-040.

## Related Requirements
- [REQ-GOV-040](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature)

## Related ADRs
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0007](0007-apply-pragmatic-cqrs-over-one-metadata-store.md)
- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md)
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
