# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** Of 84 executable Gherkin requirements, 48 are **implemented-and-validated**, `REQ-PUSH-001` is **implemented-not-e2e-validated**, and 35 are **not implemented**, with zero `needs-review`. The new push slice uses a durable UUID-scoped `REPOSITORY_PUSH` grant; execution-time writable, binding, and exact immutable-profile integrity checks; exact `protected-main-via-pr` 1.1.0 acceptance publication; a real descendant A-to-B pack through the production `LocalBareSshGitProtocolAdapter`; stock JGit as the sole expected-old ref-mutation owner; exact post-state verification; and file-backed SQLite accepted intent/completion surviving reopen. Meaningful RED was 1 failed scenario with 8 passed, 1 failed, and 3 skipped steps and zero undefined; focused GREEN passed 1 scenario/12 steps. GOV012 plus SSH regression passed 375 tests, the implemented-only regression passed 3,302 tests, and affected/full verification each passed 3,377 tests, all with zero failures/errors. Fresh final post-documentation `./mvnw -B verify` passed all 26 reactor projects; acceptance Surefire reported 3,377 tests, 0 failures/errors, and 3,301 skipped; total reactor time was 19.093 s. This does **not** establish physical quarantine, universal fencing/reconciliation, denial cleanup, server-mandatory multi-command atomicity, `REQ-PUSH-002..005`, a packaged listener, or final network E2E; the 1.1.0 evidence is limited to its exact resource and acceptance-publication path, not global catalog visibility. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
