# Download a file from a selected commit

Open a repository in the development web, select a revision, then open a file and choose **Download file**. The dedicated file view shows the download action, History and Blame for the selected file. Code opens the repository listing at that same commit. An individual attachment can exceed the 4 KiB preview. The latest ceiling is 32 MiB. [Streamed and resumed downloads](repository-file-download-resume.md). The browser saves the selected revision even if the original branch has moved. [Desktop](repository-file-download/desktop.png), [mobile](repository-file-download/mobile.png).

GitHub also places its single-file download control beside the file content. Magrathea uses a labelled button that works with the keyboard and on a narrow screen. The file action saves an individual attachment. The repository view supports source ZIP and TAR.GZ, and Raw opens UTF-8 text. [Source ZIP](repository-source-archives.md), [Raw file](repository-raw-files.md). [GitHub file controls](https://github.com/octocat/Spoon-Knife/blob/main/README.md).

## Ownership and protocol

Git Repository owns file content by repository UUID, exact commit and path in its tree. The bounded file snapshot is an immutable read projection. Each request crosses the existing stable repository browsing application boundary, resolves catalog context and checks the current repository read grant before hosted Git. The application checks the returned repository, commit, path and byte count. JGit reads a regular or executable blob on its bounded scheduler. This increment adds no durable state. [Application service](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java).

The authorized repository detail advertises the `file-download{?commitId,path}` template. A GET against the expanded link returns a complete `application/octet-stream` attachment with its byte length, a UTF-8 basename, `no-store` and `nosniff`. Control and formatting characters in a suggested filename are replaced with an underscore. Empty files have a length of zero. The URI always identifies the full file. The browser uses its current transport for a fresh request and rejects a wrong-origin or wrong-repository template and an incomplete or unexpected response. [Web adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [attachment handling](../../graphical-web-frontend/src/app/file-download.js).

## Historical verification at the original 1 MiB boundary

The first bound Cucumber failure showed that a currently authorized repository had no download template. A separate browser failure placed the selected file below its directory listing. The final story compares actual Chromium downloads with native `git show` for text with CRLF line endings, binary bytes and an empty file. It covers Unicode, spaces, an executable filename containing quotes and a semicolon, a moved branch, exactly 1 MiB, the limit plus one byte, foreign objects, symlinks, directories, missing and invalid paths, ambiguous selections and permission revocation while the file is open. The architecture stories also inject a wrong path and an oversized snapshot through the Git application port. [File story](../../src/test/resources/features/repository-revision-selection.feature), [browser and HTTP checks](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/FileDownloadJourney.java), [architecture stories](../../src/test/resources/features/domain-driven-architecture.feature).

A separate run started the executable JAR with the development launcher on a temporary sample installation. The browser downloaded a 43-byte text file from desktop and a 13,824-byte binary file from mobile. Each saved file matched native Git from the hosted repository at the selected commit after the branch advanced.

In a separate LOCAL installation, the same endpoint returned 401 without credentials. An actual local administrator exchanged credentials for a bearer, followed the advertised relation and retrieved the selected Git bytes. A request with a Range header received the full attachment with status 200.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb064AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb039AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

All 27 reactor modules passed in 10 minutes 29 seconds. The build log and 220 Surefire reports agree on 492 executed Java tests, including 280 acceptance cases, with zero failures and zero errors. The frontend passed 362 tests in 39 files. The strengthened browser check also passed all ten executed steps, including the executable filename and the terminal denial after reload. The reactor log SHA-256 is `e97fb55e35ef041cf8f22ad50c7b05f2909d3c211edf687ebe880d8e9878a47e`.
