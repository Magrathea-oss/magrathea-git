# ADR 0007 — Apply pragmatic CQRS with an initial SQLite metadata store

## Status
Accepted

Architecture state: Partial. The bounded Namespace Catalog Phase 1 CQRS trio is `implemented-and-validated`. [REQ-CQRS-001](../../src/test/resources/features/pragmatic-cqrs-metadata-behavior.feature) validates one authorized create-command commit followed by an immediate authorized query through distinct application responsibilities over the same durable file-backed SQLite authority, with `NO_PROJECTION_LAG`. REQ-CQRS-002 validates one authorized, task-named Create Repository command as the sole observed mutation path and one independently read-authorized repository query over that authority. The query invokes the query port without invoking a command port or an additional command transaction, and the complete canonically ordered non-system SQLite metadata state is byte- and value-identical before and after it. REQ-CQRS-003 validates that the command-side adapter commits first and a separately opened query-side adapter then performs one directly wired, independently authorized query against the exact same database file, without command activity or distributed projection infrastructure. This bounded trio does not establish generic separation across all bounded contexts.

ADR 0009 narrows the physical-store scope for authoritative immutable Repository Governance profile versions and binding revisions. That accepted exception is partially implemented and semantically validated only for the bounded governance slices recorded in ADR 0009; it does not establish a generic physical command/query-store split.

## Context
Command use cases such as repository creation, permission changes, pull-request transitions, and merges enforce intent, authorization, invariants, concurrency, and transaction boundaries. Query use cases such as namespace listings, repository summaries, authorization lookups, and pull-request detail need use-case-shaped results and different optimization paths.

Using the same application model and persistence interface for both responsibilities would couple reads to mutation models and make later query evolution difficult. Conversely, introducing distributed CQRS infrastructure in Phase 1 would add failure modes without a demonstrated need.

## Decision
Separate command and query responsibilities from the start:
- use task-named command handlers and command models for state-changing intent;
- use side-effect-free query handlers and immutable, use-case-shaped query models;
- define aggregate- or task-focused command persistence ports separately from purpose-specific query ports;
- keep transaction demarcation in application services or an explicit unit-of-work port;
- keep domain invariants and mutation authorization in command paths, while queries apply their own read-authorization requirements without becoming an alternate mutation path; and
- specify observable semantics such as expected versions, uniqueness outcomes, pagination, ordering, case and null handling, time handling, and retryable contention at port boundaries rather than leaking vendor exceptions or persistence sessions.

For existing and general application metadata, including the immediate Namespace Catalog slice, command and query adapters initially use one SQLite database. They may use the same physical tables and update query models in the command transaction where appropriate, providing immediate consistency. Adapter contract tests against real SQLite verify the behavior-focused port semantics.

ADR 0009 defines one narrow authority exception: immutable published Repository Governance profile versions and repository binding revisions are authoritative in a private local Governance Git store behind semantic ports. Governance query models and compiled snapshots are rebuildable projections, not co-authoritative command state. This exception does not establish a generic physical command/query-store split; SQLite remains the initial store for other application metadata, including governance projections where applicable.

Apart from that accepted authority allocation, this CQRS decision does not introduce event sourcing, a generic command or query bus, messaging, asynchronous command handling, eventual consistency, physically separate command/query stores, or duplicated data by default. Domain events remain optional expressions of meaningful domain or audit facts rather than the source of truth.

Keep adapters portable at the application boundary, not by reducing all stores to a generic CRUD or lowest-common-denominator SQL abstraction. Do not expose JDBC types, SQL dialect details, ORM entities, connections, or sessions through application ports. A future adapter may move an independently stressed query model to another relational, document, graph, search, or cache store while preserving command semantics.

Except for ADR 0009's accepted authority allocation and rebuildable governance projections, moving a query model to a separate store is a later architecture decision. It requires an actual scaling or capability need plus an outbox or change feed, idempotent projection, replay/rebuild and checkpoint behavior, lag and failure observability, and an explicit consistency and read-your-writes contract.

## Consequences
Command intent and invariants remain clear, while query models can fit their consumers and evolve independently. Existing and general application metadata, and the immediate Namespace Catalog slice, retain one SQLite database and immediate consistency. ADR 0009's planned Governance Git authority and rebuildable governance projections add a narrowly bounded cross-store consistency and recovery concern without changing the default CQRS approach. Separate interfaces and models add some deliberate structure even where both adapters currently execute similar SQL.

Portability is semantic and test-backed; it does not promise that schemas or queries can be copied unchanged to another database. Outside ADR 0009's bounded governance projections, the team must resist speculative bus frameworks, mirrored models, and projection machinery until repeated needs justify them.

## Alternatives Considered
- One CRUD model and repository interface for commands and queries: rejected because it couples mutation rules to read shapes and weakens future adapter seams.
- Event-sourced CQRS from the outset: rejected because event replay and eventual projection behavior are not required.
- Separate command and query databases as the general Phase 1 topology: rejected because the existing/general metadata scope and immediate Namespace Catalog slice require immediate consistency and operational simplicity. ADR 0009's Governance Git authority is a bounded semantic-authority exception, not adoption of this alternative.
- A generic command/query bus: deferred until multiple handlers demonstrate concrete shared dispatch behavior that cannot be met directly.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/cqrs-command-query-responsibility-segregation.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/persistence-port-portability.md`
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`

Implementation evidence refreshed and checked on 2026-07-16:

- [REQ-CQRS-001](../../src/test/resources/features/pragmatic-cqrs-metadata-behavior.feature) is `implemented-and-validated`. Distinct task-named [`CreateRepositoryForAuthorizedPrincipalUseCase`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CreateRepositoryForAuthorizedPrincipalUseCase.java) and side-effect-free [`QueryRepositoriesForAuthorizedPrincipalUseCase`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/QueryRepositoriesForAuthorizedPrincipalUseCase.java) paths use separate command/query ports backed by the same real file-backed [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java). The committed repository is immediately visible with `NO_PROJECTION_LAG`.
- [REQ-CQRS-002](../../src/test/resources/features/pragmatic-cqrs-metadata-behavior.feature) is `implemented-and-validated` by validation-only evidence against unchanged production from commit `90de903`. The observing acceptance ports establish that Create Repository authorization precedes exactly one task-named command-port mutation and its successful transaction, while Bob has independent read authorization and the subsequent query invokes one query-port operation, no command-port operation, and no additional command transaction. Canonical snapshots ordered across every non-system SQLite table, its columns, and all row values are byte- and value-identical before and after the query.
- [REQ-CQRS-003](../../src/test/resources/features/pragmatic-cqrs-metadata-behavior.feature) is `implemented-and-validated` by a validation-only Namespace Catalog Phase 1 slice, with no production-code change for this requirement. An authorized command commits first through the command-side adapter to a real file-backed SQLite database. A separately opened query adapter then reads the exact same database file under independent read authorization through one direct, one-shot query, with no command activity during that query. The validation wiring has no messaging service, projection checkpoint store, or projection worker; the query completes without publishing a message, opening a subscription, reading or writing a projection checkpoint, starting a projection worker, polling for projection progress, or waiting for projection lag.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqCqrs003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` is GREEN for 1 scenario and 11 reported steps. The CQRS regressions and full reactor `./mvnw verify -Dstyle.color=never` also pass. Acceptance verification reports 1,716 tests with zero failures or errors.
- The current executable inventory is 30/74 `implemented-and-validated` and 44/74 not implemented, with zero `needs-review`. REQ-CQRS-001 through REQ-CQRS-003 complete the bounded Namespace Catalog Phase 1 CQRS trio. Independently validated REQ-SQLITE-001 through REQ-SQLITE-003 now complete the separate bounded Namespace Catalog Phase 1 SQLite trio and contribute to the current inventory, but do not expand this CQRS evidence boundary. This evidence does not establish broker-outage resilience, command/query separation across every bounded context, generic configuration or bootstrap behavior, JDBC-level transaction callbacks, a production-code change for the REQ-CQRS-003 validation-only slice, or SQLite contention behavior beyond the separately validated `createRepository` operation.

## Related ADRs
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
