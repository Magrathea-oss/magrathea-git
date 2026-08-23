# Evidence summary — RepositoryState exact lifecycle catalogue

- Episode: `0054-repository-state-exact-lifecycle-catalogue`
- Slice: `ADR-0017-REPOSITORY-STATE-CATALOGUE-001`
- Trace: `3c309628-8fa9-49f5-9b1e-6c24bcdff2d3`
- Capture: `RAW_EVENT_STREAM`, 516 sealed events
- Subject: `works.magrathea.git.namespace.catalog.domain.RepositoryState`

## Provenance

The post-exit runtime seal is complete with exit code 0 and no patch-capture error. Independent hashing verified events SHA-256 `82e7e4a7e1fd39b5f3e51b2aa082730f6a9125ac536e841397934c1d146ed888`, metadata `da5b358582bdf391bc237ca90269da5c4183803b3dec91583e7770067bd74c8d`, seal `18efe69ec5f2b57bf6076b5ca5181f39d0bfb944f3885df34e48fd44371a715d`, and complete patch `70f20cbce7c12f531fb6e4cd18dc95a3c45337f028c77f36025bc2e271bcbe43`. All 516 canonical event links and 84 structured tool-call/result groups pass.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-195937f` from the exact Maven JAR whose SHA-256 is `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`. Initial Git was clean at commit/tree `be4013b90d683f17d686fc0a78305bdb391b2bd0` / `cc7a2ec0f9b8be459e7594a858fcef61d6ca59bd`.

Both subject and specification were absent. `javaspec describe` created the initial specification and explicitly no production class. One bounded specification edit introduced one example. The Java 21 dry-run reported the missing enum, proposed one type skeleton, applied zero writes, and left production absent. Tool call `call_URvGhBEjsN5C3XB5DdDzRVd4|fc_0f9d5cdcb837fbaf016a8b56910dd887d2814bbdb6dc6845cd` was the first production creator and reported:

`Generated enum skeleton: src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryState.java`

## RED / GREEN

- Successful closest-behavior baseline passed 1/1; complete Java 21 domain baseline passed 7/7; Maven baseline passed.
- Retained setup shows an optional report-directory exit 70 and an unprofiled Java-8 compatibility exit 64 before those successful pre-edit baselines; neither changed source or represented a project semantic failure.
- Structural Java 21 RED exited 1 with zero writes; generation-report SHA-256 `27ce78f4904328e97101dd0153420706ef8b3f96a3d44282a78914b6ffda22d1`.
- Generated and independent focused GREEN passed 1/1 with no pending stubs or later generation changes.
- Complete Namespace Catalog JavaSpec passed 8/8 with no pending generation work or stubs.
- Maven module verification passed; the RepositoryState Surefire report passed 1/1 and aggregate reports show 8/8.
- RefactorKit reported no diagnostics; exact diff and whitespace checks passed.

## Scope and curation boundary

Exactly two authorized pure-domain files were added. Production is 121 bytes, SHA-256 `4107569f95c78eac5bd5aabd158874bdaf646affc43d687fa23dc981c3c1e79b`; specification is 570 bytes, SHA-256 `f3fac4569aa6d8cb5d2f7e4b9eecc8fd6f6fbcda71c0927883d0103734f3d3ce`. The complete seal patch is byte-identical to the bounded patch and independently reconstructs dirty-worktree tree `77c2371a346f617564a8d424a9a7f44167d9c82d` from the sealed base.

Raw behavior is accepted as `BEHAVIOR_VERIFIED`. The installed agent-contract validator passes. A separately named sanitized SFT candidate may be emitted only after its workflow-owned validator passes, and it remains unapproved until an independent read-only `dataset-curator` review and later append-only decision persistence.
