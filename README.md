# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 31 of 84 executable Gherkin requirements are **implemented-and-validated**; 53 are **not implemented**, with zero `needs-review`. `REQ-AUTH-002` now validates production LOCAL credential discovery and exchange: live Spring Boot `GET /api` HAL discovery, a discovered JSON POST through the production WebFlux handler, exact Argon2id known/dummy verification on a bounded worker, durable canonical-IP/exact-username SQLite limiting, and an installation-specific ES256 JWT verified with the corresponding owner-only P-256 key. The focused Story GREEN is 1 scenario/35 Gherkin steps (36 executions including the hook), and full `./mvnw verify` passes with 2,250 reports and zero failures/errors. A successful POST has not run over a live socket—the GET is live, while POST is bound to the production `WebHandler`—so it is not successful-POST network E2E evidence. `REQ-AUTH-001` remains Gherkin `not-implemented` with observed **partial** offline-initialization evidence because its own focused scenario still does not execute route/handler-absence probes; `REQ-AUTH-002` probes are not attributed to it. The first useful release target remains 70/84, with the same 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
