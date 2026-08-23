# Resume capsule — 0052-repository-name-compatibility-grammar-rejection

- Current commit: `1733a5257b4e133fea04f24a0fec78b18a6c9678`
- Current worktree tree: `3f97882145b7fcada2a3d38d7cac51d588f93706`
- Parent episode: `0051-repository-name-exact-text`
- Requirement IDs: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Slice ID: `REPOSITORY-NAME-COMPATIBILITY-GRAMMAR-REJECTION-001`
- Owning implementation agent: `spec-driven`
- Behavior: `RepositoryName` rejects null and every value outside `[A-Za-z0-9][A-Za-z0-9._-]{0,99}` with `IllegalArgumentException`.
- Production SHA-256: `60906c4bfdd85939348cd0b9518695b4672190f7dfeede425e49a34409ba6f16`
- Specification SHA-256: `55871acd2ed1d8b0ee0580f28f79ca16be7ee4f9d31600b12c9cf02210ad98bf`
- Sealed patch SHA-256: `9d42db7ae93783a592f0e2417625b478b4c8b2f62dd42f5acef31b652e7f2a4d`
- Last verified result: selected JavaSpec 1/1, subject 2/2, Namespace Catalog 6/6, Maven PASS, no pending work/stubs, affected-module diagnostics clean.
- Last failure/stop: expected RED failed 0/1 because unchanged production threw nothing. Corrected pre-baseline invocation incidents and broad-diagnostic limitation remain raw but were not terminal.
- JavaSpec fingerprint: `launcher=1.0.0-RC4-dev-195937f; jarSha256=72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`
- Allowed implementation files: `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryName.java`, `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositoryNameSpec.java`
- Unresolved work: independent dataset-curator review; wider Repository aggregate/application/infrastructure remediation remains outside this slice.
- Next permitted action: planner delegates the exact candidate, validation, raw, events, metadata, seal, patch, and partition-family hashes to an independent read-only `dataset-curator`.
