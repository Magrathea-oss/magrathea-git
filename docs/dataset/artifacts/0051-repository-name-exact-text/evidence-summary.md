# Evidence summary — RepositoryName exact-text retention

- Episode: `0051-repository-name-exact-text`
- Slice: `REPOSITORY-NAME-EXACT-TEXT-001`
- Trace: `e04f89ac-fcc2-4c9d-a1d7-9c5ea44d2b60`
- Capture: `RAW_EVENT_STREAM`, 506 sealed events
- Subject: `works.magrathea.git.namespace.catalog.domain.RepositoryName`

## Provenance

The post-exit runtime seal is complete with exit code 0 and no patch-capture error. Independent hashing verified events SHA-256 `0c2ebf320f81eee7d61453720f5ed92de0f6d2d538e504f3fad365295e173e65`, metadata `3c8ef7a15fcfe8580983c5db116256e335198db373dc49ce48f951ac600e2f72`, seal `a13045c4e8c1c6d337040765a1f293d467c3247e743a90a679f83cea02ce33a3`, and complete patch `03f6e36ce751d6edffe942cc3b97e5aad71b1a3e5d3591c2d37a6fd5097fbd21`. All 506 canonical event links and 90 structured tool-call/result groups pass.

Before baseline, JavaSpec selected launcher `1.0.0-RC4-dev-195937f` from the exact Maven JAR whose SHA-256 is `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`. Initial Git was clean at commit/tree `4516a76dddd05d872454df448ddcdb212f360404` / `d852149af1935bca326f5d129c98a2a9dbc90c68`.

Both subject and specification were absent. `javaspec describe` created the initial specification and explicitly no production class. One bounded specification edit introduced one example. The Java 21 dry-run reported the missing record, proposed support plus type generation, applied zero writes, and left production absent. Tool call `call_NJh2UEMCOncpU7jSVtonpgkt|fc_0dfdf98cfffbab00016a8b25df707c87d28873f5d9e4443b0e` was the first production creator and reported:

`Generated record skeleton: src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryName.java`

## RED / GREEN

- Maven `test-compile` baseline passed.
- A disclosed unprofiled JavaSpec baseline stopped on the standalone Java 8 default without source writes.
- Corrected Java 21 JavaSpec baseline passed 4/4; Maven baseline passed 4/4.
- Structural Java 21 RED exited 1 with zero writes; report SHA-256 `529cb5b2c98150975ef75399ab9bbaf9a51deaa641c1383eecf5fa350b2de059`.
- Generated GREEN and focused verification passed 1/1.
- Complete Namespace Catalog JavaSpec passed 5/5 with no pending generation work or stubs.
- Maven passed 5/5; the RepositoryName Surefire report passed 1/1.
- RefactorKit reported no diagnostics; exact diff and whitespace checks passed.

## Scope and curation boundary

Exactly two authorized pure-domain files were added. Production is 102 bytes, SHA-256 `95d2cb9813b386c5ad88c5677c61f2dd200f92cbb4c2860d668d7352b3fcbdc2`; specification is 379 bytes, SHA-256 `4f8c1101a065e88759b8657896acbf82fc732e08d77fc3346153b88cc7043bfc`. The complete seal patch is byte-identical to the bounded patch and binds reconstructed dirty-worktree tree `e4dd2a07919403c02e9110978d02cfd2d7c84ce8`.

Raw behavior is accepted as `BEHAVIOR_VERIFIED`. The installed agent-contract validator passes. A separately named sanitized SFT candidate is derived and must pass the workflow-owned candidate validator, but it remains unapproved until an independent read-only `dataset-curator` review and later append-only decision persistence.
