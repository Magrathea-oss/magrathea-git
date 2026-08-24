# Evidence summary — 0059 Repository name retention

- Source: sealed `RAW_EVENT_STREAM` trace `1875b650-dcb3-4fe2-bfd0-6dc0434853d0`; 486 canonical events; complete exit 0.
- Boundary: existing `Repository` continuation from episode `0058-repository-parent-group-id-retention`; no new-subject `describe` boundary applies.
- JavaSpec executable: `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- Baseline: Repository 3/3, Java 21 domain 12/12, Maven `test-compile` PASS, Maven domain 12/12.
- RED: one spec example; dry-run proposed one production method synchronization with zero writes; generation added exactly one `RepositoryName name()` stub and failed with expected RepositoryName versus `null` plus one pending stub.
- GREEN: one coherent production edit retained the supplied immutable `RepositoryName`; selected 1/1, Repository 4/4, Java 21 domain 13/13, Maven 13/13, zero pending stubs, no diagnostics.
- Scope: exactly `Repository.java` and `RepositorySpec.java`; expected pre/post hashes pass.
- Patch/tree: sealed patch SHA-256 `a8841327c1cfc054668080f6156e1afd6f4f7ab067f4101faaf991b4e3e6d3d9`; independent replay tree `92758b036003dddbb65adba09086277a0505e6ec`.
- Curation: raw status `BEHAVIOR_VERIFIED`; any SFT candidate is unapproved and requires independent `dataset-curator` review.
