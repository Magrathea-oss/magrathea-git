# ADR 0003 — Isolate synchronous repository work from reactive orchestration

## Status
Accepted

Architecture evidence state: Partial. [REQ-SQLITE-001 and REQ-SQLITE-003](../../src/test/resources/features/sqlite-operational-boundaries.feature) are `implemented-and-validated` for the bounded Namespace Catalog adapter slices described below: JDBC work remains isolated from the observed event loop, and `createRepository` uses a finite SQLite busy policy with a typed exhausted-contention outcome. [REQ-NS-002 and REQ-NS-003](../../src/test/resources/features/nested-groups-and-inherited-permissions.feature) additionally implementation-inform use of that adapter's existing bounded JDBC boundary for grant persistence, canonical-path resolution, and current-permission lookup; those scenarios do not separately observe worker/event-loop execution. [REQ-REPO-001](../../src/test/resources/features/repository-creation-and-browsing.feature) validates reactive creation orchestration through `Mono<Boolean>` authorization and implementation-informs the existing bounded Namespace Catalog JDBC boundary plus a dedicated bounded hosted-repository provisioning boundary. Its scenario validates the resulting real storage, not worker names or event-loop availability. This evidence does not generalize the decision to every synchronous repository, SQLite adapter, or metadata command.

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
- Focused REQ-SQLITE-001 Cucumber validation passes with 1 scenario and 12 step executions. At the 2026-07-16 checkpoint, the CQRS regression and affected-reactor validations passed, and full-reactor verification including all three SQLite requirements reported 1,914 acceptance tests with zero failures or errors.
- [REQ-SQLITE-003](../../src/test/resources/features/sqlite-operational-boundaries.feature) is `implemented-and-validated` only for production `SqliteNamespaceCatalogAdapter.createRepository`. The adapter accepts an explicit positive busy timeout, the legacy three-argument constructor defaults it to 5,000 milliseconds, and every opened connection applies `PRAGMA busy_timeout`. The focused scenario uses 50 milliseconds and observes no adapter or application retry after policy exhaustion.
- A real independent SQLite writer lock causes the one authorized, task-named Create Repository invocation to terminate without a committed-success result. Only SQLite `BUSY` or `LOCKED` primary categories, including extended result codes, are translated to a typed sanitized operational outcome; the original SQL exception remains the cause, and unrelated SQL failures retain their existing propagation.
- Focused REQ-SQLITE-003 validation passes 1 scenario with 12 hook-and-step executions. The failed transaction is rolled back; the target is absent; and the complete canonically ordered metadata snapshot remains identical to its baseline, with no orphaned associated metadata row.
- This evidence is limited to the Namespace Catalog adapter and, for contention, `createRepository`. It does not validate all SQLite adapters, generic metadata-command contention handling, BlockHound detection, load or performance suitability, queue saturation, cancellation behavior, WAL or checkpoint policy, crash recovery, or backup/restore. REQ-SQLITE-002 is separately validated as persistence evidence in ADR 0004 and does not expand this blocking-boundary evidence.

### REQ-NS-002/003 JDBC-boundary clarification (checked 2026-07-18)

- The production [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) routes the newly exercised `saveCurrentGroupPermissionGrant`, `findRepositoryByCanonicalPath`, and `findCurrentPermissionScope` JDBC work through its existing `blocking` boundary, which subscribes on the existing `namespace-catalog-sqlite` bounded scheduler.
- The focused REQ-NS-002/003 evidence validates behavior, not thread placement: it does not record JDBC worker names, event-loop availability, saturation, or queue behavior. The observed REQ-SQLITE-001 slice therefore remains the bounded isolation evidence. The affected Namespace reactor passed across five projects; the final `mvn -B verify` passed across all 26 reactor projects; acceptance Surefire reported 3,077 run, 0 failures, 0 errors, and 3,005 skipped; total reactor time was 20.527 s.

### REQ-REPO-001 reactive and blocking boundaries (checked 2026-07-18)

- [`AuthorizeRepositoryCreationPort`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/governance/application/AuthorizeRepositoryCreationPort.java) now returns `Mono<Boolean>`. [`CreateGovernedRepositoryUseCase`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/governance/application/CreateGovernedRepositoryUseCase.java), [`CurrentGroupRepositoryCreationAuthorization`](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/CurrentGroupRepositoryCreationAuthorization.java), and the collaboration [use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/CreateRepositoryCollaborationUseCase.java) compose authorization, metadata, binding, and provisioning without an application-layer blocking call.
- The production [`SqliteNamespaceCatalogAdapter`](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java) routes durable `REPOSITORY_CREATE` grant persistence, deepest-current-positive ancestor lookup, and governed catalog creation through its existing `namespace-catalog-sqlite` bounded scheduler. The production [`LocalBareHostedRepositoryProvisioningAdapter`](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryProvisioningAdapter.java) schedules all filesystem and JGit provisioning on its own explicitly capped `git-repository-provisioning` bounded scheduler; the acceptance assembly uses one worker and a queue capacity of 16.
- Focused GREEN passed 1 scenario and 9 steps, and the affected regression and reactor checks passed. The scenario inspects the provisioned bare JGit repository and the reactive result but does not record scheduler thread names, event-loop progress, saturation, cancellation, or queue behavior. Final post-hardening `mvn -B verify` passed across all 26 reactor projects; acceptance Surefire reported 3,152 tests run, 0 failures, 0 errors, and 3,079 skipped; total reactor time was 18.704 s.
