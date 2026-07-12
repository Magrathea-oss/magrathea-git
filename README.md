# Magrathea Git

Magrathea Git is a self-hosted Git collaboration server under incremental implementation using Java 21 and Spring Boot 4, with reactive orchestration, planned Git fetch/push over SSH as `git`, nested groups, pull requests, and an original GitHub-familiar web experience.

Phase 1 uses pragmatic CQRS with separate command/query responsibilities over one immediately consistent local SQLite metadata database. The first vertical slice implements `REQ-NS-001`: the `engineering/platform/security` hierarchy, authorized repository creation, canonical-path return, and group listing through a real Xerial SQLite adapter. Blocking JDBC runs on a dedicated bounded-elastic scheduler.

> Status: `REQ-NS-001` is **implemented-and-validated** by Cucumber (1 scenario, 7 steps). The other 33 requirements remain **not implemented**. The Maven reactor scaffold contains 21 modules (22 projects including the parent), targets Java 21 and Spring Boot 4.1.0, and includes the planned JGit, Apache MINA SSHD, and SQLite dependencies. Focused Cucumber verification and the full `./mvnw verify` reactor passed on installed JDK 25 using `--release 21`; bootstrap startup had also passed previously. SQLite emits a Java native-access warning that remains an operational follow-up.

Git Flow governance is only a future optional repository mode: it is disabled, deferred, needs review, and is not implemented.

- [C4 System Context (PlantUML)](docs/c4/export/plantuml-structurizr/structurizr-SystemContext.puml)
- [C4 model source](docs/c4/workspace.dsl)
- [ARC42 architecture index](docs/arc42/index.adoc)
- [Architecture decisions](docs/arc42/09-architecture-decisions.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
