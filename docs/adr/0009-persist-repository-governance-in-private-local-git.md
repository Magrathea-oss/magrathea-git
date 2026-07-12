# ADR 0009 — Persist Repository Governance authority in a private local Git store

## Status
Accepted

Architecture state: Planned. The semantic ports, Governance Git adapter, authoritative records, and rebuildable projections described here are not implemented or semantically validated.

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

This is an accepted persistence architecture, not an implementation claim. The repository currently has no Governance Git adapter or validated profile/binding persistence behavior.

## Alternatives Considered
- Persist authoritative profile and binding revisions only as ordinary SQLite governance rows: not selected because the accepted model assigns immutable, versioned Repository Governance records to the semantic Git-backed adapter while retaining SQLite for other metadata.
- Model Governance Git as a hosted repository: rejected because this creates recursive domain ownership and exposes private application persistence through tenant catalog and transport surfaces.
- Expose Git concepts through domain repository ports: rejected because commits, refs, object IDs, packs, and locks are adapter mechanics rather than governance language.
- Treat compiled snapshots or query rows as authority: rejected because multiple writable representations would create drift and ambiguous recovery.
- Use an externally administered Git remote: rejected because Governance Git is local application persistence and does not need remote publisher, synchronization, webhook, or tenant trust semantics.
- Rely on Git history as the complete security audit: rejected because Git commits do not by themselves establish authenticated application actor, authorization, intent, or cross-store outcome.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-declarative-repository-workflow-governance-architecture.md`

No implementation or semantic validation evidence exists yet.

## Related ADRs
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0007](0007-apply-pragmatic-cqrs-over-one-metadata-store.md)
- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md)
