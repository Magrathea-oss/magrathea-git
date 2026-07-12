# ADR 0003 — Isolate synchronous repository work from reactive orchestration

## Status
Accepted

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
