# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original GitHub-familiar web experience, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** Of 87 executable Gherkin requirements, 70 are **implemented-and-validated** (including `REQ-GOV-021, REQ-GOV-023, REQ-GOV-024, REQ-GOV-030`, `REQ-GOV-031, REQ-GOV-032, REQ-GOV-033, REQ-GOV-034, REQ-GOV-035, REQ-GOV-036`, `REQ-PR-001..006`, `REQ-API-001, REQ-API-003`, and `REQ-SEC-001`), `REQ-PUSH-001..005` are **implemented-not-e2e-validated**, and 11 are **not implemented**, with zero `needs-review`. `REQ-GOV-020` is now `@partial` through ADR-0015's bounded production in-process receive-pack slice with one pinned existing Governance Git commit, exact authority verification, a durable repository-scoped SQLite quarantine overlay and bounded operator evidence, generic tenant denial, no promotion/ref mutation, and a restart-persistent fence. Universal fencing, packaged/network E2E, startup fan-out, repair/clearance, persistence-failure recovery, and multi-process behavior remain gaps. `REQ-GOV-019` is unchanged and blocked. See the [requirements appendix](docs/arc42/appendix-requirements.adoc).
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
