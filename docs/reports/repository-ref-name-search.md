# Find branches and tags beyond the initial revision window

**Find a branch or tag** appears in Code and its directory view when either initial selector window has more refs. It searches for a literal, case-sensitive fragment of a short ref name. Branch and tag results are grouped. Each selectable result opens the commit captured by the search. Tags that resolve to blobs or trees appear as unavailable. The selected URL still refers to the same commit after a matching branch moves.

Git Repository owns ref names, targets and reftable state. The stable-ID discovery use case resolves the current authorized catalog context and checks the current repository READ grant before calling Git. The UUID-only inventory reads the requested local branch and tag namespaces, applies the 1,024-ref ceiling to those namespaces, and filters by name before taking each window. It captures response-determining names, object IDs and reftable update indexes again before returning. The use case checks the result identity, window sizes and matching names. Web Experience extracts the optional query and maps the same HAL snapshot with a query echo and self link. The browser uses the existing ref relation, checks that the response matches its repository and request, and discards superseded replies.

The query accepts up to 256 UTF-8 bytes and preserves case and spelling. Each response includes at most 64 branches and 64 tags. REQ-WEB-086 follows matching windows with server-provided links. Ref administration remains open. [Ref pagination](repository-ref-search-pagination.md), [full commit hash navigation](repository-commit-hash-navigation.md).

## Verification

The RED story placed matching branches and tags after 65 names in each category. The server returned its unfiltered window. The failing log SHA-256 is `c46f8ad000a0a981cbaddd64087bde4c1c511c638332cd972a16a72ac5a6368c`.

The related GREEN run passed 44 acceptance cases, including 40 architecture cases. The search story verifies both independent limits, name order, case-preserving Unicode with literal plus and apostrophe, no-match results, invalid query shapes, the exact commit and blob targets, keyboard selection at mobile width, a pinned URL after branch movement and current grant revocation. The architecture example repeats authorization for each subscription and rejects foreign identity or nonmatching hosted content. The frontend passed 385 tests in 41 files.

The executable JAR with SHA-256 `870629e0675f08506749bd5256c070da55c4c1d081b8a7a4baf573f2166e8cef` passed isolated no-login desktop and LOCAL mobile checks. Native Git confirmed the branch OID. Chromium `151.0.7922.34` found the branch and both typed tags through the real endpoint, retained keyboard focus, kept the blob tag disabled and opened the exact revision by keyboard. [No-login desktop](repository-ref-name-search/desktop.png), [LOCAL mobile](repository-ref-name-search/mobile.png).

The original packaged checks found a match at 1,024 total refs and returned a typed 422 without ref content at 1,025 total refs. Case variants and regex punctuation matched literally. A Chromium check delayed one real search response until a newer query had displayed and then verified that the newer results stayed visible. Structurizr exported the updated C4 workspace to JSON.

Both packaged browser paths also passed with Temurin 21.0.13+9, the project's Java release target.

The full Maven reactor passed in 11 minutes and 44 seconds across 27 modules. The reactor log and Surefire XML account for 524 executed tests, including 312 acceptance cases and 212 other tests. The reactor log SHA-256 is `63fe0bbd8c9876dd89a0e5a6c1e0d17ee652d8a720c3f7623de952e0854b119b`.

```sh
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export CHROME_BIN
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb084AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb084AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb030AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb035AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Requirement](../../src/test/resources/features/repository-revision-selection.feature), [architecture regression](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb084AcceptanceTest.java), [browser and HTTP steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).

[Discovery use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [Git adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java).

[Browser view](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css), [browser coordinator](../../graphical-web-frontend/src/app/router.js), [ref projection](../../graphical-web-frontend/src/app/repository-revisions.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js). Existing test adapters forward the optional query to the same hosted reader. [HAL harness](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java), [browsing journey](../../acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/acceptance/RepositoryBrowsingProductionJourney.java), [discovery journey](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo006/acceptance/RepositoryRefDiscoveryProductionJourney.java).

## Browse local branches and tags in large archives

LLVM and ROCm Libraries both opened at their detached commits in the
baseline no-login Chromium run. The combined, branch and tag inventory
requests all returned HTTP 422 and the revision search was absent.
Their archives carry thousands of remote-tracking refs alongside a
small set of local branches and tags.

The Git Repository Service now reads `refs/heads/` and `refs/tags/` for
Code, with one shared limit of 1,024 refs. Each independent inventory reads
and bounds its own namespace. The adapter selects the Git prefixes
before name filtering and pagination. The stable application boundary
uses the UUID and current READ grant. The legacy repository-wide
`REQ-REPO-006` operation retains its repository-wide admission behavior.
Existing Git refs and the original detached commits remained exact.

The `REQ-WEB-084` RED reproduced the typed 422 with 1,101 remote-tracking
refs and a stash. GREEN verifies the exact branch and typed tags,
the keyboard journey, stable commit links after branch movement,
and the current READ check. It also verifies the typed 422 for a tag
namespace exceeding the work ceiling and the independent branch read.
The affected reactor passed 105 scenarios and 639 steps, including 87
architecture scenarios. Structurizr exported the C4 model.

The packaged no-login Chromium probe checked the combined and separate
inventories with HTTP 200 and selected a tag at its exact native Git
commit in each archive. It compared the full native ref map with the
frozen source after browsing.

| Archive | Full Git ref count | Local branches and tags |
| --- | ---: | ---: |
| LLVM | 1,984 | 236 |
| ROCm Libraries | 3,255 | 27 |
| ROCm Systems | 3,906 | 110 |

The same JAR ran on a fresh homelab Docker test volume through loopback
HTTP without login. All three archives passed inventory ordering, exact
tag selection, root tree and captured history checks. Native SSH v2
matched native file transport for all 9,145 named refs and their symbolic
metadata. The staged object stores were mounted read-only. The first
rehearsal hit its six-second fixture creation timeout and cleaned up. A
new fixture with a 25-second HTTP timeout passed and was removed.
[Homelab image and import checkpoint](external-git-import-inventory.md#qualify-web-ref-inventory-for-large-archives).

```sh
probe=$(cat target/large-archive-ref-browser-location)
suites=$(cat "$probe/affected-suites")
CHROME_BIN=/path/to/chrome ./mvnw -o -B -ntp -pl acceptance-tests -am \
  "-Dtest=$suites" -Dsurefire.failIfNoSpecifiedTests=false package
(cd "$probe" && sha256sum --check EVIDENCE.SHA256SUMS)
```

| Evidence | SHA-256 |
| --- | --- |
| Namespace regression RED | `989434a77cd84c50d6158971fb107ed1c6bf8637bf0244840914dc67ab4266a5` |
| Namespace regression GREEN | `9a03f083ea1ee4a0c0ba5b08bf2ba2e4c39431549fbb1898075f767399eb7654` |
| Affected reactor | `cea00a2b590f51074d47aa18c9488a48f8e3e473055dde74e0dd2e19714fa684` |
| Executable JAR | `e6455a5500a37689f48f337a3cd258ea0c4669ca49bf050bdd2b2702fb5318cd` |
| Homelab rehearsal | `53cd7220b7274b902ec6cef93850072e2242292fe9bb29a56026f6529e0d77ee` |
| Qualification receipt | `f6ab9c605636325f2809e61e9f969adae44fc0ffd7e22167c5b2921b767e2631` |
