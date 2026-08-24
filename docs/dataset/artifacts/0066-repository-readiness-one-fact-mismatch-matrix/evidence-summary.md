# Episode 0066 evidence summary

- **Behavior:** A RECOVERY_REQUIRED Repository rejects a RepositoryReadinessVerification when exactly one of repositoryId, parentId, name, or kind differs, throws RepositoryReadinessMismatch, and retains its original state and all admitted facts.
- **Training target:** one pure-domain existing-subject JavaSpec continuation.
- **Raw trace:** `024b5443-394b-4d4f-a610-449f31b759a1`; `437` canonical hash-chained events; seal complete with exit code 0.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-195937f`, selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`, fingerprinted before baseline.
- **RED:** selected 1/1 failed because `RepositoryReadinessMismatch` was expected but nothing was thrown; production SHA-256 remained `06f543766ab2beb7cad2a18ebfa6d99c9bf046f334271bc4ff2fdb209ecd62cf`; generation made zero writes and reported zero pending work/stubs.
- **GREEN:** selected 1/1, Repository 8/8, domain/Maven 20/20, reactor 10886 with zero failures/errors, no diagnostics, and no generation changes.
- **Atomicity:** one JavaSpec example contains one fixed four-case matrix; production adds one exact four-fact guard inside the existing transition and no new production member.
- **Scope:** only `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/Repository.java` and `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositorySpec.java` changed. Null-input, READY replay, persistence, application, serialization, versioning, and other non-domain work are excluded.
- **Tree:** the sealed patch reconstructs `f3fdd528e285fba46e1b5874d5a909605bc66f52` from `e5a06ba80f6cce28dcb8ce7d3cd02e153b0fe545` / `7e42c5f63b9235799bc796eb7b8c4a8f2136eedd`.
- **Curation:** behavior verified; the SFT derivative is only an unapproved candidate pending independent `dataset-curator` review. No reward, RL, preference, evaluation, or promotion artifact is emitted.
