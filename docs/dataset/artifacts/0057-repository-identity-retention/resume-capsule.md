# Resume capsule — 0057-repository-identity-retention

- Commit/tree: `c6e8998ca52c5672ce7b986da33c3703f08c327c` / `90a09459dbcc92fad8d50e61903fdb0766a68a33` (patch-bound).
- Parent/continuation: `0056-repository-controlled-admission-factory` / `repository-identity-retention`.
- Requirements: `ADR-0017`; slice `ADR-0017-REPOSITORY-ID-RETENTION`.
- Owner: `spec-driven`.
- Behavior: Repository admission retains supplied `RepositoryId` and exposes it through `id()`.
- Files: Repository `fa0a6c86b9bda8752875c4bb9398886a3e009b7e2ad853719c2e1460cda4e05d` (474 bytes); RepositorySpec `d5adba1c511eb497619e209fb01dda2dcafdf781aa6d4f72baee5f3ee93bf9bc` (1539 bytes).
- Verified: selected 1/1, Repository 2/2, domain 11/11, zero pending, Maven module/reactor, Surefire 2/2, no diagnostics, exact patch/tree.
- Last failures: corrected setup mismatches; expected RED; preview-only pollution removed.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent curation and later aggregate/non-domain behavior.
- Next: planner delegates exact hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
