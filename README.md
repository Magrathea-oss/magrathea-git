# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** Of 84 executable Gherkin requirements, 48 are **implemented-and-validated**, `REQ-PUSH-001..005` are **implemented-not-e2e-validated**, and 31 are **not implemented**, with zero `needs-review`. The five push slices exercise exactly one command in-process through production `LocalBareSshGitProtocolAdapter` and a fresh physical per-attempt bare quarantine; they do not prove packaged-listener/network E2E. `REQ-PUSH-005` validates a real A/B/C sibling race on allowed `refs/heads/feature/navigation`: current stable-UUID authority and exact profile integrity allow B, durable accepted `PENDING` precedes effects, and a controlled real JGit expected-A-to-C update wins after admission. B is promoted, but JGit 7.3 records `LOCK_FAILURE` for A-to-B and reports exactly `unpack ok` followed by `ng refs/heads/feature/navigation failed to lock`. The adapter inspects `ReceivePack.getAllCommands()` rather than treating the empty successful `PostReceiveHook` subset as acceptance, creates no accepted completion or policy-denial audit, and persists separate typed `REJECTED_STALE_EXPECTED_OLD` attempt/ref/A/B/C/result evidence before return. A migration-safe attempt-keyed SQLite terminal child retains the base `PENDING` row, excludes the known stale attempt from reopened unresolved-pending queries, and prevents later accepted completion. Final refs differ only by A-to-C, no ref points to B, B remains ordinary but unreachable, and quarantine removal makes no erasure or garbage-collection claim. Both protocol streams are bounded against private-detail, terminal-vocabulary, exception, and stack-trace leakage. Meaningful focused RED and the first focused GREEN explicitly selected the historical `ReqPush005AcceptanceIT` name; RED failed after 14 of 25 steps with `IllegalArgumentException: Completion requires an attempt and command results`, and the captured RED log SHA-256 is `aae9e30de446ac991fbfa64e3db58a397af5fac32427553d2ac6fb007e9eb95c`. After the Surefire-convention rename, focused `ReqPush005AcceptanceTest` passed 1 scenario/25 steps; the PUSH001–005 regression using that runner passed 6 scenarios/117 steps; and a default acceptance-test run selected the renamed runner. Fresh `TEST-works.magrathea.git.acceptance.ReqPush005AcceptanceTest.xml` records one active passing scenario with zero failures/errors. Final `./mvnw -B verify -Dstyle.color=never` passed all 26 reactor projects with 3,677 tests, 3,596 skipped, zero failures/errors, and total time 18.358 s; `/tmp/magrathea-req-push-005-final-full-verify.log` has SHA-256 `a4259f11ea06be87b142be22e492b2c55a6d13505b26e11eee54061eb8e116da`. Packaged/network E2E, server-mandatory multi-command atomicity, a universal fence/startup reconciliation, terminal-persistence failure recovery, promotion failure, cleanup/GC of unreachable B, and arbitrary races remain absent. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
