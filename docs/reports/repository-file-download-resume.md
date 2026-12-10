# Resume a file download at the selected commit

Open a regular or executable file in Code and choose **Download file**. The development browser checks the attachment metadata and hands the original URL to its download manager. The LOCAL web downloads through its in-memory bearer. Individual attachments up to 32 MiB are supported on both paths. The commit and path in the URL identify the original bytes after a branch advances.

## HTTP contract

The authorized `file-download{?commitId,path}` URL describes one complete attachment. `HEAD` describes its full size, strong ETag and `Accept-Ranges: bytes`. `GET` can return one closed, open-ended or suffix byte range as `206` with an exact `Content-Range`. An unsatisfiable or invalid byte range returns `416` with the complete length and no attachment. An unsupported range unit or a nonmatching `If-Range` returns the complete representation. Conditional GET runs before range selection. [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110.html#section-14).

For example, a client with an existing partial file and the ETag from its first response can continue using the same URL. The validator value includes the quotes supplied by the server.

```sh
curl --fail --continue-at - --header "If-Range: ${etag}" --output selected.bin "${url}"
```

## Ownership and resource limits

Git Repository owns blob identity and byte length. Stable repository browsing uses the current Namespace Catalog authorization for each GET and HEAD, including a resumed transfer. It checks the repository ID, captured commit, path and attachment bound before reporting metadata. The hosted adapter reopens the same immutable blob, delivers the requested window in 64 KiB chunks on its bounded scheduler and closes its Git resources on completion, error or cancellation. Four concurrent byte streams can hold resources at once. No durable transfer state is required.

Web Experience owns the HTTP validator, range negotiation and suggested filename. Binary attachments, Raw text and source archives use independent representation contracts. Raw and source line links use the 1 MiB text bound. The authenticated HTTP attachment endpoint supports the same range requests. Resumption through the native download manager is exposed in no-login development. [Source archive resumption](repository-source-archives.md#resume-an-interrupted-archive).

## Verification

The first Cucumber run reached the authorized attachment and received `200` instead of `206`. The passing story compares bounded, open-ended and suffix ranges with native Git. It exercises strong and stale validators, conditional GET, HEAD, the exact 32 MiB boundary, denial after revocation and a browser download above 1 MiB. The architecture stories exercise reauthorization and mismatched metadata.

An independent executable JAR run resumed a download with `curl --continue-at` in the no-login installation. In LOCAL mode it checked anonymous denial and reassembled the selected bytes using an actual bearer. Chromium desktop and mobile saved the complete 2 MiB file in both installations. Four deliberately stalled connections used the stream slots, a fifth received `503` without attachment metadata, and cancellation allowed a fresh `206` response.

A loopback fixture then interrupted the native Chromium transfer at byte 700,000. Chromium requested `bytes=700000-` using its validator, received `206` and saved the complete file. The result matched the original Git bytes.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb003AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb071AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb065AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb070AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Chromium was at `/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome`.

The focused package run passed 41 cases and the additional source-line run passed 40, including 36 architecture cases in both. The frontend passed 381 tests in 40 files.

The full reactor passed all 27 modules in 13 min 35 s. The Surefire reports agree on 508 executed Java cases across 228 suites, including 296 acceptance cases, with zero failures or errors. The Maven log SHA-256 is `7fbe75f2af51ba862e8f7ce71e608401683901c379042af7d12700d716c6cd98`.

## Implementation paths

- Authorized selection and scoped Git streaming. [Application](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [file attachment](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/FileAttachment.java), [hosted stream](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedAttachmentStream.java).
- HTTP negotiation and browser delivery. [HTTP response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/AttachmentHttp.java), [HAL transport](../../graphical-web-frontend/src/app/hal-client.js), [browser actions](../../graphical-web-frontend/src/app/views/repositories.js).
- Executable coverage. [Story](../../src/test/resources/features/repository-revision-selection.feature), [HTTP and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileDownloadJourney.java), [architecture](../../src/test/resources/features/domain-driven-architecture.feature).

## Recover a failed download

The download controls for files, ZIP and TAR.GZ show a copyable log reference
when the selected read fails unexpectedly. **Try again** repeats the original
commit, path and format. A typed Git storage outage also offers retry. A
current denial clears the obsolete reference and the retry action. The
download control receives keyboard focus after a successful retry. The ZIP
and TAR.GZ actions remain together above their feedback on desktop and mobile.

Git Repository owns the selected blob or source tree and enforces its
bounded read. Stable Repository Browsing obtains current READ from Namespace
Catalog on each request. Web Experience maps the error to the existing safe
problem. Attachment HEAD responses carry only the problem type and, for
an unexpected failure, the same instance as the operator log. The browser
uses that metadata to recover the preflight and hands the original URL to
the native download manager only after a successful check. The native
manager owns the transfer and its interrupted-download experience. LOCAL
uses the existing authenticated GET and interprets its RFC 9457 document
when the request fails.
[HTTP mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java) ·
[Attachment response](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/AttachmentHttp.java) ·
[Browser transport](../../graphical-web-frontend/src/app/hal-client.js) ·
[Download controls](../../graphical-web-frontend/src/app/views/source-archive-actions.js).

The first `REQ-WEB-147` run received a real logged HTTP 500 on the file HEAD
and failed because the browser omitted the reference. The passing scenario
matches the displayed and copied reference to that log and the HEAD header.
It verifies that failed HEAD responses carry no body, attachment disposition,
byte-range metadata or validator. File, repository ZIP and directory TAR.GZ
recover with the exact captured request and attachment bytes. The typed 503
case displays storage guidance. The 403 case starts no native transfer. The
frontend parser tests reject malformed, duplicated and mismatched problem
metadata. An intermediate frontend assertion was corrected to check for an
absent property instead of a property with an undefined value.
[Story](../../src/test/resources/features/repository-revision-selection.feature) ·
[Cucumber suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb147AcceptanceTest.java) ·
[Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryAttachmentRecoveryJourney.java).

```sh
run="$PWD/target/web147.ZPcjZqHV"
bash "$run/story.sh" red 147
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
java_tmp="$run/java-tmp"
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl web-experience-adapter -am \
  "-Djava.io.tmpdir=$java_tmp" -DskipTests package
bash "$run/story.sh" green 147
bash "$run/story.sh" regression 072
bash "$run/story.sh" layout 147
runners=ReqWeb147AcceptanceTest,ReqWeb064AcceptanceTest,ReqWeb071AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb073AcceptanceTest,ReqWeb074AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb109AcceptanceTest,ReqWeb144AcceptanceTest,ReqWeb146AcceptanceTest,ReqWeb003AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$java_tmp" \
  PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21/bin:$PATH" \
  python3 "$run/package.py"
bash "$run/story.sh" regression 089
bash "$run/story.sh" promoted 147
```

The focused byte-range and native download regression passed. The affected
reactor passed 60 acceptance cases across 14 suites and 27 Maven modules,
including 47 architecture cases and the Tags archive regression. The frontend
production build and 387 Vitest tests in 41 files passed. Structurizr exported
the C4 workspace to JSON and reported a warning about the hosted default theme.

The executable JAR contains all 20 verified frontend resources. Chromium
matched each copied reference to a real log entry and saved the exact bytes
on retry. The no-login probe covered the original URL after HEAD for a file
at 1440px and TAR.GZ at 390px. The LOCAL probe covered the authenticated GET
and anonymous rejection for ZIP at 1440px.
[No-login file](repository-file-download-recovery/attachment-error-reference-open-file.png) ·
[No-login mobile TAR.GZ](repository-file-download-recovery/attachment-error-reference-open-tar.png) ·
[LOCAL ZIP](repository-file-download-recovery/attachment-error-reference-local-zip.png).

| Evidence | SHA-256 |
| --- | --- |
| Story RED | `e9ed83af188990b68c49bc9de441aaf3e8b69e029c08bdd7985b22469b4405c2` |
| Initial GREEN | `d4759f0ecc0d4064895d098a96afea349648436d6060de07ab9e62cb3e4b4531` |
| Story GREEN with HEAD header assertions | `fc65bd3103ee8e2ea6d1f92743a5130d9e64937439da546b733d6bd16a40dc24` |
| Story with archive control layout assertions | `1419de12d34a12f2429127c8f58de8e953705e99f744e193e4bff59f65de4e42` |
| Byte-range regression | `3c81bb39ebbf6c893c68795dceb2ee4c958d2e2cb648864b2a0e3355d517b1cd` |
| Frontend build | `27267d23502844cdafa3da7c0b304cfdf6aa2b39275b27bed055de136590308e` |
| Frontend tests | `62570242b987a7a75d3440fe81dd0abfd632ad0dd86bbacc34c612a945ac6782` |
| Adapter package build | `d36e419001415a5fafe651d888475cf441f01781da0f3c3a784dc6677ba372ca` |
| Affected reactor before the layout adjustment | `29feb4930aee4e8bd4d1bdc9672f58986bf873800c36ce087281280c05bab69d` |
| Final affected reactor | `0066c280d051cefbfb0fbbd1078645ca47680c2b89543dfbed5756fbdbb5fc18` |
| Exported C4 workspace | `cf8c71a6111393bb509ea31c03d06bf488479ae840842e4a4f47cb6678f6e56d` |
| Executable JAR | `632df3f753e9ee1775e15019939bd32ce1f211e0f2f07ac38fde537211498f41` |
| Executable JAR browser probe | `1b5765b10bfda724202737faa14fc96f814357fd232bfc6cd19e93a08a57d855` |
| Final focused story | `86af4ceb5a9810d61fc9fbd0a042c972e29d0b881a9c4c8cf34533ab8aed15fd` |

## Recover Raw and Download when a Git blob is unavailable

`REQ-WEB-230` is `implemented-and-validated` in the acknowledged no-login development web under `ORV-036`. **Raw** and **Download file** explain that Git could not read an object required by the selected revision. Both actions retry the same repository UUID, commit and path under current READ. An advanced branch can remain readable while the captured file is unavailable. The recovered file is verified against the bytes stored by native Git. [Git object contents](https://git-scm.com/docs/git-cat-file).

Git Repository owns the blob and its bytes. The exact file reader already used by Raw supplies the typed snapshot failure. The attachment hosted adapter now gives the same result for missing, corrupt or wrong-type objects reported by JGit during the attachment lookup or read. The existing Web Experience attachment handling returns a safe 503 when that failure occurs before the response is committed. HEAD returns the problem header with an empty body and no attachment metadata. A ranged GET returns the matching problem body in that case. On recovery, the successful HEAD precedes the native GET. The writer preserves the ordinary response lifetime, range and validator behavior. The acceptance evidence covers the missing-object failure before transfer and a healthy range after recovery.

The semantic RED found the generic Raw notice after the exact Raw request returned the typed Git failure. It ran one scenario with five steps passed, one failed and five skipped. Focused GREEN passed one scenario and all eleven Cucumber steps. Chromium at 390 px recovered the original Raw bytes after the branch advanced, kept the address and restored keyboard focus. The browser showed the unavailable explanation after a failed HEAD, created no download and restored the original bytes on retry. An authorized range returned the exact prefix from native Git. After READ revocation a fresh HEAD denied the retry and transferred no bytes. The independent executable JAR probe verified Raw, HEAD and byte-range GET before, during and after the native Git blob fault. The verified executable SHA-256 is `3b8139a2ca0bdefd6f4d2362b554fa09cce0d3cae2f134b066b9e237ce8c858d`. The affected 27-module reactor passed 71 Cucumber cases and 436 steps, including the 60 Repository Browsing architecture cases. The frontend passed 465 tests in 48 files. Structurizr exported the C4 workspace.

```bash
run=$(cat target/file-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
bash "$run/verify.sh" semantic-red ReqWeb230AcceptanceTest
bash "$run/verify.sh" narrow ReqWeb230AcceptanceTest
bash "$run/verify.sh" affected "$(cat "$run/runners")"
npm --prefix graphical-web-frontend test
python "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Raw and download recovery paths

- **Git Repository** · [Hosted attachment lookup](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [attachment stream failure translation](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedAttachmentStream.java)
- **Web Experience** · [Panel failure rendering](../../graphical-web-frontend/src/app/views/repository-panel-read-status.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb230AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositorySnapshotObjectJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)
