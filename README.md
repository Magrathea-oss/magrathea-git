# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 32 of 84 executable Gherkin requirements are **implemented-and-validated**; 52 are **not implemented**, with zero `needs-review`. `REQ-AUTH-001` is now implemented-and-validated through an **ALREADY_IMPLEMENTED validation-only** production-surface scenario, with no production change: the actual LOCAL Spring Boot context has no initialization use case, service, equivalent project bean, or functional/annotated initialization, bootstrap, self-registration, or recovery mapping online before security; live method-appropriate POST probes are denied identically to an unmapped control; `GET /api` proves the router is active; and the persisted administrator UUID, login, and PHC remain unchanged. Focused AUTH001 passes 1 scenario/10 Gherkin steps (11 executions including the hook), AUTH002 regression passes, and full `./mvnw verify` remains green with 2,250 reports and zero failures/errors. `REQ-AUTH-002` separately validates production LOCAL credential discovery/exchange; its successful POST remains production-`WebHandler`, not live-socket E2E. `REQ-AUTH-003`, `REQ-SEC-001`, and `REQ-REACTIVE-001` remain explicit gaps, alongside the other unimplemented API/security requirements. The first useful release target remains 70/84, with the same 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
