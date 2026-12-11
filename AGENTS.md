# Repository Agent Policy

## Suite roadmap precedence

The current Magrathea suite roadmap supersedes legacy named agent workflows in
this file. References to `bdd-java`, `story-driven`, `spec-driven` and their
planner or scaffolder are historical process labels, not requirements to invoke
particular agents or skills. Continue story-driven Cucumber/Gherkin and
specification-driven JavaSpec practice; preserve requirement IDs, architecture
boundaries and evidence. Dataset-specific provenance rules apply when dataset
work is explicitly in scope. Never infer a passed gate from an unavailable tool
or an unexecuted test.

## Delivery model

Requirements and executable behavior are the implementation plan; do not create or maintain `PLAN.md`.

## Behavior classification

Classify every behavior test before implementation:

- Use **Story BDD with Cucumber** when the behavior is valuable as readable living documentation, including user-facing, integration, security, operational, resilience, or performance behavior.
- Use **Spec BDD with javaspec** for focused pure-domain behavior such as value objects, aggregates, invariants, policies, domain errors, and state transitions.
- Do not write direct hand-written JUnit behavior tests. JUnit Platform, runners, and build integration may remain test infrastructure.
- Do not duplicate one test purpose across Cucumber and javaspec. A story and a domain specification may cover different abstraction levels of the same capability.

Use Java 21 language features when they naturally clarify the domain model. Avoid both legacy Java idioms and ornamental use of new syntax.

## BDD execution rules

- Refresh or add the relevant `.feature` file before implementing behavior with living-documentation value.
- Establish at least one meaningful RED result before changing production behavior.
- Implement the smallest coherent GREEN change and verify it.
- A Gherkin feature file is the single source for all runners and validation modes; never duplicate feature text.
- Pure-domain javaspec work must follow the workflow's generated-skeleton and sealed-trajectory rules.

## Architecture and ownership

Domain-Driven Design is mandatory for all new behavior and subsequent changes, by
the repository owner's direction of 2026-11-19. Before implementation, identify
the owning bounded context, its domain vocabulary, invariants and authoritative
state, then express the behavior through its application boundary. Correct an
affected boundary rather than adding parallel authority or transport-layer rules.
Cross-context integration uses explicit application contracts and anti-corruption
translation; canonical routes and presentation projections are not identities or
authorization authority. Do not add domain types solely to rename transport DTOs.
Existing nonconforming paths are migration debt, not precedent. Migrate them with
behavioral equivalence evidence and retain explicit limits on conformance claims.
For repository-browsing changes, the stories in `domain-driven-architecture.feature`
are required regression checks alongside the affected domain and integration behavior.
The product roadmap determines delivery order. Apply DDD improvements within the
capability currently being delivered; do not start a repository-wide conversion
or reorder product priorities merely to remove unrelated architectural debt.

Typical module ownership is:

- `*-domain`: pure domain behavior, owned by `spec-driven`.
- `*-reactive-repository-application` and `*-reactive-application`: ports and orchestration, normally owned by `story-driven`.
- `*-reactive-infrastructure`: persistence, Git, SSH, and other outbound adapters, owned by `story-driven`.
- `*-adapter` and bootstrap modules: inbound handlers, routers, Cucumber glue, and runtime integration, owned by `story-driven`; Maven and Docker scaffolding is owned by `bdd-java-scaffolder`.
- Frontend files are owned by the corresponding frontend workflow agents.

Adapters follow `extract -> delegate -> response`. They must not contain domain rules, application orchestration, persistence logic, authorization policy, Git ref policy, or production in-memory state.

Classify each domain type before implementation as an aggregate root, entity, value object, domain event, domain service, application service, immutable protocol document, projection, repository port, or infrastructure adapter. State its identity, invariants, consistency boundary, and lifecycle. Aggregate roots normally use final classes with private construction, identity semantics, and invariant-preserving behavior. Records are the default for values, IDs, commands, events, snapshots, and projections; a record aggregate requires an explicitly approved exception.

Classify durable mechanisms precisely as a current-state repository, aggregate event store, write-ahead log (WAL)/idempotency/exact-result store, audit-evidence store, transactional outbox, immutable document store, or projection. These patterns are not interchangeable. Event sourcing requires a separately approved decision and a real aggregate stream with expected-version append, deterministic fold/replay, typed concurrency failure, and rebuildable projections.

For Java inspection and safe structural refactoring, use RefactorKit where available. Preview each refactoring, apply one transaction at a time, and verify afterward.

## Project-specific boundaries

- Spring WebFlux provides reactive orchestration. Preserve natural cardinality: `Mono<T>` represents zero or one value and `Flux<T>` represents zero to many values. Both are Reactive Streams publishers. Production application chains must not call `block`, `blockLast`, internal `subscribe`, `Future.get`, or collect an unbounded stream. JGit, filesystem, pack processing, and other blocking work must run behind explicit bounded schedulers; never block event-loop threads.
- SSH uses the fixed transport username `git`. The accepted public key identifies the principal.
- Only strictly parsed `git-upload-pack` and `git-receive-pack` commands are allowed. Never invoke a shell or authorize a raw filesystem path.
- Resolve a stable repository identity before authorization. Reauthorize mutations at execution time and use expected ref object IDs for race detection.
- Git storage owns objects and refs. Application storage owns catalog metadata, permissions, pull requests, and audit records.
- UI work may use familiar GitHub information architecture, but must use original branding and respect asset and trade-dress licenses.

## Completion and evidence

Do not claim a capability is complete based on a route, DTO, enum, configuration entry, placeholder, hardcoded response, no-op, or status-code-only smoke test. Use explicit status wording such as:

- `implemented-and-validated`
- `implemented-not-e2e-validated`
- `partial`
- `config-only`
- `placeholder`
- `absent`
- `not-implemented`

Do not delete, bypass, or semantically weaken behavior-backed code until its replacement passes the same semantic, concurrency, crash, capacity, corruption, restart, recovery, security, and end-to-end matrix. Compile-only success is not replacement evidence.

Run the narrowest relevant verification after each change, then the affected reactor verification before handoff. Report exact commands, outcomes, changed paths, and unresolved risks.

## Documentation discipline

Keep ARC42, C4, ADRs, the Gherkin requirements appendix, glossary, and README synchronized with implemented evidence. Mark uncertain content as `draft`, `planned`, `blocked`, `needs-review`, or `stale` instead of inventing certainty.

Report documentation gaps with one of: `actionable`, `blocked`, `missing-agent-capability`, `out-of-scope`, `stale`, or `unknown`.

All generated code comments, documentation, diagrams, reports, examples, and user-facing artifact text must be in English.
