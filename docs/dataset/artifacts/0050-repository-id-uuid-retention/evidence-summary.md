# Evidence summary — RepositoryId UUID retention

- Episode: `0050-repository-id-uuid-retention`
- Slice: `REPOSITORY-ID-UUID-RETENTION-001`
- Trace: `177a6dbf-960a-411f-b291-18b68d5d4707`
- Capture: `RAW_EVENT_STREAM`, 360 sealed events
- Subject: `works.magrathea.git.namespace.catalog.domain.RepositoryId`

## Provenance

The runtime seal is complete with exit code 0. Independent hashing verified events SHA-256 `6b4a7f2eee2423b7bc24fbf7aa959bb772a57b0d03ce40a74a781dca86745395`, metadata `cb0a5807d0f9f5c11dd67cfb793f33d27032e273f3e3c0c798cdfec61e7e29db`, seal `b058f9b2ea04cc058dd44d286312d4aeee4b6da5053aac116ba3cd4a50615781`, and patch `a9e245e179e9661be487388f3207c5fb501b159121e0da9d673e523d1f746fbd`. All 360 canonical event links and 67 structured tool-call/result groups pass.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-195937f` from the exact Maven JAR whose SHA-256 is `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`. Initial Git was clean at commit/tree `4804bc421f29df3741e05dfc703977f8f987ec35` / `04f7801321337bf29df5ab9a877fab3780a215bb`.

Both subject and specification were absent. `javaspec describe` created the initial specification and explicitly no production class. After one specification edit, the authoritative Java 21 dry-run reported the missing record, two planned writes, zero applied writes, and no production output. The production path remained absent immediately before generation.

The first production creator was tool call `call_un0oYUjjXFjrKaTPBQgVyXwA|fc_0e9112b534c4a26f016a8b159c11ec87d2b83f2ff341a245dd`, which reported:

`Generated record skeleton: src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryId.java`

The generation report records both writes as applied, no pending work, and no pending stubs.

## RED / GREEN

- Existing focused baseline: JavaSpec 2/2 passed.
- Maven module baseline: exited 0.
- Non-evidence incident: an unprofiled dry-run stopped on the Java 8 record profile with no writes.
- Structural RED: Java 21 dry-run exited 1, reported the missing record, and wrote no files.
- Generated GREEN: selected behavior passed 1/1.
- Focused no-generation verification: 1/1 passed with zero pending generation work/stubs.
- Complete namespace-catalog JavaSpec: 4/4 passed.
- `./mvnw -q -pl namespace-catalog-domain test -Dstyle.color=never`: exited 0; RepositoryId Surefire report records 1 test, zero failures/errors/skips.
- RefactorKit diagnostics: no diagnostics.
- Git diff checks: passed.

## Scope and curation gate

Exactly two authorized pure-domain files were added. Production SHA-256 is `8802f89cb89bb9bef6fd4a35e37908fdb8eb9911ab5c9bf3195a057456002767`; specification SHA-256 is `7f157a28390a43e39de7fbe8c0d9b2338d50ef5e98ee9b45b8d969acb3ff6891`. The complete sealed patch reconstructs dirty-worktree tree `06385593d1e5d712f4112a63a4c98c2965d21812` from the base tree.

Raw behavior is accepted as `BEHAVIOR_VERIFIED`. SFT derivation is blocked because the installed agent-contract validator reports four parent-owned `AGENTS.md` policy gaps. No candidate, reward, RL sidecar, preference view, evaluation case, or final curation approval is emitted. A clean spec-driven rerun is not required; parent policy correction and a fresh dataset-writer derivation are required.
