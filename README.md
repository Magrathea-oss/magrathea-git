# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 30 of 84 executable Gherkin requirements are **implemented-and-validated**; 54 are **not implemented**, with zero `needs-review`. The ten admitted API/security requirements (`REQ-API-001`–`003`, `REQ-AUTH-001`–`005`, `REQ-SEC-001`, and `REQ-REACTIVE-001`) remain release-critical and Gherkin-declared `not-implemented`; `REQ-AUTH-001` now has a **partial** packaged offline-initialization foundation, but the absent complete production HTTP route registry prevents validation of the required no-network-bootstrap surface. The first useful release target is 70/84; the same 14 advanced requirements remain deferred. The validated set is `REQ-NS-001`, `REQ-CQRS-001`–`003`, `REQ-SQLITE-001`–`003`, `REQ-GOV-001`–`018`, and `REQ-GOV-025`–`029`. `REQ-SQLITE-003` completes the bounded Namespace Catalog Phase 1 SQLite trio only for `SqliteNamespaceCatalogAdapter.createRepository`: every opened connection receives a positive busy timeout (legacy-constructor default 5,000 ms), no retry follows policy exhaustion, and only SQLite `BUSY`/`LOCKED` primary or extended categories are mapped after rollback to a sanitized typed outcome retaining the cause. A focused real-writer-lock scenario passes 1 scenario/12 executions with no success, exactly one invocation, an absent target, and an identical complete baseline snapshot with no orphan. The pre-admission full-verification checkpoint passed with 1,914 acceptance-test reports and zero failures/errors. The current full `./mvnw verify` checkpoint passes with 2,250 reports and zero failures/errors, including focused `REQ-AUTH-001` partial-foundation evidence (1 scenario/11 steps). This does not establish generic command coverage, WAL/checkpoint policy, load/performance suitability, crash recovery, or backup/restore. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
