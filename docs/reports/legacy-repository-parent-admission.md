# Stable parent identity during legacy VANILLA repository admission

`REQ-SQLITE-015` covers a prerequisite for future repository profile writes. A development user can browse a legacy repository before the catalog has enough evidence to admit it for mutation. During legacy VANILLA admission, Namespace Catalog must identify the single parent that will own the repository's immutable name reservation.

## Domain and storage

The existing application service takes the requested `RepositoryId`. The `Repository` aggregate owns that identity and its immutable parent `GroupId`, name and kind. Its initial state for this migration is `RECOVERY_REQUIRED`. The SQLite adapter translates the legacy evidence and commits aggregate current state and the stable sibling reservation in one transaction. The route identifies candidate rows. Exactly one must supply a canonical UUID, with no other spelling of that UUID recorded for another group.

## Executable evidence

Each Cucumber example creates a real file-backed catalog using the production schema with foreign keys enabled. Every refusal must carry the requested stable repository ID and the typed reason `LEGACY_VANILLA_EVIDENCE_INVALID`. The JDBC recorder checks that the failed transaction rolls back before any insert, update or delete. An independent connection reads back the source rows. After the original parent mapping is restored, the same application command must emit one post-commit `ADMITTED` result with the original parent and the durable reservation.

| Parent evidence | Before the fix | After repair of the fixture |
| --- | --- | --- |
| No row at the parent route | Typed refusal | Admitted in recovery state |
| Parent row with a null ID | Unexpected null-pointer exception | Admitted in recovery state |
| Only an uppercase spelling of the parent UUID | Typed refusal | Admitted in recovery state |
| Two distinct groups at the same route | Typed refusal | Admitted in recovery state |
| Same parent UUID under another spelling at another route | Incorrect admission | Admitted in recovery state |

The RED run failed the two cases above. The focused GREEN run passed all five and the five existing SQLite requirements for legacy read and mutation boundaries, immutable state, reload, overlap and exact admission/replay.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSqlite015AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqSqlite005AcceptanceTest,ReqSqlite006AcceptanceTest,ReqSqlite007AcceptanceTest,ReqSqlite008AcceptanceTest,ReqSqlite009AcceptanceTest,ReqSqlite015AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome ./mvnw -o -B --no-transfer-progress verify
```

The full reactor passed all 26 projects. Surefire recorded 426 executed Java tests, including 232 acceptance cases, with zero failures or errors. The frontend passed all 320 tests in 29 files.

The C4 documentation has an actionable validation gap. Structurizr 2026.06.28 rejects the existing `StableRepositoryBrowsing` dynamic view because a software-system-scoped view references components. The validator reported the same first error at line 1980 with both the previous and updated SQLite component descriptions. [C4 workspace](../c4/workspace.dsl).

## Paths and remaining scope

- [Canonical feature](../../src/test/resources/features/sqlite-operational-boundaries.feature), [Cucumber suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSqlite015AcceptanceTest.java), [steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/SqliteLegacyVanillaAdmissionSteps.java) and [file-backed fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/SqliteLegacyVanillaAdmissionHarness.java).
- [Existing application service](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/AdmitLegacyVanillaRepositoryUseCase.java) and [updated admission transaction](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteLegacyVanillaAdmissionTransaction.java).
- The Git default-branch command now has READY admission evidence. Authorization for profile edits, ownership of description and topics, and GOVERNED migration admission remain open. [Git write admission evidence](repository-default-branch-setting.md#validate-the-ready-write-boundary-for-the-about-prerequisite) · [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).
