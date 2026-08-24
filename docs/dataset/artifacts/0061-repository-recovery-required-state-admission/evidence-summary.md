# Evidence summary — 0061 Repository recovery-required admission state

- Source: sealed `RAW_EVENT_STREAM` trace `933ef1b2-80b4-446c-b507-7bc96c1937d9`; 539 canonical events; complete exit 0.
- Boundary: existing `Repository` continuation from episode `0060-repository-kind-retention`; no new-subject `describe` boundary applies.
- JavaSpec executable: `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- Baseline: Repository 5/5, corrected Java 21 domain 14/14, Maven `test-compile` and domain tests PASS.
- RED: one specification example; dry-run proposed one production method synchronization with zero writes; generated-support compilation failed on the absent `state()`; generation then added exactly one `RepositoryState state()` stub and failed with `RECOVERY_REQUIRED` versus `null` plus one pending stub.
- GREEN: one coherent production edit introduced immutable admission state initialized by `admitRecoveryRequired(...)`; selected 1/1, Repository 6/6, Java 21 domain 15/15, Maven domain and full reactor PASS, zero pending stubs, no diagnostics.
- Scope: exactly `Repository.java` and `RepositorySpec.java`; expected pre/post hashes pass.
- Patch/tree: sealed patch SHA-256 `7e62f935216ec6898844ad194f8f2c2d65e7baa71c4b798d3358bb2c6f643639`; independent tree `335b1049c4d7117a9d62d55623673ab0e26c017f`.
- Reactor: complete 2455-line log SHA-256 `d751c6ee1e66450ce48605eddc72f4e3269f61d8b77275d624812ee17cae29bf`; 93 passing scenario summaries and zero failure/error markers.
- Curation: raw status `BEHAVIOR_VERIFIED`; the SFT candidate is unapproved and requires independent `dataset-curator` review.
