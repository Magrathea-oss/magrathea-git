# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, and an original GitHub-familiar web experience.

> **Headline status:** 13 of 61 executable Gherkin requirements are **implemented-and-validated**; the remaining 48 are **not implemented**. The validated requirements are `REQ-NS-001`, `REQ-GOV-001`–`004`, `REQ-GOV-008`–`012`, `REQ-GOV-018`, and `REQ-GOV-025`–`026`. `REQ-GOV-012` validates raw protected-main denial at the task-named receive-pack command-set boundary, not SSH/network E2E or approved pull-request mutation. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for scope and evidence; routes, scaffolds, configuration, and component-only frontend tests do not raise requirement status.
>
> **Security status:** the first authoritative OWASP Dependency-Check baseline is **blocked** by incomplete vulnerability-feed loading. The offline zero-finding diagnostic is not a clean result; see the [baseline analysis](security/reports/dependency-check/baseline-analysis.md).

## Build and verification

```bash
# Java reactor, Cucumber, and javaspec verification
./mvnw verify

# Opt-in aggregate coverage
./mvnw clean verify -Pcoverage -Dstyle.color=never

# Independent frontend checks
cd frontend
corepack pnpm install --frozen-lockfile
corepack pnpm format:check && corepack pnpm lint && corepack pnpm test && corepack pnpm build
```

Dependency security scanning is opt-in and requires a complete vulnerability feed; follow [`security/README.md`](security/README.md) before running `./mvnw -Psecurity verify`.

## Documentation

- [ARC42 architecture hub](docs/arc42/index.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
- [C4 System Context](docs/c4/export/plantuml-structurizr/structurizr-SystemContext.puml)
- [C4 model source](docs/c4/workspace.dsl)
