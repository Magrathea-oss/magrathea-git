# Hosted Git file sizes in the development web

The Code overview shows the total size of regular files beneath the selected repository’s hosted Git directory. Open **About → Statistics** to measure an empty or populated repository. The result carries the completion time of the scan. Closing and reopening the panel refreshes both values under the current READ permission. This delivers the repository-size portion of ORV-009. Project-wide accounting, quota enforcement and storage maintenance remain open. [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Measurement contract

| Filesystem observation | Contribution to the total |
| --- | --- |
| Regular file | Its length in bytes, including Git metadata, objects, pack files and indexes. |
| Hard link | Each directory entry contributes the length of its file. |
| Sparse file | Its full logical length, including holes. Allocated disk blocks are a separate measure. |
| Directory | Its regular descendants are eligible. Its own metadata contributes zero bytes. |
| Symbolic link or other non-regular entry | Zero bytes. The scan never follows link targets. Sibling repositories, the application database and external object stores lie outside the measured directory. |
| Incomplete scan | The result omits bytes. Entry, depth and numeric ceilings produce `limit-reached`. I/O failure or lack of descriptor-relative directory access produces `unavailable`. |

The scan admits 4,096 entries beneath the root and 32 directory levels. It needs file metadata only. Reads use open directory handles and no-follow relative lookups on the existing bounded Git scheduler. A detected change to a directory’s modification time also discards the measurement. Concurrent in-place file writes can change a length during the scan. Each result describes the entries observed during that traversal and can become stale immediately afterward. The statistics resource is served with `Cache-Control: no-store`. [Hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedRepositoryStorageReader.java) and [statistics capture](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitStatisticsReader.java).

## Domain ownership and presentation

Git Repository Service owns `HostedRepositoryStorage`, an immutable application read projection scoped to the enclosing repository UUID. A completed observation requires a nonnegative 64-bit byte total and a timestamp. An unmeasured result carries its reason. Its lifecycle ends with the request. There is no new durable state or editing permission. The stable browsing service resolves the current catalog context and reauthorizes the UUID before invoking the hosted port. [Projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryStorage.java) and [application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java).

The authorized statistics representation adds `hostedStorage`. A measured result publishes `bytes` as a decimal string to preserve all signed 64-bit nonnegative values in JavaScript. The UI displays a localized integer byte count and a semantic time element. Limited, missing or malformed storage observations leave the separate Git counts and catalog creation date usable. [HTTP mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryBrowsingRestHandler.java), [frontend validation](../../graphical-web-frontend/src/app/repository-statistics.js) and [statistics disclosure](../../graphical-web-frontend/src/app/views/repository-statistics.js).

## Verification

`REQ-WEB-046` is an implemented-and-validated Cucumber integration story. Its first run reached an authorized statistics response for a newly created repository and failed because the response omitted the measured bytes. The final story compares the public response to an independent traversal of the actual hosted directory. A Git object, a sparse file with two hard-linked names, external and dangling links, and a directory link back to the repository exercise the scope. The sparse file contributes 6,000,000,002 bytes across its two names. The desktop and mobile Chromium views display the exact total. A reopened panel shows a later timestamp. [Canonical story](../../src/test/resources/features/repository-statistics.feature) and [browser and filesystem fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/HostedRepositoryStorageJourney.java).

The same story verifies the last admitted directory depth and entry count and then exceeds each ceiling. The UI removes the previous total after an unsuccessful scan and preserves ref counts and the creation date. Revocation conceals the statistics resource and removes its affordance on reload. Frontend tests exercise decimal byte totals past JavaScript’s safe integer range, malformed metrics and compatibility with an older representation. [Frontend tests](../../graphical-web-frontend/src/app/repository-statistics.test.js).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb046AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb046AcceptanceTest,ReqWeb044AcceptanceTest,RepositoryCreationDateAcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb046AcceptanceTest,ReqWeb044AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
```

The focused reactor passed all 27 selected cases, including 23 architecture checks. Vitest passed 331 tests in 31 files. Structurizr exported the revised workspace to JSON. [C4 workspace](../c4/workspace.dsl).

The full Maven reactor passed all 27 projects in 5 minutes 26 seconds. The reactor log and 190 Surefire XML reports agree on 434 executed Java tests, including 240 acceptance cases, with zero failures or errors. Both statistics scenarios passed again under the final feature heading.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-hosted-storage-red.log` | `cbb9b6bc39a65ab92ab89b3439a14b58289cd29a1710737a65ee9c06f2d613c8` |
| `magrathea-hosted-storage-bounds.log` | `5171fdb4a9c529d25796b8e50d558e33cc5667a9d1b3ed29165c9115fabe5d38` |
| `magrathea-hosted-storage-frontend.log` | `b5e06efc7e8c561eb57a903498d7c6ae0c9358a0fbe0fdf32e5e8f7aa50d6461` |
| `magrathea-hosted-storage-reactor.log` | `dbff88a108bf3213e56d77fa33ae24bce652c7b763636a167493b96823d77c92` |
