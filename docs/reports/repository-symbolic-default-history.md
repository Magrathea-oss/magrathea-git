# Open repository code and history from Git HEAD

`GET /api/repositories/{repositoryId}/commits` selects the current Git
`HEAD` when the request omits both `ref` and `commitId`. The response
contains the captured commit and includes the branch when HEAD is symbolic.
With ref discovery temporarily unavailable, **Commits** can load this
history directly. An unborn branch leaves explicit branch and commit
selections available.

Stable Repository Browsing resolves canonical catalog context and checks
the current READ grant for the UUID before invoking the hosted port. Git
Repository owns HEAD, local refs, and their objects. The hosted adapter
selects the commit from its captured ref state on the existing bounded read
scheduler. History walks all parents using the existing limit. Tree and
history compare refs again before returning. Web Experience maps the
captured result and uses the commit to open files and directories.

## Symbolic default branch verification

The original symbolic-branch RED reported `refs/heads/main` while Git
`HEAD` named the selected branch. The log SHA-256 is
`d1807b9be8d2ed8c524f08b90804323b4fb56c7f277cf05083272892f4cba620`. That
passing story checked the non-main branch against native Git order and the
32-commit window, moved `HEAD`, compared explicit selections and checked
current READ. At that point detached and unborn HEAD both returned 404.
The browser scenario uses a controlled 503 for the ref catalog and a real
unqualified history request. The architecture example verifies current
admission, identity checks and propagation of storage failures.

The related run passed 47 acceptance cases, including 39 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON. The initial detached-HEAD fixture failed to open the hosted repository with a direct Git command. The passing fixture uses JGit for hosted ref setup and compares the returned history with native Git in the source repository.

The executable JAR with SHA-256 `ec68b24ba7515618b4c123611cec192310710f80363f82dbcf6c84ab901387c8` ran on isolated no-login desktop and LOCAL mobile installations. Each fixture kept divergent `main` and `featured` branches with `HEAD` pointing to `featured`. The HTTP history matched native Git for `featured`, and an explicit `main` request returned its separate tip. Chrome for Testing `151.0.7922.34` confirmed the same default in both viewports with the controlled catalog failure. [No-login desktop](repository-symbolic-default-history/desktop.png), [LOCAL mobile](repository-symbolic-default-history/mobile.png).

The full Maven reactor verification completed in 11 minutes and 31 seconds with 27 successful modules. Surefire reports and the reactor log accounted for 522 executed tests, including 310 acceptance cases and 212 other tests. The reactor log SHA-256 is `b365c3bfcdeeb37308f79f7e2e9e255eb4f319f33f50b0aad084f8d59bc60a3f`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb083AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb083AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb040AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The original verification covers browsing. [Requirement](../../src/test/resources/features/repository-revision-selection.feature), [architecture checks](../../src/test/resources/features/domain-driven-architecture.feature), [application selection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser and HTTP steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb083AcceptanceTest.java).

The controlled architecture port exercises the default-history operation directly. Existing test decorators forward the new operation to the same hosted adapter. [Architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [HAL ref harness](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java), [repository browsing journey](../../acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/acceptance/RepositoryBrowsingProductionJourney.java), [ref discovery journey](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo006/acceptance/RepositoryRefDiscoveryProductionJourney.java).

## Open Code at a detached HEAD

The Git Repository Service captures a born symbolic branch, an unborn symbolic
branch or a detached commit in its immutable ref inventory. The projection is
scoped to the stable repository UUID and to one verified ref capture. A
detached value contains the exact commit ID. The capture verifies that it is
a commit and compares the reftable update index at the end of ref discovery.
There is no durable write or new authority. Unqualified tree and history
reads report the captured commit without a branch field.

The HAL ref response uses `detachedHead.fullCommitOid` and omits
`defaultBranch` for a detached commit. Branches and tags remain available
as explicit choices. Code selects that exact commit and keeps it in file
and directory links. The unborn first-file flow and default-branch
administration still require a symbolic branch.

The detached HEAD RED reached the authorized tree read and returned HTTP 404.
The passing scenario compares the unqualified tree and history with explicit
reads at the captured commit. Chromium follows the root directory and README
after HEAD moves back to another branch. The same scenario checks unborn
history and revokes current READ before checking tree, history and refs again.

The implementation updates the Git application results and ref discovery,
the hosted read adapter, the Web Experience ref projection, and the browser's
onboarding and Code selection. The acceptance story is in
`repository-revision-selection.feature` and reuses the existing packaged
browser steps and ref discovery regression.
[Application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java),
[application discovery](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java),
[Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java),
[HAL projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java),
[browser selection](../../graphical-web-frontend/src/app/router.js).

Glaze opened without login in a separate packaged installation. Both the
unqualified and exact-commit trees matched all 22 native Git entries at
`b518eec7a22e56ffa238b072c07f47efa7cea97f`. Chromium opened
`.editorconfig` at that commit and displayed the bytes obtained by native Git.
Strict loopback SSH protocol v2 matched the native listing for 301 named refs,
including the symbolic remote alias and the detached HEAD object ID. The
browser also observed HTTP 413 for the Glaze README preview and HTTP 404
for the default-branch Languages request. The active homelab instance was
outside this verification.

The same executable passed the detached-HEAD reads for all 34 pending
restorations on a separate homelab Docker volume.
[Homelab image and fixture evidence](external-git-import-inventory.md#qualify-the-detached-head-candidate-on-homelab-docker)

The affected reactor passed 27 modules, 100 Cucumber scenarios and 640 steps,
including 87 architecture scenarios. The frontend passed 522 tests in
48 files. Structurizr exported the updated C4 model.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B -ntp -pl acceptance-tests -am \
  -Dtest=ReqWeb083AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb084AcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb201AcceptanceTest,ReqWeb205AcceptanceTest,ReqWeb210AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
probe=$(cat target/detached-head-code-location)
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Detached HEAD RED | `cc7c565304b66a82e41d0d26ce3b71c2124a04e1dda2311e61feef9dbf3f982b` |
| Affected reactor | `b88eaaaecaa6592bb2e858bc5bb7fc45cbb6ff4f60fd4c75339b11e55f0820d7` |
| Executable JAR | `f9dc411fa95b71f98ff656c02e71ea001181f72d1bf4f65e71268dfe97c8022f` |
| Chromium file read | `b09df0e5dc0354efaca75938e391869263fe78d8a081785ab15d636cbe475c01` |
| Native SSH ref comparison | `d283e897424884ab5091166dc5833730173a4dc56d1fcb87df75540cc0faa1fb` |
| Qualification receipt | `24c1c6d4303d18dd23c78b5ce355445d8e314de4fac35c33018b88b673645e1e` |
