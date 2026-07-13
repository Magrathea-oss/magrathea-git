# ADR 0009 — Persist Repository Governance authority in a private local Git store

## Status
Accepted

Architecture state: Partial. Semantic ports and the private local Governance Git adapter implement validated publication, initial-binding, canonical persistence, authority enumeration, and deterministic projection-rebuild slices. Current implemented-and-validated Repository Governance requirements are REQ-GOV-001, REQ-GOV-002, REQ-GOV-003, REQ-GOV-004, REQ-GOV-008, REQ-GOV-009, REQ-GOV-010, REQ-GOV-011, REQ-GOV-012, REQ-GOV-018, REQ-GOV-025, and REQ-GOV-026; the persistence behavior in this ADR directly supports the binding, publication, and rebuild slices of REQ-GOV-001, REQ-GOV-004, REQ-GOV-018, and REQ-GOV-026. REQ-GOV-010 through REQ-GOV-012 consume the exact authoritative binding during validated bootstrap or raw-command evaluation, but do not add a new Governance Git persistence capability. REQ-GOV-012 persists denial audit in the separate SQLite audit authority selected by this decision. REQ-GOV-013, REQ-GOV-027, later binding lifecycle, and broad profile lifecycle and enforcement remain absent. The accepted persistence decision as a whole is not fully implemented.

## Context
ADR 0008 requires immutable profile versions, exact repository bindings, revision history, semantic hashes, and explicit compare-and-set updates. These records benefit from immutable content and version history, but treating their persistence repository as a tenant repository would recursively mix application persistence with the hosted-repository domain.

ADR 0004 selected SQLite as the initial authority for application metadata, including the governance configuration then contemplated. The accepted Repository Governance model now needs a narrower authority allocation: immutable published profile versions and repository binding revisions have their own semantic persistence ports and authority, while drafts, audit, hosted repositories, pull requests, permissions, and other application metadata retain their separately declared authorities.

Compiled policy snapshots and Policy panel query models are optimized runtime and read representations. Making them co-authoritative would create drift and ambiguous recovery behavior.

## Decision
Repository Governance exposes behavior-focused semantic ports such as `WorkflowProfileRepository` and `WorkflowBindingRepository`. Domain and application code use profile versions, binding revisions, exact versions, and semantic content hashes. They do not expose or depend on Git commits, trees, refs, reflogs, packs, lockfiles, filesystem paths, or object database operations.

An infrastructure adapter implements those ports using a private, local bare **Governance Git** store under application-owned durable storage. Authoritative immutable profile YAML/version records and authoritative repository binding revisions are persisted through the semantic ports. Adapter-internal commits, refs, and compare-and-set updates are storage mechanics, not domain concepts.

Governance Git is not a `HostedRepository`. It has no Namespace Catalog identity or entry and is never tenant exposed, resolved, advertised, cloned, fetched, pushed, listed, or associated with tenant SSH, Git HTTP, web repository routes, pull requests, webhooks, imports, or mirrors. Its filesystem location and internal ref layout are private implementation details.

Every semantic write supplies an expected logical revision. The adapter serializes writes, uses process and operating-system locking where required, and applies adapter-internal Git compare-and-set and atomic ref transactions. A conflict causes re-read and semantic revalidation rather than blind overwrite or rebase. Initial operation is single-writer; multi-instance writes require a separately accepted coordination, fencing, and shared-storage design.

Normalized and compiled policy snapshots, catalog views, repository-binding lookups, and Policy panel query models are rebuildable projections. They are keyed and verified by the authoritative logical revision/content hash together with schema and compiler version. A projection or cache never activates a binding and is never a second authority. Runtime mutation admission verifies the exact authoritative binding revision and hash; rebuilding or compilation performs blocking Git/filesystem work only on explicit bounded schedulers.

Security and policy-decision audit remains a dedicated append-only authority rather than being inferred from Git history. Cross-store commands use idempotency, durable intent or outbox where needed, and reconciliation because no transaction spans Governance Git, hosted code refs, metadata storage, and audit. Corruption, unsupported format, hash mismatch, missing authority, or irreconcilable ambiguity quarantines affected governance writes and fails closed; it never falls back to another profile, `latest`, platform invariants alone, or an unverified stale cache.

The adapter owns private-store provisioning, restrictive ownership and permissions, canonical-path and symlink defenses, integrity checking, backup, restore, storage-schema migration, and deterministic projection rebuild. Complete-store backup and isolated restore verification must preserve the authoritative records and be coordinated with other application authorities at a documented consistency point.

This decision refines ADR 0004 only for authoritative immutable Repository Governance profile versions and repository binding revisions. SQLite remains the initial authority for other application metadata, including mutable non-enforcing drafts unless a later decision assigns them elsewhere, and remains separate from Git object/ref authority for tenant-hosted repositories.

## Consequences
The domain retains semantic persistence boundaries while Git supplies immutable local history and compare-and-set mechanics inside infrastructure. Hosted-repository identity and namespace logic cannot recurse into application persistence, and tenant-facing Git services cannot reach governance state.

Compiled runtime snapshots and query models can be discarded and rebuilt, reducing dual-authority risk. Runtime evaluation does not parse YAML or traverse Governance Git on event-loop threads, but the adapter and rebuild path add operational work for locking, integrity checks, backup/restore, reconciliation, cache verification, and fail-closed recovery.

The local store naturally favors one writer. Horizontal governance writes are not supported until coordination and fencing semantics are accepted and validated. Git history can aid provenance and recovery but does not replace authenticated command audit.

This remains an accepted persistence architecture with partial implementation evidence. Governance Git publication, initial binding, canonical compiled-field persistence, authority enumeration, and deterministic projection rebuild are implemented for the validated slices. Validated Git Flow bootstrap and protected-main raw command-set denial resolve the exact authoritative binding while bootstrap provenance, writability state, and durable denial audit remain separate application persistence. This supports, but does not expand, Governance Git's authority. Backup and restore, integrity tooling, later binding revisions, multi-process locking and fencing, and the broader lifecycle and enforcement scope remain absent.

## Alternatives Considered
- Persist authoritative profile and binding revisions only as ordinary SQLite governance rows: not selected because the accepted model assigns immutable, versioned Repository Governance records to the semantic Git-backed adapter while retaining SQLite for other metadata.
- Model Governance Git as a hosted repository: rejected because this creates recursive domain ownership and exposes private application persistence through tenant catalog and transport surfaces.
- Expose Git concepts through domain repository ports: rejected because commits, refs, object IDs, packs, and locks are adapter mechanics rather than governance language.
- Treat compiled snapshots or query rows as authority: rejected because multiple writable representations would create drift and ambiguous recovery.
- Use an externally administered Git remote: rejected because Governance Git is local application persistence and does not need remote publisher, synchronization, webhook, or tenant trust semantics.
- Rely on Git history as the complete security audit: rejected because Git commits do not by themselves establish authenticated application actor, authorization, intent, or cross-store outcome.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-declarative-repository-workflow-governance-architecture.md`

Evidence refreshed and checked on 2026-07-13:

- [REQ-GOV-010 and REQ-GOV-011](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) are `implemented-and-validated`; their focused runners pass 2 scenarios and 17 steps.
- The validated Git Flow bootstrap resolves the exact family, version, binding revision, and semantic hash from Governance Git. Successful initialization records repository, actor, binding, seed, complete refs, and verified-writable outcome in separate bootstrap provenance storage; same-key replay is idempotent. Unsupported atomic capability is rejected before ref mutation, records a failed-closed outcome with no refs, leaves the repository non-writable, and retains the same authoritative Git Flow binding without fallback. This is cross-authority orchestration evidence, not evidence that hosted refs or bootstrap provenance moved into Governance Git.
- The [generic Git Flow profile](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml) declares `INITIALIZE`, exact `main`/`develop` refs, and `REQUIRED` atomicity. The real hosted repository uses repository-format-v1 reftable storage, reports JGit `performsAtomicTransactions()`, and performs the two expected-zero commands in one atomic `BatchRefUpdate` at the real seed. These hosted-ref mechanics remain outside the private Governance Git authority defined by this ADR.
- [REQ-GOV-012](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) is `implemented-and-validated` at the task-named raw receive-pack command-set boundary. Its [application use case](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteRawReceivePackCommandSetUseCase.java) resolves the current authoritative binding and exact immutable compiled profile at execution and evaluates the full command set before mutation. Four focused scenarios and 32 steps pass; protected-main creation, fast-forward, non-fast-forward or force update, and deletion are denied without changing real JGit refs or invoking the mutation adapter. This is not SSH or network end-to-end evidence, does not validate allowed mutation-adapter execution, and does not implement REQ-GOV-013.
- The [SQLite denial audit adapter](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteRawReceivePackDenialAuditStore.java) durably records actor, invocation kind, profile family/version/hash and binding revision, ref, exact old/new object IDs, decision, and diagnostic. This is the dedicated audit authority required by this ADR, not a Governance Git record inferred from Git history.
- `./mvnw clean verify -Pcoverage -Dstyle.color=never` passed all 27 reactor projects, with 23 acceptance scenarios and 152 steps passing. The [aggregate report](../../coverage-report/coverage-analysis.md) records 1,587/1,798 lines (88.3%), 362/583 branches (62.1%, severe -5.0 percentage-point flag), 373/390 methods (95.6%), and 79/84 classes (94.0%). The decline comes from the intentionally unexecuted allowed mutation path and defensive branches, not a JaCoCo configuration defect; it does not justify adding unsupported behavior for coverage.
- OWASP Dependency-Check monitoring is unchanged and remains `blocked`: the [baseline analysis](../../security/reports/dependency-check/baseline-analysis.md) records incomplete vulnerability-feed loading, not a clean security baseline. This implementation evidence does not resolve that monitoring gap.

Executable semantic and acceptance evidence validates Governance Git publication, initial binding, canonical persistence, and rebuild behavior within REQ-GOV-001, REQ-GOV-004, REQ-GOV-018, and REQ-GOV-026. The broader validated Repository Governance set is REQ-GOV-001, REQ-GOV-002, REQ-GOV-003, REQ-GOV-004, REQ-GOV-008, REQ-GOV-009, REQ-GOV-010, REQ-GOV-011, REQ-GOV-012, REQ-GOV-018, REQ-GOV-025, and REQ-GOV-026. REQ-GOV-012 adds cross-authority evaluation and SQLite denial-audit evidence, not a new Governance Git persistence slice. This does not validate the entire ADR; REQ-GOV-013, REQ-GOV-027, later binding lifecycle, allowed raw mutation execution, and broad profile lifecycle and enforcement remain absent.

## Related ADRs
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0007](0007-apply-pragmatic-cqrs-over-one-metadata-store.md)
- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md)
