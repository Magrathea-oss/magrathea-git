# Resume capsule — 0062-repository-readiness-verification-tuple

- Commit/tree: `46aa54147422b10c4abfd46b0038458616dfb394` / `aa7b5acfb5f699917b689a9b1626baade8e2f928` (independently reconstructed worktree tree).
- Parent/continuation: none; this is a new subject in the existing repository/aggregate ancestry family.
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `ADR-0017-REPOSITORY-READINESS-VERIFICATION-TUPLE`.
- Owner: `spec-driven`.
- Behavior: `RepositoryReadinessVerification` preserves one exact supplied `RepositoryId`, parent `GroupId`, `RepositoryName`, and `RepositoryKind` as one affirmative decision tuple.
- Files: production `fbb80040f9b405871cb8b3cb87ce5446d04ba04d81f39493c8cd486138c3f53d` (192 bytes); specification `c0e36f9c5320a650a5a4f182a4f4246ec01111a8c8d57a42b5e017517bc6470c` (1,154 bytes).
- Verified: strict describe/generate boundary; write-free structural RED; generated/selected 1/1; Java 21 domain and Maven module 16/16; reactor PASS; zero pending work/stubs; no diagnostics; exact patch/tree.
- Last failures: expected dry-run structural RED; one pre-authoring default Java 8 profile preflight failed and was corrected by the explicit Java 21 baseline.
- JavaSpec: `1.0.0-RC4-dev-195937f`, source commit `195937f0d439d0f154f9e9b5d74219f642f5cb08`, selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation; null-fact invariants and Repository transition behavior remain separate slices.
- Allowed files: the two RepositoryReadinessVerification paths above; `docs/dataset/**` remains dataset-writer-only.
- Next: planner delegates the exact candidate/raw/validation/seal hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
