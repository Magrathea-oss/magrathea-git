# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 34 of 84 executable Gherkin requirements are **implemented-and-validated**; 50 are **not implemented**, with zero `needs-review`. `REQ-AUTH-004` now validates OIDC bearer admission through live-socket production WebFlux and real certificate-trusted HTTPS discovery metadata/JWKS. It accepts only the exact configured RFC 9068 RS256/ES256 access-token profiles, then resolves the exact non-normalized `(iss, sub)` through a durable active binding to an immutable internal UUID; invalid tokens receive one generic no-store 401/Bearer response, while valid inactive or unmapped pairs receive one uniform no-store 403 without mutation or claim-derived grants. The issuer client enforces 2-second connect, 3-second response, and 256-KiB decoded-body bounds, cache expiry within 15 minutes without stale use, coalesced refresh, a 10-second failure throttle, zero `jku`/`x5u` retrieval, and RSA keys of at least 2048 bits. All 7/7 outline examples pass (147 concrete Gherkin steps plus 7 hooks; 154 executions), AUTH001–003 and domain regressions pass, the selected runtime classpath remains WebFlux/resource-server/JOSE-only, and full `./mvnw verify` remains green across 26 projects with 2,250 reports and zero failures/errors. Complete pre-bind mode/TLS startup validation (`REQ-SEC-001`), reactive saturation (`REQ-REACTIVE-001`), recovery (`REQ-AUTH-005`), and an operational external-binding enrollment UI/CLI remain explicit gaps. The first useful release target remains 70/84, with the same 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
