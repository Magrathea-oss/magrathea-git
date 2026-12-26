# Magrathea Git

[![Java](https://img.shields.io/badge/Java-21-blue)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-green)](https://spring.io/)

A self-hosted Git collaboration server built with **Java 21**, **Spring Boot 4.2
WebFlux**, **Hexagonal Architecture**, Domain-Driven Design, and **Cucumber Story
BDD / JavaSpec Spec BDD**.

> **Status:** Active development (Spring Boot 4.2.0 platform baseline). Single-node
> SSH/JGit hosting, nested namespaces, PR code review, and the packaged Vanilla JS
> web experience are functional; full ADR-0016 governance, governed SSH E2E, and
> multi-user production login remain in progress. Previous detailed status notes
> are preserved in [docs/arc42/legacy-readme-status.md](docs/arc42/legacy-readme-status.md).

## Features

- **Git over SSH** — embedded Apache MINA SSHD + bare JGit reftable storage (`git` transport user, public-key identity only).
- **Nested namespaces & stable UUIDs** — arbitrarily nested groups/subgroups backed by pragmatic CQRS over SQLite.
- **Declarative repository governance** — optional `GOVERNED` policy profiles stored in a private local Governance Git store.
- **Code review & web experience** — pull requests, inline comments, checks, merge assessment, HAL+JSON / RFC 9457 API, and zero-framework SPA (`graphical-web-frontend`).
- **Hexagonal DDD & executable BDD** — 27 Maven modules with pure domains (`JavaSpec`) and 62 Cucumber `.feature` suites (481 scenarios).

## Quick Start

```sh
./mvnw -B --no-transfer-progress verify
```

## Documentation

- **[User Manual](docs/usermanual/index.adoc)** — setup, SSH/LOCAL/OIDC workflows, web browsing, and code review (screenshots tracked in `docs/usermanual/images/`).
- **[Architecture (arc42)](docs/arc42/arc42-template.adoc)** — modular AsciiDoc architecture documentation, C4/Hexagonal views, 18 ADRs, quality requirements, risks, glossary, and appendices (Cucumber requirements, suite traceability, and receipts).

## License

No top-level `LICENSE` file has been published in this repository yet.
