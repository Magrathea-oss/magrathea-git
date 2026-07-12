# ADR 0007 — Apply pragmatic CQRS over one metadata store

## Status
Accepted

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

Initially, command and query adapters use one SQLite database. They may use the same physical tables and update query models in the command transaction where appropriate, providing immediate consistency. Adapter contract tests against real SQLite verify the behavior-focused port semantics.

This CQRS decision does not introduce event sourcing, a generic command or query bus, messaging, asynchronous command handling, eventual consistency, physically separate command/query stores, or duplicated data by default. Domain events remain optional expressions of meaningful domain or audit facts rather than the source of truth.

Keep adapters portable at the application boundary, not by reducing all stores to a generic CRUD or lowest-common-denominator SQL abstraction. Do not expose JDBC types, SQL dialect details, ORM entities, connections, or sessions through application ports. A future adapter may move an independently stressed query model to another relational, document, graph, search, or cache store while preserving command semantics.

Moving a query model to a separate store is a later architecture decision. It requires an actual scaling or capability need plus an outbox or change feed, idempotent projection, replay/rebuild and checkpoint behavior, lag and failure observability, and an explicit consistency and read-your-writes contract.

## Consequences
Command intent and invariants remain clear, while query models can fit their consumers and evolve independently. The initial deployment retains one database and immediate consistency. Separate interfaces and models add some deliberate structure even where both adapters currently execute similar SQL.

Portability is semantic and test-backed; it does not promise that schemas or queries can be copied unchanged to another database. The team must resist speculative bus frameworks, mirrored models, and projection machinery until repeated needs justify them.

## Alternatives Considered
- One CRUD model and repository interface for commands and queries: rejected because it couples mutation rules to read shapes and weakens future adapter seams.
- Event-sourced CQRS from the outset: rejected because event replay and eventual projection behavior are not required.
- Separate command and query databases from the outset: rejected because Phase 1 requires immediate consistency and operational simplicity.
- A generic command/query bus: deferred until multiple handlers demonstrate concrete shared dispatch behavior that cannot be met directly.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/cqrs-command-query-responsibility-segregation.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/persistence-port-portability.md`
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`

## Related ADRs
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
