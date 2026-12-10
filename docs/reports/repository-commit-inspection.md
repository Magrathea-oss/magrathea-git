# Commit inspection in the development browser

REQ-WEB-036 is implemented-and-validated for history metadata and inspection of one exact Git commit. A developer can open Commits without a login in the acknowledged development profile, inspect what changed, choose a merge parent and reload the same comparison by URL.

When a read fails temporarily, **Try again** keeps the selected commit and direct parent. [REQ-WEB-082 recovery evidence](repository-patch-read-recovery.md).

## Ownership and behavior

Git Repository owns immutable objects and the order of commit parents. The stable browsing application service resolves the catalog context, rechecks current read permission for the repository UUID on each subscription, and verifies the returned repository, commit and comparison base. The comparison is a read projection constructed for this request. The operation introduces no persistent state.

The browser follows the repository's advertised `urn:magrathea-git:rel:commit-detail` template. An exact commit can be opened outside the current history window while the object is retained in the authorized repository. Ordinary and merge commits default to their first parent. A user may choose any direct parent. A root compares against the empty tree.

History includes title, author, committer and both UTC timestamps when available. The detail adds the message, parent OIDs, comparison base and changed paths. Names are display values from Git. The projection does not publish a separate email field or attest identity. The web view shows one JGit unified hunk stream per displayable path.

| Resource | Limit and visible outcome |
| --- | --- |
| Raw commit for exact inspection | 64 KiB. An oversized commit returns a size-limit problem. History can retain the OID and parent list when display metadata is unavailable. |
| History display | A title uses up to 240 code points and a name up to 128, with an ellipsis when shortened. |
| Changed paths | Up to 32 per changed-file page. Tree traversal stops at 4,096 visited entries, depth over 32, a tree over 512 KiB or a changed path over 4,096 bytes. The response reports an incomplete list explicitly. |
| Blob content | 64 KiB per side. Binary data and non-UTF-8 content have a binary status. Size limits, mode-only changes and Git links have separate statuses. |
| Displayed patch text | Up to 128 KiB per displayed page. A patch exceeding the remaining budget is omitted as a unit. |

Separate stories cover revision comparison, file history, blame, current ref labels, related pull requests, Git diff attachments, split presentation and rename detection. Signature trust remains a roadmap gap.

## Verification

The new Cucumber story first failed when Git held a real merge title and history returned only object and parent IDs. The first integrated detail read also found that the development security configuration omitted the new GET. The authorized read is now registered in the explicit development and LOCAL configurations.

The focused suite opens the packaged browser, provisions a repository through the web UI, writes real Git objects, and compares the returned author, committer and times with native `git show`. It checks both merge parents, a deletion, binary and oversized content, a 32-path truncated root, a root outside the history window, reload, an invalid parent, another repository, and current permission revocation. The retained WEB-003 desktop/responsive geometry and navigation story also passes. ARCH-001/002/003 contribute 12 executable boundary cases. The focused gate passed all 14 cases.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb036AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb036AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

Frontend verification passed 271 tests across 29 files, including commit/base/repository mismatch containment and stale asynchronous navigation.

The full reactor passed all 26 projects in 4m05s, with 407 executed Java tests
(194 domain/application specifications and 213 acceptance executions). There were
zero failures and zero errors. The 19,973 skipped runner entries come from the
acceptance runner filters. The independent frontend count is reported above.

| Local verification log | SHA-256 |
| --- | --- |
| `magr-history-red.log` | `9ec3f965d0177d7b4222cfb8e4a02594af36c41753e36bac53e3fff6f7a6759a` |
| `magr-history-focused.log` | `db3f327ecef28044c9052a194cb1fd12271556ec151d97d04572d6d294ede3ad` |
| `magr-history-front-final.log` | `5343d4e7750145a5ba60234e2fd28bd5b6f6afa6ea8595a8305207c4bcadadb6` |
| `magr-history-verify.log` | `72febf860a3fd716a03c60c049769ffb36051c6af4fcc8e38955b3e7f2e30c76` |

## Implementation paths

- [Cucumber story](../../src/test/resources/features/repository-commit-inspection.feature) and [boundary scenarios](../../src/test/resources/features/domain-driven-architecture.feature)
- [Stable browsing application](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java) and [JGit comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java)
- [Canonical routes](../../graphical-web-frontend/src/app/route-codec.js), [navigation](../../graphical-web-frontend/src/app/router.js) and [repository views](../../graphical-web-frontend/src/app/views/repositories.js)

## See the current branches and tags at a commit

`REQ-WEB-097` adds current branch and tag labels to the exact commit detail. A branch contributes its direct commit. A lightweight or annotated tag contributes the commit reached by recursive peeling. Each group displays up to 16 matching names in full-ref order. A lower configured group limit is respected. When the group has more matches, the detail says so. The header presents the repository and namespace. The branch and tag groups identify refs at the inspected commit.

The extra result is an immutable read projection inside one response for a stable repository UUID and commit OID. Git Repository owns objects, ref names and ref generations. The existing application boundary requires current Catalog READ and checks that the reference targets describe the same commit as the parent comparison. Reftable captures bracket the bounded object inspection and compare exact names, direct OIDs and update indices. An unstable or unavailable observation publishes an unavailable state without ref rows. The already captured commit and its selected parent patch remain visible. The commit detail response uses `Cache-Control: no-store`.

- The original Cucumber RED reached a healthy patch and failed on the missing current ref window. Log SHA-256 `3acee93adad4ddc183286a8426cd6774d5e7fe953e9d5cb7d967281d66a835b2`.
- Browser review exposed a repository default presented as the current ref of an exact commit. A second targeted RED reproduced the badge on the pinned route. Log SHA-256 `f9ccde997deec959d5cd7d694c1e22584d0dc47b88f4cb451c22416e1dd2cdf6`.
- The isolated Cucumber GREEN passed with Java 21 bytecode on the production Spring context and compiled frontend. The fixture distinguishes nested annotated and lightweight tags, other commits and non-commit targets, and uses more matching refs than one window. The browser removes moved labels while keeping the exact patch and parent. A real tag move away and back between captures suppresses labels until a fresh read. The story checks oversized tag behavior and current READ. Log SHA-256 `fcfcc88e2e047cdc19150d654efc01999b3a96e0b7b430469d7e7df3d84b5f80`.
- The final focused Maven package passed 56 executed cases across 12 suites, including 44 architecture cases and both patch recovery cases. Log SHA-256 `62098d87bdb7b700cf09c092ff77dc73d1b15803777545ef7b90a5d94107e2b6`. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.
- The final executable JAR with SHA-256 `f250ee6da8a6f51113ff9d0dca2b10db444db5552ba1e67f443a4c88a7daaa26` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Native Git created the nested tags and moved the exact branch and tag refs. The desktop browser reloaded without login. The authenticated LOCAL mobile browser reopened the canonical commit and parent with its ephemeral bearer. Both retained the selected diff, and the current ref labels followed the native Git results. At 1,024 refs the no-login detail returned the exact matches. At 1,025 it returned unavailable refs with the same diff. Runtime log SHA-256 `3c201ce7004c69023ef349881042497242fa20ce12f16635a422cd7a74810fa9`. [No-login desktop](repository-commit-inspection/references-desktop.png), [LOCAL mobile](repository-commit-inspection/references-mobile.png).
- Full Maven `verify` passed 27 projects in 17m14s with 541 executed Java tests across 251 suites, including 329 acceptance cases and 212 other tests. Log SHA-256 `7553e906929f68a65d09e7a168d8f14bed4c954c1467fdae102680a8c2ba99c6`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb097AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb085AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb095AcceptanceTest,ReqWeb096AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web097.3uHk7CjJ/c4
./mvnw -o -B --no-transfer-progress verify
```

History list decoration is tracked independently. [Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [browser and Git fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitReferencesJourney.java), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable commit boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [ref label view](../../graphical-web-frontend/src/app/views/commit-references.js).

## Find related pull requests at a commit

`REQ-WEB-098` adds **Related pull requests** to the exact commit detail. Git Repository supplies the admitted commit and parent comparison. Code Review owns the relationships and reads the source from its current review record plus the integrated source and published target from completed merge audit. A viewable review can carry more than one role for the same OID. The result is a read projection scoped to a repository UUID and commit OID. Audit remains publication evidence. Associations cover these recorded roles, so a historical target baseline or an ancestor alone does not qualify.

Code Review resolves current Catalog READ and checks the repository-level review grant on every request. SQLite seeks the three exact commit roles using repository-and-OID indexes. One read snapshot coalesces matching roles by review ID, verifies the individual VIEW grant and cursor, and returns up to 50 rows in creation-time and ID order. The authorized detail advertises a same-origin link. The browser checks the returned identity and each canonical review link, discards late arrivals after navigation and retains the patch if the review page fails. The scope is the commit detail in the two development access modes.

- Cucumber RED reached the governed review's published commit and failed because the detail lacked the exact Code Review relation. SHA-256 `69d750dceaf176dcfd9e39e0c3e426cd5631d2f5f1595fd4d0539a8f80093b03`.
- Cucumber GREEN passed one scenario and 16 executions against the Spring context and built UI. The story follows a real published merge through three distinct OIDs, includes the real browser-created review in the final page, rejects malformed and unrelated cursors, exercises the closed review link by keyboard, and verifies both permission revocation and patch preservation. SHA-256 `7b5ffaf5bf73526a1a55ce468b1753ac8a0d76b454c840a3f5f5651d55302198`.
- The frontend passed 385 tests in 41 files. SHA-256 `a343bb61f09b983be78eb597d12ea93e88901f510d045a57a2527dd783f16238`.
- The focused Maven package passed 55 executed cases in ten suites, including 45 architecture cases and both patch recovery cases. SHA-256 `66287bfc9ba75704375ca5e298dea73fb4630fd5cda679cf17a44c2d67d8ed13`.
- The executable JAR with SHA-256 `a1b1c0052c788ecb9087620305c3987ccde0bd563aa25e704e8be988de674bd9` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Both runs followed the Git commit and selected parent, paged through 50 and 2 authorized reviews, rejected a hidden cursor and opened the closed review by keyboard. The LOCAL API denied requests before credential exchange. Both viewport widths passed the horizontal overflow check. Runtime log SHA-256 `7d445c5c2ebf01935b016c6dbe97cec3026cc43c68db1a2e6b36d459cf359ad6`. [No-login desktop](repository-commit-inspection/related-reviews-desktop.png), [LOCAL mobile](repository-commit-inspection/related-reviews-mobile.png).
- SQLite `EXPLAIN QUERY PLAN` on the exact query selected the three repository-and-OID indexes. The recorded-source query also returned the expected row with the audit table absent. Plan SHA-256 `e8190d50d8ebdbcc50a40706a7ab1e9f3f524d1c6e41ef8402b53d433776bcde`. Structurizr exported the C4 workspace to JSON with SHA-256 `295e449f35b1ef2a833c574d65b05e1ccff8293805d495c71e1ce7aa82274671`.
- Full Maven `verify` passed all 27 projects in 17m46s with 543 executed Java tests across 252 suites, including 331 acceptance cases and 212 other tests. Log SHA-256 `395206bcebe6fab622539bfe3a737ba3828262da12b9a9d0a2165f84867728ff`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb098AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb047AcceptanceTest,ReqWeb058AcceptanceTest,ReqPr011AcceptanceTest,ReqWeb092AcceptanceTest,ReqWeb097AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web098.Y8meFNdI/c4
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/PullRequestReadService.java), [repository port](../../code-review-reactive-repository-application/src/main/java/works/magrathea/git/code/review/repository/application/CommitReviewPagePort.java), [SQLite query](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteCommitReviewPages.java), [browser disclosure](../../graphical-web-frontend/src/app/views/commit-review-panel.js).

## Retry related reviews at a commit

`REQ-WEB-118` is implemented-and-validated in the no-login commit detail. If the Code Review store is temporarily busy, **Related pull requests** clears its earlier results and offers **Try again**. Retry follows the same full commit and cursor. The commit patch stays visible throughout. After a keyboard retry succeeds, focus returns to the review results.

The Code Review application owns the page and its authorization. Namespace Catalog supplies the current context for the stable repository UUID. The Code Review adapter translates SQLite busy or locked outcomes, and the application maps them to the existing `review-collection-unavailable` problem. Its HTTP 503 detail applies to the open collection and related review pages. The query checks current review admission and the cursor's individual view grant. A revoked cursor returns the concealed 404 and clears the affected review list while the commit and patch remain available.

The RED run held an exclusive SQLite lock and returned HTTP 500. The acceptance case tested the eventual 503 type, exact second page, preserved patch, keyboard focus, and fresh 404 after anchor revocation. The promoted Gherkin passed one scenario and twelve steps. The selected reactor passed 52 acceptance cases across 27 modules, including 47 architecture cases. The frontend build and 385 tests across 41 files passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb118AcceptanceTest,ReqWeb117AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb110AcceptanceTest,ReqWeb116AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
```

The focused reactor log SHA-256 is `d10c0063ddc9f2dd0467f82e21258c3edc29c31d1e2021694c85198f07b4bbbd`. The source promotion changed the scenario's status tag, and a direct Cucumber run verified the promoted source. Its log SHA-256 is `dd141ef079ce81c6dab2b69143d7ae737a8c12aee62525717c4f2556ffbbabe8`.

The executable JAR contained all 20 frontend resources byte-for-byte. A disposable sample with 53 related reviews ran on Java 21.0.11 and Chromium 151.0.7922.34. The no-login browser recovered the same three reviews on page two and restored focus at 1440 and 390 pixels. Archive SHA-256 `63fe5b256dfaaac91bfbb323e8e3bffe342a95551cf85b1726dcfdb31b68d3e6`. Runtime log SHA-256 `b97b892ba309f467734316fb7a3d304c46814f6a7df125f4b2277aa760517b8e`. [Desktop](repository-commit-inspection/reviews-retry-desktop.png), [mobile](repository-commit-inspection/reviews-retry-mobile.png).

## Read line counts for the selected parent

`REQ-WEB-099` keeps the counts in Git Repository's authorized exact commit and parent comparison. The hosted reader sums added and removed lines from the JGit edit list that produced each admitted text patch. An empty addition or mode-only change contributes an exact zero. Binary data, Git links and paths excluded by the existing size limits have unavailable line counts. The application projection sums included paths and carries an explicit completeness flag. The browser displays per-path counts and labels a partial summary with its coverage. The existing lookup and current Catalog READ protect metadata, patches and line counts together.

- Cucumber RED compared a real merge with the native `git diff --numstat` result and failed on the missing deletion count. Log SHA-256 `73b94303104961be82b9f86941f886406cedece6572496bffeddf46ff7567558`.
- Isolated Cucumber GREEN passed one scenario and 11 executions on Spring and Chromium. It matched both parent comparisons with native Git, covered exact zeros and a truncated root, and verified parent selection, mobile reflow, reload and current READ revocation. Log SHA-256 `4e94a0774a23be38775e8b43296ec10b1e14dc086f5ee2b5b9c1747182e2aae8`.
- The frontend passed 385 tests in 41 files. Log SHA-256 `e9e0e0229454178590ae2efdede1ff7c6b9dc8eafd46ff5a9fa090b62e5e2a40`. Structurizr exported the C4 workspace to JSON with SHA-256 `90bf5a86759baba4c3fdf2bebfdae7e5e3081586d6050ee1a0cfd883cdacdea2`.
- The focused Maven package passed 52 executed cases in seven suites, including 45 architecture cases and both patch recovery cases. Log SHA-256 `d059d3e0191bd080cb5b0a77836970a212829610b30c8a70eec10357af010a12`.
- The executable JAR with SHA-256 `7ce1eaf95ba5e75b2c9adc603838f6e1b50a2adeec0fd71ec0bc8c2d746e5b8c` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Native Git created a merge with different counts and coverage at each parent. The no-login desktop and LOCAL mobile sessions both restored the exact selected parent and its counts. LOCAL denied the unauthenticated read. Runtime log SHA-256 `ebb60beffcfd3ca8024321f7607b58fb72080e730edeeb28fb97ae184c59f656`. [No-login desktop](repository-commit-inspection/line-counts-desktop.png), [LOCAL mobile](repository-commit-inspection/line-counts-mobile.png).
- Full Maven `verify` covered line counts and selected-parent diff download together. All 27 projects passed with 547 executed Java tests across 254 suites, including 335 acceptance cases and 212 other tests. See the full reactor evidence in the download section.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb099AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb098AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser view](../../graphical-web-frontend/src/app/views/repositories.js).

## Download the selected-parent diff

`REQ-WEB-100` adds an eligible commit detail's **Download diff** action. The HAL link binds the stable repository UUID, exact commit and selected direct parent. The root link omits the parent and compares against the empty tree. The application resolves the current Catalog READ context and checks repository, commit and parent identity on every download. Git Repository reuses the bounded tree comparison and shares its JGit diff writer with revision comparison. The attachment is an immutable read result of at most 128 KiB. Its contents are ready before the HTTP response begins.

The original requirement covered nonempty comparisons with losslessly decoded paths and complete text or metadata-only changes. The current contract also includes [binary commit attachments](#download-a-binary-commit-diff). Truncation and the serialized byte limit return a typed size problem. Other unsupported comparisons have a typed unavailable result. The browser binds the action to the current inspection, verifies the response's attachment metadata and releases the saved bytes only for the same route and inspection.

- Cucumber RED reached the valid selected-parent detail and failed on the missing exact attachment relation. Log SHA-256 `ba84af47ec0df04e1918cfaed7fe5df6d1b097e614f369f4115a1520a8abeedb`.
- Isolated Cucumber GREEN passed one scenario and ten executions. Native Git reconstructed the exact merge tree from the selected parent and the exact root from an empty index. The root fixture includes a Unicode path with spaces and a final line without a newline. Chromium saved identical bytes by keyboard and ignored a delayed response after switching parents. A fresh attachment request observed READ revocation. Log SHA-256 `5b4f89eef5577c5844094a7d0cb03c989127762d69f71f8703539ddbf05e3b99`.
- The focused package passed 55 cases in eight suites, including 47 architecture cases, the preexisting revision comparison download and the final refusal of binary-only attachments. Log SHA-256 `c407f823be56b7978ef1acd83e8ed0ea8069e7db76276efb0d6a6ebd3e3b81e8`.
- The executable JAR with SHA-256 `a80db8fdd17119a506c80de3c51b06f9fb6e475ded9e3a4ea29ae768f63cc5ad` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Both modes saved the exact authorized bytes, verified the incomplete first parent has no attachment, and applied the second parent's attachment to reproduce the full Git tree. LOCAL denied the unauthenticated download. Runtime log SHA-256 `a097e87bbe4e7d2fe737bd01d3fe8509fbc9a8c55e60b3021f6bfa108009316a`. [No-login desktop](repository-commit-inspection/commit-patch-desktop.png), [LOCAL mobile](repository-commit-inspection/commit-patch-mobile.png).
- The frontend passed 385 tests in 41 files. Log SHA-256 `f0f4d34cb20c3124ca71876069dc5880a516a2a3014105f7e5952d49f21f7032`. Structurizr exported the C4 workspace to JSON with SHA-256 `a1490c0597c44b2984354e7c0cf5fd00f225aba7b2f809901d296349cbc0ed36`.
- Full Maven `verify` passed all 27 projects in 19m36s with 547 executed Java tests across 254 suites, including 335 acceptance cases and 212 other tests. Log SHA-256 `cdb7822ab62ae2c70a9ff323732584cc3802b21ace1bf3715696c2f6547fe329`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb100AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb099AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web100.tJkFFRWN/c4
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [application read](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [JGit serialization](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java), [HTTP attachment](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser action](../../graphical-web-frontend/src/app/views/repositories.js).

## Download a binary commit diff

`REQ-WEB-169` is implemented and validated in the no-login development web. **Download diff** now covers mixed text and binary changes in a commit within the existing limits. Select the desired merge parent before downloading. Root commits use the empty tree. A binary file still shows **Binary content** in the inspection. The attachment carries exact paths, object IDs, modes and forward and reverse Git binary literals for binary content changes. Exact renames preserve their path headers. [Native Git binary patches](https://git-scm.com/docs/git-show).

Git Repository owns the chosen commit, its parent and both trees. The attachment availability flag is part of the request-scoped commit projection. It applies to the stable repository UUID, selected commit and effective parent. Git Repository offers the action for a nonempty, complete comparison whose serializer succeeds within the existing limit. The web adapter exposes that result through the existing HAL relation. Each attachment request checks current Catalog READ and serializes the exact selection again. The result is an immutable, bounded Git patch and carries its originating commit and parent.

The hosted reader keeps the 32 changed-path window, 4,096 tree-visit budget, 64 KiB per inspected blob and 128 KiB serialized patch limit. If a binary blob or the complete output exceeds its limit, the detail keeps the observed file previews and omits the attachment link. A direct request returns a typed size response without an attachment. The shared writer serves both a selected commit and a revision comparison.

Native Git applies and reverses each of four attachments. The root patch starts in an empty Git repository, the ordinary patch modifies and removes binary files and retains an exact rename, and the two merge attachments start from their respective direct parents. The fixture verifies a Unicode path with a space, both effective trees, distinct merge parent results, a missing merge parent and a non-parent request. Chromium verifies that the selected-parent attachment stays exact after the branch advances and that a revoked reader is denied when following the old link.

```bash
run=$(cat target/binary-commit-patch-location)
export TMPDIR="$(cat "$run/chromium-disk-location")"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" red ReqWeb169AcceptanceTest
bash "$run/verify.sh" focused ReqWeb169AcceptanceTest,ReqWeb100AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
git diff --check
```

The initial RED reached the authorized binary root detail and found no attachment link. The focused GREEN passed both the new requirement and the existing text attachment story. In the executable JAR, a repository populated over SSH with strict host-key verification supplied all four applicable and reversible attachments. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels saved the same exact merge attachment after branch movement and omitted the action for the oversized serialized patch.

The affected Maven reactor passed 68 Cucumber scenarios in 18 suites across 27 projects, including all 49 architecture scenarios and the existing attachment, Compare and Code Review regressions. All 421 frontend tests passed. The Gherkin parser reported 313 unique requirements and 453 concrete cases. Structurizr exported the workspace JSON.

| Binary commit verification evidence | SHA-256 |
| --- | --- |
| `red.log` | `1e5b18492705682810a5d327277a091e5227fbfbecd5712d4e6b4da7870f5710` |
| `focused.log` | `58fb6927b7ec41acbc7b6522d91e52014ecc0d8bb657b7f2c24f0682c51367cd` |
| `final-reactor.log` | `c37eb7c179ad96484f8659f361f4cd06b9c59a4be930fe13433c0b8b4f9de045` |
| `frontend.log` | `39831bcd852a0de6498a52a5096f8fbc271dab8b7ed46b3ad1127ff4cc97109b` |
| `package/final-jar.log` | `70f8053576fa1e02b6f6f49a7b2b54b186afbc5f462fb8f6b97ec1b8f41e29aa` |
| `feature-inventory.log` | `c4b27d811e4d63cbc3ca2054f82d1e48a67d26856e9b6d8882220c52a2aceeca` |
| `c4-json/workspace.json` | `105d3bef0d24ec124f8a0d65902202e549501ca5bb1dfc9c622f7a4013f92955` |
| Executable JAR | `10761458b1edd8653cf119980ec48985faa281b3fb7eabc15d3e52f7c88bf715` |

[Commit projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted inspector](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [shared Git patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java), [canonical story](../../src/test/resources/features/repository-commit-inspection.feature) and [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb169AcceptanceTest.java).

## Compare and download submodule changes

Commit detail and Compare render the full recorded object IDs for a submodule addition, update or removal. A rename keeps both paths and the recorded ID. A change from a file to a submodule or back shows both entry kinds. The IDs are plain text because the referenced commits belong to the corresponding submodule. [Git short diff for submodules](https://git-scm.com/docs/git-diff).

Git Repository owns the selected superproject trees and projects each side of a change from the exact path, mode and object ID in those trees. A gitlink is an immutable tree entry scoped to a specific superproject tree, with mode `160000` and the recorded submodule commit ID. It participates in the existing request-scoped file change projection. The preview uses the Gitlink status and the existing modes and IDs. Current Catalog READ applies to both detail and attachment requests.

The shared writer emits Git short-format hunks for gitlink adds, updates and deletes. An exact rename uses the existing rename headers. A transition between a gitlink and a blob uses a deletion plus an addition in the patch and occupies one file row in the preview. The blob side uses the established text or binary writer. The 64 KiB blob and 128 KiB serialized patch ceilings still apply. A blob over the limit keeps the reference preview and prevents the entire attachment.

The acceptance fixture records commits from a separate local repository and verifies those objects are absent from the hosted superproject. Native Git confirms the short-format hunks and applies and reverses the exact commit patch and both paged comparison variants using `git apply --cached`. It verifies the entire index tree after each direction, including the binary file transition. Chromium restores the two full IDs and the same attachment after ref movement. It also verifies oversize refusal and denial after current repository READ is withdrawn. [Git apply submodule semantics](https://git-scm.com/docs/git-apply#_submodules).

An initial packaged-browser run reached the correct page and timed out waiting for the download. A controlled Firefox run held the attachment while the ref list refreshed the same commit detail. The response returned HTTP 200, but the UI discarded the bytes when the original button had been replaced. The refreshed acceptance story reproduces that race deterministically. The browser now verifies the active commit and parent at delivery so a redraw of that same selection still saves the bytes. `REQ-WEB-100` and `REQ-WEB-148` continue to verify rejection of delayed responses after parent changes.

```bash
run=$(cat target/submodule-diffs-location)
export TMPDIR="$(cat "$run/chromium-disk-location")"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" red ReqWeb170AcceptanceTest
bash "$run/verify.sh" focused ReqWeb170AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb170AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb169AcceptanceTest
bash "$run/verify.sh" remount-red ReqWeb170AcceptanceTest
bash "$run/verify.sh" remount-green ReqWeb170AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb148AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
SUBMODULE_DOWNLOAD_RACE=1 python3 "$run/package/probe.py"
git diff --check
```

The initial RED reached the authorized gitlink diff and found no attachment link. The later race RED reached the same commit and parent after the first control had been replaced and detected the discarded download. Both paths passed on the final executable JAR with all 20 frontend resources. The repository was published and freshly cloned over SSH with strict host-key verification. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels displayed the same references and saved the captured diff, including when the same view was redrawn in flight.

The affected Maven reactor passed 75 Cucumber scenarios in 25 suites across 27 projects, including all 49 architecture scenarios and the commit, comparison, review, file and archive download regressions. All 421 frontend tests passed. The Gherkin parser reported 314 unique requirements and 454 concrete cases. Structurizr exported the workspace JSON.

| Submodule diff verification evidence | SHA-256 |
| --- | --- |
| `red.log` | `613273c0e97347757547dca2f076b506c97292aedd3a23e2abb9ad7e852a8f9f` |
| `focused.log` | `4e30bb2eaba07b1ca40033e333cd241a5ccf1a98c84c9f5a71532306cea75d18` |
| `final-focused.log` | `d9171db9ca546f1f47946d9be2e1450180c1f8814c18f02012b8f03e428cb12f` |
| `remount-red.log` | `7b6627a866a3d93ec38588b4441646356214c8971bdb559c5bc5804d6905cbcf` |
| `remount-green.log` | `bf004e017fec10b7f136ffa4368ecdf69ea1a8e059c2942fd47724d605b86eb9` |
| `final-reactor.log` | `fb1b86ef879380433463c0587dcefcf7cf18b70a01b099b6db64837160aec6ce` |
| `frontend.log` | `9d827eff5912b094e2c588ca49ddedfd07d54e1fa41f2a0e8266c50c2419afa0` |
| `package/early-activation.log` | `09320e5ec2b0914dcbfa307bee80c89f8ef65b39aa0a5729b3b5786b397b89b6` |
| `package/same-commit-red.log` | `4008fa488d89f5db96fa59310131aea73d9d081f0318dbb577cd0071ef6bca16` |
| `package/same-commit-green.log` | `200266e07a55cc042b134db372c0c961fb193445b77e7e386667358459a19617` |
| `package/final-jar.log` | `d2f86961677e1d309400daaeee3a04e893b449375477a52cf76aa8575f356f7a` |
| `feature-inventory.log` | `faa6c80ad477fe63e60865a5d0526e8cfcffc3d3ef233720bfd15a5a4630df85` |
| `c4-json/workspace.json` | `bd7518896ed334a1b2fcb712951648e1a4527398f0fbbd276caeb48d0e6b2d2d` |
| Executable JAR | `ca00c505a694987b4d794bfbc33af55cad23ca8a136ed3a20c5d9932c7a64b24` |

[File change projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted inspector](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [shared Git patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java), [browser rendering](../../graphical-web-frontend/src/app/views/repositories.js), [attachment selection](../../graphical-web-frontend/src/app/router.js), [attachment action](../../graphical-web-frontend/src/app/views/source-archive-actions.js), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/SubmoduleDiffJourney.java) and [canonical story](../../src/test/resources/features/repository-commit-inspection.feature).

## Recover a selected-parent diff download

**Download diff** shows a copyable server log reference when its selected
attachment request fails unexpectedly. **Try again** repeats the same
repository, commit and direct parent. A typed Git storage outage also offers
retry. Successful recovery restores keyboard focus to **Download diff**.
Current READ denial removes the old reference and retry action. Changing
parent while retry is pending discards the earlier response.

Git Repository owns the bounded diff for the captured commit and direct parent.
The browsing application obtains current Namespace Catalog READ on every
attempt. The existing attachment HTTP handler returns the safe problem
document on GET failure. Web Experience verifies its type, status and opaque
instance, and binds the download control to the relation advertised for the
current inspection. It checks the response attachment metadata before saving
the bytes. The visible commit inspection and its download retain independent
read results.
[Browser transport](../../graphical-web-frontend/src/app/hal-client.js) ·
[Router](../../graphical-web-frontend/src/app/router.js) ·
[Download control](../../graphical-web-frontend/src/app/views/repositories.js).

The first `REQ-WEB-148` run reached a real logged HTTP 500 and failed because
the diff control omitted the reference. The passing scenario copies the
matched log reference, retries the exact GET and compares the saved bytes
with the admitted attachment. It also exercises a real Git storage outage,
a late successful retry after changing parent and a refused retry after
grant revocation. The original `REQ-WEB-100` still verifies the root attachment,
Git application to the exact selected parent, incomplete comparisons and
the original download action.
[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature) ·
[Cucumber suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb148AcceptanceTest.java) ·
[Browser and Git journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitPatchDownloadJourney.java).

```sh
run="$PWD/target/web148.S0mzzcaR"
bash "$run/story.sh" red 148
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
bash "$run/story.sh" green 148
bash "$run/story.sh" regression 100
java_tmp="$run/java-tmp"
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
runners=ReqWeb148AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb099AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb147AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$java_tmp" \
  PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21/bin:$PATH" \
  python3 "$run/package.py"
bash "$run/story.sh" promoted 148
```

The affected reactor passed 58 acceptance cases across 11 suites and 27
modules, including 47 architecture cases. The frontend production build and
387 Vitest tests in 41 files passed. Structurizr exported the C4 workspace to
JSON and reported a warning about the hosted default theme.

The executable JAR includes all 20 verified frontend resources. Chromium
matched the copied reference to one server log entry and saved the exact
diff at 1440px and 390px without login and at 1440px with LOCAL authentication.
The packaged LOCAL probe also verified that an anonymous diff request was
refused. [No-login desktop](repository-commit-inspection/commit-patch-error-reference-open-desktop.png) ·
[No-login mobile](repository-commit-inspection/commit-patch-error-reference-open-mobile.png) ·
[LOCAL desktop](repository-commit-inspection/commit-patch-error-reference-local-desktop.png).

| Evidence | SHA-256 |
| --- | --- |
| Story RED | `16a0926d3f0fef0ec20f6f5c86c0a8f871399c401279163101bb13507918770f` |
| Story GREEN | `c414f38fede296e50eb6ab3b23f98c7a2e2e466dc1c15937f63b961d6046b930` |
| Original diff regression | `7632e73d1803c6dde0d993ec8467294a817c33aab2053b19c799b54327b44dce` |
| Frontend build | `41a243039cf6a8d05142ff9d6a29c71492430f349228053cd8ced30d28fba447` |
| Frontend tests | `9cb7a3be63fb6175a8c693698bbac8ca554e15fc75fae8a9d3e6608eef439093` |
| Affected reactor | `5e1ec42e5b133102ff69bc5d0ea882d28b22c0632fe0a5f4c4546ecfb6e49529` |
| Exported C4 workspace | `acd64673e8e908f5a332698db2515a80aa50855b5e777c58b493911d996deb6a` |
| Executable JAR | `2c3d41ae011d4fcbc75e47f3b851096cb0e261c67d377c7094e34b1bca15588d` |
| Executable JAR browser probe | `28b3b63a0ff1a43f31894838f31e9ac525d0d51ce3344c812650cffa324d1d94` |
| Final focused story | `51724cc51674f94be20db12bfcc2fc62de5c1077e1bec7d744be1d862dc3543d` |

## Read the selected parent side by side

`REQ-WEB-101` adds keyboard-operated **Unified** and **Split** options to the exact commit comparison. Unified is the initial layout. Split presents the parent and commit sides as a table with exact source coordinates, removal and addition markers, context and missing newline state. Changing the selected parent keeps the chosen layout within the inspection. Both layouts use the same parent comparison and Git diff attachment relation.

Git Repository captures the numbered lines as JGit writes each unified text patch. Numbered hunks are immutable presentation projections for the exact commit, parent and path. The read emits up to 2,048 numbered lines across the comparison. A file that exceeds the remaining numbered line budget uses its complete unified patch while other eligible files can use Split. Binary, oversized and other unsupported changes keep their existing typed status.

- Cucumber RED reached an actual parent comparison with unified patch text and failed on the absent Split option. Log SHA-256 `209bf1ed697e101f0cfd3c0c27516cddd48c1226aa8f52050afa8bf98f9f8a4d`.
- Isolated Cucumber GREEN passed one scenario and 11 executions on Spring and Chromium. The browser distinguished additions, deletions and paired replacements with exact coordinates, retained focus after selecting Split, and verified the second parent's distinct text and shared download. The generated comparison covers 2,048 and 2,049 numbered lines and preserves the missing final newline on the following small path. Log SHA-256 `b4a6f8d90fcf0970a036fe8b0d86f6ba9d36d91729a28ba604eb2bd8736ddba1`.
- The frontend passed 385 tests in 41 files. Log SHA-256 `f1739a4aa8ad0c126e108b38d69848e0ea50a9897d68f6265d3d0a0a6ece11ff`. Structurizr exported the C4 workspace to JSON with SHA-256 `8acaf805978b08e853f2e46fb53345ee73e6d0a6edf28bf90ce7d112c81adc94`.
- The focused package passed 55 cases in eight suites, including all 47 architecture cases, the selected-parent attachment and the earlier revision comparison. Log SHA-256 `a55df66ddfd293fd7818c9e0eb952a225681e808a4eec230282bc0d91c082b3a`.
- The executable JAR with SHA-256 `18bc8b8145fd0f0bb0ed5edec8ac3cb25b683e246374e7648ca6b4ff587d568d` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. No-login desktop and LOCAL mobile verified the numbered replacement and addition rows, retained the selected layout across parent changes and returned to unified at the same parent. LOCAL denied the unauthenticated detail request. Runtime log SHA-256 `67e2286d13017ba41844f67e33c5be2f997de32b66b41100603b97dc939d43cf`. [No-login desktop](repository-commit-inspection/split-commit-desktop.png), [LOCAL mobile](repository-commit-inspection/split-commit-mobile.png).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb101AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [numbered formatter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NumberedDiffFormatter.java), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [browser table](../../graphical-web-frontend/src/app/views/commit-split-diff.js).

## Inspect renamed paths at the selected parent

`REQ-WEB-102` adds rename identities to commit inspection and its downloadable patch. Git Repository considers candidate additions and deletions only after capturing a complete, losslessly decoded window of up to 32 changed paths. It shares JGit's 60 percent similarity threshold and 64 KiB content-search threshold with file history. Exact object matches can establish the move without a content comparison. The result carries both paths and the similarity score. A rename with the same content contributes zero line edits, while an edited rename compares its old and new blobs. A copy from a retained source is an addition. A truncated path window retains the observed additions and deletions.

The rename is an immutable projection of this parent comparison. The destination path identifies the row and the previous path supplies display and attachment data. The browser uses the same per-file totals, unified text and numbered lines as for other changes. The Git attachment writer serializes the admitted rename pairs using JGit. Both reads retain the existing current Catalog READ and exact parent boundary. The revision comparison keeps its existing path representation.

- Cucumber RED reached the selected-parent detail and failed at the exact rename's missing identity and zero counts. Log SHA-256 `91cc65ebbc5e6fc6667ab2bd00491a1f63fea62deeb10c1016e0d1af896762d3`.
- Isolated Cucumber GREEN passed one scenario and nine executions. Native Git agreed on both rename pairs and the copy addition. Applying the downloaded patch recreated the exact tree. Chromium showed the two paths and only the edited lines. The suite checked the 32-path fallback and current READ revocation. Log SHA-256 `32a0d0e2f3406bbd2dcd1be55ec4bc711fb3d5edcf7f17556576cba23b572c49`.
- Isolated Cucumber regressions using frozen dependencies passed six scenarios and 65 executions covering basic commit inspection, revision comparison, file history, line counts, diff download and split view. Log SHA-256 `c771fedc936f879532de9514969cbbba1b3ddb5d6a1a972d92fd8a469dc62f5f`.
- The focused package passed 56 cases in nine suites, including all 47 architecture cases and both file-history and comparison regressions. Log SHA-256 `47802215e6ed10bb67705cc89384a40548ff18cd9a8cc98640e4ff70c3db6c5e`. The first attempt retained stale application classes because staged sources had older timestamps. Refreshing the affected source timestamps activated recompilation for the recorded pass.
- The executable JAR with SHA-256 `35f9bea1c6a1034883308c5bd1120a17c09b98d09bee987207877239746f85ee` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Both modes identified the exact and edited rename, reproduced the tree from the attached patch and showed the edited path in Split with Git line numbers. LOCAL denied the unauthenticated commit read. Runtime log SHA-256 `2f0f993ee72465290da8192ebd0b734506f92e82a6c96bed02b354247681b262`. [No-login desktop](repository-commit-inspection/commit-renames-desktop.png), [LOCAL mobile](repository-commit-inspection/commit-renames-mobile.png).
- The frontend passed 385 tests in 41 files. Log SHA-256 `95a052258d67fa933552cbf6db99c54e08a91127562f75dfd6f99cccb8f146e7`. Structurizr exported the C4 workspace to JSON with SHA-256 `077515199a5c5c48778c8cd8139492a6207b539ea71fd1b1695e7fbccb6dbed9`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb102AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb038AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [Git candidate matching](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [shared detector configuration](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRenameDetection.java), [JGit attachment serialization](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java), [browser view](../../graphical-web-frontend/src/app/views/repositories.js).

## Identify generated paths in the selected comparison

`REQ-WEB-103` collapses a generated file patch behind a keyboard-operable disclosure. Git Repository owns the classification and reads the committed root and nested `.gitattributes` for the admitted changed paths. Deletions use the selected parent tree. Additions, modifications and rename destinations use the selected commit tree. The projection contains only generated paths in the selected comparison. Applicable Git rules can set or unset `linguist-generated`; the custom value `true` also marks a file. Both commit inspection and language distribution use committed attributes only.

The Git reader preflights the relevant ancestor trees and attribute blobs before resolving rules. Per tree side it admits up to 64 KiB of attribute blobs, 1 MiB of context tree objects and 4,096 context entries. Unavailable or oversized attribute evidence leaves the ordinary patch visible. The generated disclosure covers the same comparison as the parent selector, counts, split layout and complete attachment.

- Cucumber RED found the expected marker with native Git and then reached the patch with no generated classification. Log SHA-256 `b4d6ca1188344a47bc9ac6d17d5d39e0068644e4472d1c2c5da6e30ec0b1d62f`.
- Isolated Cucumber GREEN passed one scenario and nine executions. The native oracle covers nested overrides, a deleted path, a later default tip, a renamed destination and a host-local conflicting attributes file. Chromium expands the collapsed exact patch by keyboard, and the test verifies that oversize attribute input retains the patch and that current READ governs disclosure. Log SHA-256 `92641a2387fb3e14e6dee725a4e88a003d08ae08d6d35b07a3b0592a154208f4`.
- The focused package passed 56 cases in nine suites, including 47 architecture cases, language analytics, Split, rename and diff attachment regressions. Log SHA-256 `be880f7cab7f96a9e7ecab2fbaf25b613aac654f3495409c368f84079a827470`.
- The executable JAR with SHA-256 `5ee4ed8b9548661676e8a06c09190cba44d2bde84fbb0a57a76421f159a680ad` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Both modes showed only the generated patch collapsed, expanded it by keyboard, disregarded the new branch tip and host-local rules, and verified the complete attachment retained generated edits. LOCAL denied the unauthenticated read. Runtime log SHA-256 `29490f1efc9c5ecb31d1cae6c64a3e8f70d541e1c266d2525474bd2e697bffae`. [No-login desktop](repository-commit-inspection/generated-commit-desktop.png), [LOCAL mobile](repository-commit-inspection/generated-commit-mobile.png).
- The frontend passed 385 tests in 41 files. Log SHA-256 `fa150dbf8aa8efd08108f78d04d9f2050403da0ae787e3eb78c740faf15ed000`. Structurizr exported the C4 workspace to JSON with SHA-256 `be2980a68261e3ccc343f2637ea5dcfd1532e4cc5c3ebab19d31b1abbf8bc77e`.
- Full Maven `verify` covered Split, rename detection and generated-file disclosure together. All 27 modules passed in 18m49s. Surefire reported 550 executed Java tests in 257 suites, with 338 acceptance cases and 212 other tests. Log SHA-256 `fdbaf9e4a3c5d7aca7eacd51ce90bc6f8c17c65995c4eb1f9676bdeb35b78cf0`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb103AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb043AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web103.39INa0a8/c4
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [committed Git attributes](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/CommittedGitAttributes.java), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [browser disclosure](../../graphical-web-frontend/src/app/views/repositories.js).

## See current tags beside history commits

`REQ-WEB-104` shows tags attached to each displayed commit in history and the first tag attached to the latest commit in the Code summary. Git Repository owns the read through its existing history application boundary. Current Catalog READ for the stable repository UUID precedes Git access. History retains its selected commit, order and continuation. Both branch and pinned commit history use the same tag projection.

The immutable projection has the lifetime of one history observation. Full commit object IDs identify its rows, and full Git references identify labels. The application validates that each tag peels to exactly its row commit and that the row belongs to the observed history. Each row carries up to 16 labels in full-ref order, within the configured tag limit, with an explicit continuation flag for additional labels. Git compares two bounded observations of current tag refs, including reftable update indexes. An oversized object or a changed observation makes the tag projection unavailable while the history remains readable. A moved tag can appear at another commit after reload, and the response uses `Cache-Control: no-store`.

- Cucumber RED reached the ordinary history response and failed because it lacked a verified tag capture. Log SHA-256 `166b1c0217f16461dee09909cea2e04c56dd4adfb0186a57c4bcea5f885c75ef`.
- Isolated Cucumber GREEN passed one scenario and 12 executions. Native Git verifies nested annotated and lightweight tags, exclusion of non-commit targets, the bounded label window and a tag moved between displayed commits. Chromium checks Code and history before and after reload. The scenario also checks a tag changed and restored within the same capture, an oversized annotation, no-store and current READ revocation. Log SHA-256 `4e4dfbbecbb0623b0fd21ec0ac2c8f50d22c2697d974161e8cb537c58fffeeb7`.
- The architecture suite passed 47 scenarios and 211 executions. Its controlled history port rejects a tag that peels to a different commit or to a non-commit object. Log SHA-256 `82270d56625a51b51d6dcdd2c1bf3c99830fc2ce6f0acecd90e5b84e5fd4947d`.
- The frontend passed 385 tests in 41 files. Log SHA-256 `ebff96c87aca9fd3d2ad1564295c93f54d2421c46d2b95ccc568457569c62b97`. Structurizr exported the C4 workspace to JSON with SHA-256 `e129ceb64577c28355676acacbae2bc4627b0a99b26702f382b34e1e515c5197`.
- The focused package passed 55 cases in eight suites, including 47 architecture cases and exact commit, ref discovery, revision selection, reference label, generated-file and patch recovery regressions. Log SHA-256 `5ccfb0dcbd3725a1817bed462d0b2cffe91a0e986c678d34b525dd1f61ba5d65`.
- The executable JAR with SHA-256 `6b38dadd0c6daf9dda20768a4563d9eec9e590d12093d6c681b3b1586ef019f8` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. No-login desktop and LOCAL mobile checked the latest summary, pinned history with keyboard navigation, nested and bounded tags, and label movement on reload. LOCAL denied the unauthenticated history request. Runtime log SHA-256 `bff0bff549039fd768fe7c16f51c7f762ad373caafb18dd80ba69d56a0885de1`. [No-login desktop](repository-commit-inspection/history-tags-desktop.png), [LOCAL mobile](repository-commit-inspection/history-tags-mobile.png).
- Full Maven `verify` passed 27 modules in 18m16s. Surefire reported 551 executed tests in 258 suites, with 339 acceptance cases and 212 other tests. Log SHA-256 `e2625c76628e993e5b10444b4cf46060947a78caeddef1b3ea6f7db6ee3b902e`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb104AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqRepo006AcceptanceTest,ReqRepo017AcceptanceTest,ReqWeb097AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb103AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted Git reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [browser tag rendering](../../graphical-web-frontend/src/app/views/commit-references.js).

## Page through history for the captured commit

`REQ-WEB-106` provides **Older commits** and **Newer commits** in the repository history. The first window may start from the default branch, an exact branch, or an exact commit. Each continuation binds to the captured commit. Opening the address again restores its window. The Code summary continues to use the captured tip when the collaborator returns from an older page.

Git Repository owns the reachable graph, traversal order and work limits. The application issues an immutable continuation token scoped to the authoritative repository UUID, captured commit, configured page size and position. The token has no grant semantics. Every page and retry checks current Namespace Catalog READ. The application checks that hosted results match the repository, commit, offset and page size and rejects repeated or out-of-window tip identities. Web Experience maps the authorized page and uses the advertised relation from the held workspace.

The Git adapter replays the time-and-object-ID frontier across all parents while scheduling each object once. The development configuration returns up to 32 rows per page. Each replay admits up to 512 visited commits, 4,096 parent edges and 8 MiB of scheduled commit object bytes. A truncated result reports reaching the work limit explicitly and omits an older continuation. The Git tag capture still applies only to displayed rows. A continued window's retry holds the exact token and selected commit in the browser.

- The isolated RED captured 32 ordered rows from a 36-commit repository. The response reported truncation without an exact continuation. Log SHA-256 `000269c9665b01133c15a771b6d7227a3cbc1176c03047381032a93b7d9f375b`.
- Isolated GREEN passed one scenario and 11 executions. It verifies the exact pages after a branch moves, keyboard continuation, reload and Back/Forward, the older commit's tag, return to Code, and exact keyboard retry after a typed Git outage. It also verifies malformed or out-of-scope requests, no duplicate row across all 16 bounded windows, merge-side inclusion, and current READ revocation. Log SHA-256 `ac0fc704f5981e31f26c6177d26a35384d1ab38d54be296ea5c6f8900cbe5ae3`.
- The isolated architecture suite passed 47 scenarios and 211 executions. It rejects a hosted offset mismatch after one authorized call and proves that the same continuation reaches no hosted Git read after revocation. Log SHA-256 `74bf9cab52941a726967856a02995fd590075d79a94f2b4b6386598be8bf9385`.
- The frontend suite passed 385 tests in 41 files. Log SHA-256 `a13f0a1d3ad7694952526466c192d67183583349e5a0962d9294162d4816dc90`.
- Structurizr exported the C4 workspace with SHA-256 `ccdb25822a5564c308e083a27f9087620a920af040d37157daa92a0f8b96e15b`.
- The first focused Maven run found that the JGit size query accepted a tag despite the commit type hint. The history reader now opens the exact object as a commit before invoking a parser that can peel tags. The existing exact-selection contract requires a safe `404` for non-commit objects. The corrected isolated run passed both scenario suites with 21 executions. First log SHA-256 `e50c0bb30cc955a3f7cb59a63952005111d594c383ca360e628d5a257388360b`. Corrected log SHA-256 `4e409319287f8b6486da01df8cc010a67d5a6db4b295f86a90bc498b88843f53`.
- The first packaged screenshots exposed an unavailable label on a valid page. The Commits tab now shows a plain navigation label when a verified history window is paged or limited. The page still discloses its actual work limit, and a failed read still shows its error. The visual regression was reproduced before the correction and the isolated RED and GREEN logs have SHA-256 `63984ad6f0e65a5cf110bec19c31d5c898e62e029fa0818747335b1448bb68ac` and `735ec5017ae88318d565a49a4c8bb30fd4ef8364eaaf6f525299a47d770ac955`. The worktree frontend rerun passed all 385 tests with log SHA-256 `56e685c6cd0e19527e8879ecd2ce2d09723383955837ebdaab1456a33c7cf80d`.
- The focused package passed 54 acceptance cases in eight suites, including 47 architecture cases and exact revision selection, commit inspection, comparison, search, tags and retry regressions. Log SHA-256 `d007093bde860549a847400888b891e35cc47d24d556713981c7915f1949af2c`.
- The executable JAR with SHA-256 `a8625c1492497d52a5ed11ee970a4892e03024d91cc45589808dd3abe8027d21` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Native Git is the oracle for the exact first and older pages. No-login desktop and LOCAL mobile verified keyboard continuation, direct entry after the source branch advances, the tag on the older commit, and the Commits label. LOCAL denied the unauthenticated read. Runtime log SHA-256 `4254b7c0424fae6ceda28c941daf60c95be9b30d30307175758af1b47876fcee`. [No-login desktop](repository-commit-inspection/history-paging-desktop.png), [LOCAL mobile](repository-commit-inspection/history-paging-mobile.png).
- Full Maven `verify` exercised history retry and pagination together and exited with one error. `REQ-WEB-093` raced with automatic Git maintenance when its fixture set permissions on the temporary `gc.log.lock`. The fixture now disables receive auto-GC for its disposable authority repository. The unchanged branch-protection scenario passed in isolation with 12 executions. Reactor log SHA-256 `40d2cac7b444c64af87c4a6fc118a8cf0bd8c3aaa5cf5138b2f035de7989c287`. Isolated fixture log SHA-256 `8a2316c342b1b00342dbd40bcb6b02be73c88adecfd7a2e66fa6de9551d5b8c6`. The follow-up then passed all 27 modules with 554 executed Java tests and 342 acceptance cases, including branch protection, history retry, history pagination, and exact file links. Follow-up log SHA-256 `e52349eac351508030def592126184b6064cd2aadc6a2747e067034f55f198f6`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb106AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb104AcceptanceTest,ReqWeb105AcceptanceTest,ReqRepo017AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [application continuation](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HistoryCursor.java), [Git traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitHistoryWalk.java), [browser routes](../../graphical-web-frontend/src/app/route-codec.js).

## Find an unexpected related review error in the server log

An unexpected failure in **Related pull requests** shows a copyable **Error reference** in place of the previous review rows. The inspected commit and its patch remain visible. **Try again** repeats the advertised continuation. A cursor whose review grant was withdrawn returns the existing concealed response and removes the reference and related reviews.

Code Review and Namespace Catalog keep their existing admission and query authority. Web Experience checks the internal problem shape and uses the common copy control and local operator guidance. The reference identifies the existing server log record for that read.

`REQ-WEB-123` is implemented-and-validated. The RED run observed the actual HTTP 500 and a missing reference. The promoted case passed twelve steps, matching the reference to the log and checking exact continuation, patch, keyboard focus and current cursor denial. The [shared reactor and frontend commands](repository-branch-inventory.md#find-an-unexpected-branch-review-error-in-the-server-log) passed 55 selected acceptance cases and 386 frontend tests. The direct final log SHA-256 is `e03c37a9b9d38f1097c1092b394d6b7dfcc611285706e1065facf48233c85170`.

The Java 21.0.11 executable JAR exercised the reference, clipboard and exact retry in Chromium 151.0.7922.34 at 1440 and 390 pixels. The archive and the shared runtime log hashes appear in the [branch verification](repository-branch-inventory.md#find-an-unexpected-branch-review-error-in-the-server-log). [Desktop](repository-commit-inspection/error-reference-desktop.png), [mobile](repository-commit-inspection/error-reference-mobile.png).

## Inspect and download symbolic link replacements

`REQ-WEB-177` is `implemented-and-validated` in the no-login development web. Commit detail and Compare show the recorded Git modes when a regular file, executable file or symbolic link changes type. A same-path replacement occupies one file row. Its complete attachment deletes the old type and adds the new type, preserving both object IDs and modes. Executable-bit changes continue to use the Git mode-change record.

Git Repository owns the comparison of the selected trees. The existing application boundary requires current Catalog READ at the stable repository UUID. The shared patch writer serializes the admitted deletion and addition within the existing bounds. The browser displays the supplied mode numbers and keeps the selected commit and parent or comparison pair in the address.

The meaningful RED failed at native `git apply --index` because Git rejected a single record from mode `100644` to `120000`. The RED log SHA-256 is `4c3d5852f0a72ffd06b8678a1f7bd525ce5d7dc010f8546c9576f28960d25abe`. The passing story checks the recorded modes and object IDs against `git ls-tree`, including an unchanged blob ID, a Unicode path, a symbolic link to binary replacement, and an executable-only mode change. Native Git applies and reverses the commit patch and the shared complete patch from two Compare pages under both comparison methods. Chromium restores the changes and downloads the exact bytes after the branch moves. An oversized replacement withholds the attachment, and current read revocation conceals the comparison.

The executable JAR has SHA-256 `ca07eef487076248ddb648780027755001c700ba83fc8c18ae60279621aa78c3`. All 20 packaged frontend resources matched the production build. A separate Java 21 process served a loopback installation. Native Git pushed the replacement and a later branch update over SSH. Firefox at 1440 pixels and Chromium at 390 pixels restored the recorded modes, saved the exact commit patch by keyboard, and opened the same comparison. An independent Git index applied and reversed the downloaded bytes to the two exact tree IDs.

```sh
run=$(cat target/symbolic-link-diff-location)
bash "$run/verify.sh" red ReqWeb177AcceptanceTest
bash "$run/verify.sh" green ReqWeb177AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 70 scenarios, including all 49 architecture cases, with zero failures or errors. The reactor log SHA-256 is `930da762e31356bbb45e8d2c5fe981dbb4aa7f7467718493dfcdfe6a12e419f0`.

The runner selection was `ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb148AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb153AcceptanceTest,ReqWeb167AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb169AcceptanceTest,ReqWeb170AcceptanceTest,ReqWeb172AcceptanceTest,ReqWeb177AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest`. The frontend passed 425 tests in 45 files. Structurizr exported the C4 workspace to JSON.

The evidence covers local Git regular, executable and symbolic-link modes within the existing blob, tree and serialization limits.

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb177AcceptanceTest.java), [Cucumber glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/SymbolicLinkDiffJourney.java), [shared patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java), and [browser views](../../graphical-web-frontend/src/app/views/repositories.js).

## Open file versions from Commit and Compare

`REQ-WEB-180` is `implemented-and-validated` in the no-login development web. In **Commit** or **Compare**, choose **View base version** or **View source version** beside a changed file. The base link uses the selected direct parent for a commit. Compare uses the selected Base for **Between tips** and the resolved merge base for **Since common ancestor**. The source link uses the inspected commit or captured Head. A rename points to its original path on the base side. Back restores the selected parent or the exact comparison method and file page.

Git Repository supplies the immutable diff, exact paths, modes and effective base. The existing application boundary checks current repository READ. Web Experience advertises an available side through the same entry relation used by repository browsing and pull request file pages. A root diff, added path or removed path offers the side backed by a Git entry. The browser validates the repository UUID, exact commit, path and resource kind before opening the file, symbolic link or submodule view. Entry reads check current repository READ separately. Compare responses are served with `Cache-Control: no-store`.

The meaningful RED reached a real merge comparison and failed because the diff had no exact base version relation. Its log SHA-256 is `2b538ed52fb712dc4b77dca20b6b478a116f47a9332949731720ac8bd1f8066e`. The passing story checks both parents, a root commit, an added and removed path, a rename, and a file replaced by a symbolic link. Native `git merge-base` and `git ls-tree` verify the two comparison methods and entry modes on the second file page. Chromium opens the historical entries with the keyboard after the branch moves and restores the original diff. Withdrawing READ denies both existing entry links and a fresh diff.

The executable JAR has SHA-256 `0ab5d2e9e49122339ad98045f2dd56aefd7bd53c453aa3722043b0b6ddb01060`. All 20 bundled frontend resources matched the production build. A separate Java 21 process served a loopback installation. Native Git published and advanced branches over SSH. Firefox at 1440 pixels and Chromium at 390 pixels opened the pinned parent, merge-base and symbolic-link entries by keyboard and restored the recorded diff locations.

```sh
run=$(cat target/diff-file-versions-location)
bash "$run/verify.sh" red ReqWeb180AcceptanceTest
bash "$run/verify.sh" focused ReqArch001AcceptanceTest,ReqWeb179AcceptanceTest,ReqWeb180AcceptanceTest
bash "$run/verify.sh" verified-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH" \
  TMPDIR="$(cat "$run/chromium-disk-location")" python3 "$run/package/probe.py"
git diff --check
```

The verification wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify` using Java 21 and Chromium. The 27-module reactor passed 72 scenarios, including all 51 architecture cases, with zero failures or errors. Its log SHA-256 is `62b1bdfa951483cabc6063d7bbb18188b1952e4c2f36ac8fb4a29918ec49bb88`.

The selected runners were `ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb167AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb170AcceptanceTest,ReqWeb172AcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb174AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb179AcceptanceTest,ReqWeb180AcceptanceTest`. The frontend passed 426 tests in 45 files. Structurizr exported the C4 workspace to JSON.

Links cover addressable paths in the bounded diff. Opening the entry remains subject to the existing Git object and preview limits.

[Canonical story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb180AcceptanceTest.java), [Cucumber glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DiffFileVersionsJourney.java), [Git diff representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [shared entry links](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryEntryLinks.java), and [pull request representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).

[Browser link validation](../../graphical-web-frontend/src/app/file-download.js), [entry actions](../../graphical-web-frontend/src/app/views/diff-file-versions.js), [Commit and Compare views](../../graphical-web-frontend/src/app/views/repositories.js), [review projection](../../graphical-web-frontend/src/app/review-files.js), [review view](../../graphical-web-frontend/src/app/views/review-files.js), and [link validation regression](../../graphical-web-frontend/src/app/review-files.test.js).

## See recorded commit signature data

The captured **Code** summary, **Commits** and an exact commit detail display **Signature present · Unverified** for a commit that carries signature data. Links to the commit and the history window continue to identify the same Git objects after a branch moves.

Git Repository owns the observation. Signature presence is a fact in the existing immutable commit metadata projection, scoped to an authorized repository UUID and the commit object ID. The hosted adapter reads the recognized header within the existing 64 KiB commit metadata limit. The authorized application read carries the boolean to Web Experience with the other commit metadata. The projection lasts for the response. Cryptographic verification and signer trust are separate product decisions.

The RED reached an SSH-signed Git commit and failed because its JSON metadata omitted the observation. Native Git creates the signed commit and successfully runs `git verify-commit` with the test's private trust file. A separate unsigned commit carries signature-like text in its message. The scenario compares the metadata with `git cat-file commit`, checks the unverified label in Code, history and exact detail, and checks its absence on the unsigned commit. It also exercises keyboard navigation, branch movement, reload, Back and current READ denial.

Verification used Java 21.0.11, Git 2.56.1 and isolated Chromium and JVM temporary directories.

```bash
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb184AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqRepo002AcceptanceTest,ReqWeb002AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb038AcceptanceTest,ReqWeb039AcceptanceTest,ReqWeb040AcceptanceTest,ReqWeb041AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb104AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb106AcceptanceTest,ReqWeb151AcceptanceTest,ReqWeb154AcceptanceTest,ReqWeb176AcceptanceTest,ReqWeb181AcceptanceTest,ReqWeb182AcceptanceTest,ReqWeb183AcceptanceTest,ReqWeb184AcceptanceTest,CodeHistoryReadReferenceAcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
git diff --check
```

The affected reactor passes 75 selected scenarios, including all 51 DDD architecture cases. Vitest passes 433 frontend tests. The C4 workspace exports to JSON. The Cucumber SSH fixtures still emit the existing owner-only shutdown diagnostic.

The independent executable probe verifies the signature with native Git, pushes the signed commit and a later unsigned tip via SSH, then compares the captured metadata with the original Git headers. Firefox at 1,440px and Chromium at 390px exercise the signed and unsigned Code summaries, pinned history, keyboard activation of the exact commit, Back and reload. The check verifies all 20 packaged frontend resources and executable SHA-256 `42d05c2da526ad127a911db79f9a8fd3749f920c5e5bbcdea8f8f51b6d90bc5c`.

[Commit metadata projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [Git header reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [commit views](../../graphical-web-frontend/src/app/views/repositories.js), [canonical feature](../../src/test/resources/features/repository-commit-inspection.feature), and [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb184AcceptanceTest.java).

## Respect binary diff attributes

`REQ-WEB-218` is `implemented-and-validated` for Git binary diff classification in the acknowledged single-operator development web. A regular or executable path marked with `-diff` or the built-in `binary` macro is displayed as **Binary content** in Commit and Compare, even when its blob contains readable text. Binary paths have no text hunks or text line counts. The complete patch contains the reversible Git binary record. The captured head supplies the attributes for the selected comparison, including an added or deleted path. Current repository READ still admits the exact selection. [Git attributes for binary files](https://git-scm.com/docs/gitattributes#_marking_files_as_binary).

Git Repository owns the captured objects, file projection and patch. The hosted read adapter uses the existing bounded native Git runner to classify admitted literal paths with `git --attr-source=<head-tree> diff-tree --numstat -z`. The runner exposes the hosted object database through an isolated temporary bare repository and clears process and repository-local attribute overrides. Git resolves quoted patterns, nested precedence and named drivers in that context. The adapter preserves the existing UTF-8 display, blob-size and complete-patch limits and uses the same classification for the ordinary and whitespace views. A later file page uses the same captured tree. Each native classifier invocation shares a six-second deadline across its path batches. An unavailable classification in the rest of a comparison withholds the complete download while the current file window can still be shown. The Linux runtime Git must support `--attr-source`. [Git command option](https://git-scm.com/docs/git/2.43.1.html).

The semantic RED reached the authorized commit and classified a text-looking `-diff` addition as text. The focused GREEN passed four Cucumber scenarios and 41 steps, including generated-file limits, entry-type replacement and whitespace comparison. The new story covers the built-in macro, a quoted path, a nested text override, a named driver, deletion, a root commit, a scoped merge-base and a binary path on the second file page. The current hosted repository's private attributes and a later commit differ from the captured rules. The browser displays the historical result in Commit and mobile Compare, and revocation prevents a later read or patch download. Native Git applies and reverses the downloaded Commit and Compare patches and compares both resulting tree IDs.

The affected reactor passed 80 Cucumber scenarios and 558 steps across 27 Maven projects, including the DDD read boundary, patch reads, comparison pages and recorded review line locations. Structurizr exported the updated C4 workspace. The standalone Java 21 probe started the same executable twice against an isolated development installation. Git 2.56.1 confirmed the binary path set and reconstructed both exact trees from both downloads before and after restart. The verified executable SHA-256 is `a286241a7456fe428ac2425bb453a89692d27270e67363e66cbe88333384dde2`.

```bash
run=$(cat target/repository-diff-attributes-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" focused-green ReqWeb218AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb217AcceptanceTest
bash "$run/verify.sh" promoted ReqWeb218AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- Git Repository · [Native diff classification](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeDiffClassification.java), [committed attribute discovery](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/CommittedGitAttributes.java), [commit and file projection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [revision comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) and [hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).
- Acceptance · [Gherkin](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb218AcceptanceTest.java) and [browser and Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).
- Documentation · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc) and [Gherkin inventory](../../src/test/resources/features/README.md).

## Find branches that contain a commit

`REQ-WEB-224` adds **Show containing branches** to the authorized commit view. The separate read finds direct local branches whose tip equals the inspected commit or reaches it through any parent. Each result opens Code at that branch's captured commit. **Refresh containing branches** requests a new observation. The panel labels an incomplete result window and distinguishes an empty match set from a failed read. [Git branch containment](https://git-scm.com/docs/git-branch).

The commit detail advertises a same-origin relation for the exact repository UUID and commit ID. The application resolves current Catalog READ on each subscription and verifies the returned identity. Git Repository owns the object graph and direct refs. Its request-scoped projection holds the selected commit and a bounded list of observed branch tip objects. The browser checks the same query and converts each tip to the existing pinned Code address.

The hosted adapter captures local branch names, direct OIDs and reftable update indices. It validates the exact commit and direct branch targets, then runs native `git for-each-ref --contains` with a private bare repository containing only the captured branch refs and the admitted object directory. The branch snapshot is limited to the configured ref ceiling of up to 1,024 entries and 1 MiB of packed refs. The native commands share the existing six-second deadline and resource ceilings. Git returns up to 16 sorted matches plus one lookahead, within the configured window. A second ref capture must agree before publishing, including update indices that detect a move and return. A work limit or changed ref state leaves the commit comparison independently available.

The semantic RED used a real merge and reached the missing no-login containment endpoint. The passing story compares exact branch names and tips with native Git for an exact branch, a second-parent merge, unrelated branches and a window with additional matches. It also verifies a retained commit with no matching branch. A controlled move and return changes the reftable generation and stops publication. Mobile Chromium refreshes after a move, opens the previous captured Code tip, and clears the window when a new READ decision denies it. The architecture regressions cover stable authorization and mismatched repository or commit identity.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb224AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb104AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The affected Maven reactor passed 65 selected scenarios and 422 steps with Java 21, Git 2.56.1 and Chromium. Vitest passed 459 tests in 47 files. Structurizr exported the updated C4 workspace to JSON. A separate executable JAR probe used two consecutive JVMs to verify the ordered native ref windows before and after an external branch move. The previously captured Code revision remained readable. The verified artifact SHA-256 was `551be1da99fdebdd9456767ece3a36da2694a4852578145ec46dc3b1a2ec270a`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `b989b62330669306f1fcc047bb5df18e6163f9cbf45bbbd692eb52b7a312dcfb` |
| `affected-verify.log` | `55ed7deec514703950afc6cb8b1d66d5d72b7fc4c5813a1d314fc1bd3d95e060` |
| `frontend.log` | `ad3e877f8d2954682d30990becde0b0d4c1e7e42c47d83567cb905b70eeba05a` |
| `package/probe.log` | `6f66757652aa093f4abada7663205d798c9a09f7d1b14abc5d38666bfa2bd9ec` |

### Changed paths for branch containment

- [Cucumber requirements](../../src/test/resources/features/repository-commit-inspection.feature), [DDD regression story](../../src/test/resources/features/domain-driven-architecture.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb224AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitContainmentJourney.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [controlled DDD reads](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- [Read projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java) and [bounded native Git](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeRefContainment.java).
- [HTTP and HAL](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [open development routing](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [LOCAL routing](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).
- [Link and identity validation](../../graphical-web-frontend/src/app/commit-containment.js), [frontend tests](../../graphical-web-frontend/src/app/commit-containment.test.js), [router](../../graphical-web-frontend/src/app/router.js), [containing branch view](../../graphical-web-frontend/src/app/views/commit-references.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js) and [styles](../../graphical-web-frontend/style.css).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc), [Gherkin inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Inspect a combined merge diff

`REQ-WEB-226` adds **Show combined diff** to the authorized merge commit view. It shows Git's dense combined text for the direct parents in their recorded order. Git includes paths changed from every parent, and the combined path headers describe the recorded path on each side. An empty result is valid. The panel can be opened or collapsed from the selected parent comparison. [Git combined diff format](https://git-scm.com/docs/git-diff#_combined_diff_format).

The exact merge detail advertises a same-origin relation for its stable repository UUID and commit ID. The application obtains current Catalog READ and checks the returned identity. The hosted adapter verifies the selected merge and admits its direct parent commit objects. The application protocol document carries the ordered parents and the bounded textual output. The browser compares those parents with the displayed merge before rendering plain text.

The reader runs native `git show --cc --combined-all-paths` in a private bare repository with the admitted Git object directory. It reads committed attributes from the captured merge tree, disables replacement objects, external diffs and text conversion, and uses a fixed abbreviation length. The bounded worker accepts 2 to 16 direct parents and up to 128 KiB of complete UTF-8 output under the existing six-second native deadline. Oversized and invalid text results have explicit states. The captured Git objects are the authoritative state.

The semantic RED reached the missing combined diff route after creating the actual three-parent merge. The passing scenario compares the full output and recorded parent order with Git. It checks a one-parent-only path, a committed binary attribute, a valid empty merge, output limits, invalid UTF-8 and rejection of an extraneous parent parameter. Mobile Chromium verifies the action at a pinned non-first-parent view, the empty and oversized states, keyboard collapse, branch advance and a denied reread. The DDD regressions reject foreign commits and repository IDs.

### Verification commands

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb226AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb218AcceptanceTest,ReqWeb224AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
```

The affected Maven reactor passed 71 selected scenarios and 435 steps with Java 21, Git 2.56.1 and Chromium. Vitest passed 465 tests in 48 files. Structurizr exported the C4 workspace to JSON. In two sequential JVMs, the executable JAR returned the exact Git text and ordered parents and enforced the empty, size and encoding cases. The verified artifact SHA-256 was `963aa5e0aeace98d099a24deaf45ac2e04d887381bf5aee744c44dd508b90419`.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `158fe5e38f9d28f8f78e6e8be9db5d59ce5153469878dff83af7450bee823273` |
| `affected-verify.log` | `64d785241bc4d514c06ee1e178a64c7ad7ed314b57b38aeea749002f8f5d2d8e` |
| `frontend.log` | `c4070406b9bd1a762a54bf8ab5e20c4dbfb9cd652ab0675867612d4d6db4731a` |
| `package/probe.log` | `af6139541794d9c78767ef53d81a64dd927bc40cc8da23fe77e12f7f1d38c6f9` |

### Changed paths for combined merge inspection

- [Cucumber story](../../src/test/resources/features/repository-commit-inspection.feature), [DDD story](../../src/test/resources/features/domain-driven-architecture.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb226AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CombinedMergeDiffJourney.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [boundary checks](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- [Protocol document](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java) and [native Git reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeMergeCombinedDiff.java).
- [HTTP and HAL](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [open development routing](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [LOCAL routing](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).
- [Browser validation](../../graphical-web-frontend/src/app/commit-merge-diff.js), [frontend tests](../../graphical-web-frontend/src/app/commit-merge-diff.test.js), [router](../../graphical-web-frontend/src/app/router.js), [combined diff panel](../../graphical-web-frontend/src/app/views/commit-merge-diff.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js) and [styles](../../graphical-web-frontend/style.css).
- [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [ARC42](../arc42/index.adoc), [requirements table](../arc42/appendix-requirements.adoc), [Gherkin inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

## Recover a combined diff with an unavailable Git object

`REQ-WEB-238` is `implemented-and-validated` for the acknowledged no-login development web under ORV-036 and ORV-040. Native Git 2.56.1 writes an earlier file diff before failing on a required blob from the third parent. Removing an unchanged applicable `.gitattributes` blob also reproduces a successful native exit that exposes text in place of the committed binary classification. The hosted read rejects both incomplete results. [Combined diff format](https://git-scm.com/docs/git-diff#_combined_diff_format).

Git Repository admits the exact merge and ordered parents. It gets candidate filenames through bounded native `show --cc --name-only -z`, preserves the raw path bytes, and verifies the regular committed attribute blobs in the merge tree along their enclosing directories. The attribute pass uses the shared 1 MiB tree budget, the 32-level depth check and the 64 KiB limit per verified attributes blob. The candidate output has the existing 2 MiB native command limit. The work also remains inside the shared six-second deadline and the existing 128 KiB diff output limit. Failed native commands corroborate recognized tree and blob diagnostics in the same authorized object reader. The Git Repository outcome is an uncached HTTP 503 before publication when a required input is unavailable. An unknown selection retains HTTP 404, and other supported read and encoding limits retain their typed responses.

Stable Repository Browsing checks current Catalog READ on each request. Web Experience retains the ordinary parent diff and opens the exact combined relation again with keyboard focus on the control. The semantic RED returned generic storage unavailability for a known required blob. Focused GREEN passes one scenario and eleven executions including the hook. Chromium at 390 px verifies the typed failure, byte-exact native output after retry despite a branch update, preserved parent selection and no browser history change. The fixture checks an unavailable parent, subtree and unchanged applicable attributes blob. A missing blob belonging to a path unchanged from one parent and an attribute blob outside the combined candidates both preserve the original output. Revocation conceals the required object failure, and native `git fsck --strict --no-dangling` checks the restored fixture.

The affected 27-module reactor passed 69 Cucumber cases and 361 executions, including 60 Repository Browsing architecture cases. The executable JAR passed the same HTTP object fault checks on loopback. Its SHA-256 is `341c62fef764b73ddb8f79d2a07ed0bba16c74fab15f76035ba137c776dd942e`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 workspace with its existing default cloud theme warning. Fault evidence covers loose Git objects and the observed diagnostics from Git 2.56.1. Packed-object corruption and concurrent transient object loss during an individual native read remain unverified.

```bash
run=$(cat target/combined-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb238AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Combined diff recovery paths

- **Git Repository** · [Native combined diff reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeMergeCombinedDiff.java), [committed attribute verification](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/CommittedGitAttributes.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [Router](../../graphical-web-frontend/src/app/router.js), [combined diff panel](../../graphical-web-frontend/src/app/views/commit-merge-diff.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb238AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CombinedMergeDiffJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Find tags that contain a commit

`REQ-WEB-255` is `implemented-and-validated` for the bounded commit detail in the acknowledged no-login development web. **Show containing tags** displays local tags whose peeled commit reaches the inspected commit through any parent, including tags on that exact commit. Each link opens Code at the captured peeled commit. **Refresh containing tags** captures the current refs and uses current READ again. The first 16 matching tags appear in Git refname order, with an explicit indication when more tags match. This initial delivery exposed one window. REQ-WEB-256 adds [paging through containing refs](#page-through-containing-refs).

`ContainingTags` is an immutable Git Repository read projection scoped to the stable repository UUID and the exact inspected commit. Each unique local tag preserves its direct object and recursively peeled commit. The application validates the returned scope after current Namespace Catalog READ. The hosted adapter captures direct tag refs and update indices from reftable, applies the existing ref, tag-byte and peel-depth limits, and passes the admitted refs to the shared bounded native containment read. It verifies the observed ref generation again before publishing the result. The native subprocess sees the captured refs in a private scratch repository and reads from the hosted object store. Branch and tag windows load independently. Web Experience validates the same-origin relation and the scope of the resulting window.

The semantic RED reached the inspected commit and failed on the missing containing-tag relation. The GREEN compares names and both object identities with `git tag --contains` and `git rev-parse`. The fixture includes a lightweight direct match, nested annotated tags on a merge, a tagged nonmatching commit, and tags whose final objects are a tree or a blob. It covers a complete empty window, truncation, a ref ceiling, and an unavailable annotation object. A concurrent move away and back changes the reftable update index and invalidates the read. The browser refreshes a changed tag, opens the captured revision and clears previous results after READ is revoked. The architecture outline cases verify fresh authorization and reject substituted repository or commit identities. The package probe deliberately delays the branch response until after the tag result arrives and verifies that both views survive the independent refresh.

The affected reactor passed 82 Cucumber scenarios and 567 steps in 17 suites. It includes 66 architecture scenarios. Vitest passed 486 tests. The production and visual preview builds passed. The executable JAR with SHA-256 `b44abb3014ab104467ef6393f4bdc9a082a0080d56993e478b00adba53ee0dbe` matched 21 frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels matched native Git and passed keyboard refresh, captured revision navigation and reload. `git fsck --strict --no-dangling` passed on the copied hosted repository. The verification covers the loopback development installation. The C4 model exported successfully with the existing hosted theme warning.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `e44b474e20dda0b02482b9af2eec3a6b036f37241adbdaa7be96e3f80122ef81` |
| `affected-reactor.log` | `c26dbb03105643429b88415483a3ee953dbc4812024ffe5be912c0a3fa56e23c` |
| `package/probe.log` | `3bd7fb9cd75376bb6cc3f5896f11857b22827c55ce56b1d448b61090619d1e74` |

```bash
run=$(cat target/commit-tag-containment-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" refactor-branches ReqWeb224AcceptanceTest
bash "$run/verify.sh" narrow-green ReqWeb255AcceptanceTest,ReqWeb224AcceptanceTest,ReqArch001AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb104AcceptanceTest,ReqWeb184AcceptanceTest,ReqWeb224AcceptanceTest,ReqWeb226AcceptanceTest,ReqWeb235AcceptanceTest,ReqWeb238AcceptanceTest,ReqWeb255AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [reftable adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [native containment](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeRefContainment.java)
- **Web Experience** · [HAL and HTTP](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [open composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LOCAL composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java), [router](../../graphical-web-frontend/src/app/router.js), [response validation](../../graphical-web-frontend/src/app/commit-containment.js), [validation tests](../../graphical-web-frontend/src/app/commit-containment.test.js), [commit view](../../graphical-web-frontend/src/app/views/commit-references.js), [commit panel and focus](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb255AcceptanceTest.java), [native Git and browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitTagContainmentJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-255)

## Page through containing refs

`REQ-WEB-256` is `implemented-and-validated` in the acknowledged no-login development web. From commit detail, **Next tags**, **Previous tags**, **Next branches**, and **Previous branches** traverse the admitted matching refs in Git refname order. Tag and branch windows retain their independent positions. Each result opens its captured commit. If the relevant ref generation changes, the next request clears the obsolete window and **Refresh** starts at page one. Each page contains up to 16 results under the existing hosted ref and native Git work limits.

`RefContainmentWindow` is an immutable Git Repository projection with the bounded result and its position in the observed generation. The continuation binds the repository UUID, inspected commit, ref namespace, page size, and the names, object IDs and update indices from the captured reftable refs. The native adapter verifies the continuation before querying Git and compares the ref state again before returning a window. The stable application boundary checks current Namespace Catalog READ and verifies the returned repository, commit and position. Web Experience follows the concrete adjacent HAL links only after matching the origin, repository, inspected commit, direction and generation. The browser keeps paging within the commit detail and retains keyboard focus on an available control.

The semantic RED reached the admitted tag window and failed because it had no next relation. The final Cucumber fixture verifies 3 successive windows for both namespaces and compares every ref with `git branch --contains` and `git tag --contains`. It checks backward navigation, terminal windows, direct and captured revision links, a tag move away and back, published cursor rejection in a different namespace or commit, malformed and out-of-range cursors, and current READ revocation. The architecture scenarios verify reauthorization and reject a hosted response for a different generation. Browser checks exercise the keyboard on each page, retain independent branch results during stale tag recovery, and reopen a previously captured Code link after the tag moves.

The affected Java 21 reactor passed 83 Cucumber scenarios and 579 steps in 18 suites, including 66 architecture scenarios. Vitest passed 493 tests. The production and visual preview builds passed. The executable JAR with SHA-256 `0f397030835a082719ba9ef9f32ac7da87c3c186ddd098ec3a506019f2a9dfde` matched 21 frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels passed the three native result windows in both directions, keyboard focus, stale refresh and pinned navigation. `git fsck --strict --no-dangling` passed on the copied fixture. The official Gherkin inventory reported 400 requirements and 557 concrete cases. The C4 export passed with the existing hosted theme warning. The verified deployment scope is the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `c44f6a87900b419434a66cc4cd71ca356fbed9a013d7a33b5529916b083cf7a3` |
| `affected-reactor.log` | `23bd6cb3541c312eecf1d60f7e257bbccb9bb366ade741d9a0794eae25ff44c1` |
| `package/probe.log` | `b5ec6eb23580da8e83688565745383269685c67a2d1ba42ba93e05fed4fbbbc2` |

```bash
run=$(cat target/commit-containment-pages-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb256AcceptanceTest,ReqWeb255AcceptanceTest,ReqWeb224AcceptanceTest,ReqArch001AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb098AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb104AcceptanceTest,ReqWeb184AcceptanceTest,ReqWeb224AcceptanceTest,ReqWeb226AcceptanceTest,ReqWeb235AcceptanceTest,ReqWeb238AcceptanceTest,ReqWeb255AcceptanceTest,ReqWeb256AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Window projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [cursor](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RefSearchCursor.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [HAL and HTTP](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [router](../../graphical-web-frontend/src/app/router.js), [link validation](../../graphical-web-frontend/src/app/commit-containment.js), [validation tests](../../graphical-web-frontend/src/app/commit-containment.test.js), [commit view](../../graphical-web-frontend/src/app/views/commit-references.js), [focus](../../graphical-web-frontend/src/app/views/repositories.js), [controls](../../graphical-web-frontend/style.css)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb256AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitContainmentPagingJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture coverage](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-256)

## Ignore whitespace in a commit

`REQ-WEB-257` is `implemented-and-validated` in the acknowledged no-login development web. Choose **Ignore whitespace** in commit detail to filter the displayed text differences and line counts against the selected parent. The setting stays in the address across parent selection, browser Back and reload. **Include whitespace changes** restores the exact display for that parent. **Download diff** saves the complete exact Git patch in either view, including whitespace changes. The root commit compares against the empty tree.

Git Repository owns the immutable commit detail projection and its selection. Stable Repository Browsing checks the repository UUID, commit, parent and whitespace mode after current Namespace Catalog READ. The hosted adapter captures the changed entries, rename candidates and committed binary classification once. It derives the filtered display using the existing whitespace-insensitive comparator and derives download eligibility using the exact comparator and the existing attachment limits. The HTTP and browser adapters only expose the mode advertised by the commit detail relation. The combined merge diff remains its own Git comparison.

The semantic RED reached the selected commit detail and failed because the whitespace mode was missing. The final Cucumber fixture compares the displayed results for both merge parents with `git diff -w --histogram --numstat`, preserves the formatting-only file in the changed-file list and verifies the empty-tree root case. Native `git apply --cached` and reverse application reconstruct the exact merge and parent trees. The browser checks the pinned second parent, moves to the first parent and back, reloads after the default branch advances, reads a substantive change in Split at the captured line and saves the exact attachment. Malformed modes, duplicate modes and revoked READ withhold the requested content. The DDD regression checks require current READ and reject a hosted result with a substituted display mode.

The affected Java 21 reactor passed 95 Cucumber scenarios and 648 steps across 26 suites, including 68 architecture scenarios.

The first GREEN attempt passed the view and browser checks. Its negative test used a helper that assumed a separate revision fixture was initialized. The corrected test asserts problem responses using the merge fixture's own identity. The focused repeat passed.

The executable JAR with SHA-256 `0c8618249f5cbac60cb45260f214f1d8574a0826e63a762662a0e1eff382a739` matched 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels passed the native whitespace comparisons, parent navigation, Split and exact download on loopback. `git fsck --strict --no-dangling` passed on the copied fixture. Vitest passed 497 tests. Both frontend builds passed. The official Gherkin inventory reported 401 requirements and 560 concrete cases. The C4 export passed with the existing hosted theme warning. The verified deployment scope is the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `64b43aee69a5f368cc411f01611fad16b097d71350d18aad29ddc3d9eb38d34c` |
| `narrow-final.log` | `d4cc79a257e3aecc54286d04a5464ff32b57bd9cb1c49431d74bf29b1c57fbdd` |
| `affected-reactor.log` | `4383328c31440bca320eaa3846018214c23de6785881be712c52da6dada754a4` |
| `package/probe.log` | `d5c5f54b56f6bd1193e5d44f0cd9986f284ee90b4c9b16849041987115275b36` |

```bash
run=$(cat target/commit-whitespace-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-final ReqWeb257AcceptanceTest,ReqWeb217AcceptanceTest,ReqArch001AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb169AcceptanceTest,ReqWeb170AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb180AcceptanceTest,ReqWeb181AcceptanceTest,ReqWeb217AcceptanceTest,ReqWeb218AcceptanceTest,ReqWeb224AcceptanceTest,ReqWeb226AcceptanceTest,ReqWeb235AcceptanceTest,ReqWeb238AcceptanceTest,ReqWeb255AcceptanceTest,ReqWeb256AcceptanceTest,ReqWeb257AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Detail projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [commit inspector](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL admission](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [navigation tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb257AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitWhitespaceJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-257)

## Page through changed files in a commit

`REQ-WEB-258` is `implemented-and-validated` in the acknowledged no-login development web. From commit detail, **Next files** and **Previous files** page through the changes for the captured commit and selected parent. Each displayed page contains up to 32 paths and can retain the selected whitespace mode in its address. The file list shows the observed range and an exact total when the bounded tree walk completes. The complete attachment uses the bounded comparison across pages and admits up to 128 KiB of exact patch output. See [complete commit attachments](#download-the-complete-diff-across-commit-file-pages).

Git Repository reuses the immutable `ComparedFiles` projection. Its identity is the requested file position within the captured commit and direct parent comparison. The read captures the bounded list of changed paths, applies rename pairing within the existing detection budget, and selects a window before materializing its patches or file links. A truncated traversal publishes only the observed range, with exact totals reserved for completed traversals. The stable application checks current Namespace Catalog READ, returned repository UUID, exact commit, exact parent, display mode and file page. Web Experience follows the advertised `filePage` parameter, checks its returned position and adjacent pages, and uses canonical commit addresses for navigation and reload.

The commit view keeps Unified and Split beside the changed-file list and uses keyboard-accessible sequential paging. GitHub’s published commit detail uses a file tree with name and extension filters. [GitHub commit detail changelog](https://github.blog/changelog/2025-03-12-refreshed-commit-details-page-now-generally-available/).

The semantic RED reached the first real commit file window and failed because that response had no next page. The passing story compares all three windows, including an exact rename from an early path to a late path, with `git diff --name-status -M`. It checks reverse navigation, a later-page whitespace edit, reload after a branch move, unavailable pages, malformed or duplicate page numbers, traversal depth exhaustion and current READ revocation. The architecture regression rejects a hosted result for a different file page. The existing patch scenarios continue to exercise exact downloads and the refusal of incomplete attachments.

The first affected run found that the previous rename fixture used a full page to simulate an incomplete traversal. The revised fixture reaches the tree depth ceiling and exercises the observed prefix across two pages. It verifies separate additions and deletions, the absence of an exact total and the absence of a partial attachment. [Rename fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitRenameJourney.java).

The final Java 21 affected reactor passed 100 Cucumber scenarios and 683 steps across 29 suites, including 70 architecture scenarios.

The executable JAR with SHA-256 `0e93b5cde16fe6b7e28471e31ce5f2192cc2a9e9ff2498d69d3728b82ab226cc` matched all 21 frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels passed three native file windows, keyboard paging, the captured whitespace setting, reload and the rename. `git fsck --strict --no-dangling` passed on the copied repository. Vitest passed 501 tests. The production and visual preview builds passed. The official Gherkin inventory reported 402 requirements and 563 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `90b71e07157ce7b43d64e699aeacdcfbe894940c40e11fcc94f19ee77d1fa4ca` |
| `narrow-green.log` | `3725471209615f5b72b06cf274403577b812f20658c5efa242c995cea48ae110` |
| `affected-reactor.log` | `bccbfe11c338d469369ee39d856eaf67e4118ec0c9682c34656cf9b094ed524f` |
| `rename-limit.log` | `0eb1119c4bd6bd0e7a7a36f460c1876b1fe2efcd6cb567c10200ba906b9887da` |
| `affected-final.log` | `8cccd8ec9980416d169fbab21a0c5cf76092558640e2434a483d9035538c30ea` |
| `package/probe.log` | `bf16c30404e415f5e73d0422954055a606f4d8436fa34b186894f6fe512ed108` |

```bash
run=$(cat target/commit-file-pages-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb258AcceptanceTest,ReqWeb257AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb036AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" rename-limit ReqWeb102AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb097AcceptanceTest,ReqWeb099AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb169AcceptanceTest,ReqWeb170AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb180AcceptanceTest,ReqWeb181AcceptanceTest,ReqWeb217AcceptanceTest,ReqWeb218AcceptanceTest,ReqWeb224AcceptanceTest,ReqWeb226AcceptanceTest,ReqWeb235AcceptanceTest,ReqWeb238AcceptanceTest,ReqWeb255AcceptanceTest,ReqWeb256AcceptanceTest,ReqWeb257AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb167AcceptanceTest,ReqWeb258AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Detail projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [file window](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL admission](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [navigation tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb258AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitFilePageJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-258)

## Filter changed files in a commit

`REQ-WEB-259` is `implemented-and-validated` in the acknowledged no-login development web. **Filter changed files** matches literal text anywhere in the name or path of a changed file. For a paired rename, its previous path also matches. Matching respects case and treats punctuation literally. Git Repository applies the filter before paging and keeps the original change order. The commit address preserves the parent, whitespace setting, filter and file page. Submitting a new filter or clearing the field opens the first page. An eligible attachment is labeled **Download full diff** while a filter is active.

`CommitDetailQuery` is the immutable selection for one inspected commit, optional explicit parent, whitespace setting, file page and optional `CommitFileFilter`. The filter value admits nonblank UTF-8 text of up to 128 code points and rejects control characters. Git Repository owns the observed changed paths and matches them after rename pairing. If the traversal or path decoding is incomplete, the filtered result has an observed prefix without an exact total. The application checks current Namespace Catalog READ and compares the returned repository, commit, parent, whitespace mode, page and filter to the requested selection. The browser uses the advertised `fileFilter` parameter. The complete attachment uses the existing unfiltered path and patch limits.

The semantic RED reached the admitted detail and failed on the missing filter selection and matching window. The passing story derives the expected filtered order from `git diff --name-status -M` for the entire captured change set. It covers an extension, a path prefix, a single later file, an old rename name, case differences and literal metacharacters. The browser applies and clears the filter by keyboard, restores the selected filtered page after the branch moves and reaches a later path directly. The API checks the eligible full attachment from a filtered view, malformed filters, an unavailable page and current READ revocation. The architecture regression rejects a hosted result with a substituted filter.

The frontend regression initially found that focus restoration called `querySelector` unconditionally on lightweight renderer fixtures. The guarded lookup uses the same pattern as the existing search controls. All frontend tests passed on the repeat.

The affected Java 21 reactor passed 103 Cucumber scenarios and 699 steps in 30 suites. The final renderer correction was followed by a rebuilt runtime check of 77 scenarios and 421 steps in six suites, including 72 architecture scenarios. Vitest passed 504 tests. The production and visual preview builds passed. The official Gherkin inventory reported 403 requirements and 566 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning.

The final executable JAR with SHA-256 `89c4b7b80a98e0c21f50d34258bfcd786c9ea0c29e79a9458677bfbc71077407` matched all 21 frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels passed keyboard filtering, native Git ordering, page restoration, the former rename path and no-match outcomes. `git fsck --strict --no-dangling` passed on the copied repository. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `f44d81eb88b0ebe219b6bb90791c2fd7c94ddbdd03ab3dc22b1cb2385d86b57b` |
| `narrow-green.log` | `98d22b8ce6d3f2258a46e9fce39a906547a81b23a95b9094a1923acae54ded7a` |
| `affected-reactor.log` | `934615a1a70874d482c0ac693f0f755f53a90b4cdd32a5f90fc6d2a41782334d` |
| `final-runtime.log` | `762f3a3e9e07bb029200af8188de6c8f6faad9232d4ffc46ebc73d4f23e07d13` |
| `vitest-final.log` | `1000930014d516d1367764df41c6764c20803c43b06ebde2140d1bb45b3504c3` |
| `package-final/probe.log` | `53e983166eaed6e173f9d4b1f87c21d6127d650cf05ae874a763bf91ac6a2c99` |

```bash
run=$(cat target/commit-file-filter-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb259AcceptanceTest,ReqWeb258AcceptanceTest,ReqWeb257AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
bash "$run/verify.sh" final-runtime ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb257AcceptanceTest,ReqWeb258AcceptanceTest,ReqWeb259AcceptanceTest
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package-final/probe.py" "$(cat "$run/package-final/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Read selection and filter](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable admission](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [filtered window](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL admission](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [navigation tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb259AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitFilePageJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-259)

## Download the complete diff across commit file pages

`REQ-WEB-260` is `implemented-and-validated` in the acknowledged no-login development web. **Download full diff** is available on a paged or filtered commit view when the entire selected-parent comparison fits the attachment limits. All pages and filters advertise the same exact commit and parent attachment. A root commit uses the empty tree. Each display page still contains up to 32 changes. The attachment uses the complete tree observation and the existing 128 KiB serialized limit.

Git Repository owns the bounded parent-relative tree comparison and patch serialization. The hosted reader derives availability and the attachment bytes through the same complete serializer. It preserves the observed rename grouping and evaluates the exact unfiltered comparison before offering a link. The serialized patch is assembled and admitted before any bytes are sent. The application requires current Namespace Catalog READ and validates the captured repository, commit and selected parent on each download. A work-limited traversal or over-budget output withholds the relation and returns a typed size problem on the exact endpoint. An unavailable object outside the displayed window can suppress the whole attachment while leaving its independent file page readable.

The semantic RED reached an admitted commit with 71 changed paths and failed on the missing exact attachment link. The passing Cucumber story confirms the same relation on three file pages, a filtered whitespace view and an unmatched filter. Native `git apply --cached` reconstructs the captured Git tree from the selected parent and the empty tree in the multi-page root case. Reverse application restores each original tree. The test preserves cross-page rename metadata, downloads the exact bytes by keyboard after branch movement, keeps an oversized comparison browsable, and verifies invalid selections and READ revocation. The older partial-root and file-page regressions now exercise a real depth ceiling in place of the former display-count limit.

The first focused GREEN attempt reconstructed both trees and saved the exact browser download. The byte-limit fixture then staged the saved artifact from inside its working directory. Moving the download directory beside the fixture isolated the intended 50 changed paths. The focused repeat passed.

The affected Java 21 reactor passed 104 Cucumber scenarios and 707 steps across 31 suites, including 72 architecture scenarios.

The executable JAR with SHA-256 `0d87664ef07d2c29d00c9b6b24f824b0c5bb0bae9d5dc3c34de0c47d99fcbe0c` matched all 21 frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels both downloaded the complete diff from a filtered file page, reconstructed and reversed the tree with Git, and verified the typed size failure on the larger change. `git fsck --strict --no-dangling` passed on the copied repository. Vitest passed 504 tests. The production and visual preview builds passed. The official Gherkin inventory reported 404 requirements and 567 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `d8e49a167b023a83a6b8916bf7018c46470ef190151c58e63c01afba4ae1691d` |
| `narrow-green.log` | `aba3accfc402e2c4e8f81a366c85e7d003ac7f88954ac5d4b198684e2f978216` |
| `narrow-final.log` | `2b04c2e356c184137a50fc2b9f0add990217666d16158c356fd85971c5af503c` |
| `affected-reactor.log` | `916da9c2d710e1a705f3eed132cb31794e4cd729832c17817612e778af144983` |
| `package/probe.log` | `f51eaf4781af29dfa0b7aadd3564a570d7b20b9b8d8ca72fe0da5f85d3dd90d8` |

```bash
run=$(cat target/commit-full-patch-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-final ReqWeb260AcceptanceTest,ReqWeb258AcceptanceTest,ReqWeb100AcceptanceTest,ReqWeb169AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Commit detail and patch projections](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [bounded whole comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [patch serializer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java)
- **Web Experience** · [Full diff action](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb260AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitFilePageJourney.java), [partial-root regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitPatchDownloadJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-260)

## Inspect Git copies at a selected commit parent

`REQ-WEB-261` is `implemented-and-validated` in the acknowledged no-login development web. **Detect copies** shows pairs from changed sources at the compared direct parent. **Include unchanged copy sources** also considers unchanged files in that parent. The changed-file list labels the source and destination and opens both exact Git revisions. Copy detection runs before literal filtering and pagination. The address restores the mode, parent, whitespace choice, filter and file page.

Git Repository owns copy pairing and similarity. The existing `ComparisonCopyMode` value extends the immutable `CommitDetailQuery` selection. The `CommitDetail` projection binds the stable repository, captured commit and parent, admitted copy mode and bounded file window for one read. The hosted adapter shares native `-C60%` and `--find-copies-harder` pairing with Compare and validates paths against the captured Git trees. The bounded copy pass admits at most 128 observed changes when candidates exist and at most 128 parent source paths in all-source mode. A failed or exhausted copy pass keeps the ordinary changes with an explicit limit indicator. A root has no parent source paths. Current Namespace Catalog READ precedes the hosted read, and the application rejects a different returned mode. The complete attachment remains independently authorized and serializes the ordinary exact parent-relative change.

The first test invocation reached the filesystem and JVM setup, where the default sandbox denied a loopback socket. The RED invocation with loopback access reached the admitted commit and the first native copy comparison, then failed on the missing copy selection in the first file page. The focused GREEN passed the story and 74 architecture scenarios, for 75 scenarios and 336 steps. The story compares both windows with native Git, including a binary rename, an exact copy, an edited copy and an unchanged source. It opens both captured sides by keyboard after a ref moves, checks a distinct second parent, preserves whitespace and filter choices, and applies and reverses the complete attachment with Git. Negative cases cover invalid and duplicated modes, a large parent source inventory and revoked READ. The architecture stories verify fresh authorization and reject a mismatched mode without publishing content.

The affected Java 21 reactor passed 111 Cucumber scenarios and 765 steps across 36 suites, including all 74 architecture scenarios.

The executable JAR with SHA-256 `3e7e5b88e5218d6724af7b6763d4d7eade23b43b125aa0f3bb5654613b2c7440` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels both verified native copy pairs, keyboard mode selection, pinned file links, the browser-saved reversible Git patch, and the bounded fallback. `git fsck --strict --no-dangling` passed on the copied repository. Vitest passed 506 tests and the visual preview build passed. The official Gherkin inventory reported 405 requirements and 570 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red-loopback.log` | `d127881dfe2d9f1cd59c5577461e31d9d81241080ca5e85f5afb483ae1a5fa66` |
| `narrow-green.log` | `2ac04eb3a3e037f022dcb7eeaa911bf26d1c88ed76f4cbcba28fa190e2174e5b` |
| `affected-reactor.log` | `6e65f4f6c5088f74ca947c110e838d716e57a5a8f64b3be74997835c8d73e6e7` |
| `vitest.log` | `237b28be535ef3f39f78578478cd4c5b60f02c4e51e13c3d75656c79ebe32fb5` |
| `package/probe.log` | `3d21e5bfea469d97fd9accef4035fc318ac35c9cf97ef43bb8ce4ac40b2aa99b` |

```bash
run=$(cat target/commit-copies-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb261AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Read selection and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable authorizing boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [commit file projection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [shared native pairing](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeComparisonCopies.java)
- **Web Experience** · [HAL advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb261AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitCopiesJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-261)

## Read more Git context around changes in the selected commit

`REQ-WEB-262` is `implemented-and-validated` in the acknowledged no-login development web. **Show more context** increases the displayed text context from three to ten unchanged lines before and after a change hunk where those lines exist. **Show less context** restores the ordinary view. The address retains the exact commit and parent, copy and whitespace options, file window and literal filter. Split links the displayed line numbers to the corresponding captured Git file. The exact download bytes and admission follow the existing commit and parent relation.

Git Repository owns the immutable tree comparison, edit list and numbered line coordinates. `CommitDiffContext` is a display value with two admitted values, no separate identity and a lifetime limited to the immutable `CommitDetailQuery` and its resulting `CommitDetail` projection. The application verifies the returned context after current Namespace Catalog READ and stable identity admission. The hosted adapter passes the selected context to the existing unified and numbered renderer. The edit list and file membership stay the same. When numbered rows exhaust their budget, files that fit the unified text budget retain their unified diff. The existing 64 KiB blob, 128 KiB display and 2,048 numbered-row bounds still apply. When a file's text exceeds the display budget, its existing unavailable status marks the displayed line summary as incomplete. The ordinary bounded serializer independently produces the complete attachment.

The semantic RED reached the authorized third file page and failed on the missing ten-line selection. The first focused run found that Git's hunk header text includes a descriptive label after its coordinates. The fixture now compares both hunk ranges and all line contents while allowing that header label. The focused repeat passed 77 scenarios and 342 steps, including 76 architecture scenarios. The native baseline uses `git diff --histogram -w -U3` and `-U10` to verify two standard hunks merging into one expanded hunk. The Cucumber story checks stable edit totals for those rendered files, exact numbered coordinates, a filtered later page after ref movement, keyboard focus and line navigation, preserved unified text at the split limit, invalid selections and fresh READ. Native Git applies and reverses the exact complete attachment to verify both trees.

The affected Java 21 reactor passed 114 Cucumber scenarios and 781 steps across 37 suites, including all 76 architecture scenarios.

The executable JAR with SHA-256 `e3d446c88d21c98972146f81443dbfffcae7eeb03eb27787d2ca0ef8b5b24b54` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels both passed native expanded context, the pinned source line, the browser-saved reversible attachment and fallback to unified text. `git fsck --strict --no-dangling` passed on the copied repository. Vitest passed 507 tests and the visual preview build passed. The official Gherkin inventory reported 406 requirements and 573 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `992165b75c1c092993bb298ba863dd5587ea7ab24a9112676d2558354fc912cb` |
| `narrow-green.log` | `2b3e1f0aaefb9b624e0541feee1560cc2c37f7700451e128e23c9eb9703cba99` |
| `narrow-final.log` | `dff34360e818a6b5eb900d2387dab3591f708c6ecd5fb526bcea8917ecd73450` |
| `affected-reactor.log` | `a2f6917799940dbf6137fa210429479d832f30af16471bed3a607e95e7372253` |
| `vitest.log` | `fd19c9e0fc7c28bc6df2fc7bb260d06eeae5e494c74e7428452218d9e1a7b035` |
| `package/probe.log` | `78c94da7f4b226567872aed0871a344079de8d7529e8104ef741861d014b2fa1` |

```bash
run=$(cat target/commit-diff-context-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-final ReqWeb262AcceptanceTest,ReqArch001AcceptanceTest
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Read selection and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable authorizing boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [display formatting](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL admission](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [commit view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb262AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitFilePageJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-262)

## Download an exact Git mailbox patch

`REQ-WEB-285` is `implemented-and-validated` for the acknowledged no-login development web under ORV-040. Open an exact root or single-parent commit with a bounded downloadable diff and choose **Download patch for git am**. Apply the saved `.patch` with `git am` from the corresponding parent or an unborn branch for the root. Git carries the recorded author, author date, message and changes into a new commit. Merge commits retain **Download diff** for the selected parent. Metadata-only commits with no downloadable change have no mailbox action.

Git Repository owns the immutable protocol document. The application keys the read by the stable repository UUID and exact full Git commit ID. Its existing gate requires current Catalog READ and verifies both returned identities. Git owns the commit, ordered parents and tracked attributes. The hosted adapter applies the complete-diff bounds and invokes native `git format-patch` on the same object through a private bare scratch repository. It uses the captured attributes, disables external diff and text conversion, and caps process time, memory and output. The attachment admits up to 128 KiB including mailbox headers and message. A payload over that ceiling fails before bytes are sent. No ref or database row is written. Web Experience advertises the eligible same-origin relation and serves a no-store attachment. The ordinary commit view continues to use the existing display metadata. Signature verification and multi-commit export remain outside this slice.

The Story BDD RED reached native Git and the live repository, then failed because the exact commit detail did not advertise the mailbox attachment. The promoted Cucumber scenario compares root and single-parent output against native Git 2.56.1, then runs `git am` to compare the reconstructed tree, recorded author name and email, date and full message. The fixture includes an accented author, multiline message, binary data and a tracked diff attribute. It checks both parent views of a merge, the size limit, exact browser restoration after branch movement and denial when READ is revoked. The architecture checks verify current authorization and containment of mismatched repository and commit identities.

```sh
run=$(cat target/commit-mailbox-location)
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
git diff --check
```

The verification script runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the listed Surefire runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify` using Java 21. The RED log SHA-256 is `102e1210e0109f51ee97e07dd3470a5f19cc458a7ce6aab82afee1342b40d0c0`.

The affected 27-module reactor passed 106 Cucumber cases and 635 step executions across 19 suites. The architecture suite covers 87 of those cases. The `final.log` SHA-256 is `5e943ff003d883cb688941326e5b7e3133e8a367779a8404a5a382213ad45365`. The frontend passed 514 tests in 48 files and the production build. All 17 ARC42 documents rendered and the C4 workspace exported.

The executable JAR SHA-256 is `0be0beb49b0412f78896719a3cf4779b471cc08a532b9ff63ee318ac16a392e8`. All 21 packaged frontend files matched the production build. A clean no-login development installation created a repository through the same-origin API. Native Git cloned and pushed through the real SSH listener. Chromium at 390 pixels and Firefox at 1440 pixels saved the exact older commit after the branch had advanced. The two downloads matched `git format-patch` byte for byte, and `git am` on both downloads reproduced the same tree, author, date and message. The standalone run is reproducible with `python3 "$run/package/probe.py"` under the recorded Java 21 and Chromium temporary-directory settings. The probe log SHA-256 is `772abeb9ce97e8fa98676d8d962a05ad7823854b262802793e6b2f4b0e86aa5d`.

- **Git Repository** · [Stable application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [document and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [typed failures](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [scheduler adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [diff admission](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java) and [Git formatter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeCommitMailboxPatch.java).
- **Web Experience** · [HTTP relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [development route](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LOCAL route](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java), [link validation](../../graphical-web-frontend/src/app/file-download.js), [download router](../../graphical-web-frontend/src/app/router.js) and [browser action](../../graphical-web-frontend/src/app/views/repositories.js).
- **Acceptance and architecture** · [Executable story](../../src/test/resources/features/repository-commit-inspection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb285AcceptanceTest.java), [native Git and browser steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture stories](../../src/test/resources/features/domain-driven-architecture.feature) and [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
