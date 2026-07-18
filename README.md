# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 46 of 84 executable Gherkin requirements are **implemented-and-validated**; 38 are **not implemented**, with zero `needs-review`. `REQ-REPO-001` now validates creation of `engineering/platform/road-runner` from real file-backed SQLite metadata and a durable current positive `REPOSITORY_CREATE` ancestor grant. Alice deliberately selects the actual bundled/published `magrathea:classic` 1.0.0 profile and its semantic hash—never a default or first profile. Creation persists a real UUID, canonical path, immutable lifetime family, `GOVERNANCE_BOOTSTRAP_PENDING`, and private Governance Git binding revision 1 before the Git Repository collaboration use case provisions existing-compatible bare reftable storage by stable UUID on a bounded scheduler. The empty repository has symbolic `HEAD` at `refs/heads/main` and no tenant refs or objects; the typed SSH clone location uses configured host/port, fixed username `git`, and `<canonical-path>.git`, without claiming packaged-listener reachability. Focused RED failed at the absent collaboration capability; focused GREEN passed 1 scenario/9 steps, the 10-scenario Governance/Namespace/CQRS/SQLite regression passed, and the affected nine-project reactors passed. Final post-hardening `mvn -B verify` passed across all 26 reactor projects; acceptance Surefire reported 3,152 tests run, 0 failures, 0 errors, and 3,079 skipped; total reactor time was 18.704 s. Bootstrap execution, push, browsing (`REQ-REPO-002/003`), cross-store compensation/recovery, existing-schema migration, and deny/override/revocation semantics remain gaps. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
