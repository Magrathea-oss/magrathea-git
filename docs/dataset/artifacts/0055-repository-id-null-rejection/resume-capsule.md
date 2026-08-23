# Resume capsule — 0055-repository-id-null-rejection

- Current commit: `39248ec1d8264c4264c668c73c789d27d15c022b`
- Current patch-bound tree: `022b8c7394c1e5b16b47b57e464bd11e8830004e`
- Requirement: `ADR-0017`
- Scenario: `REPOSITORY-ID-NULL-UUID-REJECTION-001`
- Behavior: `RepositoryId(UUID)` rejects `null` with `IllegalArgumentException` and retains non-null caller-supplied UUIDs unchanged.
- Owning agent: `spec-driven`
- Production SHA-256: `c3cb7b00e5792570560b42d1a55861fc56fe83b4bca188dd95f24b7330524cbb`
- Specification SHA-256: `5ba75dc14302a7f7571911066ad4345c5d66bc2a93246934a0fe8e7047237f7a`
- Last verified result: selected JavaSpec 1/1, full subject 2/2, domain 9/9, Maven 9/9, no diagnostics, exact two-file patch/tree checks.
- Last failure: expected JavaSpec RED 0/1 because unchanged production threw nothing. Earlier setup-only exits 127 and 64 were corrected before authoring.
- Unresolved: independent SFT curation; all wider Repository aggregate, application, persistence, adapter, and acceptance work remains outside this slice.
- Allowed implementation files: `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryId.java` and `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositoryIdSpec.java`. Dataset-writer may write only under `docs/dataset/**`.
- JavaSpec fingerprint: launcher `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Next permitted action: planner delegates the exact candidate, validation, raw episode, events, metadata, seal, patch, and partition hashes to an independent read-only `dataset-curator`; do not rewrite raw evidence.
