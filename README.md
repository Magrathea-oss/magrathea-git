# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 43 of 84 executable Gherkin requirements are **implemented-and-validated**; 41 are **not implemented**, with zero `needs-review`. `REQ-SSH-SVC-001`–`REQ-SSH-SVC-004` now validate live embedded Apache SSHD using production transport components: fixed username `git` and accepted-key principal identity; exact single-quoted upload-pack/receive-pack dispatch without a shell; canonical-path resolution to a stable repository ID before authorization and Base64 storage lookup; real JGit upload-pack advertisement/object/PACK exchange; and a real receive-pack pre-receive policy-port invocation carrying principal, stable repository ID, and exact old/new ref IDs. DENY leaves the ref unchanged. Shell, PTY, upload-archive, nested shell, arbitrary exec, traversal, absolute, and NUL-path requests fail before resolver/authorization/storage with a generic response. Focused GREEN is 10 scenarios/72 steps, SSH regression is 12 executions/68 steps, and the affected SSH reactor passed. Final full-reactor `mvn -B verify` passed across all 26 reactor projects; the acceptance Surefire summary was 2,927 tests run, 0 failures, 0 errors, and 2,857 skipped, with total reactor time 20.584 s. This validates the policy-hook boundary only—not `REQ-PUSH-001..005`, final governance integration, or packaged production SSH listener/bootstrap assembly. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
