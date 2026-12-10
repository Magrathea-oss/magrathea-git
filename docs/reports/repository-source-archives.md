# Download a repository or directory as ZIP or TAR.GZ

Choose **Download ZIP** or **TAR.GZ** beside **File tree** in Code to save the selected source revision. In a directory, either action saves that directory and its descendants with the original directory path. A branch update leaves an already selected commit unchanged.

[Desktop Code view](repository-source-archives/desktop.png) · [Mobile directory view](repository-source-archives/mobile.png)

## Scope and ownership

Git Repository owns the commit, tree and blob bytes. Stable repository browsing admits each request through Namespace Catalog and checks current read permission again. The archive is a request-scoped read projection of the repository UUID, commit, directory and requested format. Web Experience advertises each format separately and uses the canonical repository name for the attachment filename.

Both formats carry the Git export paths and bytes for regular and executable files and their directories. TAR.GZ preserves the Git executable bit and uses POSIX PAX records for long UTF-8 paths. The ZIP encoder preserves its established metadata. Included submodules appear as empty directories. A visible exported symlink or nonportable path fails the whole attachment. The captured commit supplies the archive attributes. [Apache Commons Compress TAR formats](https://commons.apache.org/proper/commons-compress/tar.html).

An archive admits at most 4,096 entries and 32 MiB of uncompressed file content. Compressed attachments are capped at 42 MiB. The Git read adapter builds them on a bounded scheduler before returning attachment headers and streams them in 64 KiB chunks. Two concurrent archive responses share staging capacity across the formats. Intermediate native TAR staging is removed after preparation. The output file is released on completion, error or cancellation. Requests carry no archive cache, background job or durable state. TAR.GZ uses `application/gzip` for the actual attachment bytes. [RFC 6713](https://www.rfc-editor.org/rfc/rfc6713.html).

## Resume an interrupted archive

ZIP and TAR.GZ have strong ETags computed from the SHA-256 of the complete compressed response. A successful HEAD describes the full archive without sending its body. GET can send one closed, open-ended or suffix byte range. An unsatisfiable byte range returns `416`. A nonmatching `If-Range` returns the full archive, so clients can start over when the compressed bytes change. Each request rechecks permission and rebuilds its bounded staging file for the selected commit and directory. [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110.html#section-14).

The no-login web checks the archive with HEAD and hands the original attachment URL to the browser download manager. The LOCAL web uses its in-memory bearer for the whole download. Authenticated HTTP clients can resume either format by sending the bearer and range headers together.

A failed ZIP or TAR.GZ check offers an explicit retry for the same selection
after a recognized temporary failure and shows the logged reference for an
unexpected failure. [Download recovery](repository-file-download-resume.md#recover-a-failed-download).

The first resumption story received a full `200` response to a range request. The passing test compares partial responses with complete ZIP and TAR.GZ bodies and verifies the validator, HEAD and conditional GET. It exercises the no-login desktop and mobile native download URLs, stale validators, range failures, source limits and denied requests after revocation.

The standalone JAR run reconstructed both authorized archives from ranges in no-login development and LOCAL. A loopback proxy cut each Chromium download at byte 700,000. Chromium sent a validator and requested `bytes=700000-` in both cases. Each `206` completed the exact archive. A partial ZIP and a partial TAR.GZ occupied both staging slots. A third request received `503` without attachment metadata. Cancelling both partial transfers released their staging files and capacity. The focused suite passed 43 cases, including 38 architecture cases. The frontend passed 383 tests in 40 files.

The full reactor passed all 27 modules in 11 min 28 s. The Surefire reports agree on 512 executed Java cases across 230 suites, including 300 acceptance cases, with zero failures or errors. The Maven log SHA-256 is `06b820adb1435adf137a18716c4d913562931af88715fb631851b3b1fbe2cafc`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb074AcceptanceTest,ReqWeb073AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb071AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

## TAR.GZ verification

The first Cucumber run reached authorized repository detail and failed on the missing TAR.GZ relation. The passing test compares root and directory paths, file bytes and the executable bit against native Git and GNU tar. It includes long UTF-8 filenames, empty files, a moved branch, invalid selectors, both archive limits, unsafe paths, symlinks and revocation. Chromium saves TAR.GZ on desktop and mobile alongside ZIP. The architecture cases reject mismatched format as well as repository, commit and directory.

The packaged checks use an independent TAR reader and Chromium with both no-login development and LOCAL authentication. A mixed ZIP and TAR.GZ load occupies both archive slots. Cancellation releases both staging files and allows a new archive. The focused package suite passed 41 cases, including 38 architecture cases and the established Code geometry and ZIP scenarios. The frontend passed 382 tests in 40 files.

The acceptance runner used GNU tar 1.35. The executable JAR contains Apache Commons Compress 1.28.0 for TAR encoding.

The full reactor passed all 27 modules in 12 min 15 s. The Surefire reports agree on 511 executed Java cases across 229 suites, including 299 acceptance cases, with zero failures or errors. The Maven log SHA-256 is `04a2ab458ba53644cd8555d9e33afbefe140313405373fe9a4e11805cd606844`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb073AcceptanceTest,ReqWeb071AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

## Original ZIP verification

The first Cucumber run reached authorized repository detail and failed on the missing source archive relation. The passing story compares every ZIP file with native Git after the fixture branch moves. It exercises complete browser downloads on desktop and mobile, invalid and ambiguous selection, a foreign commit, unsafe names and symlinks, both archive limits and revoked read access.

The controlled-port architecture stories verify fresh authorization per subscription and rejection of a different repository, commit or directory. An independent run against the executable JAR exercises both browser downloads in no-login development and LOCAL mode. LOCAL rejects anonymous archive access and sends the authorized request with an in-memory bearer. In a separate two-stream check, a third request receives a service-unavailable problem. Cancelling the held downloads removes both staging files and allows another download.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb071AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb064AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb003AcceptanceTest,ReqWeb071AcceptanceTest,ReqWeb070AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

The verification machine used `/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome` for `CHROME_BIN`. The standalone package run used `./mvnw -o -B --no-transfer-progress -pl bootstrap-application -am -DskipTests package`.

The first full run caught a Code layout regression at 1440 × 900. The archive button now shares the existing File tree row. The focused Maven runs each passed 39 cases, including 36 architecture cases. The second run also passed the Code workspace geometry scenario. The frontend passed 380 tests in 40 files.

After the layout correction, the full reactor passed all 27 modules in 10 min 40 s. The Surefire reports agree on 507 executed Java cases across 227 suites, including 295 acceptance cases, with zero failures or errors. The Maven log SHA-256 is `2a6efe5527d888e9131fd1507a26e7307e6e6c7f038ee4a2c59c5fbe9ad5963f`.

## Download source from Tags

`REQ-WEB-089` adds ZIP and TAR.GZ directly to the commit rows in Tags. Each action follows its advertised archive relation with the captured peeled commit and selects the complete source tree. The row continues to identify that commit if the tag moves. Tags pointing to a blob or tree show their Git target without archive actions. [No-login desktop](repository-source-archives/tags-desktop.png), [LOCAL mobile](repository-source-archives/tags-mobile.png).

Git Repository owns the tree and staged archive. The existing archive query identifies the repository by UUID, the exact commit, the empty directory path for the root, and the requested format. It resolves and reauthorizes current READ before opening hosted Git. Tags contributes a presentation selection from the current tag window. The browser discards a reply if the selection has been replaced by navigation or by a new tag window. A revoked grant blocks the existing HTTP transfer before it discloses attachment metadata.

- The Cucumber RED reached the populated Tags page and failed on missing archive controls. The RED log SHA-256 is `6a48c9dea800376ed66bbe44d76a1b3485148b2e4f687ddaabca2b2c388bd9b0`.
- The related Maven run passed 49 executed cases, including 43 architecture cases. No-login Chromium saved ZIP from an annotated tag and TAR.GZ from a lightweight tag after both moved. The browser used the exact attachment URLs. The test compared the saved bytes and Git contents, including the executable bit in TAR.GZ. A held preflight could not start a download after a search replaced the old rows. A revoked preflight returned 403 and handed no URL to the browser download manager. The existing Code, directory, paging, archive and attachment cases passed.
- The frontend passed 385 tests in 41 files. Structurizr exported the updated C4 workspace to JSON.
- The executable JAR with SHA-256 `4e9a0ef5861d49aaed1a7bf327bbc39d9ff07687c6776ff96e46d6f284a95f4d` passed in isolated no-login desktop and authenticated LOCAL mobile installations on Temurin 21.0.13+9 and Chromium 151.0.7922.34. Both formats matched the exact archived response and every tracked file at the captured commit, including a nested annotated tag. The no-login browser used native HEAD and attachment download. The LOCAL browser used bearer-authenticated GET and saved the result. Both archive endpoints rejected an anonymous LOCAL request. The mobile view stayed within its viewport with 44-pixel archive targets.
- The full Maven reactor passed 27 modules in 15 minutes and 39 seconds. Surefire recorded 532 executed Java tests across 243 suites, including 320 acceptance cases, with zero failures and errors. The seeded Cucumber installations logged the SSH owner-only shutdown warning also present in the preceding reactor run. The full log SHA-256 is `260cd0cbec993feb3bf4ab715ea0bb7d103ac3da23a2af6e5c553b9639c20339`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb089AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb089AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb071AcceptanceTest,ReqWeb073AcceptanceTest,ReqWeb074AcceptanceTest,ReqWeb064AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Tag selection](../../graphical-web-frontend/src/app/file-download.js), [download orchestration](../../graphical-web-frontend/src/app/router.js), [tag rows](../../graphical-web-frontend/src/app/views/repository-tags.js), [shared archive controls](../../graphical-web-frontend/src/app/views/source-archive-actions.js), [Code and directory controls](../../graphical-web-frontend/src/app/views/repositories.js), [layout](../../graphical-web-frontend/style.css).

[Gherkin](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb089AcceptanceTest.java), [step definitions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [archive test journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ArchiveDownloadJourney.java).

ORV-021 remains partial. REQ-WEB-095 exposes the current direct push decision for exact tag refs. Signature trust and release associations remain open. [Tag protection evidence](repository-tag-inventory.md#inspect-current-tag-protection).

## Implementation paths

- The browser ties the download to the visible tree and checks the attachment response. [Selection](../../graphical-web-frontend/src/app/file-download.js), [HAL transport](../../graphical-web-frontend/src/app/hal-client.js), [navigation](../../graphical-web-frontend/src/app/router.js), [views](../../graphical-web-frontend/src/app/views/repositories.js).
- Git Repository checks admission and stages the exact selected tree. [Application](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [Git reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [archive staging](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java).
- Web Experience advertises and streams the attachment. [Discovery](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [scoped archive response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/SourceArchiveHttp.java), [range negotiation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/AttachmentHttp.java).
- [Story BDD](../../src/test/resources/features/repository-revision-selection.feature) and [architecture regression](../../src/test/resources/features/domain-driven-architecture.feature).

## Apply the captured Git archive attributes

`REQ-WEB-216` is `implemented-and-validated` for source ZIP and TAR.GZ in the development web. The request is still identified by the authorized repository UUID, full Git commit, optional literal directory and archive format. The captured commit supplies `.gitattributes`. Native Git decides which entries to export and expands the substitutions for those entries. The host application's global and repository-local attributes and mutable ref names are outside this captured export context. Substitutions that need those names have only the references available in the isolated repository. [Git archive attributes](https://git-scm.com/docs/git-archive#_attributes).

The Git Repository adapter runs a local, read-only `git archive --format=tar` against the hosted objects through the existing bounded native Git runner. The process has a private temporary bare repository, fixed arguments, cleared inherited Git configuration and an admitted exact commit and literal directory. The adapter validates native member paths and modes against the captured tree and re-encodes them with the existing ZIP and TAR.GZ writers. An excluded directory returns a valid empty attachment. Visible unsupported entry types or unsafe names reject the whole response. The archive still enforces 4,096 members, 32 MiB of source and exported file bytes, and 42 MiB of compressed output. The native intermediate TAR is separately bounded to allow its entry headers, padding and path records. No permissions or Git refs are changed.

The semantic RED reached the authorized root export and found different directory membership from native Git. The final Cucumber story compares full and scoped exports across two commits. It covers a quoted pattern, an ignored ancestor, nested unset precedence, a custom attribute value, the `export-subst` commit placeholder and isolation from the hosted repository's local attributes. Chromium saves the ZIP from the pinned desktop Code view and the TAR.GZ from the pinned mobile directory. Revoked READ returns the existing safe problem and no source attachment.

The affected reactor passed 71 Cucumber scenarios and 473 steps across 27 Maven projects, including the DDD repository browsing boundary and the existing archive, Tags download, range and retry journeys. The packaged Java 21 application produced the same Git 2.56.1 export membership and bytes across two JVMs. The probe also verified identical strong validators, correct ranged responses and valid empty ZIP and TAR.GZ downloads after restart. The tested executable SHA-256 is `8905655cea3c3e4b39da2ae9422c95cc5b05becb7a1da4941f68ecf237c63a47`.

```bash
run=$(cat target/repository-archive-attributes-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" promoted ReqWeb216AcceptanceTest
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

- Git Repository infrastructure · [SourceArchiveStage.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java), [BoundedNativeGit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java), [LocalBareHostedRepositoryReadAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).
- Acceptance · [repository-source-archive-attributes.feature](../../src/test/resources/features/repository-source-archive-attributes.feature), [ReqWeb216AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb216AcceptanceTest.java), [ArchiveDownloadJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ArchiveDownloadJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java).
- Documentation · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc) and [Gherkin inventory](../../src/test/resources/features/README.md).

## Export recorded submodules

`REQ-WEB-249` is `implemented-and-validated` in the acknowledged no-login development web. ZIP and TAR.GZ export an included submodule as an empty directory at the path in the captured superproject. The committed export attributes determine inclusion. The target commit can be absent from the superproject object database.

Git Repository checks every emitted submodule directory against the `160000` gitlink in the captured tree. The directory carries no payload and counts toward the archive entry limit. The archive walks the superproject tree, where a gitlink is a leaf. Stable Repository Browsing admits each ZIP and TAR.GZ read using the selected repository UUID and current READ from Namespace Catalog. The hosted worker stages the complete format before Web Experience supplies attachment metadata or a byte range.

The verified Story BDD RED reached the selected archive and received HTTP 422 for the visible gitlink. RED SHA-256 `cdffa2b848721507d14642be141934322d3cac3e8cbd3b17d10f8c4d1c18e1b0`. GREEN compared root and directory membership and exported file bytes against native Git. The fixture uses two recorded gitlinks with absent targets, a space, a hash and a non-ASCII character in their parent path. It excludes one submodule through `.gitattributes`, then replaces the other with a regular directory on a later branch commit. Chromium saves the original root ZIP and directory TAR.GZ, and the story verifies HEAD, exact byte ranges, strong validators and permission revocation. The focused scenario passed all nine steps.

The first test run encountered JGit maintenance changing a lock file during fixture setup. The fixture now uses native fetch with automatic maintenance disabled. The first affected reactor also found that Apache Commons Compress's acceptance-side reader could not decode a native TAR containing only a global PAX header for an excluded tree. Cucumber uses native ZIP for the shared member comparison. The standalone probe independently compares each delivered format with its corresponding native Git archive.

The final affected reactor passed 71 scenarios and 432 steps across 12 suites, including 60 architecture scenarios. The log SHA-256 is `0c7df04fdd7be8de6d122d2ac14913146ff72e5577e5bfed703901145df78af7`. The executable JAR with SHA-256 `3e718b0301c6031518624f99d527f960bd1e3ae9c35978c16e08c544bc628793` matched native Git ZIP and TAR.GZ at the root and selected directory across two JVMs. The two runs produced equal strong validators and matching byte ranges. After READ revocation, HEAD and ranged GET concealed attachment metadata. All 465 frontend tests passed. Structurizr exported the updated C4 model with the existing hosted theme warning.

```bash
run=$(cat target/gitlink-source-archives-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" verified-red ReqWeb249AcceptanceTest
bash "$run/verify.sh" archive-equivalence ReqWeb216AcceptanceTest,ReqWeb249AcceptanceTest
runners=ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb071AcceptanceTest,ReqWeb073AcceptanceTest,ReqWeb074AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb147AcceptanceTest,ReqWeb173AcceptanceTest,ReqWeb216AcceptanceTest,ReqWeb231AcceptanceTest,ReqWeb232AcceptanceTest,ReqWeb249AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Archive member validation](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-source-archive-attributes.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb249AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ArchiveDownloadJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [Usage](../../README.md), [ADR-0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [architecture index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-249), [inventory](../../src/test/resources/features/README.md), [component view](../c4/workspace.dsl)

## Recover an archive with an unavailable Git object

`REQ-WEB-231` is `implemented-and-validated` in the acknowledged no-login development web under `ORV-036`. If native archive generation needs an unavailable Git tree or blob, **Download ZIP** and **TAR.GZ** explain the failure. **Try again** repeats the exact repository, commit, directory and format under current READ. A file already excluded by the captured export rules can be unavailable while the original archive still succeeds. [Git archive attributes](https://git-scm.com/docs/git-archive).

Git Repository owns archive staging and the typed read outcome. A failed native export can identify an exact object in its terminal diagnostic. The hosted reader confirms that the reported object is missing or unreadable before producing the typed snapshot failure. The classifier reads at most 4 KiB of the private diagnostic file. The native process retains the existing CPU, deadline and per-file output limits. An unrecognized diagnostic retains the generic storage result. Native Git still selects members on successful exports. The archive stage cleans up the diagnostic alongside its existing scratch files.

The HTTP adapter emits a header-only 503 for HEAD or a problem response for GET, including a ranged request, before sending attachment metadata. The browser restores focus and downloads only after the pinned preflight succeeds. The semantic RED reached the exact archive HEAD, which returned a generic storage problem for the missing blob. It ran one scenario with six steps passed, one failed and three skipped. Focused GREEN passed the scenario and all ten steps. Chromium at 390 px recovered the exact ZIP from the repository root and TAR.GZ from the selected directory. Native Git independently verified that an excluded blob does not change archive membership, and the API kept the archive bytes and validator identical. The fixture also withholds a required tree, restores both objects and checks repository integrity. An archive requested with READ revoked returns the ordinary denial even while the required blob is absent.

The affected 27-module reactor passed 70 Cucumber cases and 368 steps, including the 60 Repository Browsing architecture cases. The frontend passed 465 tests in 48 files. Structurizr exported the C4 workspace. The executable JAR verified HEAD, ranged GET and full reads across both object failures and the recovery. Its SHA-256 is `760f14bb92c6ecef76bfda0f8389071c69bf8e3bd70188a27f772369b146a0f3`.

The independent native observation also found that a scoped archive can succeed when an applicable attributes blob is missing. REQ-WEB-232 adds the successful-export diagnostic for that case. [Attribute input recovery](#require-the-captured-archive-attributes).

```bash
run=$(cat target/archive-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb231AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb231AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Archive object recovery paths

- **Git Repository** · [Bounded Git process](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java), [archive stage](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java), [hosted read adapter](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-source-archive-attributes.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb231AcceptanceTest.java), [native Git fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositorySnapshotObjectJourney.java), [browser and header checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryAttachmentRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)

## Require the captured archive attributes

`REQ-WEB-232` is `implemented-and-validated` under `ORV-036` for scoped ZIP and TAR.GZ in the acknowledged no-login development web. A scoped `git archive` can succeed when an indexed `.gitattributes` blob is missing, while including a path that the captured rules excluded. When Git reports this condition for a committed attributes blob in the selected subtree or an ancestor, Magrathea withholds the staged output and returns the existing unavailable snapshot result. **Try again** repeats the original selection after restoration. A missing attributes blob in an unrelated sibling directory leaves the scoped archive and validator available. [Git archive attributes](https://git-scm.com/docs/git-archive). [Attribute scope](https://git-scm.com/docs/gitattributes).

The Git Repository adapter retains native Git as the attribute evaluator. Its existing bounded subprocess writes diagnostics into private scratch space. For a successful subprocess the archive stage streams those diagnostics using a fixed 4 KiB record buffer. It verifies the candidate's literal path, regular or executable mode and object ID against the exact captured tree before accepting it as an unavailable attribute input. The private records are removed with the existing staging files. The recognition boundary is the regular indexed-object diagnostic emitted by native Git 2.56.1 for supported archive paths. Web Experience reuses the existing unavailable-object response and archive retry under current stable-ID READ.

The semantic RED proved that the exact scoped export included an originally excluded file when an applicable attributes blob was missing. The app replied 200. The run recorded six steps passed, one failed and two skipped. Focused GREEN passed all nine Cucumber steps. Native Git distinguishes omissions governed by the root, ancestor and selected directory. The final story advances the original branch to different export rules and checks that both pinned archive formats retain the old membership. The failure checks confirm the scoped archive is withheld for each applicable missing blob. Chromium at 390 px retries the same scoped TAR.GZ and restores focus after downloading the original bytes. The unrelated sibling case keeps bytes and ETags identical.

The affected 27-module reactor passed 69 Cucumber cases and 357 steps, including the 60 Repository Browsing architecture cases. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model. The executable JAR confirmed empty HEAD and typed ranged GET refusal for both formats under all three applicable failures. The same probe confirmed unchanged bytes with a missing sibling attributes blob and exact range recovery after restoration. The executable SHA-256 is `a3bf23393f1573d4379f33bc17777be9ef27bf7bcf60cf2461d32a42bbf3fd30`.

```bash
run=$(cat target/archive-attribute-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb232AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb232AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Archive attribute recovery paths

- **Git Repository** · [Archive staging verification](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SourceArchiveStage.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-source-archive-attributes.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb232AcceptanceTest.java), [native Git fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositorySnapshotObjectJourney.java), [browser retry](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryAttachmentRecoveryJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)
