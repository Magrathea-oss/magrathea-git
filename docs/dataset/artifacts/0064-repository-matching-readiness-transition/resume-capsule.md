# Resume capsule — Repository matching readiness transition

- **Current commit:** `98ea337ae1e2f78b4f631f5dbe8fe8687dfa098c`
- **Current worktree tree:** `09c60f5858f8136d8768027791431f31085d29c2`
- **Requirement IDs:** `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- **Slice ID:** `ADR-0017-REPOSITORY-MATCHING-READINESS-TRANSITION`
- **Owning implementation agent:** `spec-driven`
- **Trace:** `e8e45c8c-b3d3-4bbd-a4b5-024feeb51821` (`RAW_EVENT_STREAM`, sealed)
- **JavaSpec:** `launcher=1.0.0-RC4-dev-195937f; selectedJar=/home/paperboy/.m2/repository/io/github/jvmspec/javaspec/1.0.0-RC4-dev-195937f/javaspec-1.0.0-RC4-dev-195937f.jar; jarSha256=72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`

## Current behavior

A `RECOVERY_REQUIRED` Repository receiving an exactly matching `RepositoryReadinessVerification` returns a new `READY` Repository preserving repository ID, parent ID, name, and kind. The prior immutable Repository remains `RECOVERY_REQUIRED`.

## File hashes

- `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/Repository.java`
  - SHA-256: `06f543766ab2beb7cad2a18ebfa6d99c9bf046f334271bc4ff2fdb209ecd62cf`
  - Bytes: `1375`
- `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositorySpec.java`
  - SHA-256: `e76b8083ba31b0873f9f50d94d25ee2c1276d73ca9b9be28a6985acb0640e8fa`
  - Bytes: `4794`

## Last evidence

- **Verified:** selected `1/1`; Repository `7/7`; complete domain and Maven `18/18`; affected reactor exit `0`; final generation `NO_CHANGES`; zero pending stubs; no diagnostics; exact two-file patch/tree.
- **Expected RED:** generated transition returned `null`, producing one failed matching-path example plus one pending-stub sentinel.
- **Recovered verification issue:** Maven RC4 initially omitted a proxy inferred only by the newer CLI syntax. The same example was refactored to common chained typed-proxy syntax and all final verification passed.

## Unresolved work

1. Independent read-only `dataset-curator` review and later append-only decision persistence.
2. Mismatch rejection, null transition input, READY replay, custom domain errors, persistence, application orchestration, adapters, and acceptance behavior remain separate future slices.
3. This episode does not establish replay, mismatch handling, or complete Repository remediation.

## Allowed paths for this recorded slice

- `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/Repository.java`
- `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositorySpec.java`
- `docs/dataset/**` (`dataset-writer` only)

## Next permitted action

The planner may delegate the exact candidate, SFT validation, raw episode, events, metadata, seal, sealed patch, trace validation, and partition-family hashes to an independent read-only `dataset-curator`. Do not rewrite immutable evidence or claim mismatch/replay completion.
