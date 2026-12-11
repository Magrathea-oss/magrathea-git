# Comparing repository revisions

REQ-WEB-037 is implemented-and-validated for comparing two exact commits in one repository through the login-free development browser. The executable [comparison story](../../src/test/resources/features/repository-revision-comparison.feature) uses a repository created through the UI, real SQLite permissions, real Git objects, HTTP and Chromium.

When the comparison fails temporarily, **Try again** uses the previously submitted pair and method. [REQ-WEB-081 recovery evidence](repository-patch-read-recovery.md).

## What the comparison means

| Choice | Files in the result | Commit statistics |
| --- | --- | --- |
| Between tips (`direct`) | The change from the requested base tree to the head tree. Works even when the tips are unrelated. | Ahead counts head-only commits. Behind counts base-only commits. |
| Since common ancestor (`merge-base`) | The change from the unique or explicitly selected best common ancestor to the head tree. This is the initial browser method. | Uses the same two reachability sets as direct comparison. |

The form accepts refs from the current bounded branch/tag catalog and full lowercase commit IDs. An annotated tag resolves to its peeled commit. A non-commit tag cannot be selected. The address stores the repository UUID, two OIDs and method. A subsequent branch move cannot change the meaning of that address.

Git Repository owns the authoritative trees and parent graph. Namespace Catalog resolves the stable repository context and decides current read access. The application reauthorizes on each subscription and verifies repository, head, base, method, effective diff base and both page positions before emitting the result. The HTTP handler extracts single query values and projects the typed result.

## Limits and partial results

- Graph traversal permits at most 2,048 visits and 8,192 parent edges across both tips, including a probe of up to 64 single-parent steps per side. Equal tips have exact zero counts immediately. When two linear prefixes meet, their exclusive commits prove the counts and unique common ancestor without walking their older shared history. A graph-limit result omits unknown counts and the common ancestor. The direct diff can still compare both tip trees.
- A completed graph distinguishes unrelated tips from multiple best common ancestors. Both permit direct comparison and exact divergence counts. An ancestry-based patch needs the unique or explicitly selected best ancestor. See [ancestor selection](#choose-a-best-common-ancestor).
- Up to 32 head-only commits are listed per page in breadth-first order, starting at the head and following Git parent order. Each page keeps the exact ahead count for the full comparison.
- Tree and patch reading use the [commit inspection limits](repository-commit-inspection.md), including 32 changed paths per page, 64 KiB per blob and 128 KiB of displayed hunks per page. The changed-path traversal visits at most 4,096 tree entries and exposes any exhausted bound.
- A downloadable patch requires a complete, losslessly named change set and at most 128 KiB of serialized output. Compare supports bounded text, mode-only, binary, gitlink and symbolic-link changes. An oversized or truncated comparison can withhold the complete download. [Git entry replacements](repository-commit-inspection.md#inspect-and-download-symbolic-link-replacements).
- Cross-fork comparison requires a separate two-repository access contract. File history and blame remain subsequent roadmap capabilities.

## Verification

The first fully bound Cucumber run failed because the current repository offered no compare relation. The completed story uses native `git merge-base`, `git rev-list --left-right --count` and `git diff --name-only` as independent oracles on divergent tips. It covers equal tips, unrelated histories, a criss-cross graph, a 2,050-commit chain and two recent children of its tip, a truncated commit list, nullable counts and a binary/oversized download exclusion. Both the API patch and the actual browser download pass `git apply --reverse --check` against a working tree with the head's README.

The browser chooses a branch, annotated tag and pasted commit, changes method, reloads, navigates Back and checks a 390-pixel viewport. The comparison keeps Code, Commits and Pull requests navigable. It does not label an unrelated default ref as the comparison target. Negative coverage includes another repository, blob/tag IDs, a revision expression, duplicate parameters, method errors and current permission revocation. ARCH-001/002/003 validate 14 boundary cases. Frontend tests also reject mismatched pairs and late responses.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb037AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb037AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The complete Maven reactor passed all 26 projects in 04:03 min. It executed 410 Java tests, including 216 acceptance executions, with zero failures or errors. The frontend passed 280 tests across 29 files. The focused combined gate passed all 17 cases. The final focused run repeated the comparison and all 14 architecture cases after the deep-history and navigation corrections.

| Local verification log | SHA-256 |
| --- | --- |
| `magr-compare-red.log` | `e17cb8da8147f0608eb0dc1cc137eff903c0f4acb1ced9e1c672d82c42d7ebc9` |
| `magr-compare-deep-red.log` | `b578245cdde7f2ade30c2a2e40e7329f3b00d58f644af37cfa8bcb134810b95e` |
| `magr-compare-gate.log` | `f529a2ee11d48258581de632ac2508d38bd79d3a58c3ab14ce357a5ab2b3fe4b` |
| `magr-compare-final-focused.log` | `6f5bea901bcfd9ce1d8137b3dda361a28adfb4c6ad9cec90c061d53c5dea6849` |
| `magr-compare-frontend-final.log` | `20f168191a0525ac67ad3c5b89365225bbb00ea8a4b835f7310b166232dbbeb0` |
| `magr-compare-verify-final.log` | `66cbfc14f517f1cfc1edd2b6611033caea1b7a8c11e31480fa3c7cc7f5ad248b` |

The tested layout is captured at [1440 × 900](repository-revision-comparison/desktop.png) and [390 × 844](repository-revision-comparison/mobile.png).

## Page through head-only commits

**Next commits** and **Previous commits** move through the commits reachable only from Head. Each page keeps Base, Head and comparison method in the address. An existing comparison link opens the first page. A continued link restores the same commit range after either branch moves. A keyboard activation focuses the heading and brings the range and paging controls into view. A typed storage outage offers **Try again** at the same address. Current repository READ applies to every page and retry.

Git Repository owns the head-only sequence derived from immutable parent objects. `ComparisonCommitPage` is an application read value with a canonical position from 1 through 64 and a fixed page size of 32. It has no independent identity or persistence. `RevisionComparison` is a request-scoped projection associated with the repository UUID, ordered tip IDs, method and page. The authorized application port rejects a result that differs from the request. The read recomputes the graph under the existing visit and edge bounds and loads commit metadata for the selected page. A page outside a completed graph produces a typed unavailable response. Files and the patch still describe the selected comparison and have independent limits.

The Cucumber scenario uses 70 exact commits and checks both methods against `git rev-list`. Its 32, 32 and 6 rows have no overlap or gaps. The story checks malformed and duplicate pages, page exhaustion, branch movement, keyboard focus, browser history and exact retry after a real storage outage and after revocation. The architecture story rejects the wrong page from the Git port. Frontend tests reject malformed page addresses, inconsistent results and late responses for the same commit pair.

The initial RED found that the advertised comparison could never request another page. A separate mobile RED showed the range and paging controls outside the 390-pixel viewport after keyboard activation. The final focused Cucumber run passed one scenario and nine reported steps. The build staged 20 verified frontend resources. Vitest passed 392 tests in 41 files. Structurizr exported the updated application and router descriptions with the existing default theme warning.

The final affected Maven reactor passed 58 acceptance cases in 10 suites across 27 modules. These include 47 architecture cases and the existing commit inspection, Branches comparison, patch recovery, review opening and reviewer assignment regressions. The executable JAR has SHA-256 `66cda4798b6f521b3499c5aabd1a5d0e4f590b21fc311df8a33c92993dbafda3`. Its 20 frontend resources match the build byte for byte. An isolated no-login installation received the comparison history via native Git push. Chromium 151.0.7922.34 and Firefox 148.0.2 verified keyboard focus and visible paging, browser history, the first-page link from an unavailable page and exact reload after a second push at 1440 and 390 CSS pixels. [Desktop Firefox](repository-revision-comparison/commit-pages-desktop.png), [mobile Chromium](repository-revision-comparison/commit-pages-mobile.png).

```sh
run=$(cat target/web151-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb151AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
runners=ReqWeb151AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb050AcceptanceTest,ReqWeb063AcceptanceTest,ReqWeb030AcceptanceTest,ReqArch001AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/final-package/tmp" python3 "$run/final-package/probe.py"
git diff --check
```

| Verification log | SHA-256 |
| --- | --- |
| `red.log` | `b45d0f524c32bdb26ad8600608319e707c387b80a6c7ca8db2a90af517a7041c` |
| `mobile-red.log` | `eac31eb6a62d2d95064ff0027ab5c9a61b40487dbd7ba47ea28ecac973847031` |
| `final-focused.log` | `023f9946e7621ec6ecd5927ba672b3582dd22d4d5e950d0405d4b04f914c2a7d` |
| `final-reactor.log` | `1cf38250fc3dac4bec48e014b0cd38c09564d5c9cc7986ca25fbf0b3b2bed331` |
| `final-frontend.log` | `4a6e9df59de369b39be45ee5926a1fef3a2dbff3b8b3e85d0df7223000f1a6a1` |
| Packaged browser `run.log` | `3d996aec7e511150fb698c478a44f05c02c521b5515135cdd4def9c19a3c4b86` |
| Structurizr `workspace.json` | `303ca2a722f85cb3eafa4b060bfc91845653cda39be53f65f53d32794d1bf293` |

## Page through changed files

**Next files** and **Previous files** preserve the Base, Head, method and current commit page while changing the file window. At most 32 paths and their bounded patches are rendered at a time. Keyboard activation brings the heading, range and paging controls into view. The browser restores both page positions after a branch advances. A typed storage outage repeats the same selection through **Try again** with current repository READ.

`ComparisonFilePage` is a bounded application read value with positions from 1 through 128. `ComparedFiles` is a request-scoped projection of the selected window and the number of paths observed in Git tree order. Git Repository is authoritative for the two immutable trees, and the application verifies the returned page positions with the exact repository and pair. The scan walks at most 4,096 entries, with existing depth, path and tree-object limits. It renders blob patches in the requested window. Complete download uses the entire admitted change set. The page advertises forward navigation only when another path was observed. An exhausted budget shows the bounded range without a total, while a comparison without an effective diff base also omits the total. Downloads still require one complete, supported patch for the entire comparison. Single-commit inspection and pull request preview keep their existing bounded views.

The initial RED found that the advertised comparison did not allow a file page. The final focused run passed both comparison stories in the Maven reactor. The new scenario compares the ordered paths and unchanged commit page against native Git for both methods. It covers 70 changes, including a file replaced by a directory and a binary row. It visits a tree with more than 4,100 entries and verifies that the browser explains the limit without offering a partial download. Other checks cover unavailable and malformed pages, branch movement, keyboard navigation, exact storage retry and revocation. The architecture story rejects a returned file page that differs from the requested page.

The executable JAR with SHA-256 `3f513a35f293f9ef33ded71edc4c13e89e149d5f99941f6fba9ebc63bf210611` contained 20 frontend resources matching the build. An isolated no-login installation received 70 changed paths through native Git push. Chromium 151.0.7922.34 and Firefox 148.0.2 verified the ordered paths, immediate keyboard visibility, browser Back, the link from an unavailable file page, and exact restoration after a second push at widths of 1440 and 390 CSS pixels. Vitest passed 397 tests in 41 files. Structurizr exported the C4 descriptions with the existing default theme warning. [Desktop Firefox](repository-revision-comparison/file-pages-desktop.png), [mobile Chromium](repository-revision-comparison/file-pages-mobile.png).

The affected Maven reactor for changed-file paging passed 65 acceptance cases in 17 suites across 27 modules, including 47 architecture cases and the shared commit inspection, patch download, rename, comparison, and review regressions.

```sh
run=$(cat target/web152-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb152AcceptanceTest,ReqWeb037AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/package/tmp" python3 "$run/package/probe.py"
git diff --check
```

| Verification log | SHA-256 |
| --- | --- |
| `red.log` | `231205b45a5c40bb291f0bd72457ee1b3e71527178011041e6526b9702ff17e5` |
| `final-focused.log` | `dc18fef12606dc5981fb94bb85176f8f9a74d2cfa299852e7a80bb44087c102d` |
| `final-reactor.log` | `c2178c952db7309665d563b27e374227ffe9ca0e4b41d834d040cc27ad00fc05` |
| `frontend.log` | `e2efeb048a3504b6a08f73bb31e8e40aed22daa18646c08ff9ca39ca1e3110ce` |
| Packaged browser `run.log` | `cbf4269c6d6f8350cb4ce0b69b43b4042179b2dc58c88c3433da6349088631a6` |
| Structurizr `workspace.json` | `0728c416a7197ba0e5c8a38f5348b46419f4eb519f36a62052ba9cfbcad97961` |

## Download a comparison with binary changes

Choose **Download diff** for a complete comparison. **Between tips** uses the selected Base. **Since common ancestor** uses the unique or explicitly selected best common ancestor shown above the changes. The patch can recreate Head from that effective base and can be reversed. The address preserves the captured IDs after the branch advances.

Git Repository owns the tree delta and the request-scoped patch projection. Its identity is the stable repository and the exact comparison pair and method. The existing application checks repository READ before accessing Git. The hosted reader uses exact blob IDs and file modes. For a binary entry it writes the compressed forward and reverse literals with Git's base-85 framing. A file-type change is represented as a deletion and addition. Each blob side is bounded at 64 KiB, and the entire encoded patch, including headers, is bounded at 128 KiB. Web Experience saves the immutable result already admitted by the application. Single-commit inspection and the review preview retain their existing attachment behavior. [Git binary diff emission](https://github.com/git/git/blob/master/diff.c), [Git base-85 framing](https://github.com/git/git/blob/master/base85.c).

The initial RED found no applicable download for a complete mixed comparison. The focused scenario applies and reverses the patch with native `git apply --index` for both methods and compares `git write-tree` with the captured tree IDs. It covers binary additions, modifications, deletions, an executable change, a regular file replaced by a symlink, a Unicode path, invalid UTF-8 and a changed README. A 65,537-byte blob and two 60 KiB incompressible sides demonstrate that an out-of-budget patch is withheld in full. The Chromium journey downloads the exact bytes after a branch moves and checks that fresh read revocation removes the comparison.

The executable JAR with SHA-256 `80199db1461be36716fa99f537a25383f2d16c3496a8d3b442f5b2f4881f0d84` contains 20 frontend resources that match the build. An isolated no-login installation received the mixed comparison and a later ref update through native Git push. Chromium 151.0.7922.34 and Firefox 148.0.2 downloaded the patch by keyboard at 1440 and 390 CSS pixels. Each download matched the authorized response byte for byte. Applying each downloaded file recreated the captured head tree, and reversing it restored the effective base. Vitest passed 397 tests in 41 files. The C4 workspace exported with the existing default theme warning. [Desktop Firefox](repository-revision-comparison/binary-patch-desktop.png), [mobile Chromium](repository-revision-comparison/binary-patch-mobile.png).

The final affected Maven reactor passed 66 acceptance cases in 18 suites across 27 modules. The run includes the 47 architecture cases and regressions for comparison pages, review, ordinary Git patches and single-commit attachments. Cross-fork comparison remains open in ORV-023.

```sh
run=$(cat target/web153-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb153AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/package/tmp" python3 "$run/package/probe.py"
git diff --check
```

| Verification log | SHA-256 |
| --- | --- |
| `red.log` | `86fd5d8bb331e097eae810725bd93db5831569ca3fb870991a78233ae63758d8` |
| `focused.log` | `16066306b0bc00ec2c50bf28481c1a7d347cbe40040bbdbb2350697d47e8988c` |
| `final-reactor.log` | `70b9f8f464e6d8409e3c03bfee21e1fd86183513bca1bd74a7ff90f9a12dd407` |
| `frontend.log` | `d884a4a70c25f164d85cd37d063658cf85d6612b86b32df7c6c34e350df6b733` |
| Packaged browser `run.log` | `af09e563d6fc02cecb850cd58a52a1e73725237b33419cb7d6dfcba7cae35e08` |
| Structurizr `workspace.json` | `5c291dc1718c6ce233cbcd67ab11f54d944f457083f9f6b77cb6f525e2d00221` |

## Download the whole comparison from any file page

**Download diff** returns the complete patch for the pinned pair and method from any changed-file page, including when the commit list is paged independently. The patch compares the chosen Base with Head for **Between tips** and the effective merge base with Head for **Since common ancestor**. [Git diff](https://git-scm.com/docs/git-diff).

Git Repository captures the full changed-path set under the existing tree budget and renders the selected 32-path window. Its download writer processes one change at a time, reuses the bounded binary and text serializers, and stops when the 128 KiB output limit is exceeded. A traversal that did not finish, a path that cannot be represented losslessly, or a file anywhere in the comparison that cannot be serialized withholds the whole patch. The selected window remains available when an off-page blob cannot be read. The comparison is an immutable request projection under current repository READ. Code Review continues to resolve original anchors against its exact recorded file window. [Comparison selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) · [Tree window](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java) · [Bounded patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java).

The meaningful RED reached the 70-file comparison and found no download on the first page. The corrected `REQ-WEB-152` scenario checks all three file windows for both methods. Git applies the returned text-and-binary patch to the index and matches the exact Head tree, including the replacement of a file by a directory. Applying the patch in reverse restores the effective base. The browser downloads the same bytes from page two after the branch advances. The tree-limit and READ-revocation assertions still require the download to be withheld. [Executable story](../../src/test/resources/features/repository-revision-comparison.feature) · [Git apply](https://git-scm.com/docs/git-apply).

The executable JAR embeds 20 frontend resources matching the build. Firefox desktop and Chromium mobile download identical bytes from the continued page after a native SSH push advances the live branch. Git independently verifies both methods. An oversized blob beyond the visible window and a separate serialization overflow each withhold the whole download on all three pages. The 32-path windows and exact totals remain available in both cases.

The focused Maven run passed four Cucumber cases. The final affected reactor passed 27 modules and 65 selected Cucumber cases, including 49 architecture cases and the existing review location and patch recovery stories. All 420 frontend tests passed. Structurizr exported the updated hosted-read component with its existing hosted-theme warning.

```sh
run=$(cat target/comparison-full-patch-location)
bash "$run/verify.sh" red ReqWeb152AcceptanceTest
bash "$run/verify.sh" focused ReqWeb152AcceptanceTest,ReqWeb153AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb165AcceptanceTest
bash "$run/verify.sh" final-reactor "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
python3 "$run/package/probe.py"
git diff --check
```

| Whole comparison download evidence | SHA-256 |
| --- | --- |
| `red.log` | `e4453d7997b3c42514a73ac8e509dbd42509c74900240bed6e2a47acb32e89ab` |
| `focused.log` | `b26b6bf9fff640911f2eebbebbb6ab76d95000bdb4029287d0a3fe546c46e053` |
| `final-reactor.log` | `aa0567903e7d4d69eb3073d6fd803e007c5c98270671ed976a1fead9c3f8a520` |
| `frontend.log` | `e5efae8f69fd80f97b74b7edd639c2eb6403f6f24054944da04b3f688565a51f` |
| `package/final-jar.log` | `f209f66d471340d0cbf4fc1c4f8970b9cc0c1e542a469242f624cacbfe2c0b74` |
| `feature-inventory.log` | `df297a49e420c0eecde88c3bb74c687a9df8c1dbdb2b467931586f098f679336` |
| `c4-json/workspace.json` | `2f3e7710c32c8595c7f6d517eb81c8545055875f20bf48be38bc6a64a00b6866` |
| Executable JAR | `70a8995d45f41f277eb7a853963d5eeb51217e5db8abe494ac0950c0a0dd7b37` |

## Group renames before paging

`REQ-WEB-167` is **implemented-and-validated** in the no-login development web.

**Changed files** shows a detected rename once, with the old and new paths. The destination determines its place in Git path order. The count, page boundaries and complete download use the same ordered comparison at both pinned object IDs. When rename detection is limited, Compare shows the individual paths and explains the fallback. A complete fallback still offers a lossless Git patch within the ordinary download bounds.

The Git Repository bounded context owns this read. The authoritative inputs are the effective base and head trees in the stable repository, after current repository read admission. The comparison file row and its containing page are ephemeral read projections. The source and destination are exact paths scoped to the old and new trees. The projection lives for the request and carries both sides together across preview and download. Code Review owns the recorded discussion and its exact opening anchor. Its Git application contract locates the current row on the correct side of the grouped window. The anti-corruption translation produces a link only when the mapped line is still an addition or removal in that window. A pure rename can make an opening added or removed line outdated in Compare while the recorded discussion remains readable.

The hosted reader keeps the 4,096-entry tree traversal, 32-change page, 64 KiB content inspection and 128 KiB serialized patch bounds. Rename detection requires a complete scan with exact paths and at most 128 additions and deletions combined. The shared JGit detector uses the same 60 percent threshold as commit inspection. Exact binary renames use their Git object identity. JGit skips binary-content similarity. Where JGit matches an edited file that Compare treats as binary because of its encoding, the download carries both path headers and forward and reverse Git binary literals. The CLI exposes configurable similarity and copy detection options. [Git diff options](https://git-scm.com/docs/git-diff).

The acceptance fixture has 31 ordinary modifications, an exact binary rename, an edited non-UTF-8 rename and an edited text rename across two pages. Native `git diff --name-status -M60%` confirms the ordered paths and pairings. For **Between tips** and **Since common ancestor**, `git apply --index` builds the exact head tree and `git apply --index --reverse` restores the effective base tree. A second comparison exceeds the rename candidate budget and agrees with the individual path list from `git diff --no-renames`. The complete patch in this fallback also applies and reverses. Chromium verifies keyboard paging, both displayed paths, the exact restored file page after branch movement and the fallback notice.

The refreshed `REQ-WEB-164` fixture moves a discussion's containing window from raw page 2 to grouped page 1. It verifies the page for both the opening pair and the advanced source, follows the link by keyboard and retains the recorded anchor. It also records a discussion on the raw added side of a pure rename and checks the resulting outdated state. `REQ-WEB-165` continues to validate a unique rename between observed revisions and ambiguity when a source has competing destinations.

Saved addresses for the old standalone Compare can display a different file window after upgrading because grouped renames affect the page positions. Recorded discussion links continue to use the review and comment IDs. Cross-fork Compare remains a roadmap gap governed by the fork relationship and read authorization in both repositories.

The initial RED reproduced separate rename paths and a stale review page. Further checks reproduced the unavailable patch for an edited non-UTF-8 rename and the incomplete binary marker on an exact rename. The final focused proof covers `REQ-WEB-102`, `REQ-WEB-164`, `REQ-WEB-165` and `REQ-WEB-167`. The executable JAR repeats the compare from a repository populated over SSH with strict host checking. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels save the same complete patch from page 2 and show the fallback after the rename budget is exceeded.

```bash
run=$(cat target/compare-renames-location)
export TMPDIR="$(cat "$run/chromium-disk-location")"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" red ReqWeb164AcceptanceTest,ReqWeb167AcceptanceTest
bash "$run/verify.sh" edited-binary-red ReqWeb167AcceptanceTest
bash "$run/verify.sh" focused-green ReqWeb164AcceptanceTest,ReqWeb165AcceptanceTest,ReqWeb167AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb102AcceptanceTest,ReqWeb164AcceptanceTest,ReqWeb165AcceptanceTest,ReqWeb167AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
git diff --check
```

The affected Maven reactor passed 67 Cucumber scenarios in 17 suites across 27 modules, including all 49 architecture scenarios. The frontend passed all 420 tests. The Gherkin parser reported 311 unique requirements and 451 concrete cases. Structurizr exported the workspace JSON.

| Rename verification evidence | SHA-256 |
| --- | --- |
| `red.log` | `d96cde955cabc45e55098a261eb7dad0dbdf5a54cd5a8ac8d30a98f6992ad8aa` |
| `edited-binary-red.log` | `0d39500305b5d9613c4ecafa7548b5d0dc0011533ee539e95bea5b0d19540436` |
| `focused-green.log` | `bf2eecfd4ff571bce68351ff966e1008abf648db57da81b338781f7f7dc6194c` |
| `final-focused.log` | `b1e7b1ef32b49f1611e46775fd45119c7e606290a14b8209e443ea6ace05af0a` |
| `final-reactor.log` | `f453f6eacba8074e3526c60273370a938a560427120499019172f21401d963a8` |
| `frontend.log` | `b4cb08f1df2abf1973fff2122e9d0cd612bdb9273b26a3e9bc35fabb6b3510e7` |
| `package/final-jar.log` | `b56f8287a71a58a49797eff5ad178b39a0a9cd182c85f294d9edf4f05fabaecb` |
| `feature-inventory.log` | `2896dad6077a802980df64f7cad6c10d63657434e764393d9723d185e74fe452` |
| `c4-json/workspace.json` | `e116f6eab46429824e742d0c3fbca8d20f59548c7a2dd4eebc3888ad1620efd8` |
| Executable JAR | `90a3090c183cbf6532de8bbc24308c105e74e345d3382926fc33edbfbbd7acf7` |

## Inspect copies in Compare

Open **Compare revisions**, select both commits and enable **Detect copies**. A copied row shows the source from the effective base tree and the destination from the head tree. The source keeps its own row if it changed. This mode searches the changed source paths. The all-source option can also match an unchanged source. The comparison link carries the selected option and both independent page positions. Native `git diff -C60%` defines these pairings and scores. [Git diff-tree documentation](https://git-scm.com/docs/git-diff-tree).

Git Repository owns this read after current repository authorization. Copy detection is an optional query value for the ordered immutable comparison. `PathOrigin` is a read value scoped to one rename or copy row, identified by its exact base-tree path within the selected trees. The selected row carries a distinct destination and a Git similarity from 0 to 100. The value exists only in the read projection. The application rejects a response for a different copy selection. Code Review continues to use its own recorded anchors and links to the regular Compare view.

The hosted adapter requires a complete, losslessly decoded tree scan with at most 128 changes for copy detection when both an addition and a possible source are present. A private bare scratch repository supplies isolated Git config. The process reads the admitted object directory and emits NUL-delimited rename and copy pairs. It runs on the bounded hosted scheduler with process limits of 512 MiB address space, four CPU seconds, six seconds on the wait and 2 MiB output. The adapter checks source and destination paths against the captured trees before rendering the selected window. The existing blob and patch bounds apply to previews and downloads. A limited read falls back to the regular comparison and displays a notice.

`Download diff` uses the regular patch in both modes. A native Git experiment with a copied file and a separately modified source applies the `-C` patch forward but reports that the source already exists in the index when applying it in reverse. The reversible download preserves the complete set of changes and expresses a copied destination as an addition in the tested comparison.

The acceptance fixture spans two file pages and contains an exact copy, an edited copy, a binary rename, a changed source and an addition with only an unchanged matching source. The test compares the ordered rows and similarity scores with native Git for both methods. It applies and reverses the same download to obtain the exact trees. Chromium verifies keyboard selection, pagination, reload after branch movement, the limit notice and current READ revocation.

```bash
run=$(cat target/compare-copies-location)
export TMPDIR="$(cat "$run/chromium-disk-location")"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" red ReqWeb168AcceptanceTest
bash "$run/verify.sh" focused-green ReqWeb168AcceptanceTest
bash "$run/verify.sh" final-focused ReqArch001AcceptanceTest,ReqWeb168AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
git diff --check
```

The initial RED reached the authorized comparison and showed that the copy selection had no effect. The focused GREEN verified the copy view, and the final focused run added the architecture suite and a simultaneous native Git rename. The executable JAR embedded all 20 frontend resources and served a repository populated over SSH with strict host verification. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels restored the pinned option on page 2, downloaded the reversible patch and showed the copy limit notice.

The affected Maven reactor passed 75 Cucumber scenarios in 23 suites across 27 modules, including all 49 architecture scenarios and the shared native Git blame and recovery regressions. All 421 frontend tests passed. The Gherkin parser reported 312 unique requirements and 452 concrete cases. Structurizr exported the workspace JSON.

| Copy verification evidence | SHA-256 |
| --- | --- |
| `red.log` | `7a5152888f6aa685e3825f49c1a94af08ed546674702e8320df8f9019af2b457` |
| `focused-green.log` | `b1388af1a111e02f32d5d9e8fbdb91b620c733c0179aec8b30f6eea71ee5a1c3` |
| `final-focused.log` | `874fb6c310d2711a2988e66ad6397c0104be4244f8216ad0e6545efb8cbefa66` |
| `final-reactor.log` | `03eda10c690e559caae5b1061cf573ba03fc2331169b8410e1d1813864d8b3f5` |
| `frontend.log` | `ee54fdfbd211b52315ea022a2bfd963ec98dca40831778e2dc6a8155b5f87b60` |
| `native-copy-reverse.log` | `51690b84c7f4f60a06ea69892d541d81bd2af8f68f130c6d69c2a2848a9bc49d` |
| `package/final-jar.log` | `70420af22f550a3ccc1e0c8eb631d6a74e869919256f95296e237e157c98c89d` |
| `feature-inventory.log` | `91fb1360638fdfa2506a26f7a7a470a37e5e1e0f526c78ca010893d7e9ead350` |
| `c4-json/workspace.json` | `4325193ecc8ae4905990b94c44eb71fbe7bd62ec3c0e70a9767465b41d0ca354` |
| Executable JAR | `0510ddb2d35460e3a6182e70885fbc249ae7762d779f2380db1c56d16a222137` |

The paged download also includes recorded submodule reference changes. The browser keeps the exact object IDs in the selected file window, and Git applies the complete patch to the superproject index. [Submodule comparison and attachment evidence](repository-commit-inspection.md#compare-and-download-submodule-changes).

## Open an exact file version

**View base version** opens an entry from the effective comparison base. **View source version** opens the captured head entry. A detected rename uses its original path on the base side. Back restores the file window and comparison method. [Native Git and browser evidence](repository-commit-inspection.md#open-file-versions-from-commit-and-compare).

## Follow a line from Split Compare

Choose **Split** under **Changed files** to see Base or Merge base on the left and Head on the right. Selecting a numbered line opens the recorded ordinary file and highlights the line. A renamed file's left link uses its original path. Back, reload and file or commit pagination preserve the layout and the captured comparison. **Unified** removes only the layout suffix. Commit Split also uses the same line links for its selected parent and commit.

The Git Repository bounded context owns the edits and source coordinates. The effective base and head trees, scoped by the authorized stable repository ID, are authoritative. The existing immutable `NumberedDiffHunk` and `NumberedDiffLine` records are request-scoped projections with no independent identity or persistence. Hunk coordinates are scoped to a changed path and its two tree entries. The hosted Git adapter captures them from the same bounded edit list that produces the unified patch. The application returns them through the existing authorized comparison read. Web Experience owns the canonical layout address and builds source-line destinations from validated file-version relations. The exact blob read rechecks current Catalog READ.

The page can include at most 2,048 numbered diff lines. A text patch that exceeds the remaining numbered-line budget uses its unified preview. A line number is actionable only when that side has a verified ordinary-file relation. The existing page and patch byte limits still apply.

`REQ-WEB-181` is implemented-and-validated for the no-login development web. The meaningful RED reached the real Git fixture and failed because Compare omitted the numbered hunk. GREEN uses native `git diff -M` to confirm the ranges and `git show` to confirm the rendered source coordinates. The no-login journey uses a rename containing spaces, a hash and a Unicode letter on the second file page. It follows the old and new numbers by keyboard, checks current-line highlighting, restores Split through Back, reload and file pagination, and confirms the unified fallback for a 2,049-line addition. It also checks the direct comparison's target-only deleted line and the absence of a source-line link on the symbolic-link side.

The verification used Git 2.56.1 and Java 21.0.11.

```bash
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb181AcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb180AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb151AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb153AcceptanceTest,ReqWeb167AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb179AcceptanceTest,ReqWeb180AcceptanceTest,ReqWeb181AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
git diff --check
```

The Maven runner sets `CHROME_BIN` to the installed Chromium binary and uses an isolated temporary directory. The affected reactor passes 68 selected scenarios, including all 51 DDD architecture scenarios. Vitest passes 429 tests. The isolated executable probe matches all 20 packaged frontend resources and opens both exact lines through Firefox at 1,440px and Chromium at 390px after native SSH pushes move both branches. The generated C4 workspace exports to JSON. [Canonical feature](../../src/test/resources/features/repository-revision-comparison.feature) and [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb181AcceptanceTest.java).

The tested executable SHA-256 is `f52c18b7a72618f3c72cafa667873e588dbeb33823f83f5d2ae637a7664eab38`. The Cucumber logs contain SSH fixture shutdown diagnostics about owner-only file modes, also seen before the change. The isolated packaged SSH run stops without that diagnostic.

## Compare a file or folder

Enter a path relative to the repository root under **Path (optional)**. Use the exact spelling, for example `src/main` or `docs/[release] # ü.md`. Use a forward slash between components and omit a leading or trailing slash. An empty field compares the whole repository. A folder matches itself and the paths beneath it. The commit history panes still describe the captured pair.

Git Repository owns the path membership of the two immutable trees, already scoped by a stable repository ID and current Catalog READ. `ComparisonPath` is an application value identified by its exact repository-relative spelling. It admits at most 1,024 UTF-8 bytes and uses the existing openable-path syntax. It exists for one comparison read and has no persistence. Web Experience projects that selection into the address. Stable Repository Browsing and the browser both reject a reply bound to a different path.

The Git tree walk applies the scope before pairing candidates or assigning file pages. For example, selecting the original path of a rename shows a deletion when the destination falls outside the scope. Optional copy detection receives the identical literal scope through native Git. Every populated page offers the same bounded patch for the full scoped result. An empty scope has no downloadable patch. The captured pair and current read budgets continue to govern the comparison.

`REQ-WEB-182` is implemented-and-validated for the no-login development web. The RED reached Git and failed because the comparison omitted the path. The canonical story checks the file list against `git --literal-pathspecs diff`, both effective bases across a scoped rename, an actual copy with an in-scope source, a competing copy with a source outside the scope, a bracketed Unicode filename, an absent path and current READ denial. Native `git apply --cached` reconstructs the selected directory from the complete attachment on each page, and reversing the patch restores the base tree. The browser submits the scope and restores it through paging, reload and Back after the branch moves.

The Maven checks used Java 21.0.11, Git 2.56.1 and isolated Chromium and JVM temporary directories.

```bash
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb182AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb168AcceptanceTest,ReqWeb182AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb101AcceptanceTest,ReqWeb102AcceptanceTest,ReqWeb103AcceptanceTest,ReqWeb151AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb153AcceptanceTest,ReqWeb167AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb177AcceptanceTest,ReqWeb179AcceptanceTest,ReqWeb180AcceptanceTest,ReqWeb181AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb182AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
git diff --check
```

The final affected reactor passes 73 selected scenarios, including all 51 DDD architecture scenarios. The frontend passes 433 tests. C4 exports to JSON. The development browser regression preserves the keyboard order from Comparison method to Detect copies.

The isolated executable probe validates SHA-256 `6f225cd086c65dd8499bc39976fe905b1ef3ad5fa269430b4fcba883841061c8`. It clones and pushes over native SSH, compares the two pages with Git, matches all 20 packaged frontend resources, and checks scoped navigation and actual downloaded UTF-8 patch bytes in Firefox desktop and Chromium mobile. Firefox Back and Forward run before reloading because a minimal HTML history probe reproduced an extra history entry from Playwright's reload command for that browser setup. The packaged test verifies the reloaded second page separately. The Cucumber SSH fixtures still log the pre-existing owner-only shutdown diagnostic.

[Canonical feature](../../src/test/resources/features/repository-revision-comparison.feature) and [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb182AcceptanceTest.java).

The path selection runs through the existing bounded repositories and comparison port. [Application value and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [comparison tree page](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [native copy scope](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeComparisonCopies.java), [HAL adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [canonical address](../../graphical-web-frontend/src/app/route-codec.js), [browser form](../../graphical-web-frontend/src/app/views/repositories.js), and [native Git acceptance journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DiffFileVersionsJourney.java).

## Implementation paths

- [Stable application read](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java) and [immutable projections](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java)
- [Bounded Git graph and patch download](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) and [shared tree comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- [HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [advertised relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [LOCAL](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) and [development access](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- [Route codec](../../graphical-web-frontend/src/app/route-codec.js), [browser navigation](../../graphical-web-frontend/src/app/router.js) and [comparison form and result](../../graphical-web-frontend/src/app/views/repositories.js)
- [Canonical comparison feature](../../src/test/resources/features/repository-revision-comparison.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb151AcceptanceTest.java), [browser and HTTP fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [DDD boundary regression](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- [Changed-file traversal](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java) and [changed-file acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb152AcceptanceTest.java)
- [Binary literal writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitBinaryPatch.java), [comparison patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java) and [binary comparison acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb153AcceptanceTest.java)
- [Live review Git application contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedCommitComparison.java), [Code Review translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/HostedReviewLineMapping.java) and [rename acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb167AcceptanceTest.java)
- [Native copy read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeComparisonCopies.java), [shared process bounds](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java) and [copy acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb168AcceptanceTest.java)

## Ignore whitespace in Compare

`REQ-WEB-217` is `implemented-and-validated` in the acknowledged single-operator development web. Select **Ignore whitespace** and run Compare. The captured link preserves the ordered commit IDs, method and whitespace choice. The changed-file list still identifies all recorded tree changes. A text file whose differences consist only of whitespace shows **Only whitespace changed**. The complete download represents the exact changes, including whitespace, and can reconstruct the selected Git tree. [Git whitespace comparison](https://git-scm.com/docs/git-diff#Documentation/git-diff.txt---ignore-all-space).

Git Repository owns the read projection and its comparison bounds. The existing stable-UUID application boundary verifies current repository READ and checks the whitespace option together with the pair, effective base, method, path and page positions before publishing the result. The hosted reader uses the existing bounded histogram diff and its whitespace-insensitive line comparator for the selected view. This keeps the existing rendering and line coordinates for real changes. File identity, rename and copy candidates, and the complete patch use the original tree entries. The exact patch keeps the existing size and availability rules. The HTTP adapter accepts one explicit `whitespace=ignore-all` value. The browser carries that value in its shareable route and rejects a response for a different selection.

The semantic RED reached the API with a native Git fixture and failed because the requested whitespace view was absent. The passing story exercises indentation and spacing, a missing final newline, a genuine content edit and an added blank line, and checks the line counts against native `git diff -w --numstat`. It checks a literal path in a merge-base comparison, rejects duplicate and invalid options, and checks current READ revocation. A keyboard-driven mobile browser submits the option, reloads it after a native ref moves and returns to the ordinary exact view with Back. The route codec also exercises the option alongside copy detection, Split, both page positions and a Unicode path.

The affected reactor passed 67 Cucumber scenarios and 437 steps across 27 Maven projects, including stable repository browsing, changed-file pages, split rendering, scope, renames, copy detection and binary patch downloads. The final promoted story and the patch retry and reference suites passed five additional executions and 42 steps. The frontend passed 452 tests across 46 files. Structurizr exported the updated C4 workspace. A separate executable probe used Git 2.56.1 and two Java 21 processes to confirm the same filtered counts, byte-identical complete differences, and the exact base and head trees after reverse and forward application to a temporary native index. The tested executable SHA-256 is `6e89a24df1067e6620977623b08f6d64a176473a5a8f776db26751f75ca17ba0`.

```bash
run=$(cat target/repository-compare-whitespace-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" promoted ReqWeb217AcceptanceTest,PatchReadRecoveryAcceptanceTest,PatchReadReferenceAcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- Application · [Hosted repository read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [comparison read projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java).
- Infrastructure · [Hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [revision comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [text comparator and exact patch](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java).
- HTTP and browser · [HAL discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP comparison](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [Compare view](../../graphical-web-frontend/src/app/views/repositories.js), [stylesheet](../../graphical-web-frontend/style.css), [route codec tests](../../graphical-web-frontend/src/app/route-codec.test.js) and [router tests](../../graphical-web-frontend/src/app/router-canonical-navigation.test.js).
- Acceptance · [Gherkin](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb217AcceptanceTest.java), [browser and Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [controlled read boundary](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- Documentation · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc) and [Gherkin inventory](../../src/test/resources/features/README.md).

## Find copies from unchanged files

`REQ-WEB-219` is `implemented-and-validated` for the **Include unchanged copy sources** option in Compare for the acknowledged single-operator development web. Enable **Detect copies** to reveal the option. With both selections active, Compare calls native Git with `-C60% --find-copies-harder` against the captured trees. The changed-source mode still uses `-C60%`. A copy row identifies its exact source in the effective base, the destination in the head tree and the Git similarity. The shareable address retains the selection, literal path and file page. [Native Git copy detection](https://git-scm.com/docs/git-diff#Documentation/git-diff.txt---find-copies-harder).

Git Repository owns the read projection. The request-scoped copy mode selects off, changed sources or all sources in the selected Git scope. Stable Repository Browsing checks the mode along with the authorized repository UUID, effective base, head and page positions before returning the projection. The hosted adapter preflights up to 128 scoped base entries with the existing tree traversal and depth bounds. It validates an unchanged source's exact path, mode and object ID in both captured trees. Native Git runs on the bounded hosted scheduler with isolated config and the existing process limits. A scan or copy assessment that reaches its limit returns the regular comparison and a limit notice. The complete patch uses the original changes, including the addition of a copied file, so it can be applied and reversed.

The semantic RED reached the API after native Git found an unchanged copy and failed because the server rejected the all-source option. The final story compares both methods against native Git, including an exact copy from an unchanged source and an edited copy in a literal directory scope with only one addition. It follows the unchanged base entry, applies and reverses the complete patch, restores the keyboard-selected copy mode on mobile page two after branch movement and reload, and verifies the source budget notice and READ revocation. The route round trip also combines the all-source mode with a Unicode path, Split, whitespace and both page positions. An ordinary-comparison regression caught an extra options row affecting mobile paging. The new control is displayed after the user enables copy detection.

The final affected reactor passed 73 Cucumber scenarios and 491 steps across 27 Maven projects, including the DDD read boundary, ordinary and copy comparisons, paging, diff attributes, and recovery. The frontend passed 452 tests across 46 files. Structurizr exported the C4 workspace. Two separate Java 21 processes used the same packaged executable and Git 2.56.1 to verify the Git pairs, exact base source links and content, and complete patch reconstruction in both directions. The tested executable SHA-256 is `334ac7317430f682a1732d23fc95d4612fe2ff0cfcc453fe3199b3a63fa9d983`.

```bash
run=$(cat target/repository-unchanged-copies-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" layout-green ReqWeb152AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb219AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- Application · [Comparison copy mode and read projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java) and [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java).
- Infrastructure · [native copy detection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeComparisonCopies.java), [copy source validation](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [revision comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) and [hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).
- HTTP and browser · [comparison REST handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [Compare view](../../graphical-web-frontend/src/app/views/repositories.js), [stylesheet](../../graphical-web-frontend/style.css) and [route codec tests](../../graphical-web-frontend/src/app/route-codec.test.js).
- Acceptance · [Gherkin](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb219AcceptanceTest.java), [browser and Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [controlled read boundary](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).
- Documentation · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc) and [Gherkin inventory](../../src/test/resources/features/README.md).

## Read more context in a pinned revision comparison

`REQ-WEB-263` is `implemented-and-validated` in the acknowledged no-login development web. **Show more context** expands the text diff from three to ten unchanged lines before and after each hunk where those lines exist. **Show less context** restores the ordinary view. The address keeps the two captured commits, comparison method, path scope, copy and whitespace choices, both pages and the Split layout. Split links an expanded line to its captured side, including the original path of a rename.

Git Repository owns the ordered pair, graph observation and scoped comparison. `RevisionComparisonQuery` is an immutable read selection scoped to a single authorized repository request. It binds both commit IDs, the chosen method, the file and commit windows, scope and display modes. It has no independent identity, persistence or lifecycle. The bounded context is the same three- or ten-line value used by commit detail. Stable Repository Browsing obtains current Namespace Catalog READ and validates the effective base and the returned selection. The hosted adapter formats the displayed context from the existing edit list. When the expanded window reaches its text limit, the complete patch can still fit because it uses the ordinary exact comparison and its independent output budget. The base and scope for the attachment continue to follow the chosen comparison method.

The semantic RED reached the authorized comparison and failed on the missing ten-line selection. The focused GREEN passed 79 scenarios and 351 steps, including 78 architecture scenarios. The Cucumber story compares native `git diff --histogram -C60% -w -U3` and `-U10` on the same rename for both effective bases. It verifies captured context line links with the keyboard after ref movement, scoped download equivalence, invalid selections and current READ. An independent fixture changes one line in each of 32 files. The ten-line rendering reaches the text limit, while Git applies and reverses the same complete attachment as the ordinary display. The first selected reactor found an assertion using the previous HAL template. Both pagination tests now verify the expanded advertised contract. The first paging repeat exposed a mobile pointer navigation failure after the file page recovered from a temporary error. Placing the context control after the paging links restored that journey. The focused repeat passed both pagination scenarios and the new context scenario.

The final Java 21 reactor passed 121 Cucumber scenarios and 847 steps across 42 suites, including all 78 architecture scenarios and the recorded pull request diff, file version and inline discussion regressions.

The executable JAR with SHA-256 `5726ba9bd98844bf928fa7e6dcc660c53ff3d0d5f45e25d6ffbc5491c222c518` matched all 21 production frontend resources. Chromium at 390 pixels and Firefox at 1440 pixels verified native expanded context, keyboard navigation to the pinned source line, return to the same page, and the browser-saved reversible attachment. The packaged byte-limit fixture verified complete downloads when expanded text reached its limit. `git fsck --strict --no-dangling` passed on the copied Git repository. Vitest passed 508 tests and the visual preview build passed. The official Gherkin inventory reported 407 requirements and 576 concrete cases. Structurizr exported the C4 model with the existing hosted theme warning. The verification covers the loopback development installation.

| Local verification log | SHA-256 |
| --- | --- |
| `semantic-red.log` | `babbcb34f68c73fcc809a50075c53ce6ec90f306be267feb85b1c64b6d2e4679` |
| `narrow-green.log` | `ba8c2b011f1f6ca867e4604a849cbacf49948e8d1c0298c794ae9b604201e1f7` |
| `affected-reactor.log` | `2465ef2f17a83d035a8ce667c7c0ee1bc9161f8a17b8d7d3bf49339d549be999` |
| `paging-regression.log` | `88b2ca1e5447ddc5ba17f12a0c63efecf5eefd3a9c8dceb6397ec69d8948887a` |
| `paging-final.log` | `d21cd9d9a229a60f6306b4ba0ea0c09321a41f35cf2a397ad72b11b4b6120d50` |
| `affected-reactor-final.log` | `97661a43a7a44811dbb3be8e2d1295ea4c3c323eb8b08d3e25569fb795c66b1f` |
| `vitest-final.log` | `5ab327893b695721a2a8529dcc9a03de6f234ae57f4fda96a7d61cc5de7b7b01` |
| `package/probe.log` | `61a88fc6d8f3331bdc65fa5214521f8465ba5bf8431cd1198ebca897bfb6b7a8` |

```bash
run=$(cat target/comparison-diff-context-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" narrow-green ReqWeb263AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" paging-final ReqWeb151AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb263AcceptanceTest
runners=$(cat "$run/runners-final")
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

- **Git Repository** · [Read query and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable authorization boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [captured comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [display and patch serialization](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [request admission and projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [route tests](../../graphical-web-frontend/src/app/route-codec.test.js), [router](../../graphical-web-frontend/src/app/router.js), [comparison view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Executable story](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb263AcceptanceTest.java), [Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DiffFileVersionsJourney.java), [development and pagination steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture scenarios](../../src/test/resources/features/domain-driven-architecture.feature), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42](../arc42/index.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-263)

## Page through base-only commits

`REQ-WEB-272` is `implemented-and-validated` for a same-repository comparison in the development web without login. **Base commits** shows the exclusive history of the selected base. **Head commits** returns to the existing head window. Switching sides starts at the first commit page, keeps the file options and leaves the patch's direction unchanged. The selected side and page are shareable. Each continuation or retry requires current repository READ.

Git Repository owns the immutable comparison selection and read projection. The selected commit side has no independent identity or persistence. It identifies which exclusive set supplies the bounded page at the same repository UUID and ordered Git tips. The hosted reader keeps its existing parent graph and applies Git's date-based revision order with stable timestamp ties to the base set. Only the selected 32 commits receive display metadata. The stable read boundary rejects results for any other side. Web Experience projects the option in the comparison template, renders the selected side and retains it across canonical navigation. The tree comparison and patch still use the original effective base and exact head.

The semantic RED reached the real comparison and found the requested base window absent. The focused scenario compares a 73-commit base history that contains a merge and a one-commit head history with native `git rev-list head..base` and `git rev-list base..head`. All three base pages match native order, including second-parent history. Direct and common-ancestor comparison each keep their original patch bytes and counts. The story also checks invalid side values, an exhausted page, an empty base side, keyboard focus, history and reload after the branch advances, exact outage retry and current grant revocation. The architecture suite also rejects the wrong side from the hosted read port. An independent generated graph check compared the ordering rule with native Git across 168 pairs with merges, clock skew and timestamp ties.

The packaged executable SHA-256 is `c7542719d54681451bcec80a7a3751df598213aeae16ef6cc9ccfd7ec122440e`. Its 21 frontend resources match the production build. Chromium at 390 pixels and Firefox at 1440 pixels navigated both sides, checked all three base windows and restored the requested side after reload and Back. The downloaded patch applies and reverses to the exact Git trees with `git apply --cached`. Native Git also confirmed base-exclusive membership for unrelated histories and multiple best common ancestors. The whole ref and object inventories were unchanged and `git fsck --strict --no-dangling` passed.

The focused reactor passed 83 scenarios and 368 steps. The affected reactor passed 108 scenarios and 712 steps across 25 acceptance suites and 27 modules. Vitest passed 514 tests across 48 files. The isolated visual-preview build and C4 JSON export passed. Structurizr reported an advisory about the existing hosted default theme.

```bash
run=$(cat target/comparison-base-side-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb272AcceptanceTest
bash "$run/verify.sh" focused ReqWeb272AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/comparison-base-side.tlyE4Qc3`. The Maven log SHA-256 values are `492e98afaaa00c37861b0f5e46d5110443fdfef68cb3a2e0a34f5b85ee774779` for `semantic-red.log`, `a462582e75289fa30875574a83220951cb9657024d89ecd24d8c68e265dd28b2` for `focused.log`, and `363553b345a723df28aea43a74c6d977189242921dc13d0f8e684b5a9e31760e` for `affected.log`. The packaged verification output is in `package/probe.log`.

- **Git Repository** · [Comparison selection and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [bounded graph](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java)
- **Web Experience** · [Comparison handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL template](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [Compare view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb272AcceptanceTest.java), [browser and native Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [stable read boundary steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-272), [feature inventory](../../src/test/resources/features/README.md)

## Choose a best common ancestor

`REQ-WEB-273` is `implemented-and-validated` for same-repository Compare in the development web without login. **Since common ancestor** shows the exact candidate commits when a completed graph has multiple best common ancestors. Choose one under **Common ancestor**, then select **Compare from ancestor**. The file diff and complete bounded patch use that commit as the effective base. The ordered comparison tips, commit counts and selected commit window remain fixed. Changing the ancestor starts a new first file page. The address keeps the ancestor, path and display options across reload, Back and retry.

The optional ancestor belongs to the immutable Git Repository comparison query and has no independent identity or persistence. The hosted read computes the best ancestor set within the existing bounded parent graph. After current repository READ, it admits only an exact member of that proved set before reading either comparison tree. A syntactically valid but unproven selection yields a typed unavailable outcome. The browser offers a link back to the candidate view at the same pair and scope. Stable Repository Browsing checks the admitted selection, candidates and effective diff base through the existing application port. Web Experience presents the authorized choices.

The semantic RED found the candidate set absent on a native criss-cross fixture. The focused GREEN passed 83 scenarios and 368 steps with the architecture checks. The acceptance story compares the full set with `git merge-base --all`. The two candidates have different trees. Each downloaded patch independently applies to the exact head and reverses to the chosen ancestor with native Git. The story exercises an older common ancestor, a tip that belongs to only one side, an unknown object ID, malformed or repeated selections, direct comparison, unique ancestry, keyboard selection, exact scope, branch movement, browser history and outage retry after READ revocation. The stable read boundary also rejects an unproven returned ancestor.

Two affected reactor attempts also exposed a regression in `REQ-WEB-152`. Retry reopened the requested file page but placed focus at the top of Compare, leaving the file paging controls outside the mobile viewport. The correction focuses **Changed files** and brings its controls into view after retrying a continued file page. The updated story checks the actual focus and viewport before activating the previous-page link. The narrow reactor on the corrected build passed 84 scenarios and 378 steps.

The executable JAR SHA-256 is `987873ddde0ded0d1034d0a867f4f8d96b430922f18c4702422c6c4fed82f7a6`. Its 21 frontend resources matched the production build byte for byte. Chromium at 390 pixels and Firefox at 1440 pixels verified both ancestor choices, focus after keyboard selection, both downloaded patches, restoration in history, reload and clearing the selection. Native Git verified the exact trees, unchanged object and ref inventories and `git fsck --strict --no-dangling`. The Firefox driver added a same-location history entry on its reload command before application routing ran. The standalone verifier checks Back and reload independently on the same executable. The diagnostic is retained as `package/probe-trace.log`.

The final affected reactor passed 109 scenarios and 722 steps across 26 suites and 27 modules. Vitest passed 514 tests across 48 files. The isolated visual-preview build and C4 JSON export passed. Structurizr reported its existing hosted theme advisory.

```bash
run=$(cat target/comparison-ancestor-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb273AcceptanceTest
bash "$run/verify.sh" focused-final ReqWeb273AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" focus-recovery ReqWeb152AcceptanceTest,ReqWeb273AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The local evidence directory is `target/comparison-ancestor.jCipHHJd`. The Maven log SHA-256 values are `4eb4723e9f91bce1d88d75406b417d5b423c2bb138d561e4b05d08a926a70360` for `semantic-red.log`, `db5340486d768954d811626e499037dca8962845a8b00745e6d6abb76687c128` for `focused-final.log`, `b3025884679300b8cd194434b0a3ae8ead4772b26836ae0c8dab63573a0ed6d6` for `focus-recovery.log` and `169412d0fbe681ebeb6b82413ca30c29ad6d0a979c6c7eacdd25934745ff5310` for `reactor-final.log`. The standalone evaluation output is in `package/probe.log`.

- **Git Repository** · [Comparison query and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [typed failure](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [bounded comparison graph](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java)
- **Web Experience** · [Comparison handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL template](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [router](../../graphical-web-frontend/src/app/router.js), [read problem](../../graphical-web-frontend/src/app/repository-read-problem.js), [Compare view](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb273AcceptanceTest.java), [browser and native Git steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [stable read boundary steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-273), [feature inventory](../../src/test/resources/features/README.md)

## Read the complete patch line totals

`REQ-WEB-277` is `implemented-and-validated` in the acknowledged no-login development web under `ORV-023`. **Complete patch** in **Changed files** shows the text lines added and deleted in the exact downloadable patch. Every file page shows the same totals for the selected effective base, head and literal path scope. A binary record contributes no text lines. A complete empty comparison has zero additions and deletions. Display choices such as whitespace and expanded context leave the exact patch totals intact.

Git Repository owns the selected trees, the complete patch and its line totals. The comparison snapshot is a request-scoped projection keyed by repository UUID and its captured selection. The existing immutable `LineStatistics` value carries two nonnegative counts and has no independent identity or persistence. On the bounded Git worker, the hosted read parses the hunks of the already serialized complete patch with JGit. This requires no new Git process, database or repository write. The projection only carries totals with a complete download and an effective base. A partial tree scan, unavailable full patch or incomplete parse withholds the summary. The existing 128 KiB download limit also bounds the serialized input to the parser. Catalog supplies current READ for every window. The REST handler maps the totals and the browser displays them next to the file range.

The Story first failed because the comparison did not return complete patch totals. The focused Maven run passed 85 scenarios and 384 steps, including the existing changed-file windows and 83 architecture scenarios. Native Git 2.56.1 verified text and binary records across three file pages in both comparison methods, zero counts for an empty comparison, and the exact scoped patch with `git diff --numstat` and `git apply --numstat`. A scan beyond the tree bound withheld the full result. Chromium also verified keyboard file paging, the same totals after ref movement and reload, and concealment after READ revocation.

The affected Maven reactor passed 109 Cucumber scenarios and 671 steps across 25 suites and 27 modules. The standalone executable contained all 21 matching frontend resources. Chromium at 390 px and Firefox at 1,440 px retained the native totals across keyboard paging and reload. Native Git independently checked the three API windows, scoped patch, unchanged refs and objects, and `git fsck --strict --no-dangling` on the isolated copy. Vitest passed 514 tests in 48 files. The isolated visual preview and C4 JSON export passed. Structurizr emitted its hosted theme advisory. Cross-fork comparison remains tracked by ORV-053.

```bash
run=$(cat target/comparison-line-stats-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb277AcceptanceTest
bash "$run/verify.sh" focused ReqWeb277AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb152AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend test
env TMPDIR="$run/reactor-tmp" npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/comparison-line-stats.PMXKBRkU`. The Maven log SHA-256 values are `8fbe68b255ac10fabb8f3e33d808210b336380ed3a63e6955b867582e67cd461` for `semantic-red.log`, `2aa182aa381899bee36c382a78ad0169f2a76d274cec2db29649b3560fef357c` for `focused.log`, and `74cf9e882aecf37745ef41e6bce2c47da6e09176fb8632abe1f354594e406710` for `affected.log`. Packaged verification is in `package/probe.log`.

- [Story](../../src/test/resources/features/repository-revision-comparison.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb277AcceptanceTest.java), [native oracle and browser checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- [Comparison projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [Git patch writer](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitPatchWriter.java)
- [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser projection validation](../../graphical-web-frontend/src/app/router.js), [comparison view](../../graphical-web-frontend/src/app/views/repositories.js)
- [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-277), [feature inventory](../../src/test/resources/features/README.md)

## Mark equivalent patches in Compare

**2026-11-26 · REQ-WEB-289 · implemented-and-validated**

In the no-login development Compare view, choose **Mark equivalent patches**. A commit marked **Equivalent patch in base** or **Equivalent patch in head** introduces a patch that Git also found on the opposite side. Both entries keep their original commit IDs. The option stays in the shared address and survives paging, side switching, branch movement and reload. Git evaluates each commit’s complete patch. Path and whitespace selections still govern the displayed file comparison. Ahead and behind counts, file changes and the downloadable patch continue to use the selected comparison method. [Git revision-list documentation](https://git-scm.com/docs/git-rev-list#Documentation/git-rev-list.txt---cherry-mark).

Git Repository owns the immutable, request-scoped selection and page projection. The stable repository UUID and current READ admit the read. The ordered full commit IDs define the comparison. The application verifies that the result matches the requested mark selection and that marked IDs belong to the selected page in its displayed order. The hosted adapter runs native `git rev-list --cherry-mark <base>...<head>` in isolated scratch storage with bounded memory, CPU time, elapsed time, and output. It uses the admitted object directory. A complete response must contain a unique record for each commit in the symmetric difference and include every commit on the selected page. Unreadable historical inputs and exceeded work limits publish an explicit status with zero marks. The direct diff can still be read when its own input trees are available.

The semantic RED used Git to produce two different commit IDs for the same patch. The API lacked native Git's marks. The passing story compares both methods and both commit sides with the native marks, verifies the equivalent Head commit on page two, and checks paging, branch advances, reload and current READ. A historical-only tree is withheld in the fixture. The marked view reports unavailable, keeps the ordinary direct diff and commit rows, and returns the original proof after the tree is restored. A separate existing graph scenario verifies the explicit limit outcome. The architecture suite rejects a result that omits the requested mark projection.

```sh
run=$(cat target/comparison-equivalent-patches-location)
bash "$run/verify.sh" green-boundaries ReqWeb289AcceptanceTest,ReqWeb037AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The wrapper uses Java 21 and `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am` with the listed Surefire runners, `-Dsurefire.failIfNoSpecifiedTests=false` and `verify`. The focused run passed 89 scenarios and 405 step executions. The frontend passed 514 tests across 48 files and built successfully in the reactor. The semantic RED SHA-256 is `664918f195efbc0e1f2e40c9ca54de6ce9cac0dcd43b03a26b03fee3daa0129b`. The focused boundary log SHA-256 is `be079225cc1925660ff5846741674ff1e7abbfae9280452f10bf5b74bb8802ce`.

The executable JAR SHA-256 is `ce343e262e4cff8f7fc0ebf67e4997d0c889f2fc776491f4642488b8803dfa28`. All 21 packaged frontend assets matched the production build. Native Git 2.56.1 pushed both comparison branches to the real SSH listener, confirmed the equivalence pair, and then advanced Head. Both responses retained the original complete direct patch. Chromium at 390 pixels and Firefox at 1440 pixels opened the captured commits, switched sides and restored the corresponding marks after reload. The packaged log SHA-256 is `461c9375e5f0d2c0afd11fe656c636ee9e92a6d5f5c5af7ebc909ec01c677777`.

The affected 27-module reactor passed 109 scenarios and 679 step executions in 22 suites, including the 87 repository browsing architecture checks. The final log SHA-256 is `6ceeb1570b467881e409369d8ff21e62cb51367616ae940907949d2b8082b533`. All 17 ARC42 documents rendered. The C4 export, `git diff --check`, and the Gherkin inventory check passed with 434 requirements and 612 concrete cases.

- **Git Repository** · [Immutable selection and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [bounded comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java) and [native marks](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeComparisonPatchEquivalence.java).
- **Web Experience** · [HAL capability](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [HTTP selection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical URL](../../graphical-web-frontend/src/app/route-codec.js), [response validation](../../graphical-web-frontend/src/app/router.js) and [Compare view](../../graphical-web-frontend/src/app/views/repositories.js).
- **Acceptance** · [Canonical story](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb289AcceptanceTest.java), [Git and Chromium journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [stable boundary checks](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java).

## Compare with rename detection disabled

`REQ-WEB-295` is `implemented-and-validated` for the no-login development web under ORV-023. In **Compare**, clear **Detect renames** and select **Compare**. The changed-file inventory and complete patch show individual path removals and additions, as in `git diff --no-renames`. The path filter, independent pages and exact ordered commit pair remain in the saved comparison. Selecting the ungrouped mode clears and disables copy detection for that comparison. [Git diff](https://git-scm.com/docs/git-diff).

Git Repository owns the immutable comparison query and result. The stable application verifies the rename selection with the repository UUID, captured pair, effective base and selected windows after current READ. The hosted reader uses the admitted unpaired tree entries for the file pages, counts and complete patch. The ordinary comparison still groups renames within its existing bounds. Web Experience maps the option through HAL and retains it in the browser address, window navigation and retry. The application rejects conflicting copy and rename selections before reading Git.

The meaningful RED reached the native path fixture and found a grouped comparison after requesting the ungrouped mode. The focused GREEN passed 88 scenarios and 392 step executions, including 87 architecture scenarios. Git 2.56.1 provides the ordered rows from both pages for exact, edited, binary and non-UTF-8 rename fixtures. The same attachment accompanies both pages under each comparison method. Native `git apply --index` and reverse application reproduce the exact head and base trees. The story verifies the literal source-only scope, rejected conflicting options, keyboard navigation, a pinned second page after the branch advances, exact downloaded bytes and READ revocation.

The JAR probe matched 21 packaged frontend resources and published a text and binary rename using native Git over SSH. It compared both live API methods with native path output and applied and reversed both downloadable patches. Chromium at 390 pixels and Firefox at 1440 pixels reopened the selected mode after the branch advanced and downloaded the API’s exact bytes. Vitest passed 514 tests in 48 files. The packaged verification covers the isolated development runtime.

The first affected run identified two exact HAL assertions that still expected the previous query template and a keyboard assertion that skipped the new control. The paging stories now assert the expanded template. The copy story verifies the checked rename control before reaching copy detection with Tab. The focused contract rerun passed four scenarios and 41 step executions. Its log SHA-256 is `138dc57379125deabac0c3763f93508a1044d3eeecf7588cbbab03d7bd6012fa`. A separate native fixture confirms that the single `--no-renames` mode returns a distinct addition for a copy and distinct deletion and addition entries for a move.

The final affected reactor passed 114 scenarios and 729 step executions across 26 Cucumber runners and 27 Maven modules. Its log SHA-256 is `882d29b02d6f9c9dadcbf827be9ad76adbb8cd28a2144a48d7d59689d8208440`. ARC42 rendered all 17 documents, and Structurizr exported C4 with its existing hosted theme warning. The Gherkin inventory reconciles 60 features, 440 requirements, 4,924 source steps and 618 concrete cases.

The RED log SHA-256 is `9635e6ba9c301c84e870268913744853b663e6ba22cd64e15109f2a64a2817d9`. The focused GREEN log SHA-256 is `ed41bd441250274e338868c8ac5a869082f4c0637200b38d292342a77a4e028c`. The tested executable SHA-256 is `124ad9b3cc4ddbffc4dd3ebdae6293a3c73ff1ecd57a83348b25cc6fce4243da`. The packaged probe log SHA-256 is `2e89d7720d77cba8c6b0b0f1365a896e90a06218a941ba076d00fe5b586cd4d1`.

```bash
run=$(cat target/compare-no-renames-location)
bash "$run/verify.sh" red ReqWeb295AcceptanceTest
bash "$run/verify.sh" focused-green ReqWeb295AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" compare-contract ReqWeb151AcceptanceTest,ReqWeb152AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb295AcceptanceTest
bash "$run/verify.sh" final-retry "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Query and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable browsing boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [comparison orchestration](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [tree grouping and patch](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java)
- **Web Experience** · [HAL relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical location](../../graphical-web-frontend/src/app/route-codec.js), [comparison state](../../graphical-web-frontend/src/app/router.js), [Compare form](../../graphical-web-frontend/src/app/views/repositories.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-revision-comparison.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb295AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture verification](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-295), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [C4](../c4/workspace.dsl)

## Comparison navigation fixture in the G01 candidate

The comparison browser story expects all sibling destinations to be live. It now explicitly enables the repository's Code Review access through the existing stopped-service launcher before checking those destinations. This makes its permission precondition match the expected navigation while the independent denied-access stories retain their existing checks. The comparison, patch, captured commits and security assertions remain in the story. Full G01 reactor qualification remains a separate gate.
