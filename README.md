# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** Of 84 executable Gherkin requirements, 48 are **implemented-and-validated**, `REQ-PUSH-001` and `REQ-PUSH-002` are **implemented-not-e2e-validated**, and 34 are **not implemented**, with zero `needs-review`. Both push slices use the production adapter's fresh physical per-attempt bare quarantine: target objects are read-only alternates, incoming objects stay outside ordinary target storage until accepted promotion, target refs remain JGit-owned, client `atomic` is not advertised, and this implementation accepts exactly one command. `REQ-PUSH-001` persists accepted intent before promoting the accepted A-to-B closure and applying the expected-old ref update. `REQ-PUSH-002` proves provisional service admission followed by durable `REPOSITORY_PUSH` revocation, one fresh stable-UUID permission query, transactional sanitized `DENIED_PERMISSION` audit before denial, no accepted intent/promotion/ref mutation, unchanged refs and ordinary A/B visibility, quarantine deletion, and audit reload after reopen. Meaningful RED failed at the ordinary-storage leak before the permission query with zero undefined steps; focused GREEN passed 1 scenario/15 concrete steps (17 executions including hooks), the shared PUSH001/002 and GOV012/SSH regressions passed, and affected/full verification passed. Final `mvn verify` passed all 26 reactor projects; acceptance Surefire reported 3,452 tests, 0 failures/errors, and 3,375 skipped; total reactor time was 18.977 s. This does **not** establish accepted-promotion failure recovery, universal fencing/reconciliation, server-mandatory multi-command atomicity, `REQ-PUSH-003..005`, a packaged listener, or network E2E; the 1.1.0 evidence remains scenario-private rather than global catalog evidence. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
