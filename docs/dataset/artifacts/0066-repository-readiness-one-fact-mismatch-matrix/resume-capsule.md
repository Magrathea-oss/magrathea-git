# Resume capsule — 0066-repository-readiness-one-fact-mismatch-matrix

- Current commit: `e5a06ba80f6cce28dcb8ce7d3cd02e153b0fe545`
- Current worktree tree: `f3fdd528e285fba46e1b5874d5a909605bc66f52`
- Requirement IDs: `ADR-0017, BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1, BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Scenario/slice ID: `ADR-0017-REPOSITORY-READINESS-ONE-FACT-MISMATCH`
- Behavior: A RECOVERY_REQUIRED Repository rejects a RepositoryReadinessVerification when exactly one of repositoryId, parentId, name, or kind differs, throws RepositoryReadinessMismatch, and retains its original state and all admitted facts.
- Owning implementation agent: `spec-driven`
- Production SHA-256: `5bef591f5c90dee96bc9903a68a5f46f1cc1f37fcbe5792e8d1758de5ef744fc`
- Specification SHA-256: `3e41a5445c26de720fef706544a13e9d9a27399a79b1062ae4ec28e1f92385b3`
- Last verified result: selected 1/1; Repository 8/8; domain/Maven 20/20; reactor 10886 PASS; no diagnostics; zero pending generation.
- Last failure: meaningful RED expected `RepositoryReadinessMismatch`, but nothing was thrown; production stayed unchanged.
- Unresolved work: independent read-only dataset-curator review only. Null-input, READY replay, and non-domain behavior are outside this episode and require separate approved slices/traces.
- Allowed source files: `namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/Repository.java`, `namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositorySpec.java`
- JavaSpec fingerprint: launcher `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`
- Next permitted action: planner delegates the exact candidate/validation/raw/events/metadata/seal/patch/trace-validation/manifest hash bundle to `dataset-curator`; do not rewrite any hashed artifact.
