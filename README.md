# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 45 of 84 executable Gherkin requirements are **implemented-and-validated**; 39 are **not implemented**, with zero `needs-review`. `REQ-NS-002/003` now validate canonical namespace-path resolution against durable catalog metadata to a real repository UUID before current `REPOSITORY_READ` authorization. The authorization query receives only principal ID, stable UUID, and permission; positive group grants are read recursively from SQLite on `namespace-catalog-sqlite`, and the deepest matching ancestor is selected deterministically. Alice receives an `ALLOWED` summary with the real UUID, canonical route, and inherited `engineering` scope; Mallory receives typed `DENIED` with no summary or scope. Focused GREEN passed 2 scenarios/14 steps, the 7-scenario Namespace/CQRS/SQLite regression passed, and the affected five-project Namespace reactor passed. The namespace-authorization increment's final full-reactor `mvn -B verify` passed across all 26 reactor projects; acceptance Surefire reported 3,077 tests run, 0 failures, 0 errors, and 3,005 skipped, with total reactor time 20.527 s. The implemented boundary admits only current positive `REPOSITORY_READ` group grants—no deny, override, revocation-history, cache, broader permission, or packaged API/SSH integration semantics—and deepest-overlap selection is not separately Gherkin-validated. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
