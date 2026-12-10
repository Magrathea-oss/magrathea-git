# Repository revision selection

Date: 2026-11-19
Status: `implemented-and-validated` at the bounded read/browser scope below.
Final full reactor verification passes; the product roadmap and repository-wide DDD remain partial.

## Scope and ownership

This is the ORV-REFS read increment in the product roadmap. REQ-REPO-017 and
REQ-WEB-035 are Story BDD integration and browser behavior. Their single source
is `repository-revision-selection.feature`; ARCH-001/002 remain regression gates.
No pure-domain behavior or new domain type is admitted in this increment.

Git Repository Service owns bounded reads and exact commit selection. Git object
IDs identify immutable objects inside the selected hosted repository. A branch or
tag name is mutable discovery context, not snapshot identity or authorization.
Namespace Catalog owns the stable repository UUID and current grants; its existing
application contracts supply context and fresh read permission. Canonical routes
remain presentation projections. The HTTP adapter extracts query shape, delegates
to the application service, and maps the result.

The touched application service is stateless orchestration. The hosted read port
is an application repository port; the JGit implementation is an infrastructure
adapter with bounded scheduling and resource lifetimes. Tree, history, file and
ref snapshots remain immutable per-read projections without independent lifecycle
or durable state. No aggregate, schema, event store, cache, or alternative authority
is introduced. Git continues to own its immutable objects and current refs.

Selection must preserve one exact commit across Code, directory, README, file,
history and canonical browser restoration. A moved or deleted ref cannot redirect
the selected commit. A missing object fails without falling back to HEAD. Existing
repository-level read permission also governs an object retained after its ref
moves; this does not introduce a reachability authorization claim or retention
guarantee. Non-commit tags cannot select a code snapshot. Ref windows, tree entries,
history commits and blob bytes keep explicit bounds and truncation evidence.

## Implementation

- `HostedRepositoryReadPort` adds exact-commit tree/history operations; the JGit
  adapter materializes them on its existing bounded scheduler with resource closure,
  existing path/size/history bounds and ref recapture checks. Canonical lowercase
  40-character IDs are required. Annotated tag object IDs do not silently peel:
  discovery supplies their commit target, while a non-commit selection is rejected.
- `StableRepositoryBrowsingUseCases` reuses the same cold context/current-ACL
  sequence and rejects hosted results for another repository or selected commit.
  `RepositoryBrowsingRestHandler` accepts one optional `commitId` for tree/history,
  retains required `commitId` for file, and rejects duplicate/blank selection or
  combined `ref` and `commitId`. Exact reads omit `ref` instead of claiming a mutable
  name; the internal snapshot's empty `exactRef` documents that distinction.
- The browser expands the advertised ref template with independent windows of 64,
  preserves explicit truncation, and disables non-commit tags. Canonical locations
  `#/repositories/{UUID}/revision/{OID}/code` and `/commits` retain the chosen
  snapshot. Existing blob locations restore their commit for root/history too.
  Default-ref discovery pins one commit before parallel tree/history requests.
- Directory navigation now renders the requested level instead of retaining the
  root table. Back to Code retains the snapshot. Directory path is transient UI
  state; reload restores the pinned root. Existing large/incomplete tree/history
  UI remains explicitly unavailable rather than inventing complete counts.
- Selection reloads the repository application boundary, clears prior content,
  and retains the existing navigation-generation guards against late responses.
  Selected commit identity is checked before publishing tree/history responses.

## Verification

Runtime: Java 25 targeting Java 21, offline Maven, real SQLite/JGit and installed
Chromium. Fixtures import real objects/refs with JGit into the browser-created
hosted repository. They do not claim multi-ref SSH push capability. Existing
first-push regressions separately exercise native Git/SSH.

Backend meaningful RED:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqRepo017AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

`/tmp/magrathea-revision-red-2.log` fails because the selected-commit tree silently
returns HEAD. The earlier `/tmp/magrathea-revision-red.log` fails at a multi-ref SSH
fixture write and is not counted as meaningful read RED.

Focused backend GREEN uses the same command with
`-Dtest=ReqRepo017AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqWeb002AcceptanceTest`.
`/tmp/magrathea-revision-green.log`: 14 scenarios PASS. Covers both new exact reads,
fresh authorization, repository/commit identity checks, invalid shapes and object
types, missing/cross-repository objects, path safety, explicit bounds, moved/deleted
refs and current permission revocation, plus existing browsing behavior.

Browser meaningful RED uses the same Maven command with
`-Dtest=ReqWeb035AcceptanceTest`: `/tmp/magrathea-revision-browser-red.log` fails
because the operational selector is absent. The second GREEN attempt then exposes
the real nested-directory rendering defect (`guide.txt` never appears). That
production defect is corrected; two other iterations correct new test locators
for actual buttons and the existing inactive-current-tab contract.

`/tmp/magrathea-revision-browser-green-4.log`: one complete browser scenario PASS,
including bounded branch/tag choices, non-commit eligibility, mobile focus/layout,
selection, exact bytes, nested directory, file/history reload, Back/Forward after
ref movement/deletion, missing storage and read revocation. The six existing
first-push/unavailable scenarios also PASS in `magrathea-revision-browser-green.log`;
that earlier combined invocation fails only at the new story's incorrect directory
locator, so it is not described as a successful whole invocation.

Frontend: `(cd graphical-web-frontend && npm test)` passes 29 files / 266 tests,
including strict canonical route round trips and malformed/stale ref projections.
Log: `/tmp/magrathea-revision-frontend-final.log`.

Final full reactor: PASS, 26 projects, 404 executed Java tests (194 module/spec
tests and 210 acceptance cases), zero failures/errors. This count excludes
Cucumber runner-filtered skipped cases. Command:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress verify
```

Final log: `/tmp/magrathea-revision-reactor-verify-2.log`. The initial full run
`magrathea-revision-reactor-verify.log` failed the prior WEB-003 UX contract and is
not successful verification evidence.
Screenshots inspected (the final native selector also retains the original 31-pixel control geometry): `/tmp/magrathea-revision-selector-mobile.png` and
`/tmp/magrathea-revision-selected.png`.

## Limits and documentation gaps

- `out-of-scope`: branch/tag mutation, searching or paging beyond the 64-entry
  windows, rich commit metadata/diff, large-tree/history UI completion, retention
  across Git garbage collection, deployment, manual assistive-technology review
  and repository-wide DDD migration. Commit understanding is the next roadmap slice.
- `blocked`: rendered C4 export remains subject to local renderer availability;
  `docker image inspect structurizr/cli:latest --format '{{.Id}}'` exits 127 because
  `docker` is not installed. The DSL is synchronized, with no new container or
  authority introduced; no successful render or DSL validation is claimed.
- `actionable`: historical README/audit paragraphs retain older bounded evidence;
  this report and the current requirements rows identify the new read slice.

## Evidence digests

| Log | SHA-256 |
| --- | --- |
| `magrathea-revision-red-2.log` | `ee86a3fa01e57ad46069696165b679cd3268a9a19d39d0f363db3f97395b6a0c` |
| `magrathea-revision-green.log` | `37edb501b4375e0f71d3a1292d1e8c063abdd41c360416bcac7948b9f79aa4b3` |
| `magrathea-revision-browser-red.log` | `d5ec546e533020058034af7277050b9a862c71d2a177146f96ea49ec5cf123b4` |
| `magrathea-revision-browser-green-4.log` | `9418f4a4a4b983fe9ac1244183e92110b2f85a581d2611c71a86876cce3555fc` |
| `magrathea-revision-frontend-final.log` | `6f208acbad3d31138afcb5d4ac6c1fe41c3feb6c581866b92402246a62a5e51a` |

## Changed paths in this increment

- Git application contracts and orchestration: `git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/{HostedRepositoryReadPort,RepositoryBrowsingResults,StableRepositoryBrowsingUseCases}.java`.
- Git reader: `git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java`.
- HTTP boundary: `web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java`.
- Living requirements: `src/test/resources/features/repository-revision-selection.feature` and `domain-driven-architecture.feature`.
- Cucumber: new `ReqRepo017AcceptanceTest` / `ReqWeb035AcceptanceTest` runners, `OpenDevelopmentAccessSteps`, `StableRepositoryReadBoundarySteps`, and existing monitored read-port fixtures in repository browsing, ref discovery and WEB-030.
- Frontend: `graphical-web-frontend/src/app/{route-codec,hal-client,router,repository-revisions,repository-widget-projection}.js`, `views/repositories.js`, route/projection tests and `graphical-web-frontend/style.css`.
- Documentation: root/frontend/feature READMEs, ARC42 building blocks/runtime/crosscutting/decisions/risks/glossary and requirements/evidence/roadmap appendices, ADR-0011, C4 DSL and this report.

The worktree already contained unrelated and previous-increment changes. They were
preserved; no commit, push or deployment was performed. `git diff --check` passes.

## Retained UX equivalence

The original WEB-003 story required an inert planned selector. Its living table now
requires `Ready · Fixed commit`; the native control is independently checked for
accessible name, focusability and real commit choices. The exact planned inventory
changes from nine to eight because only the delivered selector leaves that set.
Every other unavailable-control, non-disclosure, browser-navigation, desktop
geometry, common-axis and responsive assertion remains in force. The selector
retains the 31-pixel height, 1-pixel border, 6-pixel radius and 152-pixel desktop slot.

Implicit default browsing retains its existing canonical Code/Commits destinations,
while pinning one discovered OID for its parallel reads. Explicit selection and
blob restoration retain the OID in subsequent locations. A current matching default
ref may label that snapshot; otherwise the header identifies only the commit.

The new mobile focus check waits for content settlement, avoiding an assertion
against a transient element while initial asynchronous rendering is still active.
`magrathea-revision-ux-regression-2.log` passes the new WEB-035 journey; its remaining
old-suite failure is a corrected measurement-variable error. The retained complete
WEB-003 matrix passes in `magrathea-revision-ux-regression-4.log`: 1 scenario / 68 steps PASS.

Exact focused command:

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome \
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
-Dtest=ReqWeb003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

The final frontend rerun is `magrathea-revision-frontend-after-ux.log`: 29 files /
266 tests PASS. The same `npm test` command applies. The original first-push and
remaining integration stories are included in the final reactor gate.

Final focused UX log SHA-256: `944e8a2dd924dae60c5fab1cf14ae071145e94d56562a00f23fa692d5c906e34`.
Final frontend log SHA-256: `ed97898c3d00387c675975254b4f96cc95480c69308d7660ac376e6c43955648`.

Final full reactor log SHA-256: `516118443c95448d53e3301c244554715cbe05d7895e9633a0ebdb9c31650061`.
The complete reactor finishes successfully in 3m54s, including the retained
WEB-003 matrix, WEB-033/034 first-push cases and the new WEB-035 journey.

Final retained screenshots:

- [Selected commit desktop](repository-revision-selection/desktop.png)
- [Bounded revision selector mobile](repository-revision-selection/mobile.png)
