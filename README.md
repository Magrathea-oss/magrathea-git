# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** Of 84 executable Gherkin requirements, 48 are **implemented-and-validated**, `REQ-PUSH-001..003` are **implemented-not-e2e-validated**, and 33 are **not implemented**, with zero `needs-review`. The three push slices exercise one command in-process through production `LocalBareSshGitProtocolAdapter` and fresh physical per-attempt bare quarantine; they do not prove packaged-listener/network E2E. `REQ-PUSH-003` sends one real A-to-descendant-B fast-forward to exact `refs/heads/main`, freshly revalidates current `REPOSITORY_PUSH`, `GOVERNANCE_WRITABLE`, and scenario-private protected-main-via-PR 1.1.0 binding revision 2/hash integrity, then transactionally persists exact `Decision.DENY`/`GOV-POLICY-002` raw command-level evidence before generic JGit rejection. It leaks no policy/profile/UUID/route/path detail, creates no accepted intent, promotes nothing, invokes no completion, mutates no ref, removes quarantine, preserves ordinary A/B visibility, and reloads the audit after reopen. Meaningful RED was `production governed receive-pack policy-denial audit boundary: expected <1> but was <0>` with 1 scenario/19 steps (11 passed, 1 failed, 7 skipped); focused GREEN passed 1 scenario/19 steps. PUSH001–003 passed 3 scenarios/48 steps, GOV012 plus SSH-service passed 14 scenarios/104 steps, and affected/full Maven verification completed with zero failures. `REQ-GOV-012` remains the raw four-form protected-main matrix owner. This does **not** establish a packaged listener/network E2E, server-mandatory multi-command atomicity, accepted-promotion fencing/reconciliation, audit/cleanup failure alternatives, or `REQ-PUSH-004/005`. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
