# Evidence summary — RepositoryKind exact closed catalogue

- Episode: `0053-repository-kind-exact-closed-catalogue`
- Slice: `SPEC-ADR-0017-REPOSITORY-KIND-001`
- Trace: `7c03abc7-d33f-459d-820a-6e7b6f1dab16`
- Capture: `RAW_EVENT_STREAM`, 486 sealed events
- Subject: `works.magrathea.git.namespace.catalog.domain.RepositoryKind`

## Provenance

The post-exit runtime seal is complete with exit code 0 and no patch-capture error. Independent hashing verified events SHA-256 `733c5bf568ac411777fd1a7b952c1e4be442cd86d6a3b4c2cffc51ec635e5efc`, metadata `5e6d5b2413966f962755734e469fb85c02d89ac4f2158d06b8ba2d2592c07c2b`, seal `b826e0f18641246708361e0ea6595439d3dd400725ae3e800163fa3521a35330`, and complete patch `115000bb07265405d84b124226096b1269093fe2a860fca72a2343cd07582ce4`. All 486 canonical event links and 79 structured tool-call/result groups pass.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-195937f` from the exact Maven JAR whose SHA-256 is `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`. Initial Git was clean at commit/tree `452ddfcbbe0c0e6ac6ed4e662dcc0c043d3218fe` / `7ccd0daa0d2c340b980d1a10d9b65306a4786726`.

Both subject and specification were absent. `javaspec describe` created the initial specification and explicitly no production class. One bounded specification edit introduced one example. The Java 21 dry-run reported the missing enum, proposed one type skeleton, applied zero writes, and left production absent. Tool call `call_AzW06OyuwpgGsRalbXsxxGOx|fc_04296a546d5b2089016a8b4a8f8db487d29832fe9bef248bba` was the first production creator and reported:

`Generated enum skeleton: src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryKind.java`

## RED / GREEN

- JavaSpec baseline passed 6/6; Maven module baseline exited 0.
- Structural Java 21 RED exited 1 with zero writes; generation-report SHA-256 `2a8e740fd0ffbf443b2e893641517fdf4a4915389c8fea10a7385a10bef5e7d8`.
- Generated focused GREEN passed 1/1 with one applied enum-skeleton write and no pending stubs.
- Complete Namespace Catalog JavaSpec passed 7/7 with no pending generation work or stubs.
- Maven module verification exited 0; the RepositoryKind Surefire report passed 1/1.
- RefactorKit reported no diagnostics; exact diff and whitespace checks passed.

## Scope and curation boundary

Exactly two authorized pure-domain files were added. Production is 113 bytes, SHA-256 `ede38ccd76ebf6bd64c3f03d8d2d4a5f9ed2bcb9ec878e9d87c67be98b1b9a20`; specification is 566 bytes, SHA-256 `75776b8fae6895f9e267ec240899a853c66127092d8a8ad88685d5250848e137`. The complete seal patch is byte-identical to the bounded patch and independently reconstructs dirty-worktree tree `770d52130d1234c8b7fa45757868bb6f08515a59` from the sealed base.

Raw behavior is accepted as `BEHAVIOR_VERIFIED`. The installed agent-contract validator passes. A separately named sanitized SFT candidate may be emitted only after its workflow-owned validator passes, and it remains unapproved until an independent read-only `dataset-curator` review and later append-only decision persistence.
