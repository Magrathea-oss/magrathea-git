# Domain-driven read boundary

Date: 2026-11-19
Status: `implemented-and-validated` at the bounded read/UI boundary below.
Repository-wide DDD conformance remains `partial`.

## Direction and scope

The owner requires Domain-Driven Design for all subsequent work. Existing domain
ownership, aggregate lifecycle, stable identity and storage-authority rules remain
binding. This slice removes the alternative Namespace Catalog orchestration from
the repository HTTP adapter and the unused route-based read authority from the
LOCAL/open runtime. It also completes actual unborn-default-branch disclosure in the existing first-push journey.

REQ-ARCH-001/002 are Story BDD: architecture and security integration contracts.
No domain model behavior is introduced; no domain specification is duplicated.
Compiled dependency checks cover only the browsing HTTP boundary touched by this roadmap increment.
Controlled-port tests cover cold subscriptions, fresh authorization, two identity
checks and failure containment; real SQLite/JGit/Chrome stories remain necessary
for integration and end-to-end evidence.

The affected ports are application integration contracts owned by Git Repository
Service. Their UUID is an immutable protocol identity, translated to the Namespace
Catalog RepositoryId only in its anti-corruption layer. Canonical paths are response
projections, never authorization or storage identity. Allowed/Denied are immutable
protocol results, not persisted grants or authority tokens. Application services
are stateless and per-subscription orchestration owns current admission. No new
aggregate, entity, domain value, storage mechanism, schema or migration is added.
The retained route-based core is compatibility behavior with its original tests;
it is not an alternative production web authority.

The roadmap controls delivery order. The owner explicitly excludes an immediate
repository-wide DDD conversion: unrelated contexts, broad architecture checks and
cosmetic port renaming remain deferred. This slice continues ADR-0017 and the
repository-view priority of SSH clone plus actual default-ref discovery, before
a general selector. No branch/tag management or new bounded context is added.

## Implementation

- `RepositoryBrowsingRestHandler` now has one stable-ID application delegate. Its
  former Namespace Catalog orchestration, route-based constructor and duplicated
  error mapping were removed. Missing authentication still maps to the existing
  application access-denied reason.
- `LocalCatalogConfiguration` no longer publishes the unused route-based browsing
  and route-based read-authorization beans. Existing stable-ID ports, ACLs and the
  route-based application core remain unchanged.
- The repository projection uses current, matching Git reference discovery when
  no captured tree/history ref exists. The header identifies an unborn default
  branch without manufacturing a commit. Failed/non-live reference responses
  cannot populate that fallback.
- Existing REST and browser fixtures now exercise the same stable-ID application
  boundary. Their original semantic, snapshot, authorization, browser and real-Git
  assertions remain; the old route-based core keeps its existing tests.
- `AGENTS.md` records mandatory DDD within the roadmap, without a whole-project
  conversion or cosmetic renaming campaign.

## Evidence

Runtime: local Java 25 compiler/runtime targeting Java 21, offline Maven, real
SQLite/JGit, native Git/SSH and the installed Chromium. This is local acceptance
and build evidence, not a new deployment or a Java 21 runtime certification.
Commands below run from the repository root unless a directory is shown.

Meaningful RED, before changing production:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqArch001AcceptanceTest,ReqWeb033AcceptanceTest \
-Dsurefire.failIfNoSpecifiedTests=false test
```

`/tmp/magrathea-ddd-roadmap-red.log`: ARCH-001 fails because compiled HTTP code
imports Namespace Catalog orchestration/types. WEB-033 fails in all three first-push
variants because the header loses the actual unborn branch. The four ARCH-002
controlled-port cases were already GREEN; no new application behavior or artificial
RED is claimed for them. An earlier `jdeps` multi-release setup error was test
infrastructure failure, not the meaningful RED.

Replacement-path verification **before removing** the old HTTP constructor/beans:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqWeb001AcceptanceTest,ReqWeb002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb033AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest \
-Dsurefire.failIfNoSpecifiedTests=false test
```

`/tmp/magrathea-ddd-equivalence.log`: PASS, 13 scenarios / 229 step executions,
26 reactor projects. Includes real REST/browser browsing, six first-push/unavailable
cases, exact-file/history/ref checks and the original core tests. This slice changes
read composition, not persistence, crash recovery, concurrency policy or limits.

Focused GREEN after removing the alternative composition:

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
```

The first command passes 5 scenarios / 27 steps
(`/tmp/magrathea-ddd-boundary-green-2.log`). The first complete `verify` then exposed
a harness defect: it assumed bytecode lived in `target/classes`, while packaged
reactor dependencies supply a JAR. Reading the loaded class resource into a
short-lived file fixes both layouts without weakening dependency checks. The second
command passes 5 scenarios / 28 step executions including cleanup
(`/tmp/magrathea-ddd-packaged-boundary-green.log`). The failed full run is retained
at `/tmp/magrathea-ddd-reactor-verify.log`; its only failing scenario is ARCH-001.

Frontend and final reactor commands:

```sh
(cd graphical-web-frontend && npm test)
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress verify
git diff --check
```

Frontend: PASS, 28 files / 260 tests (`/tmp/magrathea-ddd-frontend.log`).
Final reactor: PASS across all 26 projects, 397 executed Java tests (194 domain/spec
and 203 acceptance), zero failures/errors. Maven reports 19,530 discoveries with
19,133 filtered skips; these are not 19,530 executed tests. Log:
`/tmp/magrathea-ddd-reactor-verify-2.log`, elapsed 3m50s. `git diff --check`: PASS.
The successful final run also includes the strengthened unborn/no-commit and unavailable/no-stale-ref
browser assertions. RefactorKit reference and outline inspection informed the Java
boundary change; no automated rename transaction was applied.

Final reactor log SHA-256: `880f5a96dce6d815b822c3244b5a3664bc29bf1a0b267a7f2d2e743a50955ed2`. Raw local logs under `/tmp` are
ephemeral; the commands and bounded outcomes above are the durable evidence summary.

The official Gherkin parser reports 23 features, 163 requirements, 2,285 source
steps and 249 concrete cases (139 plain plus 110 outline rows). Classifications:
F149/NF141. Statuses: 132 validated, 5 not end-to-end validated, 9 partial,
1 placeholder and 16 not implemented. Filtered skipped Cucumber discoveries are
not executed tests and do not promote absent capabilities.

## Changed paths for this increment

Production:

- `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java`
- `bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java`
- `graphical-web-frontend/src/app/repository-widget-projection.js`
- `graphical-web-frontend/src/app/views/repositories.js`

Behavior and fixtures:

- `src/test/resources/features/domain-driven-architecture.feature`
- `src/test/resources/features/open-development-web-access.feature`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqArch001AcceptanceTest.java`
- `acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/ArchitectureBoundarySteps.java`
- `acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java`
- `acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/rest/acceptance/RepositoryBrowsingRestAcceptanceHarness.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003RepositoryFirstAcceptanceHarness.java`
- `acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java`

Direction/evidence: `AGENTS.md`, `README.md`, the graphical frontend and feature READMEs, ARC42 chapters
5/6/8/9/11/12 and index, the requirements/evidence/repository-view appendices,
ADR-0011, `docs/c4/workspace.dsl`, and this report. These are edits within an already
dirty worktree; pre-existing unrelated changes are not part of this increment.

## Remaining scope

Repository-wide DDD conformance remains `partial`. This bounded correction cannot prove good aggregate modeling or complete bounded-context consistency.
Other inbound adapters, legacy catalog consumers and cross-context contracts are
`actionable` only when reached by the roadmap; executable replacement evidence
must precede their retirement. There is no immediate audit/conversion campaign.

Documentation gaps:

- `blocked`: the installed Structurizr wrapper depends on an absent container.
  C4 source removes obsolete HTTP/runtime edges and the obsolete route-based HTTP
  sequence, but has not been rendered or officially validated in this increment.
- `stale`: older embedded inventory/status prose outside the current generated
  catalogue and this touched read boundary still needs reconciliation when reached
  by its roadmap capability. Sealed historical evidence is not rewritten.
- `out-of-scope`: general branch selection, branch/tag mutation, unrelated DDD
  migration, SSH-key management UI, production deployment and broad browser claims.

The next product work remains the roadmap's repository experience continuation,
including commit/file understanding; this change adds no new architectural phase
before it.
