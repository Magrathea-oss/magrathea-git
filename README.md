# Magrathea Git

Magrathea Git is a self-hosted Git collaboration server under incremental implementation using Java 21 and Spring Boot 4, with reactive orchestration, planned Git fetch/push over SSH as `git`, nested groups, pull requests, and an original GitHub-familiar web experience.

Phase 1 uses pragmatic CQRS with separate command/query responsibilities. Existing/general application metadata initially uses one immediately consistent local SQLite database; accepted governance architecture narrowly assigns immutable profile and binding authority to private Governance Git. The first vertical slice implements `REQ-NS-001`: the `engineering/platform/security` hierarchy, authorized repository creation, canonical-path return, and group listing through a real Xerial SQLite adapter. Blocking JDBC runs on a dedicated bounded-elastic scheduler.

> Status: `REQ-NS-001` is **implemented-and-validated** by Cucumber (1 scenario, 7 steps). The other 60 Gherkin requirements remain **not implemented**. Repository Governance now has four scaffolded modules (`domain`, `reactive-repository-application`, `reactive-application`, and `reactive-infrastructure`) and bootstrap/coverage wiring. Its immutable Java 21 `ProfileSelection` record is **implemented-and-javaspec-validated** for exact family/version/semantic-hash capture, providing only `PARTIAL_PURE_DOMAIN_SUPPORT` for `REQ-GOV-001`; the Gherkin scenario remains `@not-implemented`. The reactor now contains 25 modules (26 projects including the parent), and full `./mvnw test` passes. SnakeYAML Engine 3.0.1 and JGit are wired as infrastructure dependencies, but safe YAML parsing and Local Governance Git adapter behavior are absent. Project-local `bin/javaspec` is available. SQLite still emits a Java native-access warning that requires operational follow-up.

The accepted R1 architecture adds declarative Repository Governance behind one repository **Policy** panel. Every repository must deliberately select a profile family before becoming writable and pin an exact immutable YAML profile version and semantic hash. The initial catalog is ordered `magrathea:git-flow`, `magrathea:protected-main-via-pr`, then `magrathea:classic`; Git Flow is first-party YAML compiled by the same constrained public engine, not a privileged mode. R1 permits only explicit conformant same-family upgrades—no arbitrary family switching, governance disablement, or custom-fork rebinding—and every profile defines safe server-mediated bootstrap semantics.

Authoritative immutable profile versions and binding revisions are planned for a private local bare Governance Git store behind an infrastructure persistence adapter. That store is not a hosted repository and is never tenant-visible, listed, cloned, or routed through tenant Git features; compiled snapshots and query models are rebuildable. **Status:** the governance architecture is accepted and the module boundaries are scaffolded. Only the exact `ProfileSelection` value is implemented at the pure-domain level; no repository binding workflow, YAML parser/compiler safety, bootstrap/evaluation, Policy panel, or Local Governance Git adapter behavior exists.

- [C4 System Context (PlantUML)](docs/c4/export/plantuml-structurizr/structurizr-SystemContext.puml)
- [C4 model source](docs/c4/workspace.dsl)
- [ARC42 architecture index](docs/arc42/index.adoc)
- [Architecture decisions](docs/arc42/09-architecture-decisions.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
