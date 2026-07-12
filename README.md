# Magrathea Git

Magrathea Git is a planned self-hosted Git collaboration server using Java 21 and Spring Boot 4, with reactive orchestration, Git fetch/push over SSH as `git`, nested groups, pull requests, and an original GitHub-familiar web experience.

Phase 1 uses pragmatic CQRS with separate command/query responsibilities over one immediately consistent local SQLite metadata database. Blocking Xerial JDBC is the preferred baseline behind a dedicated bounded database scheduler, pending compatibility verification. Git Flow governance is only a future optional repository mode: it is disabled, deferred, needs review, and is not implemented.

> Status: Phase 1 architecture draft with an initial 34-requirement Story BDD backlog; every requirement is marked `@not-implemented`, and no application implementation exists.

- [C4 System Context (PlantUML)](docs/c4/export/plantuml-structurizr/structurizr-SystemContext.puml)
- [C4 model source](docs/c4/workspace.dsl)
- [ARC42 architecture index](docs/arc42/index.adoc)
- [Architecture decisions](docs/arc42/09-architecture-decisions.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
