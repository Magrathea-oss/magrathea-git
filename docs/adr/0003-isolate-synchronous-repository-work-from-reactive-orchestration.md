# ADR 0003 — Isolate synchronous repository work from reactive orchestration

## Status
Accepted

Architecture evidence state: Partial. [REQ-SQLITE-001](../../src/test/resources/features/sqlite-operational-boundaries.feature) is `implemented-and-validated` for the bounded Namespace Catalog adapter slice described below. This evidence does not generalize the decision to every synchronous repository or SQLite adapter.

## Context
Spring WebFlux and Reactor provide reactive orchestration, but JGit, filesystem access, pack processing, compression, and parts of SSH repository execution are synchronous or CPU-intensive. Wrapping such work in a reactive type does not make it non-blocking. Running it on Netty or Reactor event-loop threads would permit starvation under load.

## Decision
Use Spring WebFlux for web/API orchestration and bounded streaming. Isolate every synchronous JGit, filesystem, and SSH repository operation at an adapter boundary on dedicated bounded schedulers and bounded resources; never execute that work on a reactive event loop.

Use separate concurrency and queue limits where workloads differ, including upload-pack, receive-pack, diff, merge, and metadata persistence. JDBC access runs on a database-specific bounded blocking scheduler rather than an event loop or the JGit scheduler, so pack load cannot starve metadata access. Bound the database connection pool and scheduler concurrency consistently.

Apply timeouts and size/resource limits, propagate cancellation where safe, close repositories, walkers, inserters, JDBC resources, and streams deterministically, and serialize ref mutations per repository when correctness requires it.

Instrument queue depth, saturation, execution duration, rejection, timeout, and cancellation. Verify the boundary with event-loop blocking tests.

## Consequences
Reactive request handling remains responsive while blocking and CPU-heavy work is explicitly capacity-controlled. Overload may cause bounded queues to reject or delay work; these outcomes need defined protocol/API behavior. Scheduler sizing and resource limits require measurement and operational tuning.

## Alternatives Considered
- Run JGit work on event loops: rejected because synchronous work can starve unrelated sessions.
- Use an unbounded elastic scheduler: rejected because it moves overload into unbounded threads or queues.
- Replace JGit solely to claim end-to-end non-blocking behavior: rejected because Git repository work remains resource-intensive and needs bounds regardless of API style.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/reactive-blocking-boundary.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/sqlite-in-reactive-services.md`
- [C4 workspace](../c4/workspace.dsl)

Implementation evidence refreshed and checked on 2026-07-16:

- [REQ-SQLITE-001](../../src/test/resources/features/sqlite-operational-boundaries.feature) is `implemented-and-validated` by validation-only evidence against the unchanged production [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java). The validated adapter instance uses the bounded database executor name `namespace-catalog-sqlite`, a thread cap of 1, and a queue capacity of 8.
- The acceptance harness uses a unique delegating recording JDBC driver backed by real SQLite. Latches hold connection opening until explicit release while the application metadata query subscription and an independent heartbeat are observed on the same named single-thread `metadata-event-loop`. The heartbeat completes before release; after release, the query succeeds.
- The recording boundary observes exactly one connection-open operation and one prepared-query execution. Both execute on one designated `namespace-catalog-sqlite` database worker and never on the event-loop thread. The validation uses no sleeps, source inspection, or reflection.
- Focused Cucumber validation passes with 1 scenario and 12 step executions. The CQRS regression, affected-reactor, and full-reactor validations also pass; acceptance verification reports 1,782 tests with zero failures or errors.
- This evidence is limited to the Namespace Catalog adapter. It does not validate all SQLite adapters, BlockHound detection, load or performance suitability, queue saturation, cancellation behavior, or [REQ-SQLITE-002 and REQ-SQLITE-003](../../src/test/resources/features/sqlite-operational-boundaries.feature).
