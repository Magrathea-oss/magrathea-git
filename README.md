# Magrathea Git

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended product scope includes nested groups, repository governance, pull requests, restricted Git fetch/push over SSH as the fixed user `git`, an original GitHub-familiar web experience, and full Git Flow plus meaningful bounded workflow variants expressed through generic typed deterministic public primitives.

> **Headline status:** Of 84 executable Gherkin requirements, 48 are **implemented-and-validated**, `REQ-PUSH-001..004` are **implemented-not-e2e-validated**, and 32 are **not implemented**, with zero `needs-review`. The four push slices exercise one command in-process through production `LocalBareSshGitProtocolAdapter` and a fresh physical per-attempt bare quarantine; they do not prove packaged-listener/network E2E. Validation-only `REQ-PUSH-004` adds two protected-main policy-denial paths without a production-code change. Force sends exact main A to real divergent B, proves A is not B's ancestor, flushes the command, supplies a real nonempty PACK, and keeps B physically quarantine-only and never ordinarily visible. Deletion sends exact A to the forty-zero SHA-1 ID, flushes, then reaches EOF with no pack bytes; quarantine reads A through the target alternate, contains no received loose, `.pack`, or `.idx` object files, and preserves the zero verbatim in `RawReceivePackDenialAudit`. Both paths freshly revalidate stable-UUID `REPOSITORY_PUSH`, `GOVERNANCE_WRITABLE`, and scenario-private protected-main-via-PR 1.1.0 binding revision 2/hash integrity; commit exact `Decision.DENY`/`GOV-POLICY-002` evidence before generic JGit rejection; leak nothing; create no accepted intent, promotion, completion, or ref mutation; preserve the complete ref/object-file snapshots with main A; remove quarantine; and reload the audit. `REQ-GOV-012` remains the raw four-form matrix owner and `REQ-PUSH-003` the production fast-forward owner. Meaningful RED failed both scenarios only at `REQ-PUSH-004 production-path validation boundary is explicitly absent`: 2 scenarios/44 steps, zero undefined. Focused GREEN passed 2/44; PUSH003/004 passed 3/63; PUSH001–004 passed 5/92; GOV012 plus SSH-service passed 14/104; affected and full Maven verification were green. Packaged network E2E, server-mandatory multi-command atomicity, `REQ-PUSH-005` stale races, allowed force/delete, force-with-lease CLI behavior, GC/erasure, fencing/reconciliation, and audit/cleanup failure alternatives remain absent. The first useful release target remains 70/84, with 14 advanced requirements deferred. See the [requirements appendix](docs/arc42/appendix-requirements.adoc) for exact scope and evidence.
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
