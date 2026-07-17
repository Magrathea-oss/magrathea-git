# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** 39 of 84 executable Gherkin requirements are **implemented-and-validated**; 45 are **not implemented**, with zero `needs-review`. `REQ-AUTH-005` validates packaged stopped-service LOCAL administrator recovery through stdin and no-flag TTY dispatch. The live runtime holds the owner-only installation lock for its full lifecycle; recovery uses durable intent plus a prepared P-256 key, atomic signer replacement, and one SQLite PHC/audit commit, refuses incomplete state before listener bind, resumes an interrupted same-secret operation, and safely restarts after an orphaned prepared key. A same-current-secret rerun after completed recovery is idempotent only to close the post-commit crash window; a different replacement secret starts a new recovery. The recovered installation preserves exact principal/login cardinality and identity, leaks no secret/key/PHC/audit material or predecessor artifact, rejects the old token and old credential with generic 401 responses, and accepts the new credential over a live exchange with the current `kid`; no recovery route exists. Focused evidence is 1 scenario with 25 Gherkin steps plus 1 hook, AUTH001–004/domain regressions and full `./mvnw verify` are green, and complete mode/transport startup validation (`REQ-SEC-001`), reactive saturation (`REQ-REACTIVE-001`), normal signing-key rotation policy, and operational external-binding enrollment remain explicit gaps. `REQ-SSH-ID-001`–`REQ-SSH-ID-004` validate SSH public-key identity: an accepted key identifies its principal for the fixed transport username `git`, non-`git` usernames are rejected, authentication fails closed without an active accepted key, and non-key authentication is unavailable. Focused SSH evidence is 4 scenarios with 25 Gherkin steps plus 1 hook, focused SSH tests are 300/0/0, and full `./mvnw verify` passed. The first useful release target remains 70/84, with the same 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
