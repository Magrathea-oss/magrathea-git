# ADR 0004 — Separate metadata authority from Git object and ref authority

## Status
Accepted

Architecture evidence state: Partial. The bounded Namespace Catalog Phase 1 SQLite trio is `implemented-and-validated`. [REQ-SQLITE-002](../../src/test/resources/features/sqlite-operational-boundaries.feature) validates stable repository identity across the validation-only fresh-process simulation described below, and REQ-SQLITE-003 validates one explicit exhausted writer-contention policy for `createRepository`. [REQ-AUTH-005](../../src/test/resources/features/stateless-local-and-oidc-security.feature) additionally implementation-informs SQLite authority for the local credential, recovery intent, and exact audit marker while installation storage remains authoritative for signing material. This evidence does not complete the wider SQLite compatibility or operational spike. Transaction-boundary conformance is resolved: `CrashSafeLocalAdministratorRecoveryRepository` now requires a held `OwnerOnlyInstallationLock` in its constructor, and `completeRecovery` performs active-kid and prepared-path filesystem checks before SQLite `BEGIN`, making the completion transaction DB-only.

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

Implementation evidence refreshed and checked on 2026-07-16:

- [REQ-SQLITE-002](../../src/test/resources/features/sqlite-operational-boundaries.feature) is `implemented-and-validated` by validation-only evidence over a real newly created file-backed SQLite database. A first production [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) and production application services create the `engineering/platform` hierarchy as setup and then create one authorized repository through the task-named [`CreateRepositoryForAuthorizedPrincipalUseCase`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CreateRepositoryForAuthorizedPrincipalUseCase.java). The committed result retains the repository's exact UUID and canonical path.
- The first adapter is publicly closed, its database schedulers are disposed, and its adapter, application, authorization, command, and result objects are discarded. A second independently assembled production adapter, [`QueryRepositoriesForAuthorizedPrincipalUseCase`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/QueryRepositoriesForAuthorizedPrincipalUseCase.java), and independently reconstructed read authorization use the same database file. Only because the query contract requires a preceding-commit observation to determine visibility status, the second node reconstructs that observation from the expected UUID and canonical path retained by the test oracle. The authorized query returns exactly one repository with the same UUID and path and reports `NO_PROJECTION_LAG`.
- No first-node object crosses the simulated restart boundary; only installation-configuration values, the database-file path, and the expected UUID/path oracle values are retained. The validation uses public production contracts and no reflection or private implementation coupling.
- Focused REQ-SQLITE-002 validation passes 1 scenario with 12 executions. This is a fresh-process simulation, not evidence of an operating-system or JVM restart or full production bootstrap. It does not validate migrations, persistence of authorization or wider governance state, backup/restore, or crash consistency.
- [REQ-SQLITE-003](../../src/test/resources/features/sqlite-operational-boundaries.feature) is `implemented-and-validated` only for production [`SqliteNamespaceCatalogAdapter.createRepository`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java). The adapter requires an explicit positive busy-timeout value when supplied, preserves the legacy three-argument constructor with a 5,000 millisecond default, and applies `PRAGMA busy_timeout` on every opened connection. The focused real-lock scenario configures 50 milliseconds and performs no adapter or application retry after that policy is exhausted.
- An independent connection holds a real SQLite writer lock while one authorized task-named Create Repository command executes. It produces no committed-success result and invokes `createRepository` exactly once. The adapter rolls back the failed transaction and translates only SQLite `BUSY` or `LOCKED` primary categories, including extended result codes and the driver's matching SQLState representation, to [`NamespaceCatalogOperationalException`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/NamespaceCatalogOperationalException.java). The typed outcome retains the SQL exception as its cause while exposing only sanitized `operation=create-repository`, contention category/reason `SQLITE_BUSY_OR_LOCKED`, and configured-timeout fields; unrelated SQL failures retain their existing propagation.
- After lock release, a fresh direct-authority read finds the target repository absent. The complete canonically ordered non-system SQLite schema-and-row snapshot is byte- and value-identical to its pre-attempt baseline, and no orphaned associated metadata row exists. Focused validation passes 1 scenario with 12 hook-and-step executions.
- SQLite/CQRS regressions and full-reactor verification pass; acceptance verification reports 1,914 tests with zero failures or errors. Together with REQ-SQLITE-001 and REQ-SQLITE-002, REQ-SQLITE-003 completes the bounded Namespace Catalog Phase 1 SQLite trio.
- This evidence does not establish generic metadata-command contention coverage, WAL or checkpoint policy, load or performance suitability, crash recovery, backup/restore, or completion of the wider compatibility and operational spike.

### REQ-AUTH-005 metadata and signing-material authority (checked 2026-07-17)

- The production [recovery repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/CrashSafeLocalAdministratorRecoveryRepository.java) keeps the administrator PHC credential, durable recovery intent, and exact `{event_id,event_type,principal_id,occurred_at}` audit marker in the owner-only SQLite application store. The production [key store](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/InstallationSigningKeyStore.java) keeps the current P-256 private/public signing pair and opaque `kid` in atomically replaced owner-only installation material. No Git object or ref store participates.
- The validated protocol does not claim one transaction across SQLite and the filesystem. It prepares and fsyncs the replacement key, persists an intent, atomically activates the key, and then commits the PHC replacement, exact audit insert, and intent deletion in one SQLite transaction. Runtime startup fails closed on incomplete intent, prepared-key, or SQLite recovery residue; same-secret resume and secure prepared-key-orphan restart provide the bounded reconciliation behavior recorded in [ADR 0013](0013-enroll-and-recover-the-local-administrator-offline.md).
- Transaction-boundary conformance is resolved: `CrashSafeLocalAdministratorRecoveryRepository` now requires a held `OwnerOnlyInstallationLock` in its constructor, and `completeRecovery` performs the active-kid and prepared-path filesystem checks before the SQLite `BEGIN IMMEDIATE`. The completion transaction is now DB-only. REQ-AUTH-005 validates the resulting security behavior through the accepted filesystem-before-database boundary.

## Related ADRs
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
- [ADR 0013](0013-enroll-and-recover-the-local-administrator-offline.md)
