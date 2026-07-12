# ADR 0004 — Separate metadata authority from Git object and ref authority

## Status
Accepted

## Context
Application metadata and Git repository state have different consistency and access requirements. A database transaction cannot atomically commit SQLite changes together with JGit/filesystem object and ref changes. Treating either store as authoritative for all state would duplicate or distort the Git model.

Phase 1 prioritizes a simple, single-node deployment. The initially considered PostgreSQL metadata store would add client/server database operations before multi-instance or sustained-write requirements are demonstrated.

## Decision
Use one SQLite database as the initial authority for principals, SSH keys, memberships, grants, group and repository catalog metadata, pull requests, reviews, mutable non-enforcing governance drafts, and audit records. ADR 0009 separately assigns authoritative immutable Repository Governance profile versions and repository binding revisions to semantic ports backed by a private local Governance Git adapter. Keep the database, `-wal`, and `-shm` files on local durable storage.

Use bare hosted-repository Git storage as the authority for tenant repository objects, packs, refs, and accepted ref updates. Governance Git is separate private application persistence and is never a hosted repository. Do not represent every Git object as a database entity, and do not infer catalog identity or authorization solely from a filesystem path.

Prefer the maintained Xerial SQLite JDBC driver behind a database-specific bounded blocking scheduler. Adoption is conditional on a spike validating the selected and pinned versions with Java 21 and Spring Boot 4, including datasource construction, transactions, schema migrations, health checks, shutdown, backup/restore, and the target packaging and container platforms. An unselected community SQLite R2DBC driver is not the baseline merely to expose reactive types.

Enable WAL for the intended single-node workload. Keep read and write transactions short, and never perform Git, filesystem, diff, or network work inside a SQLite transaction. Configure a measured busy timeout. Treat `SQLITE_BUSY` and `SQLITE_BUSY_SNAPSHOT` as observable contention outcomes; use capped retry with backoff only where the operation is idempotent, and surface exhausted contention rather than retrying indefinitely. Monitor write wait and latency, busy counts, transaction duration, scheduler queue and pool use, WAL size and checkpoint behavior, disk space, and backup/restore verification.

Model SQLite/Git operations as explicit, idempotent workflows with observable intermediate states and reconciliation for incomplete provisioning, lifecycle, ref-projection, and pull-request merge transitions. Git ref mutations use expected old object IDs. Derived post-push projections may be asynchronous, but they cannot determine whether a push is accepted. Do not introduce messaging or a transactional outbox until an actual cross-process or separately stored projection requires one.

Begin migration evaluation to a client/server metadata store when any of these triggers occurs:
- more than one application instance must write shared metadata;
- sustained concurrent writes cause busy-retry exhaustion, unacceptable write latency, or availability SLO violations after measured transaction and checkpoint tuning;
- required high availability, failover, remote access, or storage topology is incompatible with a local SQLite database and its WAL files; or
- verified backup, restore, database-size, or operational requirements can no longer be met safely by the single-node design.

Before production operation, define the numeric SLOs and alert thresholds used to evaluate the contention and availability triggers.

## Consequences
Phase 1 gains local, durable metadata storage without operating a database server. WAL permits reader/writer overlap but SQLite still has one writer per database file. Blocking JDBC work consumes explicitly bounded capacity, and overload can produce visible contention failures. The compatibility spike and operational threshold definition remain required evidence; this ADR does not claim that either has completed.

Each datum has one declared authority, and failure recovery is designed rather than hidden behind a false atomicity assumption. Cross-store workflows still need idempotency, auditability, reconciliation, and operator-visible failure states. A later client/server adapter and migration procedure will be required if a trigger is reached.

## Alternatives Considered
- PostgreSQL from Phase 1: not selected because current single-node requirements favor lower operational complexity; it remains a likely migration option when a trigger is reached.
- An unselected SQLite R2DBC driver: not selected without evidence for maintenance, transaction and cancellation behavior, native packaging, R2DBC compatibility, and Spring Boot 4 support.
- Store Git objects and refs in SQLite application tables: rejected because it duplicates the Git object database and repository semantics.
- Treat filesystem paths as catalog and authorization identity: rejected because paths are mutable and unsafe as sole identity.
- Best-effort dual writes without explicit workflow state or reconciliation: rejected because partial failure would be silent and persistent.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/sqlite-in-reactive-services.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/persistence-port-portability.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/git-repository-model.md`
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`

## Related ADRs
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
