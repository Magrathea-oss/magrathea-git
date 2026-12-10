# Browse a directory at a fixed commit

Open a folder in **Code**. The list shows its immediate children in Git order. The path above the list links to each ancestor, including the repository root at the same commit. A file inside a folder also links back to its parent. Folder entries are ordinary links and support keyboard activation, copying the URL and opening another tab.

A path such as `#/repositories/{repositoryId}/tree/{commitId}/src/platform` opens the captured tree in another browser. Reload, Back and Forward retain the commit even when the branch moves. Choosing a different revision explicitly keeps the directory path. If that commit lacks the directory, the page reports it as unavailable.

[Desktop capture](repository-directories/desktop.png) · [Mobile capture](repository-directories/mobile.png)

## Scope and ownership

Web Experience owns the URL, revision selector, breadcrumbs and directory listing. Each path segment is encoded separately. Git Repository owns tree membership, entry order and commit identity. Its stable browsing application resolves the Namespace Catalog context and fresh permission for the repository UUID before reading hosted Git. It accepts a snapshot only for the requested directory and configured bound. Every returned path must be a distinct immediate child. A truncated result must fill the requested window. These checks cover both symbolic-default and exact-commit reads. [Application service](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [router](../../graphical-web-frontend/src/app/router.js), [presentation](../../graphical-web-frontend/src/app/views/repositories.js).

An empty Git tree shows an empty-directory message. A large directory presents **Next** and **Previous** links. Each page holds up to 64 entries in the development installation. When the root directory exceeds the overview limit, **Browse root directory** opens the same paginated view. Use **Go to file** to locate a path anywhere in the captured commit. [File finder](repository-file-finder.md). The directory picker and hierarchy support a familiar GitHub browsing workflow. GitHub also provides a file tree next to the branch dropdown. [GitHub branch navigation](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-branches-in-your-repository/viewing-branches-in-your-repository).

## Verification

The new codec test failed on the unknown directory route. The application story reproduced a hosted response for a different directory reaching the caller. A separate browser failure showed that choosing a different revision discarded the directory. The final Cucumber journey compares displayed names with native `git ls-tree`, including a Unicode directory with spaces and a literal hash. It checks navigation from the default view, historical links after a branch advance, changing to a commit missing the path, a clean 390-pixel mobile browser, empty and truncated directories, permission revocation and a delayed response arriving after the reader has navigated elsewhere. [Directory story](../../src/test/resources/features/repository-revision-selection.feature), [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java), [architecture stories](../../src/test/resources/features/domain-driven-architecture.feature).

A separate run started the executable JAR on an isolated, acknowledged no-login development installation. Desktop and mobile displayed the same children of `src/platform` in exactly the order returned by native Git from hosted storage at the original commit. The mobile browser opened the file and returned to that directory using its breadcrumb.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb066AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb065AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The focused reactor passed 34 cases, including 30 architecture cases. The frontend passed 375 tests in 40 files.

The first full build reported a horizontally clipped **Create root group** button while preparing the existing REQ-WEB-046 statistics story. The unchanged story passed in isolation. A separate run on the executable JAR opened the disclosure and submitted a new group with real pointer input at viewport widths of 320, 390, 768, 780 and 1440 pixels. The measured submit button was inside each viewport. The cause of the original observation remains undetermined.

The unchanged full reactor subsequently passed all 27 modules in 10 minutes 3 seconds. Its log and 222 Surefire reports agree on 496 executed Java tests, including 284 acceptance cases, with zero failures and zero errors. The verified log SHA-256 is `2d4d2f9f4669e8d4ca1c5d1ad01ece30dde385a6bccad4333215e51c301e51cd`.

## Directory pages

REQ-WEB-067 adds Previous and Next links to both root and nested directories. Their versioned cursor carries a position bound to the captured repository UUID, Git commit, directory path and configured page size. A fresh request obtains current read authorization. The hosted reader uses JGit to skip earlier entries and materializes at most one page plus one lookahead. The cursor is stateless. JGit still loads the selected tree object before walking it, so the response bound describes the published entries rather than constant storage work.

The first Cucumber run failed because a full window had no continuation. The passing story compares three successive windows of a 135-entry directory against native Git. It restores a copied link from a separate mobile browser after the branch advances, reaches the end of a 71-entry root, and verifies invalid scope and revoked reads. The equivalent JAR run compares a second page against native Git and opens a file on it before returning with Back.

[Desktop page two](repository-directories/page-two-desktop.png) · [Mobile page two](repository-directories/page-two-mobile.png)

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am   -Dtest=ReqWeb067AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb035AcceptanceTest,ReqArch001AcceptanceTest   -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The focused run passed 33 acceptance cases, including 30 architecture cases. The frontend passed 376 tests in 40 files.

The full reactor passed all 27 modules in 10 minutes 34 seconds. The build log and 223 Surefire reports agree on 497 executed Java tests, including 285 acceptance cases, with zero failures and zero errors. The verified log SHA-256 is `9089fce485443e222eef02099f609e0d7cab1dff08ff8208606854777065a112`.

## Inspect a recorded submodule

Choose a submodule from a directory or the expandable **File tree**. Its detail shows the superproject commit, the recorded submodule commit and the declaration name and URL when the same commit contains usable .gitmodules metadata. **View .gitmodules** opens the tracked file at that commit. The URL is presented as text.

Git Repository owns the immutable submodule snapshot keyed by repository UUID, superproject commit and literal tree path. The recorded commit is the object ID in the mode-`160000` entry. A separate repository may own that object. Stable Repository Browsing checks current Catalog READ and verifies the selected repository, commit and path against the returned snapshot. Web Experience projects the result and same-origin relations. Both directory entry points use the same canonical browser destination. The snapshot lives for the current read.

The metadata source is the regular or executable root .gitmodules blob at the selected commit. The reader consumes up to 64 KiB of strict UTF-8 and selects one declaration with the exact literal path and a usable URL. Included files fall outside the tracked blob. Missing metadata or unusable syntax, duplicate declarations and oversized blobs leave the recorded Gitlink visible with an explicit configuration status. The adapter uses the existing bounded Git worker. The server sends the detail with `Cache-Control: no-store`.

The `REQ-WEB-173` RED reached a real Gitlink and failed at its missing relation. The passing scenario compares the detail with native `git ls-tree` and `git config --no-includes --blob`. It checks the missing foreign object, literal URL presentation, lack of ordinary blob access, exact path admission, keyboard navigation through both entry points after branch movement, and current READ denial. The fixture also checks absent, malformed, ambiguous and oversized declarations. Vitest passed 424 tests, including the submodule relation scope assertions.

The affected reactor passed across 27 projects with 61 Cucumber cases in 13 runners, including all 49 architecture cases. The executable JAR with SHA-256 `be866c5b420a6f4ff1081e4aff73142913c82221d7980b5b60536f2875f6df8f` matched all 20 frontend resources. Native SSH pushes recorded and then changed both the Gitlink and .gitmodules URL. Firefox desktop and Chromium mobile reopened the original recorded commit and URL by keyboard, restored the selection on reload, and opened the pinned declaration. Structurizr exported the updated workspace with the existing hosted-theme end-of-life warning.

```sh
run=$(cat target/recorded-submodule-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb173AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- [Git snapshot](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/SubmoduleSnapshot.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [authorized use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [Git metadata read](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSubmodule.java) and [hosted worker](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).
- [Browsing HTTP adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [catalog relations](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [open development admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [local authentication admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).
- [Browser route](../../graphical-web-frontend/src/app/route-codec.js), [authorized link checks](../../graphical-web-frontend/src/app/file-download.js), [link tests](../../graphical-web-frontend/src/app/file-download.test.js), [browser loader](../../graphical-web-frontend/src/app/router.js), [directory](../../graphical-web-frontend/src/app/views/repositories.js), [file tree](../../graphical-web-frontend/src/app/views/file-tree.js), [submodule view](../../graphical-web-frontend/src/app/views/submodule.js) and [responsive styles](../../graphical-web-frontend/style.css).
- [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb173AcceptanceTest.java), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java) and [native and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/SubmoduleDiffJourney.java).

## Inspect a recorded symbolic link

Choose a symbolic link in the Code table or the expandable **File tree**. The detail shows the link's recorded target and its commit. A resolved destination opens at the same commit, even if the branch advances. The Back to directory link keeps the containing directory at that commit.

Git Repository owns the request-scoped snapshot of the mode-120000 entry. Its identity is the repository UUID, commit and literal link path. The immutable result keeps the link blob ID and target text separate from the resolved destination. The hosted adapter traverses relative targets against the exact Git tree, starting from the containing directory. It follows nested links in component order before interpreting later parent segments. The successful terminal entry can be a file, directory or recorded submodule. Current Catalog READ governs the initial link read and the subsequent destination read.

Target blobs and expanded paths have a 4,096-byte bound. The resolver admits up to 16 symbolic links and 128 path components. Absolute targets and traversal past the root are classified as outside the tree. Dangling paths, cyclic traversal and unavailable target text have explicit outcomes. Only a resolved tracked entry supplies a destination relation. The browser checks the scope of that relation against the repository UUID, commit and resolved tree path before rendering an action.

The `REQ-WEB-174` RED verified the Git symbolic link and failed at the missing relation. The passing scenario reads the native `git cat-file` target and checks POSIX component traversal using a fixture whose lexical path would reach a different file. Chromium follows the actual file and directory from the pinned snapshot after a ref changes, then reaches the link from a later expandable tree window by keyboard. The story also verifies the root target, external and dangling paths, a cycle, the ordinary blob route boundary and current READ denial.

The affected reactor passed across 27 projects with 62 Cucumber cases in 14 runners, including all 49 architecture cases. The packaged run used the executable JAR with SHA-256 `0e14c34c187ccaa5625105235f5d0fe527b2f9abc3d3682cea0c4dc4af5b4daa`. All 20 frontend resources matched the build. Native Git pushed one recorded link and then changed its target over SSH. Firefox desktop and Chromium mobile restored the original link on reload and followed its resolved file at the pinned commit. Vitest passed 424 tests. Structurizr exported the updated C4 workspace with the existing hosted-theme end-of-life warning.

```sh
run=$(cat target/recorded-symlink-location)
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb174AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Duser.home="$run" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- [Snapshot](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/SymlinkSnapshot.java), [hosted port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [authorized application read](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [Git resolution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitSymbolicLink.java) and [hosted worker](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).
- [HTTP browsing adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [catalog relations](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [open admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java) and [local authentication admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).
- [Browser route](../../graphical-web-frontend/src/app/route-codec.js), [relation checks](../../graphical-web-frontend/src/app/file-download.js), [loader](../../graphical-web-frontend/src/app/router.js), [directory](../../graphical-web-frontend/src/app/views/repositories.js), [file tree](../../graphical-web-frontend/src/app/views/file-tree.js), [symbolic link detail](../../graphical-web-frontend/src/app/views/symlink.js), [shared pinned view](../../graphical-web-frontend/src/app/views/pinned-entry.js), [submodule view](../../graphical-web-frontend/src/app/views/submodule.js) and [styles](../../graphical-web-frontend/style.css).
- [Canonical feature](../../src/test/resources/features/repository-revision-selection.feature), [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb174AcceptanceTest.java), [step bindings](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [native and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/SymlinkJourney.java) and [ordinary-file regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java).

## Follow the advertised file link

`REQ-WEB-107` exposes an exact file link on each readable regular or executable entry in an authorized directory page. Git Repository supplies the entry kind from the captured tree and owns the file bytes. The same stable Repository Browsing application read checks current Namespace Catalog READ before serving the blob. The file response's self link repeats its stable repository UUID, commit OID and literal path. Directory and file responses use `Cache-Control: no-store`.

Web Experience follows the row's concrete same-origin link from the Code table and checks the request and returned identity. The expandable File tree admits file navigation from the same kind of row link. Direct file navigation, reload and project-document reads use the authorized repository's file template. The browser keeps a file visible in the listing when its exact relation is missing or mismatched. Symlink and Gitlink entries have their own Git kinds and carry no file link.

- Isolated RED reached an authorized repository and found the missing file template. Initial log SHA-256 `df3eb2a5ecbbf47320e9cbccc4a3a5854f2f77cc76f2fc12ef2259ba4bb3695b`. The canonical scenario with the executable fixture fails for the same reason on the previous build. Log SHA-256 `2469606d8e1055c73cb246b557ba3fb7c7fb881d9d60d89286a096dda9ea88a7`.
- Isolated GREEN passed one scenario and nine executions. The fixture includes a Unicode nested directory, an executable with reserved characters and a trailing space, and a symlink. Chromium follows the exact regular and executable file requests, restores the pinned regular file after its branch advances, and withholds the action when the response omits the row link or changes its commit. The HTTP check verifies the exact self link, no-store and a current READ denial. Log SHA-256 `e51fa408b302d3784588db6bfb23438f9251642c72a57fca76126a1ccf79a00b`.
- Isolated browser regressions for selected lines, directories, expandable File tree and Raw passed four scenarios and 40 executions. Log SHA-256 `5a92239653d29e4181e120ac54301e00d3c2038faa92d033e7132bfb951d8e1c`.
- The About and README source regression passed one scenario and 11 executions. Log SHA-256 `9894256c8108e72786f80bc086f5944d461d597b9cfb2420988816274fcdc18f`.
- The architecture suite passed 47 scenarios and 211 executions. Log SHA-256 `e028d82bf55d671c89441e5a2c6aa746263fee7370a563c7d29fb11f5b90b775`. The worktree frontend passed 385 tests in 41 files and verifies that a mismatched file request never reaches the transport. Log SHA-256 `25677c2894bda7c8e2eed3c2fab279fc88f5ecbfddf8d21ec987266d75fb6a3e`. Structurizr exported the C4 workspace with SHA-256 `aef32a2e4539e2da4a6feb447ca78cefc212aaafbbf796a41b7b6f6bca66643b`.
- The first packaged build stopped at the emitted-path guard, which matched the minified browser-state key for the file template as a file URI. The browser state now uses `fileBrowse`. The unchanged guard passed on the production bundle. First log SHA-256 `fd49e6efeaba24c47323533d28d1590dacea7991e1603f383093218420f9a45c`. Production build log SHA-256 `5c90a4bf7a970faeda6962d219efb82f85c41e57ab61cc2a0261c55975ff17dc`. The final worktree frontend run passed 385 tests in 41 files, with log SHA-256 `5e9d4bca58105ed8353303b1277b468689add867d62866309c875ad40c5b7465`.
- The final isolated scenario passed against the production bundle with nine executions. Log SHA-256 `139ae4186e865b4a7ac5c4aa4866685659f430728e31c138432d759fcf711a88`.
- The focused package passed 58 acceptance cases in twelve suites, including 47 architecture cases, the repaired branch-protection fixture and both history regressions. Log SHA-256 `3709d77de021fb3dc8bc710c44e1d48f4db46c3902f713b96c24bdde35546aa3`.
- The executable JAR with SHA-256 `98e1450fce04a8d47dab75554eb3a22ff3fd61c3cba4046646ffc636deb2d354` passed on Temurin 21.0.13+9 and Chromium 151.0.7922.34. No-login desktop and LOCAL mobile followed the advertised executable link and restored the file after the branch moved. Native Git supplied the fixture bytes. LOCAL denied the unauthenticated read. Runtime log SHA-256 `2a8afe386344df332c1bb37c165760e805b83583a2613aae6731078e526c0360`. [No-login desktop](repository-directories/file-links-desktop.png), [LOCAL mobile](repository-directories/file-links-mobile.png).
- Full Maven `verify` passed for the file links, history retry and pagination, and the branch-protection fixture correction. All 27 modules passed in 19 minutes 59 seconds. The log and 261 Surefire reports agree on 554 executed Java tests, including 342 acceptance cases. Log SHA-256 `e52349eac351508030def592126184b6064cd2aadc6a2747e067034f55f198f6`.

The desktop file-link screenshot also captured the former generic `Unavailable` tab status. The following increment resolves that part of ORV-066.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb107AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb001AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb064AcceptanceTest,ReqRepo017AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb105AcceptanceTest,ReqWeb106AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress verify
```

## Navigate sections from an exact file

`REQ-WEB-108` is `implemented-and-validated` for section navigation in the development file view. Web Experience projects the existing advertised destinations as plain section labels. Code identifies the parent location with `aria-current="location"` and links to the captured commit's root. Starting from a directory link or opening the exact URL keeps the Git commit selected. The file panel displays the existing typed read result and retry action. Git Repository owns the content read, and Namespace Catalog supplies the current admission decision.

- The canonical RED loaded the exact file after the branch moved. Chromium found `Unavailable` on all three section labels. Log SHA-256 `68aa4e9933a4edc27246d8e6862286d2504f6fbda3fae42fb7b6c950d8ce21d0`.
- Isolated GREEN passed one scenario and eight executions. Desktop Chromium uses the keyboard to open the old root after the branch advances. Mobile Chromium observes a real hosted-storage outage in the selected file panel, with a retry action and no retained file text. Log SHA-256 `97a3aedff206840898e27313adbcfaa7674cb8f52fd5c1cb2ccea43ba601b17e`.
- The selected browser regression run passed seven scenarios and 126 executions. It includes the existing original-brand repository navigation journey, source lines, directories, expandable File tree, Raw, and exact file links. Log SHA-256 `c26722bf9b6eab7ab137316a33868271aba59762af671f5f26851fdddc5776df`. The architecture suite passed 47 scenarios and 211 executions. Log SHA-256 `f09a7181ae06fdf21d1b46ac16c57d2952847ae6334cba5b85031c52fa432a54`.
- The frontend passed 385 tests in 41 files and the production build passed its emitted-asset and path checks. Test log SHA-256 `c1ad71e85f3e6c656bacc9ede2a05d861554246d83e6fe2987418e7989b4c51e`. Build log SHA-256 `35201b954b00e526fe1d10e3f1d8fb4568797d13e7746031882424905ca2a7df`.
- The standard Maven executable JAR contains all 20 graphical-web resources byte-for-byte and passes no-login desktop and authenticated LOCAL mobile on Java 21.0.11 and Chromium 151.0.7922.34. The browser follows the file, opens the captured Code root by keyboard and restores the selected bytes after branch movement. Archive SHA-256 `eda61df20cdd0954b536e198de73a20d16d6cfab127723cb6a3d6ed86e0eb047`. Runtime log SHA-256 `1aff5e42e266aa1a24068a07c6bb0bf6d78ac0aeb20b64f348a9bfd62c2f411d`. [No-login desktop](repository-directories/file-sections-desktop.png), [LOCAL mobile](repository-directories/file-sections-mobile.png).
- The affected Maven reactor passed all 27 modules and 54 selected acceptance cases across eight suites in 2 minutes 17 seconds. The 47 architecture cases and the seven browser scenarios match the individual Surefire reports. Log SHA-256 `56091373fd29ae2448388d0d7adb57726080de160384f593fa98fc77fe57f147`.

Opening a file from the repository and choosing Raw or Blame beside its contents follows the interaction described in [GitHub's file browsing documentation](https://docs.github.com/en/repositories/working-with-files/using-files/viewing-and-understanding-files).

The section-navigation screenshots show the former overview toolbar and current ref disclosure on the file page. The dedicated file view below resolves those findings. ORV-066 remains partial for wider read and collaboration status handling.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb108AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb107AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
```

## Inspect a confirmed file revision

`REQ-WEB-109` is `implemented-and-validated` for the dedicated development file view. Web Experience displays the commit recorded by the successful exact file response after matching the repository UUID, commit OID and literal path. Git Repository owns the bytes and Namespace Catalog supplies current READ. A direct visit resolves the repository context and requests the selected file. Within the preview limit this issues one repository content request. Larger source-line selections can follow the existing Raw relation. Overview panels and their reads belong to their own destinations.

The file panel keeps Download file, Raw, History, Blame and source line selection together. Go to file and File tree link to the same revision. Code opens the captured root and the directory breadcrumb retains the captured parent. Commits loads the captured history and Pull requests loads the repository context for its collection. A storage outage clears the file and its confirmed commit. Keyboard retry can restore the same file and commit.

- The isolated RED reached the loaded file after the branch moved and found that the panel omitted its confirmed commit. Log SHA-256 `45f28a6aeb99576b596a335af538759634ab7b821f76b5fe1e1c5ecc89ade649`.
- The first isolated GREEN passed one scenario and ten executions. It checked the desktop file actions, the first mobile viewport, the actual requests after a fresh direct visit, a real storage outage and exact keyboard recovery. Log SHA-256 `917a2f4fbe76d6a82ed8d804b8987bf8c0f1c5d629069f3ef6353eb9b46e4166`. An extended RED then verified that Pull requests lost its current ref when reached from a direct file visit. Log SHA-256 `c3c68c95079bb130d84bfcff768baaf1407b16e3063712a866718944f37a2b9b`.
- The first affected reactor reached the download scenario and found its inline-listing expectation. The canonical download story now checks that the action is within the initial viewport and that Code opens the listing at the same commit. It retains the original byte, oversized preview, filename, invalid selection and revocation checks. First reactor log SHA-256 `a2bcf7ba72815d702de1adc8258df15e90987b825839840e8f22d857f4ba67f3`.
- The next affected reactor passed the download scenario. The file scenario sampled the Pull requests header before its reference read settled. The acceptance check now waits for the current ref and the collection panel together. Second reactor log SHA-256 `bc19c28d7f17e3478f1c67902025503d71382d36d711848dc15bf17e7152fbb8`.
- The architecture suite passed 47 scenarios and 211 executions. Log SHA-256 `dfe66e5c5486d012fae00777857842627f7feccc1b82fd06fbbc7e6753b5e473`. The frontend passed 385 tests in 41 files and the production build passed the emitted-asset and path checks. Test log SHA-256 `bc77862ce096dcd69f27e8bfd0905b61e4fd01f30ffbebc1cedc70041df93784`. Build log SHA-256 `bb7b39ce8147b8ea20c2ff2a28169239a9bf11cf999695790f48ab043c4ed572`.
- The final isolated browser run passed both the direct file and download scenarios, with 21 executions. It checks the loaded reference after navigation settles, the captured history, the original download bytes, and recovery of the same file. Log SHA-256 `63e3e9cbd31daf800ef063ba2b1bba3e4d25782a66a6d5279756e8c2951db58d`.
- The standard Maven executable JAR contains the 20 verified frontend resources byte-for-byte. On Java 21.0.11 and Chromium 151.0.7922.34, no-login desktop and authenticated LOCAL mobile show the confirmed commit, use the exact Code link and request one repository content resource on direct entry. Native Git supplies the file bytes. Archive SHA-256 `83eb49b35ef28ed57ce4c816581f781676ff04328b453d1facded28db6d147e5`. Runtime log SHA-256 `a0d5cb4808615b3c4e52fcc90bc7156ad625a3976b5e558a568fdffc9634f61d`. [No-login desktop](repository-directories/file-view-desktop.png), [LOCAL mobile](repository-directories/file-view-mobile.png).
- The final affected Maven reactor passed 27 modules and 62 selected acceptance cases across 15 suites in 3 minutes 43 seconds. The log and Surefire reports agree, including 47 architecture cases and the 11 executions for the dedicated file story. Log SHA-256 `2c97bf536e0503d57cb8cbbc97a16379d6d0381b7c192f3a845dcf29704cf905`.
- The unfiltered verification passed the dedicated file story and reported one source-audit failure in `REQ-SQLITE-013`. An isolated build copy for REQ-WEB-110 was created under `target` while the prior run was active. The migration audit walked that copy and found a second legacy migrator. Full log SHA-256 `f2b9d15ccf8d0ea7262ec7836ba0147012bd586953ca13b425af81a379f10c1c`. The copy now lives beside the project. The regular reactor passed the unchanged audit and started new unfiltered verification. [Relocation and rerun evidence](pull-request-read-boundary.md#retry-a-busy-collection-page).
- The unfiltered rerun passed all 27 modules, with 557 executed Java tests including 345 acceptance cases. It includes the exact file view and the Code Review collection retry. Log SHA-256 `7c32ae9d8af28beed1b171d1927bf5c60223ada0db07c192caf20f079913fac2`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb109AcceptanceTest,ReqWeb108AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb042AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb065AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb078AcceptanceTest,FileInspectionRecoveryAcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
```

[Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [read relation adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [browser relation validation](../../graphical-web-frontend/src/app/file-download.js), [browser scenario](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DirectoryJourney.java).

## Find an unexpected selected-file error in the server log

When the no-login file view fails unexpectedly, it shows a copyable **Error reference** for one `instance=` record in the server log. The file view clears its confirmed revision, source and file actions while the read is unavailable. **Try again** repeats the file relation that failed and keeps the current address and browser history. On recovery the returned snapshot confirms the same Git commit and path, and keyboard focus returns to the file region. A fresh READ denial removes the reference and keeps file data and actions hidden.

Stable Repository Browsing supplies current catalog admission for the repository UUID. Git Repository supplies the snapshot at the captured commit and literal path. Web Experience retains the already validated problem instance and the file relation only for the failed request. The reference identifies a log record. [Router](../../graphical-web-frontend/src/app/router.js), [file view](../../graphical-web-frontend/src/app/views/repositories.js) and [Cucumber scenario](../../src/test/resources/features/repository-revision-selection.feature).

`REQ-WEB-132` is `implemented-and-validated`. The RED temporarily removed the read-grant table from an isolated SQLite fixture, observed HTTP 500 on the actual advertised file request, and failed on the absent reference. The passing scenario recovered the exact nested file after main advanced and confirmed its original Git commit. It also verified keyboard focus and a real HTTP 403 after the subsequent READ revocation. The RED log SHA-256 is `81617bf869e1abc4538b61ab9d021775c2f82a0dd7b9d5187da8b544920b151e`. The passing seven-step log SHA-256 is `9a580d6b09b23b1e5c4c869120b6f33a1cbc3d4657c9df272ec00838389c14ad`.

The packaged Chromium run copied the exact logged reference and recovered the selected file and focus at 1440 and 390 pixels. [Desktop](repository-directories/file-error-reference-desktop.png) and [mobile](repository-directories/file-error-reference-mobile.png).

[Shared reactor, packaged browser verification and commands](repository-file-tree.md#find-an-unexpected-file-tree-error-in-the-server-log).

## See the last change for a file or folder

In **Code**, the message beside each available file or folder link opens its last change at the revision you are browsing. The wider layout also shows the Git committer date in UTC. The directory link and its continuation keep their captured commit after a branch moves.

Git Repository owns the observation. `DirectoryLastChanges` is an immutable, request-scoped projection keyed by the paths in one authorized directory window, with the stable repository UUID, commit and directory path supplied by its tree snapshot. It reuses the existing commit metadata projection. Current Catalog READ precedes the tree and history reads. Each commit link uses the existing authorized commit detail read. The projection lasts for the response.

Code requests `lastChanges=include` on the ordinary directory route. The hosted adapter first captures the tree window, then runs native `git --literal-pathspecs log -1 --format=%H <commit> -- <path>` for each eligible row. Git's default history simplification follows the parent that already contains the recorded path version when a merge inherits it. An always-empty directory has an empty history cell. The native subprocesses share a 1.5-second budget across at most 64 displayed paths, run on the hosted read scheduler and use a private temporary bare repository with the admitted object directory. A limited result retains previously established links and the directory entries. The expandable File tree uses the plain directory request.

The RED reached the real Git snapshot and failed on the missing last-change projection. The canonical scenario verifies the full entry set on the root and a later page against native Git, including a mode-only change at a second parent, a path changed by the merge itself, and an empty directory without history. A Git path with a control character exercises limited coverage. The browser verifies keyboard navigation, preservation after branch movement, reload and Back, and current READ denial. The file relation regression requires the row to remain inert when its file relation is missing or mismatched. The history link uses that same row admission.

Verification used Java 21.0.11 and Git 2.56.1. The Maven wrapper ran with the installed Chromium and separate temporary directories for the JVM and browser.

```bash
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb183AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb183AcceptanceTest,ReqWeb067AcceptanceTest,CodeHistoryReadReferenceAcceptanceTest,ReqWeb003AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb107AcceptanceTest,ReqWeb183AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqArch001AcceptanceTest,ReqRepo002AcceptanceTest,ReqRepo003AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb033AcceptanceTest,ReqWeb039AcceptanceTest,CodeHistoryReadReferenceAcceptanceTest,FileReadReferenceAcceptanceTest,ReqWeb125AcceptanceTest,ReqWeb127AcceptanceTest,ReqWeb077AcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb066AcceptanceTest,ReqWeb067AcceptanceTest,ReqWeb068AcceptanceTest,ReqWeb069AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb107AcceptanceTest,ReqWeb108AcceptanceTest,ReqWeb109AcceptanceTest,ReqWeb168AcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb174AcceptanceTest,ReqWeb175AcceptanceTest,ReqWeb178AcceptanceTest,ReqWeb182AcceptanceTest,ReqWeb183AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
git diff --check
```

The affected reactor passes 89 selected Cucumber scenarios, including all 51 architecture cases. Vitest passes all 433 frontend tests. The C4 workspace exports to JSON. The Cucumber SSH fixture logs contain the existing owner-only shutdown diagnostic.

The packaged check clones and pushes an actual second-parent merge through native Git over SSH. It compares the root and later directory page with native Git and exercises keyboard navigation, reload and Back in Firefox at 1,440px and Chromium at 390px. The packaged run validates executable SHA-256 `4dab57ea461e57ae949709d8c84676b02ef88219db942efb6aa785c0a29d00aa` and matches all 20 frontend resources.

[Directory projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [authorized application read](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [native path history](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeDirectoryLastChanges.java), [HAL projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [Code rows](../../graphical-web-frontend/src/app/views/repositories.js), [canonical feature](../../src/test/resources/features/repository-revision-selection.feature), and [acceptance runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb183AcceptanceTest.java).
