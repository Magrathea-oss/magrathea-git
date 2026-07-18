# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 48 of 84 executable Gherkin requirements are **implemented-and-validated**; 36 are **not implemented**, with zero `needs-review`. `REQ-REPO-001` validates governed creation and stable-UUID empty hosted storage. `REQ-REPO-002/003` now validate the bounded repository-browsing core: every tree, exact-commit file, and exact-ref history request resolves the canonical route to its UUID and current `REPOSITORY_READ` before UUID-only JGit access; denied reads do not touch storage. Git-authoritative symbolic `HEAD`, exact refs/objects, captured-commit tree plus README consistency while `main` moves, strict Git-path/non-blob rejection, deterministic finite all-parent history with merged-side reachability and explicit `COMPLETE`/`TRUNCATED`, dedicated bounded scheduling, immutable materialization/resource closure, and unchanged refs are covered. Focused GREEN is 1 scenario/15 steps for REPO002 and 1 scenario/16 steps for REPO003; combined REPO001–003 is 3 scenarios/40 steps. Fresh final post-documentation `./mvnw -B verify` passed all 26 reactor projects; acceptance Surefire reported 3,302 tests, 0 failures/errors, and 3,227 skipped; total reactor time was 17.622 s. Inbound HTTP/runtime bootstrap, frontend, a packaged browsing endpoint, pagination, token expiry, rendering/privacy, generalized limits/capacity, cancellation/load evidence, bootstrap execution, push, and cross-store recovery remain gaps. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
