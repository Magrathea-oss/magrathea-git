# Resume capsule — 0063-repository-readiness-verification-null-rejection

- Current commit: `0737f70031c32350e68a4c886ec96fe6fe4ab9a9`
- Current patch-bound tree: `078c6bfd297cf3350ef795ad597c5f6d5d17d62f`
- Parent episode: `0062-repository-readiness-verification-tuple`
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Scenario/slice: `ADR-0017-REPOSITORY-READINESS-VERIFICATION-NULL-REJECTION`
- Behavior: `RepositoryReadinessVerification` rejects construction with `IllegalArgumentException` when any one of `repositoryId`, `parentId`, `name`, or `kind` is null, while preserving the complete-tuple behavior.
- Owning agent: `spec-driven`
- Production SHA-256: `629f53e8c1d5cc6e17e6105be7dc31f3a858257902ab8b24fe7db7d57ea7264f` (470 bytes)
- Specification SHA-256: `fddacfa2fb651dbfe436ef3e9268815a130f30de48264f9abb1be9a4d3214030` (2,568 bytes)
- Last verified result: focused JavaSpec 1/1, complete subject 2/2, complete domain 17/17, Maven module 17/17, full 26-project reactor PASS, no diagnostics, exact two-file patch/tree checks.
- Last failure: expected focused JavaSpec RED 0/1 because unchanged production threw nothing. An initial default launcher lookup failed before the exact executable was fingerprinted; no baseline or edit preceded the successful fingerprint.
- JavaSpec fingerprint: launcher `1.0.0-RC4-dev-195937f`, source commit `195937f0d439d0f154f9e9b5d74219f642f5cb08`, selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation; Repository transitions, mismatch/replay, custom errors, persistence, application, adapter, and acceptance behavior remain outside this slice.
- Allowed implementation files: `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessVerification.java` and `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessVerificationSpec.java`. Dataset-writer may write only under `docs/dataset/**`.
- Next permitted action: planner delegates the exact candidate, validation, raw episode, events, metadata, seal, patch, trace-validation, and partition hashes to an independent read-only `dataset-curator`; immutable evidence must not be rewritten.
