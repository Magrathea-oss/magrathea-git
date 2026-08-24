# Evidence summary — 0058 Repository parent GroupId retention

- Source: sealed `RAW_EVENT_STREAM` trace `ecdf818b-e7a7-4d90-9457-f9d01b9fbf7e`; 402 canonical events; complete exit 0.
- Boundary: existing `Repository` continuation from episode `0057-repository-identity-retention`; no new-subject `describe` boundary applies.
- JavaSpec executable: `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- Baseline: Repository 2/2, Maven `test-compile` PASS, domain Maven 11/11.
- RED: one spec example; dry-run proposed one production method synchronization with zero writes; generation added exactly one `GroupId parentId()` stub and failed with expected GroupId versus `null` plus one pending stub.
- GREEN: one coherent production edit retained the immutable parent `GroupId`; selected 1/1, Repository 3/3, Java 21 domain 12/12, Maven 12/12, zero pending stubs, no diagnostics.
- Scope: exactly `Repository.java` and `RepositorySpec.java`; expected pre/post hashes pass.
- Patch/tree: sealed patch SHA-256 `a34ca0c63b92f75a35dd1e51034ed0f6036a101ebe8b5c8c6270aad1fa79acf3`; independent replay tree `22e877b2c5cd8779f81032213506889619975b04`.
- Curation: raw status `BEHAVIOR_VERIFIED`; SFT candidate is unapproved and requires independent `dataset-curator` review.
