# Repository creation date in the development web

**About → Statistics** on the Code overview displays when Namespace Catalog recorded the creation of a new online VANILLA repository. A reader can see the date before the first push and during a Git storage outage. A repository whose original creation was never recorded displays **Creation date unavailable**. This delivers the creation-date portion of ORV-009. The subsequent [hosted-storage increment](hosted-repository-storage.md) defines the repository file-byte measurement. Project totals and quotas remain open. [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Ownership and read contract

Namespace Catalog owns the creation instant for the stable repository UUID. The existing online begin transaction inserts the UTC epoch millisecond in the repository current-state row together with the sibling reservation, creator grants and creation WAL entry. The instant corresponds to the initial admission of the repository. The READY transition, exact replay and later reads preserve it. An immutable-column trigger also protects a historical unknown. The schema change serializes writers, checks the schema again after acquiring the write lock and rolls back both the new column and its guard if installation fails. [Begin transaction](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteOnlineVanillaRepositoryCreationBeginTransaction.java) and [schema upgrade](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteRepositoryCreationDateSchema.java).

The existing authorized repository-detail projections carry an optional instant. After the current READ check, a detail GET includes `createdAt` in ISO 8601 UTC when known and omits the field when unknown. Code uses the detail for the selected UUID independently of the Git counts request. A semantic `time` element exposes the machine-readable instant and displays the reader’s local date and time. Historical records keep their original identities, states and grants. No creation date can be inferred from the first commit, the migration time or the filesystem. [Catalog detail](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RepositoryDetailProjection.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java) and [Code disclosure](../../graphical-web-frontend/src/app/views/repository-statistics.js).

## Acceptance evidence

| Requirement | Exercised behavior |
| --- | --- |
| `REQ-WEB-045` | Create through the packaged browser in acknowledged no-login development mode. Compare the creation window, SQLite value, authorized GET and displayed instant for an unborn repository. Check the separate Git-outage state, replay the POST with the original key, reopen the installation at mobile width and revoke current READ. |
| `REQ-SQLITE-016` | Open a populated five-column catalog. Force a real DDL failure with a same-name trigger on a different table, verify rollback, remove the fixture conflict and retry with two catalog adapters. Read the original READY repository and a legacy-only sibling with unknown dates. Create after upgrade and reopen the installation to verify its recorded instant. |

Both are Cucumber integration stories. The first RED exposed the missing creation instant and schema column. Another RED exposed a migration that accepted an unrelated trigger and committed without installing immutability protection. The corrected migration preserves the original trigger and permits a subsequent retry. [Canonical feature](../../src/test/resources/features/repository-creation-date.feature), [browser and migration fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryCreationDateJourney.java) and [browsing architecture checks](../../src/test/resources/features/domain-driven-architecture.feature).

## Verification

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=RepositoryCreationDateAcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=RepositoryCreationDateAcceptanceTest,ReqSqlite011AcceptanceTest,ReqSqlite015AcceptanceTest,ReqWeb027AcceptanceTest,ReqWeb044AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=RepositoryCreationDateAcceptanceTest,ReqApi004AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

The focused catalog, browser and architecture regression passed all 33 cases. Vitest passed 330 tests in 31 files. The official Gherkin parser found 178 distinct requirements across 33 features and expanded them to 285 concrete cases. The C4 workspace exported to JSON with the updated catalog adapter and authorized HTTP detail responsibilities. [Requirements inventory](../../src/test/resources/features/README.md) and [C4 workspace](../c4/workspace.dsl).

The first full run exposed a shared test setting. Starting the browser fixture disabled the JVM root logger, so the subsequent API scenario could not observe its correlated error record. Removing the fixture override allowed both creation stories and the existing error-correlation story to pass together.

The mobile check now opens the saved repository URL in a fresh document at 390 × 844 and waits for the empty Code overview to finish rendering before using the pointer. The two date scenarios and the error-correlation scenario passed together on three consecutive runs.

Final Maven verification passed all 27 projects in 5 minutes 17 seconds. The reactor log and the 189 Surefire XML reports agree on 433 executed Java tests, including 239 acceptance cases, with zero failures or errors.

| Local verification log | SHA-256 |
| --- | --- |
| `magrathea-created-date-red.log` | `a8f279ae057b9c4a1cc849c05014f8607b7dfe18c99689c63b603d1c7306ce05` |
| `magrathea-created-date-rollback-red.log` | `2bb5eb262069ae6a4813eaa1b14297bd349420b0fb35d5da3ca73ab874703afb` |
| `magrathea-created-date-regression.log` | `66242e9d456d90ddcc0f0f5716dd53f2a91b0cc5d009665b5a8980888ffe4d03` |
| `magrathea-created-date-isolation.log` | `596fed15bb5d5c6793a1d686e179332a9cb3f0eceb47952e1260c9fcbe45b333` |
| `magrathea-created-date-frontend.log` | `3dae80d847c4e736ec241face9fdcd863d8fb500222c0dd2e10cfc563430eb5a` |
| `magrathea-created-date-mobile-1.log` | `93562711e2f9b61c3534423a152a2c640643d8711b270e2081bac446ec8276a0` |
| `magrathea-created-date-mobile-2.log` | `d212399bbb4c78b57bc6cc768d998f66f1e55b058db3e5fa33fb6c99848344fd` |
| `magrathea-created-date-mobile-3.log` | `74e5eb22ec143efd667e758bb558b36da531bd989f8e951ee9318ce6b6e379c6` |
| `magrathea-created-date-verified.log` | `3f43a226e0774ccfb27650cfd450398c2ed4d591a908ee7973fa9b0db02f5f03` |
