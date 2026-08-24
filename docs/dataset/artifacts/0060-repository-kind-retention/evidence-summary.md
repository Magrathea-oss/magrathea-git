# Evidence summary — 0060 Repository kind retention

- Source: sealed `RAW_EVENT_STREAM` trace `10d20009-8748-4f0d-97dc-264b849ca171`; 550 canonical events; complete exit 0.
- Boundary: existing `Repository` continuation from episode `0059-repository-name-retention`; no new-subject `describe` boundary applies.
- JavaSpec executable: `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- Baseline: Repository 4/4, Java 21 domain 13/13, Maven `test-compile` PASS, Maven domain 13/13.
- RED: one spec example; dry-run proposed one production method synchronization with zero writes; generation added exactly one `RepositoryKind kind()` stub and failed with expected `GOVERNED` versus `null` plus one pending stub.
- GREEN: one coherent production edit retained the supplied immutable `RepositoryKind`; selected 1/1, Repository 5/5, Java 21 domain 14/14, Maven 14/14, zero pending stubs, no diagnostics.
- Scope: exactly `Repository.java` and `RepositorySpec.java`; expected pre/post hashes pass.
- Patch/tree: sealed patch SHA-256 `d35354ba84c500f715c2a54c280716df23a2015c62eb5552a5bc97a282f5e6f5`; independent tree `4cd2eae4e000719eb1ffb37ff60bd78d7f8715ad`.
- Notes: the final dry-run is only a no-generation check (its behavior executions were skipped); a provider transport failure after evidence capture recovered before handoff.
- Curation: raw status `BEHAVIOR_VERIFIED`; the SFT candidate is unapproved and requires independent `dataset-curator` review.
