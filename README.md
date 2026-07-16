# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 27 of 74 executable Gherkin requirements are **implemented-and-validated**; 47 are **not implemented**, with zero `needs-review`. The validated set is `REQ-NS-001`, `REQ-CQRS-001`–`003`, `REQ-GOV-001`–`018`, and `REQ-GOV-025`–`029`. The bounded Namespace Catalog Phase 1 CQRS trio is complete: validation-only `REQ-CQRS-003` commits through the command-side adapter to real file-backed SQLite, then a separately opened query adapter performs one independently authorized direct query against the exact same file with no command activity and no messaging, subscription, checkpoint, projection-worker, polling, or lag-wait dependency. Focused Cucumber is GREEN for 1 scenario/11 steps; CQRS regressions and the full reactor pass, with acceptance at 1,716 tests and zero failures/errors. This does not claim broker-outage resilience, generic all-context separation/configuration/bootstrap, JDBC callbacks, production changes for this slice, or `REQ-SQLITE-001`–`003`. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
- [C4 model and default-view workflow](docs/arc42/index.adoc#c4-viewing-workflow)
- [Authoritative Structurizr workspace](docs/c4/workspace.dsl)
