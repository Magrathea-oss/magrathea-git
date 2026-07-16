# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 33 of 84 executable Gherkin requirements are **implemented-and-validated**; 51 are **not implemented**, with zero `needs-review`. `REQ-AUTH-003` now validates LOCAL bearer admission through live-socket production WebFlux requests: any Authorization/query/cookie credential invokes admission, only an Authorization Bearer token is accepted, the exact current ES256/P-256 token profile is enforced, and the immutable administrator is re-resolved from durable SQLite on every admitted request. Removing the current login binding makes the same token fail; `NoOpServerSecurityContextRepository` and a subsequent anonymous request prove request-scoped context; rejection is a generic no-store problem 401 with `WWW-Authenticate: Bearer`. All 12/12 outline examples pass (168 concrete Gherkin steps; 180 executions including hooks), AUTH001/002 regressions pass, and full `./mvnw verify` remains green with 2,250 reports and zero failures/errors. Anonymous no-credential `/api` remains `REQ-AUTH-002`; its successful credential-exchange POST is still production-`WebHandler`, not live-socket E2E. Startup trust validation (`REQ-SEC-001`), reactive saturation (`REQ-REACTIVE-001`), OIDC (`REQ-AUTH-004`), and recovery (`REQ-AUTH-005`) remain explicit gaps. The first useful release target remains 70/84, with the same 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
